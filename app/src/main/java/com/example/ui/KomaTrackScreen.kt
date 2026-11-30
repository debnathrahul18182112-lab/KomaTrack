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
import com.example.model.MangaItem
import com.example.model.UpdateCheckState
import com.example.ui.components.CloudSyncDialog
import com.example.ui.components.EditMangaDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FilterAndSearchSection
import com.example.ui.components.KomaHeader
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface EditModalTarget {
    data object Hidden : EditModalTarget
    data object CreateNew : EditModalTarget
    data class EditExisting(val item: MangaItem) : EditModalTarget
}

@Composable
fun KomaTrackScreen(
    viewModel: LibraryViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showImportModal by remember { mutableStateOf(false) }
    var showCloudModal by remember { mutableStateOf(false) }
    var showUpdateModal by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<EditModalTarget>(EditModalTarget.Hidden) }

    val openCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    viewModel.importCsvText(text)
                } else {
                    scope.launch { snackbarHostState.showSnackbar("Selected file is empty.") }
                }
            }.onFailure { err ->
                scope.launch {
                    snackbarHostState.showSnackbar(err.message ?: "Could not read CSV file.")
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
                scope.launch { snackbarHostState.showSnackbar("Exported library CSV successfully.") }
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
                    val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    createCsvLauncher.launch("manga-list-$dateStamp.csv")
                },
                onResyncUnknowns = { viewModel.resyncUnknowns() },
                onAddNew = { editTarget = EditModalTarget.CreateNew }
            )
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
            onDismiss = { showImportModal = false },
            onImportText = { csv -> viewModel.importCsvText(csv) },
            onPickCsvFile = {
                openCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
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
            savedRepo = state.githubRepo,
            updateState = state.updateState,
            onCheckNow = { repo -> viewModel.checkForAppUpdates(repo) },
            onOpenUrl = openExternalUrl,
            onDismiss = { showUpdateModal = false }
        )
    }

    when (val target = editTarget) {
        EditModalTarget.Hidden -> Unit
        EditModalTarget.CreateNew -> {
            EditMangaDialog(
                item = null,
                onDismiss = { editTarget = EditModalTarget.Hidden },
                onSave = { viewModel.saveItem(it) },
                onDelete = {}
            )
        }
        is EditModalTarget.EditExisting -> {
            EditMangaDialog(
                item = target.item,
                onDismiss = { editTarget = EditModalTarget.Hidden },
                onSave = { viewModel.saveItem(it) },
                onDelete = { viewModel.deleteItem(it) }
            )
        }
    }
}
