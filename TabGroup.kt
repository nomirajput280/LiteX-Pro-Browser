package com.litex.pro.domain

data class TabGroup(
    val id: String,
    val workspaceId: String,
    val name: String,
    val tabIds: List<String> = emptyList(),
    val collapsed: Boolean = false
)
