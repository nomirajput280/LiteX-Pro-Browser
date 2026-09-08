package com.litex.pro.domain

import com.litex.pro.browser.BrowserTab
import kotlinx.coroutines.flow.StateFlow

interface BrowserRepository {
    val workspaces: StateFlow<List<Workspace>>
    val groups: StateFlow<List<TabGroup>>
    val tabs: StateFlow<List<BrowserTab>>

    fun createWorkspace(name: String): Workspace
    fun deleteWorkspace(id: String)
    fun createGroup(workspaceId: String, name: String, tabIds: List<String> = emptyList()): TabGroup
    fun updateGroup(group: TabGroup)
    fun deleteGroup(id: String)
    fun upsertTab(tab: BrowserTab)
    fun removeTab(id: String)
    fun snapshot(): BrowserSnapshot
    fun restore(snapshot: BrowserSnapshot)
}

data class BrowserSnapshot(
    val workspaces: List<Workspace>,
    val groups: List<TabGroup>,
    val tabs: List<BrowserTab>
)
