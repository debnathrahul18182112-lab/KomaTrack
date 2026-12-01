package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.KomaTrackDatabase
import com.example.data.local.LibraryTabEntity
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
import com.example.model.DEFAULT_TAB_ID
import com.example.model.DEFAULT_TAB_NAME
import com.example.model.FolderFilter
import com.example.model.FolderType
import com.example.model.GistSyncConfig
import com.example.model.ImportTarget
import com.example.model.MangaItem
import com.example.model.OriginCategory
import com.example.model.SortOption
import com.example.model.SyncPhase
import com.example.model.SyncProgress
import com.example.model.UpdateCheckState
import com.example.model.sanitizeTabFilename
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

data class LibraryUiState(
    val hydrated: Boolean = false,
    val tabs: List<LibraryTabEntity> = emptyList(),
    val activeTabId: String = DEFAULT_TAB_ID,
    val activeTab: LibraryTabEntity? = null,
    val tabItemCounts: Map<String, Int> = emptyMap(),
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
    val updateState: UpdateCheckState = UpdateCheckState.Idle
)

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val networkMonitor = NetworkMonitor(application)
    private val database = KomaTrackDatabase.getInstance(application)

    private val repository = LibraryRepository(
        mangaDao = database.mangaDao(),
        libraryTabDao = database.libraryTabDao(),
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

    private val tabWorkspaceFlow = combine(
        repository.tabsFlow,
        repository.activeTabIdFlow,
        repository.itemsFlow
    ) { dbTabs, storedActiveId, allGlobalItems ->
        val safeTabs = if (dbTabs.isEmpty()) listOf(LibraryTabEntity.defaultMain()) else dbTabs
        val effectiveActiveTab = safeTabs.firstOrNull { it.id == storedActiveId } ?: safeTabs.first()
        val countsByTab = allGlobalItems.groupingBy { it.tabId.ifBlank { DEFAULT_TAB_ID } }.eachCount()
        TabWorkspaceBundle(
            tabs = safeTabs,
            activeTabId = effectiveActiveTab.id,
            activeTab = effectiveActiveTab,
            tabItemCounts = countsByTab
        )
    }

    private val activeTabItemsFlow = tabWorkspaceFlow
        .map { it.activeTabId }
        .distinctUntilChanged()
        .flatMapLatest { tabId ->
            repository.observeItemsForTab(tabId)
        }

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
        updateStateFlow
    ) { hydrated, gist, update ->
        MetaBundle(hydrated, gist, update)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        tabWorkspaceFlow,
        activeTabItemsFlow,
        filterBundleFlow,
        statusBundleFlow,
        metaBundleFlow
    ) { workspace, items, filters, status, meta ->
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
            CategoryFilter.ANIME to categoryScopedByFolder.count { it.category == OriginCategory.ANIME },
            CategoryFilter.OTHER to categoryScopedByFolder.count { it.category == OriginCategory.OTHER },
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
            tabs = workspace.tabs,
            activeTabId = workspace.activeTabId,
            activeTab = workspace.activeTab,
            tabItemCounts = workspace.tabItemCounts,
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
            updateState = meta.updateState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    init {
        viewModelScope.launch {
            val existingTabs = repository.ensureDefaultTabExists()
            val storedTabId = repository.getActiveTabIdOnce()
            if (existingTabs.none { it.id == storedTabId }) {
                repository.setActiveTabId(existingTabs.first().id)
            }
            val loadedItems = repository.getAllItemsOnce()
            hydratedFlow.value = true

            if (networkMonitor.isCurrentlyOnline()) {
                // Silent GitHub Releases check on launch against locked repository
                val result = repository.checkGithubUpdate()
                if (result is UpdateCheckState.Available) {
                    updateStateFlow.value = result
                }

                // Auto-pull & merge tabs + items from Private GitHub Gist on startup
                val cfg = repository.getGistConfigOnce()
                if (cfg.autoSync && cfg.token.isNotBlank() && cfg.gistId.isNotBlank()) {
                    runCatching {
                        val pull = repository.pullFromGist(cfg)
                        val mergedItems = repository.mergeCloudAndLocal(loadedItems, pull.items)
                        val mergedTabs = repository.mergeCloudAndLocalTabs(
                            localTabs = existingTabs,
                            remoteTabs = pull.tabs,
                            mergedItems = mergedItems
                        )
                        repository.saveAllTabs(mergedTabs)
                        repository.saveAllItems(mergedItems)
                    }
                }
            }
        }
    }

    fun selectTab(tabId: String) {
        if (tabId == uiState.value.activeTabId) return
        viewModelScope.launch {
            repository.setActiveTabId(tabId)
            selectedCategoryFlow.value = CategoryFilter.ALL
            selectedFolderFlow.value = FolderFilter.ALL
            searchQueryFlow.value = ""
        }
    }

    fun createTab(name: String, description: String) {
        viewModelScope.launch {
            val created = repository.createTab(name = name, description = description)
            repository.setActiveTabId(created.id)
            selectedCategoryFlow.value = CategoryFilter.ALL
            selectedFolderFlow.value = FolderFilter.ALL
            searchQueryFlow.value = ""
            scheduleAutoPush()
        }
    }

    fun updateTab(id: String, name: String, description: String) {
        viewModelScope.launch {
            repository.updateTabDetails(id = id, name = name, description = description)
            scheduleAutoPush()
        }
    }

    fun deleteTab(tabId: String, moveItemsToTabId: String?) {
        viewModelScope.launch {
            val tabsBefore = repository.getAllTabsOnce()
            if (tabsBefore.size <= 1) return@launch

            val nextActiveId = if (uiState.value.activeTabId == tabId) {
                moveItemsToTabId
                    ?: tabsBefore.firstOrNull { it.id != tabId }?.id
                    ?: DEFAULT_TAB_ID
            } else {
                uiState.value.activeTabId
            }

            repository.deleteTab(tabId = tabId, moveItemsToTabId = moveItemsToTabId)
            repository.setActiveTabId(nextActiveId)
            selectedCategoryFlow.value = CategoryFilter.ALL
            selectedFolderFlow.value = FolderFilter.ALL
            searchQueryFlow.value = ""
            scheduleAutoPush()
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
        importText(csvText, ImportTarget.ExistingTab(uiState.value.activeTabId))
    }

    fun importText(rawText: String, target: ImportTarget) {
        errorMessageFlow.value = null
        viewModelScope.launch {
            try {
                syncProgressFlow.value = SyncProgress(
                    active = true,
                    phase = SyncPhase.PARSING,
                    message = "Parsing imported entries…"
                )
                val rows = CsvService.parseImportText(rawText)
                if (rows.isEmpty()) {
                    syncProgressFlow.value = SyncProgress()
                    errorMessageFlow.value = "No valid rows found in the imported CSV/JSON."
                    return@launch
                }

                val targetTabId = when (target) {
                    is ImportTarget.CreateNewTab -> {
                        val created = repository.createTab(
                            name = target.name,
                            description = target.description
                        )
                        repository.setActiveTabId(created.id)
                        selectedCategoryFlow.value = CategoryFilter.ALL
                        selectedFolderFlow.value = FolderFilter.ALL
                        searchQueryFlow.value = ""
                        created.id
                    }
                    is ImportTarget.ExistingTab -> {
                        val resolved = target.tabId.ifBlank { uiState.value.activeTabId }
                        if (resolved != uiState.value.activeTabId) {
                            repository.setActiveTabId(resolved)
                            selectedCategoryFlow.value = CategoryFilter.ALL
                            selectedFolderFlow.value = FolderFilter.ALL
                            searchQueryFlow.value = ""
                        }
                        resolved
                    }
                }

                val existingInTab = repository.getItemsForTabOnce(targetTabId)
                val mergedTabItems = repository.mergeCsvRows(
                    rows = rows,
                    existingInTab = existingInTab,
                    tabId = targetTabId
                )
                repository.saveItemsForTab(targetTabId, mergedTabItems)
                scheduleAutoPush()

                if (networkMonitor.isCurrentlyOnline()) {
                    runSync(mergedTabItems, onlyUnknownOrMissingCover = true)
                } else {
                    syncProgressFlow.value = SyncProgress(
                        active = false,
                        phase = SyncPhase.DONE,
                        completed = mergedTabItems.size,
                        total = mergedTabItems.size,
                        message = "Saved ${rows.size} titles offline. Tap Sync when online to auto-categorize."
                    )
                }
            } catch (e: Exception) {
                syncProgressFlow.value = SyncProgress()
                errorMessageFlow.value = e.message ?: "Failed to import file."
            }
        }
    }

    fun loadSampleList() {
        importText(
            rawText = CsvService.SAMPLE_MANGA_CSV,
            target = ImportTarget.ExistingTab(uiState.value.activeTabId)
        )
    }

    fun resyncUnknowns() {
        viewModelScope.launch {
            val activeTabId = uiState.value.activeTabId
            val current = repository.getItemsForTabOnce(activeTabId)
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
                onBatchUpdate = { snapshot -> repository.upsertItems(snapshot) }
            )
            repository.upsertItems(updated)
            scheduleAutoPush()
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
            scheduleAutoPush()
        }
    }

    fun saveItem(item: MangaItem) {
        viewModelScope.launch {
            repository.upsertItem(item)
            scheduleAutoPush()
        }
    }

    fun deleteItem(id: String) {
        viewModelScope.launch {
            repository.deleteItem(id)
            scheduleAutoPush()
        }
    }

    fun buildExportCsv(): String = CsvService.exportLibraryToCsv(uiState.value.allItems)

    fun buildExportFilename(): String {
        val tabName = uiState.value.activeTab?.name ?: DEFAULT_TAB_NAME
        val slug = sanitizeTabFilename(tabName)
        val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return "$slug-$dateStamp.csv"
    }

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
                val tabs = repository.ensureDefaultTabExists()
                val items = repository.getAllItemsOnce()
                val res = repository.pushToGist(config, tabs, items)
                cloudStatusFlow.value =
                    "Uploaded ${tabs.size} ${if (tabs.size == 1) "tab" else "tabs"} & ${items.size} titles to Private Gist (${res.gistId.take(8)}…)."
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
                val localTabs = repository.ensureDefaultTabExists()
                val localItems = repository.getAllItemsOnce()
                val res = repository.pullFromGist(config)
                val mergedItems = repository.mergeCloudAndLocal(localItems, res.items)
                val mergedTabs = repository.mergeCloudAndLocalTabs(
                    localTabs = localTabs,
                    remoteTabs = res.tabs,
                    mergedItems = mergedItems
                )
                repository.saveAllTabs(mergedTabs)
                repository.saveAllItems(mergedItems)
                cloudStatusFlow.value =
                    "Pulled & merged ${mergedTabs.size} ${if (mergedTabs.size == 1) "tab" else "tabs"} & ${mergedItems.size} total titles from GitHub Gist."
            } catch (e: Exception) {
                cloudStatusFlow.value = e.message ?: "Cloud pull failed."
            } finally {
                cloudBusyFlow.value = false
            }
        }
    }

    fun checkForAppUpdates() {
        viewModelScope.launch {
            updateStateFlow.value = UpdateCheckState.Checking
            updateStateFlow.value = repository.checkGithubUpdate()
        }
    }

    private fun scheduleAutoPush() {
        autoPushJob?.cancel()
        autoPushJob = viewModelScope.launch {
            val cfg = repository.getGistConfigOnce()
            if (!cfg.autoSync || !cfg.isConfigured || !networkMonitor.isCurrentlyOnline()) return@launch
            delay(1500L)
            runCatching {
                val tabs = repository.ensureDefaultTabExists()
                val items = repository.getAllItemsOnce()
                repository.pushToGist(cfg, tabs, items)
            }
        }
    }

    private data class TabWorkspaceBundle(
        val tabs: List<LibraryTabEntity>,
        val activeTabId: String,
        val activeTab: LibraryTabEntity,
        val tabItemCounts: Map<String, Int>
    )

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
        val updateState: UpdateCheckState
    )
}
