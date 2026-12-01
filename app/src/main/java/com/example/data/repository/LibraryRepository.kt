package com.example.data.repository

import com.example.data.local.LibraryTabDao
import com.example.data.local.LibraryTabEntity
import com.example.data.local.MangaDao
import com.example.data.local.MangaEntity
import com.example.data.local.SettingsDataStore
import com.example.data.service.CategorizerService
import com.example.data.service.GistPullResult
import com.example.data.service.GistPushResult
import com.example.data.service.GistSyncService
import com.example.data.service.GithubUpdaterService
import com.example.model.CsvRow
import com.example.model.DEFAULT_TAB_ID
import com.example.model.GistSyncConfig
import com.example.model.MangaItem
import com.example.model.SyncProgress
import com.example.model.UpdateCheckState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class LibraryRepository(
    private val mangaDao: MangaDao,
    private val libraryTabDao: LibraryTabDao,
    private val settingsDataStore: SettingsDataStore,
    private val categorizerService: CategorizerService,
    private val gistSyncService: GistSyncService,
    private val updaterService: GithubUpdaterService
) {

    val tabsFlow: Flow<List<LibraryTabEntity>> = libraryTabDao.observeAllTabs()

    val activeTabIdFlow: Flow<String> = settingsDataStore.activeTabIdFlow

    val itemsFlow: Flow<List<MangaItem>> = mangaDao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    val gistConfigFlow: Flow<GistSyncConfig> = settingsDataStore.gistConfigFlow

    fun observeItemsForTab(tabId: String): Flow<List<MangaItem>> =
        mangaDao.observeByTab(tabId).map { entities -> entities.map { it.toDomain() } }

    suspend fun ensureDefaultTabExists(): List<LibraryTabEntity> {
        val current = libraryTabDao.getAllTabsOnce()
        if (current.isEmpty()) {
            val mainTab = LibraryTabEntity.defaultMain()
            libraryTabDao.upsertTab(mainTab)
            return listOf(mainTab)
        }
        return current
    }

    suspend fun getAllTabsOnce(): List<LibraryTabEntity> = libraryTabDao.getAllTabsOnce()

    suspend fun createTab(name: String, description: String = ""): LibraryTabEntity {
        val trimmedName = name.trim().ifBlank { "Untitled Tab" }
        val nextSort = (libraryTabDao.getMaxSortOrder() ?: -1) + 1
        val newTab = LibraryTabEntity(
            id = "tab_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            name = trimmedName,
            description = description.trim(),
            createdAt = System.currentTimeMillis(),
            sortOrder = nextSort
        )
        libraryTabDao.upsertTab(newTab)
        return newTab
    }

    suspend fun updateTabDetails(id: String, name: String, description: String) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return
        libraryTabDao.updateTabDetails(
            id = id,
            name = trimmedName,
            description = description.trim()
        )
    }

    suspend fun deleteTab(tabId: String, moveItemsToTabId: String? = null) {
        if (moveItemsToTabId != null && moveItemsToTabId != tabId) {
            mangaDao.moveItemsToTab(fromTabId = tabId, toTabId = moveItemsToTabId)
        } else {
            mangaDao.deleteByTabId(tabId)
        }
        libraryTabDao.deleteTabById(tabId)
        ensureDefaultTabExists()
    }

    suspend fun saveAllTabs(tabs: List<LibraryTabEntity>) {
        libraryTabDao.replaceAllTabs(tabs)
    }

    suspend fun getActiveTabIdOnce(): String = settingsDataStore.getActiveTabIdOnce()

    suspend fun setActiveTabId(tabId: String) = settingsDataStore.setActiveTabId(tabId)

    suspend fun getAllItemsOnce(): List<MangaItem> =
        mangaDao.getAllOnce().map { it.toDomain() }

    suspend fun getItemsForTabOnce(tabId: String): List<MangaItem> =
        mangaDao.getByTabOnce(tabId).map { it.toDomain() }

    suspend fun saveAllItems(items: List<MangaItem>) {
        mangaDao.replaceAll(items.map { MangaEntity.fromDomain(it) })
    }

    suspend fun saveItemsForTab(tabId: String, items: List<MangaItem>) {
        val entities = items.map { MangaEntity.fromDomain(it.copy(tabId = tabId)) }
        mangaDao.replaceItemsForTab(tabId, entities)
    }

    suspend fun upsertItems(items: List<MangaItem>) {
        if (items.isEmpty()) return
        mangaDao.upsertAll(items.map { MangaEntity.fromDomain(it) })
    }

    suspend fun upsertItem(item: MangaItem) {
        mangaDao.upsert(MangaEntity.fromDomain(item))
    }

    suspend fun deleteItem(id: String) {
        mangaDao.deleteById(id)
    }

    fun mergeCsvRows(
        rows: List<CsvRow>,
        existingInTab: List<MangaItem>,
        tabId: String = DEFAULT_TAB_ID
    ): List<MangaItem> = categorizerService.mergeCsvRowsWithLibrary(rows, existingInTab, tabId)

    suspend fun syncMetadata(
        items: List<MangaItem>,
        onlyUnknownOrMissingCover: Boolean,
        onProgress: (SyncProgress) -> Unit,
        onBatchUpdate: suspend (List<MangaItem>) -> Unit
    ): List<MangaItem> = categorizerService.syncLibraryMetadata(
        items = items,
        onlyUnknownOrMissingCover = onlyUnknownOrMissingCover,
        onProgress = onProgress,
        onBatchUpdate = onBatchUpdate
    )

    suspend fun getGistConfigOnce(): GistSyncConfig = settingsDataStore.getGistConfigOnce()

    suspend fun saveGistConfig(config: GistSyncConfig) = settingsDataStore.saveGistConfig(config)

    suspend fun pushToGist(
        config: GistSyncConfig,
        tabs: List<LibraryTabEntity>,
        items: List<MangaItem>
    ): GistPushResult {
        val result = gistSyncService.pushLibraryToGist(config, tabs, items)
        settingsDataStore.saveGistConfig(
            config.copy(gistId = result.gistId, lastSyncedAt = result.syncedAt)
        )
        return result
    }

    suspend fun pullFromGist(config: GistSyncConfig): GistPullResult {
        val result = gistSyncService.pullLibraryFromGist(config)
        settingsDataStore.saveGistConfig(config.copy(lastSyncedAt = result.syncedAt))
        return result
    }

    fun mergeCloudAndLocal(localItems: List<MangaItem>, remoteItems: List<MangaItem>): List<MangaItem> =
        gistSyncService.mergeCloudAndLocal(localItems, remoteItems)

    fun mergeCloudAndLocalTabs(
        localTabs: List<LibraryTabEntity>,
        remoteTabs: List<LibraryTabEntity>,
        mergedItems: List<MangaItem>
    ): List<LibraryTabEntity> =
        gistSyncService.mergeCloudAndLocalTabs(localTabs, remoteTabs, mergedItems)

    suspend fun checkGithubUpdate(): UpdateCheckState =
        updaterService.checkGithubUpdate()
}
