package com.litex.pro.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Persistent browser library: history, bookmarks, bookmark folders and privacy counters. */
class BrowserDataStore private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("litex_browser_data", Context.MODE_PRIVATE)

    data class HistoryEntry(val url: String, val title: String, val timestamp: Long)
    data class BookmarkEntry(val url: String, val title: String, val folder: String, val favorite: Boolean, val timestamp: Long)
    data class PrivacyStats(val blockedRequests: Long, val trackerRequests: Long, val permissionPrompts: Long, val secureNavigations: Long)

    @Synchronized fun addHistory(url: String, title: String) {
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("data:")) return
        val items = history().filterNot { it.url == url }.toMutableList()
        items.add(0, HistoryEntry(url, title, System.currentTimeMillis()))
        saveHistory(items.take(500))
    }
    fun history(): List<HistoryEntry> = readHistory()
    fun searchHistory(query: String): List<HistoryEntry> = history().filter { it.title.contains(query, true) || it.url.contains(query, true) }
    fun deleteHistoryUrl(url: String) = saveHistory(history().filterNot { it.url == url })
    fun clearHistory() = prefs.edit().remove("history").apply()

    @Synchronized fun addBookmark(url: String, title: String, folder: String = "Favorites", favorite: Boolean = true) {
        if (url.isBlank() || url.startsWith("about:")) return
        val items = bookmarks().filterNot { it.url == url }.toMutableList()
        items.add(0, BookmarkEntry(url, title, folder.ifBlank { "Favorites" }, favorite, System.currentTimeMillis()))
        saveBookmarks(items.take(500))
    }
    fun removeBookmark(url: String) = saveBookmarks(bookmarks().filterNot { it.url == url })
    fun updateBookmarkFolder(url: String, folder: String, favorite: Boolean? = null) {
        saveBookmarks(bookmarks().map { if (it.url == url) it.copy(folder = folder, favorite = favorite ?: it.favorite) else it })
    }
    fun bookmarks(): List<BookmarkEntry> = readBookmarks()
    fun searchBookmarks(query: String): List<BookmarkEntry> = bookmarks().filter { it.title.contains(query, true) || it.url.contains(query, true) || it.folder.contains(query, true) }
    fun bookmarkFolders(): List<String> {
        val stored = try { JSONArray(prefs.getString("bookmark_folders", "[\"Favorites\"]"))
            .let { a -> buildList { for (i in 0 until a.length()) add(a.optString(i)) } }
        } catch (_: Exception) { emptyList() }
        return (listOf("Favorites") + stored + bookmarks().map { it.folder }).filter { it.isNotBlank() }.distinct()
    }
    @Synchronized fun createBookmarkFolder(name: String): Boolean {
        val clean = name.trim().take(40)
        if (clean.isBlank() || clean.equals("Favorites", true)) return false
        val folders = bookmarkFolders().toMutableList()
        if (folders.any { it.equals(clean, true) }) return false
        folders.add(clean)
        val a = JSONArray(); folders.forEach { a.put(it) }
        prefs.edit().putString("bookmark_folders", a.toString()).apply()
        return true
    }
    @Synchronized fun deleteBookmarkFolder(name: String) {
        if (name.equals("Favorites", true)) return
        val a = JSONArray(); bookmarkFolders().filterNot { it.equals(name, true) }.forEach { a.put(it) }
        prefs.edit().putString("bookmark_folders", a.toString()).apply()
        saveBookmarks(bookmarks().map { if (it.folder.equals(name, true)) it.copy(folder = "Favorites") else it })
    }
    fun isBookmarked(url: String): Boolean = bookmarks().any { it.url == url }

    fun incrementBlocked(tracker: Boolean) {
        val s = privacyStats()
        prefs.edit().putLong("blocked", s.blockedRequests + 1).putLong("trackers", s.trackerRequests + if (tracker) 1 else 0).apply()
    }
    fun incrementPermissionPrompt() = prefs.edit().putLong("permission_prompts", privacyStats().permissionPrompts + 1).apply()
    fun incrementSecureNavigation() = prefs.edit().putLong("secure_nav", privacyStats().secureNavigations + 1).apply()
    fun privacyStats() = PrivacyStats(prefs.getLong("blocked", 0), prefs.getLong("trackers", 0), prefs.getLong("permission_prompts", 0), prefs.getLong("secure_nav", 0))

    fun clearAll() = prefs.edit().clear().apply()

    private fun saveHistory(values: List<HistoryEntry>) {
        val a = JSONArray(); values.forEach { a.put(JSONObject().put("url", it.url).put("title", it.title).put("timestamp", it.timestamp)) }
        prefs.edit().putString("history", a.toString()).apply()
    }
    private fun readHistory(): List<HistoryEntry> = try {
        val a = JSONArray(prefs.getString("history", "[]")); buildList { for (i in 0 until a.length()) { val o=a.getJSONObject(i); add(HistoryEntry(o.optString("url"), o.optString("title"), o.optLong("timestamp"))) } }
    } catch (_: Exception) { emptyList() }

    private fun saveBookmarks(values: List<BookmarkEntry>) {
        val a=JSONArray(); values.forEach { a.put(JSONObject().put("url",it.url).put("title",it.title).put("folder",it.folder).put("favorite",it.favorite).put("timestamp",it.timestamp)) }
        prefs.edit().putString("bookmarks", a.toString()).apply()
    }
    private fun readBookmarks(): List<BookmarkEntry> = try {
        val a=JSONArray(prefs.getString("bookmarks", "[]")); buildList { for (i in 0 until a.length()) { val o=a.getJSONObject(i); add(BookmarkEntry(o.optString("url"),o.optString("title"),o.optString("folder","Favorites"),o.optBoolean("favorite",true),o.optLong("timestamp"))) } }
    } catch (_: Exception) { emptyList() }

    companion object {
        @Volatile private var instance: BrowserDataStore? = null
        fun getInstance(context: Context): BrowserDataStore = instance ?: synchronized(this) { instance ?: BrowserDataStore(context).also { instance = it } }
    }
}
