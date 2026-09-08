package com.litex.pro.domain

data class BrowserProfile(
    val id: String,
    val name: String,
    val privateMode: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
