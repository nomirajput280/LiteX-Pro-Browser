package com.litex.pro.data

data class AppSettings(
    val dataSaverEnabled: Boolean = true,
    val adBlockerEnabled: Boolean = true,
    val darkMode: Boolean = true,
    val downloadPath: String = "",
    val maxThreads: Int = 8,
    val searchEngine: String = "Google"
)
