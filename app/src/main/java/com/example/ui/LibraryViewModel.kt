package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.KomaTrackDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.repository.LibraryRepository
import com.example.data.service.AniListService
import com.example.data.service.CategorizerService
import com.example.data.service.CsvService
import com.example.data.service.GistSyncService
import com.example.data.service.GithubUpdaterService
import com.example.data.service.JikanService
import com.example.data.service.NetworkMonitor
import com.example.model.CategoryFilter
import com.example.model.FolderFilter
import com.example.model.FolderType
import com.example.model.GistSyncConfig
import com.example.model.MangaItem
import com.example.model.OriginCategory
import com.example.model.SortOption
import com.example.model.SyncPhase
import com.example.model.SyncProgress
import com.example.model.UpdateCheckState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

data class LibraryUiState(
    val hydrated: Boolean = false,
    val allItems: List<MangaItem> = emptyList(),
    val visibleItems: List<MangaItem> = emptyList(),
    val selectedCategory: CategoryFilter = CategoryFilter.ALL,
    val selectedFolder: FolderFilter = FolderFilter.ALL,
    val searchQuery: String = "",
    val sortBy: SortOption = SortOption.UPDATED_DESC,
    val categoryCounts: Map<CategoryFilter, Int> = emptyMap(),
    val folderCounts: Map<FolderFilter, Int> = emptyMap(),
    val isOnline: Boolean = true,
    val syncProgress: SyncProgress = SyncProgress(),
    val errorMessage: String? = null,
    val gistConfig: GistSyncConfig = GistSyncConfig(),
    val cloudBusy: Boolean = false,
    val cloudStatus: String? = null,
    val githubRepo: String = "",
    val updateState: UpdateCheckState = UpdateCheckState.Idle
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val networkMonitor = NetworkMonitor(application)

    private val repository = LibraryRepository(
        mangaDao = KomaTrackDatabase.getInstance(application).mangaDao(),
        settingsDataStore = SettingsDataStore(application),
        categorizerService = CategorizerService(
            aniListService = AniListService(okHttpClient),
            jikanService = JikanService(okHttpClient)
        ),
        gistSyncService = GistSyncService(okHttpClient),
        updaterService = GithubUpdaterService(okHttpClient)
    )

    private val hydratedFlow = MutableStateFlow(false)
    private val selectedCategoryFlow = MutableStateFlow(CategoryFilter.ALL)
    private val selectedFolderFlow = MutableStateFlow(FolderFilter.ALL)
    private val searchQueryFlow = MutableStateFlow("")
    private val sortByFlow = MutableStateFlow(SortOption.UPDATED_DESC)
    private val syncProgressFlow = MutableStateFlow(SyncProgress())
    private val errorMessageFlow = MutableStateFlow<String?>(null)
    private val cloudBusyFlow = MutableStateFlow(false)
    private val cloudStatusFlow = MutableStateFlow<String?>(null)
    private val updateStateFlow = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)

    private var syncJob: Job? = null
    private var autoPushJob: Job? = null

    private val filterBundleFlow = combine(
        selectedCategoryFlow,
        selectedFolderFlow,
        searchQueryFlow,
        sortByFlow
    ) { cat, folder, query, sort ->
        FilterBundle(cat, folder, query, sort)
    }

    private val statusBundleFlow = combine(
        networkMonitor.observeIsOnline(),
        syncProgressFlow,
        errorMessageFlow,
        cloudBusyFlow,
        cloudStatusFlow
    ) { online, progress, error, busy, cloudMsg ->
        StatusBundle(online, progress, error, busy, cloudMsg)
    }

    private val metaBundleFlow = combine(
        hydratedFlow,
        repository.gistConfigFlow,
        repository.githubRepoFlow,
        updateStateFlow
    ) { hydrated, gist, repo, update ->
        MetaBundle(hydrated, gist, repo, update)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.itemsFlow,
        filterBundleFlow,
        statusBundleFlow,
        metaBundleFlow
    ) { items, filters, status, meta ->
        val categoryScopedByFolder = if (filters.folder == FolderFilter.ALL) {
            items
        } else {
            items.filter { it.folder == filters.folder.folder }
        }
        val categoryCounts = mapOf(
            CategoryFilter.ALL to categoryScopedByFolder.size,
            CategoryFilter.MANGA to categoryScopedByFolder.count { it.category == OriginCategory.MANGA },
            CategoryFilter.MANHWA to categoryScopedByFolder.count { it.category == OriginCategory.MANHWA },
            CategoryFilter.MANHUA to categoryScopedByFolder.count { it.category == OriginCategory.MANHUA },
            CategoryFilter.UNKNOWN to categoryScopedByFolder.count { it.category == OriginCategory.UNKNOWN }
        )

        val folderScopedByCategory = if (filters.category == CategoryFilter.ALL) {
            items
        } else {
            items.filter { it.category == filters.category.category }
        }
        val folderCounts = mapOf(
            FolderFilter.ALL to folderScopedByCategory.size,
            FolderFilter.READING to folderScopedByCategory.count { it.folder == FolderType.READING },
            FolderFilter.PLAN_TO_READ to folderScopedByCategory.count { it.folder == FolderType.PLAN_TO_READ },
            FolderFilter.COMPLETED to folderScopedByCategory.count { it.folder == FolderType.COMPLETED },
            FolderFilter.ON_HOLD to folderScopedByCategory.count { it.folder == FolderType.ON_HOLD }
        )

        val query = filters.query.trim().lowercase()
        val filtered = items.filter { item ->
            val catOk = filters.category == CategoryFilter.ALL || item.category == filters.category.category
            val folderOk = filters.folder == FolderFilter.ALL || item.folder == filters.folder.folder
            val searchOk = query.isEmpty() ||
                item.title.lowercase().contains(query) ||
                item.genres.any { it.lowercase().contains(query) }
            catOk && folderOk && searchOk
        }

        val sorted = when (filters.sort) {
            SortOption.UPDATED_DESC -> filtered.sortedByDescending { it.updatedAt }
            SortOption.TITLE_ASC -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            SortOption.TITLE_DESC -> filtered.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title })
            SortOption.CHAPTER_DESC -> filtered.sortedByDescending { it.chapter }
            SortOption.CHAPTER_ASC -> filtered.sortedBy { it.chapter }
        }

        LibraryUiState(
            hydrated = meta.hydrated,
            allItems = items,
            visibleItems = sorted,
            selectedCategory = filters.category,
            selectedFolder = filters.folder,
            searchQuery = filters.query,
            sortBy = filters.sort,
            categoryCounts = categoryCounts,
            folderCounts = folderCounts,
            isOnline = status.isOnline,
            syncProgress = status.syncProgress,
            errorMessage = status.errorMessage,
            gistConfig = meta.gistConfig,
            cloudBusy = status.cloudBusy,
            cloudStatus = status.cloudStatus,
            githubRepo = meta.githubRepo,
            updateState = meta.updateState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    init {
        viewModelScope.launch {
            val loaded = repository.getAllItemsOnce()
            hydratedFlow.value = true

            if (networkMonitor.isCurrentlyOnline()) {
                // Silent GitHub Releases check on launch if repo is configured
                val savedRepo = repository.getGithubRepoOnce()
                if (savedRepo.isNotBlank() && savedRepo.contains("/") && !savedRepo.contains("<")) {
                    val result = repository.checkGithubUpdate(savedRepo)
                    if (result is UpdateCheckState.Available) {
                        updateStateFlow.value = result
                    }
                }

                // Auto-pull & merge from Private GitHub Gist on startup
                val cfg = repository.getGistConfigOnce()
                if (cfg.autoSync && cfg.token.isNotBlank() && cfg.gistId.isNotBlank()) {
                    runCatching {
                        val pull = repository.pullFromGist(cfg)
                        val merged = repository.mergeCloudAndLocal(loaded, pull.items)
                        repository.saveAllItems(merged)
                    }
                }
            }
        }
    }

    fun selectCategory(category: CategoryFilter) {
        selectedCategoryFlow.value = category
    }

    fun selectFolder(folder: FolderFilter) {
        selectedFolderFlow.value = folder
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun updateSort(sort: SortOption) {
        sortByFlow.value = sort
    }

    fun dismissError() {
        errorMessageFlow.value = null
    }

    fun dismissSyncBanner() {
        syncProgressFlow.value = SyncProgress()
    }

    fun cancelSync() {
        syncJob?.cancel()
    }

    fun clearCloudStatus() {
        cloudStatusFlow.value = null
    }

    fun importCsvText(csvText: String) {
        errorMessageFlow.value = null
        viewModelScope.launch {
            try {
                syncProgressFlow.value = SyncProgress(
                    active = true,
                    phase = SyncPhase.PARSING,
                    message = "Parsing CSV rows…"
                )
                val rows = CsvService.parseReadingListCsv(csvText)
                if (rows.isEmpty()) {
                    syncProgressFlow.value = SyncProgress()
                    errorMessageFlow.value = "No valid rows found in the CSV text."
                    return@launch
                }

                val existing = repository.getAllItemsOnce()
                val merged = repository.mergeCsvRows(rows, existing)
                repository.saveAllItems(merged)
                scheduleAutoPush(merged)

                if (networkMonitor.isCurrentlyOnline()) {
                    runSync(merged, onlyUnknownOrMissingCover = true)
                } else {
                    syncProgressFlow.value = SyncProgress(
                        active = false,
                        phase = SyncPhase.DONE,
                        completed = merged.size,
                        total = merged.size,
                        message = "Saved ${rows.size} titles offline. Tap Sync when online to auto-categorize."
                    )
                }
            } catch (e: Exception) {
                syncProgressFlow.value = SyncProgress()
                errorMessageFlow.value = e.message ?: "Failed to import CSV."
            }
        }
    }

    fun loadSampleList() {
        importCsvText(CsvService.SAMPLE_MANGA_CSV)
    }

    fun resyncUnknowns() {
        viewModelScope.launch {
            val current = repository.getAllItemsOnce()
            if (current.isEmpty()) return@launch
            if (!networkMonitor.isCurrentlyOnline()) {
                errorMessageFlow.value = "Connect to the internet to auto-categorize titles."
                return@launch
            }
            runSync(current, onlyUnknownOrMissingCover = true)
        }
    }

    private fun runSync(listToSync: List<MangaItem>, onlyUnknownOrMissingCover: Boolean) {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            val updated = repository.syncMetadata(
                items = listToSync,
                onlyUnknownOrMissingCover = onlyUnknownOrMissingCover,
                onProgress = { progress -> syncProgressFlow.value = progress },
                onBatchUpdate = { snapshot -> repository.saveAllItems(snapshot) }
            )
            repository.saveAllItems(updated)
            scheduleAutoPush(updated)
        }
    }

    fun stepChapter(id: String, delta: Int) {
        viewModelScope.launch {
            val current = uiState.value.allItems.find { it.id == id } ?: return@launch
            val nextChapter = if (delta > 0) {
                floor(current.chapter) + 1.0
            } else {
                max(0.0, ceil(current.chapter) - 1.0)
            }
            val updated = current.copy(
                chapter = nextChapter,
                updatedAt = System.currentTimeMillis()
            )
            repository.upsertItem(updated)
            scheduleAutoPush(repository.getAllItemsOnce())
        }
    }

    fun saveItem(item: MangaItem) {
        viewModelScope.launch {
            repository.upsertItem(item)
            scheduleAutoPush(repository.getAllItemsOnce())
        }
    }

    fun deleteItem(id: String) {
        viewModelScope.launch {
            repository.deleteItem(id)
            scheduleAutoPush(repository.getAllItemsOnce())
        }
    }

    fun buildExportCsv(): String = CsvService.exportLibraryToCsv(uiState.value.allItems)

    fun saveCloudSettings(config: GistSyncConfig) {
        viewModelScope.launch {
            repository.saveGistConfig(config)
            cloudStatusFlow.value = "Settings saved locally."
        }
    }

    fun pushCloudNow(config: GistSyncConfig) {
        viewModelScope.launch {
            cloudBusyFlow.value = true
            cloudStatusFlow.value = null
            try {
                repository.saveGistConfig(config)
                val items = repository.getAllItemsOnce()
                val res = repository.pushToGist(config, items)
                cloudStatusFlow.value =
                    "Uploaded ${items.size} titles to Private Gist (${res.gistId.take(8)}…)."
            } catch (e: Exception) {
                cloudStatusFlow.value = e.message ?: "Cloud push failed."
            } finally {
                cloudBusyFlow.value = false
            }
        }
    }

    fun pullCloudNow(config: GistSyncConfig) {
        viewModelScope.launch {
            cloudBusyFlow.value = true
            cloudStatusFlow.value = null
            try {
                repository.saveGistConfig(config)
                val local = repository.getAllItemsOnce()
                val res = repository.pullFromGist(config)
                val merged = repository.mergeCloudAndLocal(local, res.items)
                repository.saveAllItems(merged)
                cloudStatusFlow.value =
                    "Pulled & merged ${merged.size} total titles from GitHub Gist."
            } catch (e: Exception) {
                cloudStatusFlow.value = e.message ?: "Cloud pull failed."
            } finally {
                cloudBusyFlow.value = false
            }
        }
    }

    fun checkForAppUpdates(repo: String) {
        viewModelScope.launch {
            repository.saveGithubRepo(repo)
            updateStateFlow.value = UpdateCheckState.Checking
            updateStateFlow.value = repository.checkGithubUpdate(repo)
        }
    }

    private fun scheduleAutoPush(latestItems: List<MangaItem>) {
        autoPushJob?.cancel()
        autoPushJob = viewModelScope.launch {
            val cfg = repository.getGistConfigOnce()
            if (!cfg.autoSync || !cfg.isConfigured || !networkMonitor.isCurrentlyOnline()) return@launch
            delay(1500L)
            runCatching {
                repository.pushToGist(cfg, latestItems)
            }
        }
    }

    private data class FilterBundle(
        val category: CategoryFilter,
        val folder: FolderFilter,
        val query: String,
        val sort: SortOption
    )

    private data class StatusBundle(
        val isOnline: Boolean,
        val syncProgress: SyncProgress,
        val errorMessage: String?,
        val cloudBusy: Boolean,
        val cloudStatus: String?
    )

    private data class MetaBundle(
        val hydrated: Boolean,
        val gistConfig: GistSyncConfig,
        val githubRepo: String,
        val updateState: UpdateCheckState
    )
}
