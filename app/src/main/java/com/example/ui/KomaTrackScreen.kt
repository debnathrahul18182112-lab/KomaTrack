package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.local.LibraryTabEntity
import com.example.model.DEFAULT_TAB_NAME
import com.example.model.ImportTarget
import com.example.model.MangaItem
import com.example.model.UpdateCheckState
import com.example.remote.DynamicLabsScreen
import com.example.remote.EclipseRemoteManager
import com.example.remote.RemoteBannerCard
import com.example.ui.components.CloudSyncDialog
import com.example.ui.components.EditMangaDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FilterAndSearchSection
import com.example.ui.components.KomaHeader
import com.example.ui.components.LibraryTabsBar
import com.example.ui.components.ManageTabDialog
import com.example.ui.components.MangaCard
import com.example.ui.components.PasteImportDialog
import com.example.ui.components.SyncProgressBanner
import com.example.ui.components.UpdateDialog
import com.example.ui.theme.Emerald200
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Red300
import com.example.ui.theme.Red500
import com.example.ui.theme.Surface900
import com.example.ui.theme.Surface950
import com.example.ui.theme.Zinc500
import com.example.ui.theme.Zinc800
import kotlinx.coroutines.launch

private sealed interface EditModalTarget {
    data object Hidden : EditModalTarget
    data object CreateNew : EditModalTarget
    data class EditExisting(val item: MangaItem) : EditModalTarget
}

private sealed interface TabModalTarget {
    data object Hidden : TabModalTarget
    data object CreateNew : TabModalTarget
    data class ManageExisting(val tab: LibraryTabEntity) : TabModalTarget
}

@Composable
fun KomaTrackScreen(
    viewModel: LibraryViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val remoteConfig by EclipseRemoteManager.config.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showLabsScreen by remember { mutableStateOf(false) }
    var dismissedBannerId by remember { mutableStateOf<String?>(null) }
    var showImportModal by remember { mutableStateOf(false) }
    var showCloudModal by remember { mutableStateOf(false) }
    var showUpdateModal by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<EditModalTarget>(EditModalTarget.Hidden) }
    var tabModalTarget by remember { mutableStateOf<TabModalTarget>(TabModalTarget.Hidden) }
    var pendingFileImportTarget by remember { mutableStateOf<ImportTarget?>(null) }

    if (showLabsScreen) {
        DynamicLabsScreen(onBack = { showLabsScreen = false })
        return
    }

    val openImportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val target = pendingFileImportTarget ?: ImportTarget.ExistingTab(state.activeTabId)
        pendingFileImportTarget = null
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    viewModel.importText(text, target)
                } else {
                    scope.launch { snackbarHostState.showSnackbar("Selected file is empty.") }
                }
            }.onFailure { err ->
                scope.launch {
                    snackbarHostState.showSnackbar(err.message ?: "Could not read selected file.")
                }
            }
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val csv = viewModel.buildExportCsv()
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(csv) }
            }.onSuccess {
                val tabLabel = state.activeTab?.name ?: DEFAULT_TAB_NAME
                scope.launch {
                    snackbarHostState.showSnackbar("Exported \"$tabLabel\" CSV successfully.")
                }
            }.onFailure { err ->
                scope.launch {
                    snackbarHostState.showSnackbar(err.message ?: "Failed to save CSV file.")
                }
            }
        }
    }

    val openExternalUrl: (String) -> Unit = { rawUrl ->
        val cleaned = rawUrl.trim()
        if (cleaned.isNotEmpty()) {
            val normalized = if (cleaned.startsWith("http://") || cleaned.startsWith("https://")) {
                cleaned
            } else {
                "https://$cleaned"
            }
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }.onFailure {
                scope.launch { snackbarHostState.showSnackbar("Could not open link.") }
            }
        }
    }

    Scaffold(
        containerColor = Surface950,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            )
        },
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                KomaHeader(
                    totalCount = state.allItems.size,
                    isSyncing = state.syncProgress.active,
                    isOnline = state.isOnline,
                    cloudConnected = state.gistConfig.isConfigured,
                    hasAppUpdate = state.updateState is UpdateCheckState.Available,
                    onOpenImportModal = { showImportModal = true },
                    onOpenCloudModal = {
                        viewModel.clearCloudStatus()
                        showCloudModal = true
                    },
                    onOpenUpdateModal = { showUpdateModal = true },
                    onExportCsv = {
                        createCsvLauncher.launch(viewModel.buildExportFilename())
                    },
                    onResyncUnknowns = { viewModel.resyncUnknowns() },
                    onAddNew = { editTarget = EditModalTarget.CreateNew }
                )

                if (state.tabs.isNotEmpty()) {
                    LibraryTabsBar(
                        tabs = state.tabs,
                        activeTabId = state.activeTabId,
                        tabItemCounts = state.tabItemCounts,
                        onSelectTab = { viewModel.selectTab(it) },
                        onManageTab = { tab -> tabModalTarget = TabModalTarget.ManageExisting(tab) },
                        onCreateTab = { tabModalTarget = TabModalTarget.CreateNew }
                    )
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Surface950)
                .padding(top = innerPadding.calculateTopPadding()),
            contentAlignment = Alignment.TopCenter
        ) {
            val columns = if (maxWidth >= 600.dp) 2 else 1

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 14.dp,
                    bottom = innerPadding.calculateBottomPadding() + 28.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .widthIn(max = 900.dp)
                    .fillMaxSize()
                    .testTag("library_grid")
            ) {
                // Launch Update Banner
                val availableUpdate = state.updateState as? UpdateCheckState.Available
                if (availableUpdate != null) {
                    item(span = { GridItemSpan(columns) }, key = "update_banner") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Emerald500.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showUpdateModal = true }
                                .testTag("launch_update_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Update v${availableUpdate.release.version} is available! Tap to install.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = Emerald200,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp)
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Emerald500
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_update),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Surface950,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Error Banner
                if (!state.errorMessage.isNullOrBlank()) {
                    item(span = { GridItemSpan(columns) }, key = "error_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Red500.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Red500.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.errorMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Red300,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                )
                                Text(
                                    text = stringResource(R.string.action_dismiss),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Red300,
                                    textDecoration = TextDecoration.Underline,
                                    modifier = Modifier
                                        .clickable { viewModel.dismissError() }
                                        .padding(4.dp)
                                )
                            }
                        }
                    }
                }

                // Sync Progress Banner
                item(span = { GridItemSpan(columns) }, key = "sync_banner") {
                    SyncProgressBanner(
                        progress = state.syncProgress,
                        onCancel = { viewModel.cancelSync() },
                        onDismiss = { viewModel.dismissSyncBanner() }
                    )
                }

                // Eclipse Core Remote Banner
                val remoteBanner = remoteConfig.banner
                val showRemoteBanner = remoteBanner.enabled &&
                    (remoteBanner.title.isNotBlank() || remoteBanner.message.isNotBlank()) &&
                    !(remoteBanner.dismissible && dismissedBannerId == remoteBanner.id)
                if (showRemoteBanner) {
                    item(span = { GridItemSpan(columns) }, key = "remote_banner") {
                        RemoteBannerCard(
                            modifier = Modifier.padding(vertical = 2.dp),
                            onDismissed = { dismissedBannerId = it }
                        )
                    }
                }

                // Main Content States
                if (!state.hydrated) {
                    item(span = { GridItemSpan(columns) }, key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.loading_library),
                                style = MaterialTheme.typography.bodySmall,
                                color = Zinc500
                            )
                        }
                    }
                } else if (state.allItems.isEmpty()) {
                    item(span = { GridItemSpan(columns) }, key = "empty_state") {
                        EmptyStateCard(
                            activeTabName = state.activeTab?.name ?: DEFAULT_TAB_NAME,
                            activeTabDescription = state.activeTab?.description.orEmpty(),
                            onOpenImportModal = { showImportModal = true },
                            onLoadSample = { viewModel.loadSampleList() }
                        )
                    }
                } else {
                    // Dual Filter + Search/Sort Header
                    item(span = { GridItemSpan(columns) }, key = "filter_bar") {
                        FilterAndSearchSection(
                            selectedCategory = state.selectedCategory,
                            onSelectCategory = { viewModel.selectCategory(it) },
                            categoryCounts = state.categoryCounts,
                            selectedFolder = state.selectedFolder,
                            onSelectFolder = { viewModel.selectFolder(it) },
                            folderCounts = state.folderCounts,
                            searchQuery = state.searchQuery,
                            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                            sortBy = state.sortBy,
                            onSortChange = { viewModel.updateSort(it) }
                        )
                    }

                    if (state.visibleItems.isEmpty()) {
                        item(span = { GridItemSpan(columns) }, key = "empty_filtered") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Surface900.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, Zinc800.copy(alpha = 0.85f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 44.dp, horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.empty_filtered),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Zinc500
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = state.visibleItems,
                            key = { it.id }
                        ) { manga ->
                            MangaCard(
                                item = manga,
                                onChapterDelta = { id, delta -> viewModel.stepChapter(id, delta) },
                                onEdit = { entry -> editTarget = EditModalTarget.EditExisting(entry) },
                                onOpenUrl = openExternalUrl
                            )
                        }
                    }
                }
            }
        }
    }

    // Modals
    if (showImportModal) {
        PasteImportDialog(
            tabs = state.tabs,
            activeTabId = state.activeTabId,
            onDismiss = { showImportModal = false },
            onImportText = { rawText, target -> viewModel.importText(rawText, target) },
            onPickFile = { target ->
                pendingFileImportTarget = target
                openImportFileLauncher.launch(
                    arrayOf("text/csv", "text/comma-separated-values", "application/json", "text/plain", "*/*")
                )
            }
        )
    }

    if (showCloudModal) {
        CloudSyncDialog(
            config = state.gistConfig,
            busy = state.cloudBusy,
            statusMessage = state.cloudStatus,
            onDismiss = { showCloudModal = false },
            onSaveConfig = { viewModel.saveCloudSettings(it) },
            onPushNow = { viewModel.pushCloudNow(it) },
            onPullNow = { viewModel.pullCloudNow(it) }
        )
    }

    if (showUpdateModal) {
        UpdateDialog(
            updateState = state.updateState,
            enabledLabsCount = remoteConfig.enabledLabs.size,
            onCheckNow = { viewModel.checkForAppUpdates() },
            onOpenUrl = openExternalUrl,
            onOpenLabs = {
                showUpdateModal = false
                showLabsScreen = true
            },
            onDismiss = { showUpdateModal = false }
        )
    }

    when (val target = editTarget) {
        EditModalTarget.Hidden -> Unit
        EditModalTarget.CreateNew -> {
            EditMangaDialog(
                item = null,
                activeTabId = state.activeTabId,
                onDismiss = { editTarget = EditModalTarget.Hidden },
                onSave = { viewModel.saveItem(it) },
                onDelete = {}
            )
        }
        is EditModalTarget.EditExisting -> {
            EditMangaDialog(
                item = target.item,
                activeTabId = state.activeTabId,
                onDismiss = { editTarget = EditModalTarget.Hidden },
                onSave = { viewModel.saveItem(it) },
                onDelete = { viewModel.deleteItem(it) }
            )
        }
    }

    when (val target = tabModalTarget) {
        TabModalTarget.Hidden -> Unit
        TabModalTarget.CreateNew -> {
            ManageTabDialog(
                tab = null,
                itemCount = 0,
                canDelete = false,
                fallbackTab = null,
                onDismiss = { tabModalTarget = TabModalTarget.Hidden },
                onCreateTab = { name, desc -> viewModel.createTab(name, desc) },
                onUpdateTab = { _, _, _ -> },
                onDeleteTab = { _, _ -> }
            )
        }
        is TabModalTarget.ManageExisting -> {
            val tabToManage = target.tab
            val fallbackTab = state.tabs.firstOrNull { it.id != tabToManage.id }
            ManageTabDialog(
                tab = tabToManage,
                itemCount = state.tabItemCounts[tabToManage.id] ?: 0,
                canDelete = state.tabs.size > 1,
                fallbackTab = fallbackTab,
                onDismiss = { tabModalTarget = TabModalTarget.Hidden },
                onCreateTab = { _, _ -> },
                onUpdateTab = { id, name, desc -> viewModel.updateTab(id, name, desc) },
                onDeleteTab = { id, moveTarget -> viewModel.deleteTab(id, moveTarget) }
            )
        }
    }
}
