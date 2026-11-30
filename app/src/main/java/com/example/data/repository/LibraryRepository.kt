package com.example.data.repository

import com.example.data.local.MangaDao
import com.example.data.local.MangaEntity
import com.example.data.local.SettingsDataStore
import com.example.data.service.CategorizerService
import com.example.data.service.GistPullResult
import com.example.data.service.GistPushResult
import com.example.data.service.GistSyncService
import com.example.data.service.GithubUpdaterService
import com.example.model.CsvRow
import com.example.model.GistSyncConfig
import com.example.model.MangaItem
import com.example.model.SyncProgress
import com.example.model.UpdateCheckState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LibraryRepository(
    private val mangaDao: MangaDao,
    private val settingsDataStore: SettingsDataStore,
    private val categorizerService: CategorizerService,
    private val gistSyncService: GistSyncService,
    private val updaterService: GithubUpdaterService
) {

    val itemsFlow: Flow<List<MangaItem>> = mangaDao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    val gistConfigFlow: Flow<GistSyncConfig> = settingsDataStore.gistConfigFlow
    val githubRepoFlow: Flow<String> = settingsDataStore.githubRepoFlow

    suspend fun getAllItemsOnce(): List<MangaItem> =
        mangaDao.getAllOnce().map { it.toDomain() }

    suspend fun saveAllItems(items: List<MangaItem>) {
        mangaDao.replaceAll(items.map { MangaEntity.fromDomain(it) })
    }

    suspend fun upsertItem(item: MangaItem) {
        mangaDao.upsert(MangaEntity.fromDomain(item))
    }

    suspend fun deleteItem(id: String) {
        mangaDao.deleteById(id)
    }

    fun mergeCsvRows(rows: List<CsvRow>, existing: List<MangaItem>): List<MangaItem> =
        categorizerService.mergeCsvRowsWithLibrary(rows, existing)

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

    suspend fun pushToGist(config: GistSyncConfig, items: List<MangaItem>): GistPushResult {
        val result = gistSyncService.pushLibraryToGist(config, items)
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

    suspend fun getGithubRepoOnce(): String = settingsDataStore.getGithubRepoOnce()

    suspend fun saveGithubRepo(repo: String) = settingsDataStore.saveGithubRepo(repo)

    suspend fun checkGithubUpdate(repo: String): UpdateCheckState =
        updaterService.checkGithubUpdate(repo)
}
