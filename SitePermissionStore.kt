package com.litex.pro.browser

import android.content.Context
import org.json.JSONObject

class SitePermissionStore private constructor(context: Context) {
    data class Entry(val host: String, val permissions: Map<String, Boolean>)
    private val prefs = context.applicationContext.getSharedPreferences("litex_site_permissions", Context.MODE_PRIVATE)

    @Synchronized fun isAllowed(host: String, type: String): Boolean = JSONObject(prefs.getString(host, "{}")).optBoolean(type, false)
    @Synchronized fun setAllowed(host: String, type: String, allowed: Boolean) {
        if (host.isBlank()) return
        val obj=JSONObject(prefs.getString(host,"{}")); obj.put(type,allowed); prefs.edit().putString(host,obj.toString()).apply()
    }
    @Synchronized fun revoke(host: String, type: String? = null) {
        if (type == null) prefs.edit().remove(host).apply() else { val o=JSONObject(prefs.getString(host,"{}")); o.remove(type); if(o.length()==0) prefs.edit().remove(host).apply() else prefs.edit().putString(host,o.toString()).apply() }
    }
    fun entries(): List<Entry> = prefs.all.keys.sorted().mapNotNull { host -> try { val o=JSONObject(prefs.getString(host,"{}")); val map=o.keys().asSequence().associateWith { o.optBoolean(it,false) }; Entry(host,map) } catch(_:Exception){null} }
    fun clear() = prefs.edit().clear().apply()
    companion object { @Volatile private var instance: SitePermissionStore?=null; fun getInstance(context: Context)=instance ?: synchronized(this){instance ?: SitePermissionStore(context).also{instance=it}} }
}
