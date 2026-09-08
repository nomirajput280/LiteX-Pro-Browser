package com.litex.pro.browser

data class BrowserTab(
    val id: String,
    val url: String,
    val title: String = "New Tab",
    val incognito: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
