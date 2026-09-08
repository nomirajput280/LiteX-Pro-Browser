package com.litex.pro.data

import android.content.Context
import android.content.SharedPreferences
import com.litex.pro.ai.AIProvider
import com.litex.pro.security.SecureStore

class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("litex_pro_prefs", Context.MODE_PRIVATE)
    private val secure = SecureStore.getInstance(context)
    init {
        // One-time migration from v4 plaintext preferences to Android Keystore storage.
        val oldVpn = prefs.getString("vpn_config", "").orEmpty()
        if (oldVpn.isNotBlank() && secure.get("vpn_config").isBlank()) secure.put("vpn_config", oldVpn)
        AIProvider.entries.forEach { provider ->
            val oldKey = prefs.getString("api_key_${provider.id}", "").orEmpty()
            if (oldKey.isNotBlank() && secure.get("api_key_${provider.id}").isBlank()) secure.put("api_key_${provider.id}", oldKey)
        }
        if (oldVpn.isNotBlank()) prefs.edit().remove("vpn_config").apply()
        AIProvider.entries.forEach { provider -> prefs.edit().remove("api_key_${provider.id}").apply() }
    }
    var dataSaverEnabled: Boolean get()=prefs.getBoolean("data_saver",true) set(v)=prefs.edit().putBoolean("data_saver",v).apply()
    var adBlockerEnabled: Boolean get()=prefs.getBoolean("ad_blocker",true) set(v)=prefs.edit().putBoolean("ad_blocker",v).apply()
    var darkMode: Boolean get()=prefs.getBoolean("dark_mode",true) set(v)=prefs.edit().putBoolean("dark_mode",v).apply()
    var maxThreads: Int get()=prefs.getInt("max_threads",4) set(v)=prefs.edit().putInt("max_threads",v.coerceIn(1,16)).apply()
    var maxConcurrentDownloads: Int get()=prefs.getInt("max_concurrent_downloads",2) set(v)=prefs.edit().putInt("max_concurrent_downloads",v.coerceIn(1,4)).apply()
    var searchEngine: String get()=prefs.getString("search_engine","Google")?:"Google" set(v)=prefs.edit().putString("search_engine",v).apply()
    var onboardingCompleted: Boolean get()=prefs.getBoolean("onboarding_completed",false) set(v)=prefs.edit().putBoolean("onboarding_completed",v).apply()
    var aiAssistantEnabled: Boolean get()=prefs.getBoolean("ai_assistant",true) set(v)=prefs.edit().putBoolean("ai_assistant",v).apply()
    var selectedAIProvider: String get()=prefs.getString("selected_ai_provider",AIProvider.GROK.id)?:AIProvider.GROK.id set(v)=prefs.edit().putString("selected_ai_provider",v).apply()
    var vpnEnabled: Boolean get()=prefs.getBoolean("vpn_enabled",false) set(v)=prefs.edit().putBoolean("vpn_enabled",v).apply()
    var vpnServer: String get()=prefs.getString("vpn_server","Auto")?:"Auto" set(v)=prefs.edit().putString("vpn_server",v).apply()
    var vpnProfileName: String get()=prefs.getString("vpn_profile_name","")?:"" set(v)=prefs.edit().putString("vpn_profile_name",v).apply()
    var vpnTier: String get()=prefs.getString("vpn_tier","FREE")?:"FREE" set(v)=prefs.edit().putString("vpn_tier",v).apply()
    var vpnConfig: String get()=secure.get("vpn_config") set(v)=secure.put("vpn_config",v.trim())
    var language: String get()=prefs.getString("language","English")?:"English" set(v)=prefs.edit().putString("language",v).apply()
    var cloudBoost: Boolean get()=prefs.getBoolean("cloud_boost",true) set(v)=prefs.edit().putBoolean("cloud_boost",v).apply()
    var notificationsEnabled: Boolean get()=prefs.getBoolean("notifications_enabled",true) set(v)=prefs.edit().putBoolean("notifications_enabled",v).apply()
    var defaultBrowserPrompted: Boolean get()=prefs.getBoolean("default_browser_prompted",false) set(v)=prefs.edit().putBoolean("default_browser_prompted",v).apply()
    fun getApiKey(id:String)=secure.get("api_key_$id")
    fun setApiKey(id:String,key:String)=secure.put("api_key_$id",key.trim())
    fun getAIModel(id:String)=prefs.getString("ai_model_$id", AIProvider.fromId(id).defaultModel) ?: AIProvider.fromId(id).defaultModel
    fun setAIModel(id:String,model:String)=prefs.edit().putString("ai_model_$id",model.trim()).apply()
    fun hasAnyApiKey()=AIProvider.entries.any{getApiKey(it.id).isNotBlank()}
    companion object { @Volatile private var instance: PreferencesManager?=null; fun getInstance(context:Context)=instance ?: synchronized(this){instance ?: PreferencesManager(context).also{instance=it}} }
}
