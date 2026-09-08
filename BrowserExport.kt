package com.litex.pro.data.pro

import com.litex.pro.domain.BrowserSnapshot
import org.json.JSONArray
import org.json.JSONObject

object BrowserExport {
    fun toJson(snapshot: BrowserSnapshot): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("workspaces", JSONArray().apply {
            snapshot.workspaces.forEach {
                put(JSONObject().put("id", it.id).put("name", it.name)
                    .put("createdAt", it.createdAt).put("color", it.color))
            }
        })
        root.put("groups", JSONArray().apply {
            snapshot.groups.forEach {
                put(JSONObject().put("id", it.id).put("workspaceId", it.workspaceId)
                    .put("name", it.name).put("collapsed", it.collapsed)
                    .put("tabIds", JSONArray().apply { it.tabIds.forEach { tabId -> put(tabId) } }))
            }
        })
        root.put("tabs", JSONArray().apply {
            snapshot.tabs.forEach {
                put(JSONObject().put("id", it.id).put("url", it.url).put("title", it.title)
                    .put("incognito", it.incognito).put("createdAt", it.createdAt))
            }
        })
        return root.toString(2)
    }
}
