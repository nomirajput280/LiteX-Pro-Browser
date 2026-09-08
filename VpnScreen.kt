package com.litex.pro.ui.screens

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litex.pro.ui.theme.*
import com.litex.pro.vpn.VpnManager
import kotlinx.coroutines.launch

@Composable
fun VpnScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val manager = remember { VpnManager.getInstance(context) }
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(manager.state()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var configDialog by remember { mutableStateOf(false) }
    var configName by remember { mutableStateOf("") }
    var configText by remember { mutableStateOf("") }
    var tier by remember { mutableStateOf("PREMIUM") }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            val result = manager.connect()
            message = result.exceptionOrNull()?.message ?: "VPN connected"
            state = manager.state()
        } else {
            message = "VPN permission was not granted"
        }
    }
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Unable to read configuration")
        }.onSuccess { text ->
            configText = text
            if (configName.isBlank()) configName = "Imported WireGuard"
            configDialog = true
        }.onFailure { message = it.message ?: "Unable to import configuration" }
    }

    Column(Modifier.fillMaxSize().background(DeepBlack).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = PureWhite) }; Text("VPN", color = PureWhite, fontSize = 22.sp) }
        Card(colors = CardDefaults.cardColors(containerColor = if (state.connected) Color(0xFF103D2A) else DarkSurface), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (state.connected) Icons.Default.VerifiedUser else Icons.Default.VpnKey, null, tint = if (state.connected) Color(0xFF65E49A) else NeonCyan, modifier = Modifier.size(52.dp))
                Spacer(Modifier.height(10.dp))
                Text(if (state.connected) "Protected" else "You are unprotected", color = PureWhite, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(state.profile.ifBlank { "No VPN profile" }, color = SoftGray, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                Button(onClick = {
                    if (state.connected) { manager.disconnect(); state = manager.state(); message = "VPN disconnected" }
                    else if (!manager.hasConfig()) message = "Create a Free VPN profile or import your Premium provider configuration first"
                    else {
                        val intent = manager.vpnPrepareIntent()
                        if (intent != null) vpnPermissionLauncher.launch(intent)
                        else { val r = manager.connect(); message = r.exceptionOrNull()?.message ?: "VPN connected"; state = manager.state() }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text(if (state.connected) "Disconnect" else "Connect") }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (message.isNotBlank()) Text(message, color = if (message.contains("connected", true)) NeonCyan else Color(0xFFFFB4AB), fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))

        VpnCard("Free VPN", "Free WireGuard-based WARP profile", "No subscription required") {
            Button(enabled = !busy, onClick = {
                scope.launch {
                    busy = true; message = "Creating free VPN profile…"
                    val result = manager.registerFreeWarp()
                    message = result.getOrElse { it.message ?: "Free VPN setup failed" }
                    if (result.isSuccess) {
                        val intent = manager.vpnPrepareIntent()
                        if (intent != null) vpnPermissionLauncher.launch(intent)
                        else {
                            val connect = manager.connect()
                            message = connect.exceptionOrNull()?.message ?: "Free VPN connected"
                            state = manager.state()
                                        }
                    }
                    state = manager.state(); busy = false
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Setting up…" else "Connect Free VPN") }
        }

        VpnCard("Premium VPN", "Use your paid provider's WireGuard profile", "Fast servers • provider-controlled subscription") {
            OutlinedButton(onClick = { tier = "PREMIUM"; fileLauncher.launch(arrayOf("text/plain", "application/octet-stream", "application/x-wireguard")) }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.UploadFile, null); Spacer(Modifier.width(6.dp)); Text("Import .conf") }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { tier = "PREMIUM"; configName = "Premium WireGuard"; configText = ""; configDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("Paste WireGuard config") }
        }

        VpnCard("Security", "Real encrypted tunnel • Android system VPN permission", "WireGuard userspace backend; one active tunnel at a time") {
            Text("LiteX Pro does not fake VPN status. A connection is shown only after the WireGuard backend accepts the profile and Android grants VPN permission.", color = SoftGray, fontSize = 11.sp)
        }
    }

    if (configDialog) AlertDialog(
        onDismissRequest = { configDialog = false },
        title = { Text("WireGuard profile") },
        text = {
            Column {
                OutlinedTextField(configName, { configName = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Profile name") })
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(configText, { configText = it }, modifier = Modifier.fillMaxWidth().height(220.dp), label = { Text("[Interface] / [Peer] configuration") })
            }
        },
        confirmButton = { TextButton(onClick = {
            val r = manager.saveImportedConfig(configName, tier, configText)
            message = r.exceptionOrNull()?.message ?: "VPN profile saved"
            state = manager.state(); configDialog = false
        }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { configDialog = false }) { Text("Cancel") } }
    )
}

@Composable private fun VpnCard(title: String, subtitle: String, note: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = DarkSurface), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Shield, null, tint = NeonCyan); Spacer(Modifier.width(10.dp)); Column { Text(title, color = PureWhite, fontWeight = FontWeight.Bold); Text(subtitle, color = SoftGray, fontSize = 11.sp) } }
            Spacer(Modifier.height(5.dp)); Text(note, color = SoftGray, fontSize = 10.sp); Spacer(Modifier.height(10.dp)); content()
        }
    }
}
