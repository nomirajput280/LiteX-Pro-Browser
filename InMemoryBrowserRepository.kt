package com.litex.pro.data.pro

import com.litex.pro.browser.BrowserTab
import com.litex.pro.domain.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class InMemoryBrowserRepository : BrowserRepository {
    private val _workspaces = MutableStateFlow(listOf(Workspace("default", "Personal")))
    private val _groups = MutableStateFlow(emptyList<TabGroup>())
    private val _tabs = MutableStateFlow(emptyList<BrowserTab>())

    override val workspaces: StateFlow<List<Workspace>> = _workspaces.asStateFlow()
    override val groups: StateFlow<List<TabGroup>> = _groups.asStateFlow()
    override val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    override fun createWorkspace(name: String): Workspace {
        val item = Workspace(UUID.randomUUID().toString(), name.trim().ifEmpty { "Workspace" })
        _workspaces.value = _workspaces.value + item
        return item
    }

    override fun deleteWorkspace(id: String) {
        if (id == "default") return
        _workspaces.value = _workspaces.value.filterNot { it.id == id }
        _groups.value = _groups.value.filterNot { it.workspaceId == id }
    }

    override fun createGroup(workspaceId: String, name: String, tabIds: List<String>): TabGroup {
        val group = TabGroup(UUID.randomUUID().toString(), workspaceId, name.trim().ifEmpty { "Tab Group" }, tabIds)
        _groups.value = _groups.value + group
        return group
    }

    override fun updateGroup(group: TabGroup) {
        _groups.value = _groups.value.map { if (it.id == group.id) group else it }
    }

    override fun deleteGroup(id: String) {
        _groups.value = _groups.value.filterNot { it.id == id }
    }

    override fun upsertTab(tab: BrowserTab) {
        _tabs.value = _tabs.value.filterNot { it.id == tab.id } + tab
    }

    override fun removeTab(id: String) {
        _tabs.value = _tabs.value.filterNot { it.id == id }
        _groups.value = _groups.value.map { it.copy(tabIds = it.tabIds.filterNot { t -> t == id }) }
    }

    override fun snapshot() = BrowserSnapshot(_workspaces.value, _groups.value, _tabs.value)

    override fun restore(snapshot: BrowserSnapshot) {
        _workspaces.value = snapshot.workspaces.ifEmpty { listOf(Workspace("default", "Personal")) }
        _groups.value = snapshot.groups
        _tabs.value = snapshot.tabs
    }
}
