package com.litex.pro.browser

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class TabSessionStore private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("litex_tab_session", Context.MODE_PRIVATE)

    fun save(tabs: List<BrowserTab>, activeId: String?) {
        val arr = JSONArray()
        tabs.filter { !it.incognito }.take(20).forEach {
            arr.put(JSONObject().apply {
                put("id", it.id); put("url", it.url); put("title", it.title)
            })
        }
        prefs.edit().putString(KEY_TABS, arr.toString()).putString(KEY_ACTIVE, activeId ?: "").apply()
    }

    fun restore(): Pair<List<BrowserTab>, String?> {
        return try {
            val arr = JSONArray(prefs.getString(KEY_TABS, "[]"))
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(BrowserTab(o.optString("id"), o.optString("url"), o.optString("title", "New Tab")))
                }
            }.filter { it.id.isNotBlank() && it.url.isNotBlank() }
            list to prefs.getString(KEY_ACTIVE, null)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) { emptyList<BrowserTab>() to null }
    }

    fun clear() { prefs.edit().clear().apply() }

    companion object {
        private const val KEY_TABS = "tabs"
        private const val KEY_ACTIVE = "active"
        @Volatile private var instance: TabSessionStore? = null
        fun getInstance(context: Context): TabSessionStore = instance ?: synchronized(this) {
            instance ?: TabSessionStore(context).also { instance = it }
        }
    }
}
