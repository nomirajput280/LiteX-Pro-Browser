package com.litex.pro.vpn

import android.content.Context
import com.litex.pro.data.PreferencesManager
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import com.wireguard.crypto.KeyPair
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.util.UUID

/** Real VPN controller using the embeddable WireGuard userspace backend.
 * Free tier: Cloudflare WARP registration (no paid account required).
 * Premium tier: import/paste a valid WireGuard configuration from the user's paid provider.
 */
class VpnManager private constructor(private val context: Context) {
    private val prefs = PreferencesManager.getInstance(context)
    private val backend = GoBackend(context.applicationContext)
    private var activeTunnel: AppTunnel? = null
    private var activeConfig: Config? = null

    data class Profile(val id: String, val name: String, val tier: String, val config: String)
    data class State(val connected: Boolean, val profile: String, val tier: String, val message: String)

    fun state(): State = State(
        connected = activeTunnel != null,
        profile = prefs.vpnProfileName,
        tier = prefs.vpnTier,
        message = if (activeTunnel != null) "Protected by WireGuard" else "Disconnected"
    )

    fun hasConfig(): Boolean = prefs.vpnConfig.isNotBlank()

    fun vpnPrepareIntent(): android.content.Intent? = android.net.VpnService.prepare(context)

    fun profiles(): List<Profile> {
        val stored = prefs.vpnConfig
        return buildList {
            if (stored.isNotBlank()) add(Profile("stored", prefs.vpnProfileName.ifBlank { "Imported VPN" }, prefs.vpnTier, stored))
        }
    }

    suspend fun registerFreeWarp(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val keyPair = KeyPair()
            val installId = UUID.randomUUID().toString().replace("-", "").take(22)
            val body = JSONObject().apply {
                put("key", keyPair.publicKey.toBase64())
                put("install_id", installId)
                put("fcm_token", "$installId:litex-pro")
                put("tos", "2026-09-07T00:00:00.000Z")
                put("model", "LiteX Pro Android")
                put("serial_number", installId)
                put("locale", context.resources.configuration.locales[0].toLanguageTag())
                put("type", "Android")
                put("warp_enabled", true)
            }
            val client = OkHttpClient()
            val request = Request.Builder()
                .url("https://api.cloudflareclient.com/v0/reg")
                .header("CF-Client-Version", "a-6.10-2158")
                .header("User-Agent", "LiteX-Pro-Android")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            val response = client.newCall(request).execute()
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) error("Free VPN registration failed (${response.code})")
            val root = JSONObject(text)
            val cfg = root.optJSONObject("config") ?: error("Free VPN provider returned no WireGuard configuration")
            val iface = cfg.getJSONObject("interface")
            val addresses = iface.getJSONObject("addresses")
            val peers = cfg.getJSONArray("peers")
            require(peers.length() > 0) { "Free VPN provider returned no peer" }
            val peer = peers.getJSONObject(0)
            val endpoint = peer.getJSONObject("endpoint")
            val endpointHost = endpoint.optString("host").ifBlank { endpoint.optString("v4") }
            require(endpointHost.isNotBlank()) { "Free VPN provider returned no endpoint" }
            val wg = """
                [Interface]
                PrivateKey = ${keyPair.privateKey.toBase64()}
                Address = ${addresses.optString("v4")}/32
                DNS = 1.1.1.1, 1.0.0.1

                [Peer]
                PublicKey = ${peer.getString("public_key")}
                AllowedIPs = 0.0.0.0/0, ::/0
                Endpoint = $endpointHost
                PersistentKeepalive = 25
            """.trimIndent()
            Config.parse(ByteArrayInputStream(wg.toByteArray(StandardCharsets.UTF_8)))
            prefs.vpnConfig = wg
            prefs.vpnProfileName = "LiteX Free VPN"
            prefs.vpnTier = "FREE"
            prefs.vpnServer = "Cloudflare WARP"
            "Free VPN profile created"
        }
    }

    fun saveImportedConfig(name: String, tier: String, configText: String): Result<Unit> = runCatching {
        Config.parse(ByteArrayInputStream(configText.toByteArray(StandardCharsets.UTF_8)))
        prefs.vpnConfig = configText.trim()
        prefs.vpnProfileName = name.ifBlank { "Imported WireGuard" }
        prefs.vpnTier = tier
        prefs.vpnServer = "Custom WireGuard"
    }

    fun disconnect() {
        val tunnel = activeTunnel ?: return
        runCatching { backend.setState(tunnel, Tunnel.State.DOWN, null) }
        activeTunnel = null
        activeConfig = null
        prefs.vpnEnabled = false
    }

    fun connect(): Result<Unit> = runCatching {
        val text = prefs.vpnConfig
        require(text.isNotBlank()) { "No VPN profile is configured" }
        val config = Config.parse(ByteArrayInputStream(text.toByteArray(StandardCharsets.UTF_8)))
        val tunnel = AppTunnel(prefs.vpnProfileName.ifBlank { "LiteX VPN" })
        backend.setState(tunnel, Tunnel.State.UP, config)
        activeTunnel = tunnel
        activeConfig = config
        prefs.vpnEnabled = true
    }

    private class AppTunnel(private val tunnelName: String) : Tunnel {
        override fun getName(): String = tunnelName
        override fun onStateChange(newState: Tunnel.State) = Unit
        override fun toString(): String = tunnelName
    }

    companion object {
        @Volatile private var instance: VpnManager? = null
        fun getInstance(context: Context): VpnManager = instance ?: synchronized(this) {
            instance ?: VpnManager(context.applicationContext).also { instance = it }
        }
    }
}
