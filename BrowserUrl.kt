package com.litex.pro.browser

import android.net.Uri

object BrowserUrl {
    fun resolve(input: String, searchEngine: String): String = normalize(input, searchEngine)
    fun normalize(input: String, searchEngine: String): String {
        val value = input.trim()
        if (value.startsWith("https://", true) || value.startsWith("http://", true)) return value
        if (value.contains(".") && !value.contains(" ")) return "https://$value"
        val q = Uri.encode(value)
        return when (searchEngine.lowercase()) {
            "bing" -> "https://www.bing.com/search?q=$q"
            "duckduckgo" -> "https://duckduckgo.com/?q=$q"
            else -> "https://www.google.com/search?q=$q"
        }
    }
}
