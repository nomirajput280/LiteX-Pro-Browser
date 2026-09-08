package com.litex.pro.domain

data class Workspace(
    val id: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val color: Long? = null
)
