package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.service.CsvService
import com.example.model.DEFAULT_TAB_ID
import com.example.model.FolderType
import com.example.model.MangaItem
import com.example.model.OriginCategory
import com.example.model.formatChapterNumber
import com.example.ui.theme.Indigo300
import com.example.ui.theme.Indigo500
import com.example.ui.theme.Indigo600
import com.example.ui.theme.Red400
import com.example.ui.theme.Red500
import com.example.ui.theme.Surface900
import com.example.ui.theme.Surface950
import com.example.ui.theme.Zinc100
import com.example.ui.theme.Zinc200
import com.example.ui.theme.Zinc300
import com.example.ui.theme.Zinc400
import com.example.ui.theme.Zinc500
import com.example.ui.theme.Zinc600
import com.example.ui.theme.Zinc800
import java.util.UUID

@Composable
fun EditMangaDialog(
    item: MangaItem?,
    activeTabId: String = DEFAULT_TAB_ID,
    onDismiss: () -> Unit,
    onSave: (MangaItem) -> Unit,
    onDelete: (String) -> Unit
) {
    val isNew = item == null
    var title by remember(item) { mutableStateOf(item?.title.orEmpty()) }
    var chapterText by remember(item) { mutableStateOf(formatChapterNumber(item?.chapter ?: 0.0)) }
    var folder by remember(item) { mutableStateOf(item?.folder ?: FolderType.READING) }
    var category by remember(item) { mutableStateOf(item?.category ?: OriginCategory.MANGA) }
    var urlAl by remember(item) { mutableStateOf(item?.urlAl.orEmpty()) }
    var urlMal by remember(item) { mutableStateOf(item?.urlMal.orEmpty()) }
    var urlMu by remember(item) { mutableStateOf(item?.urlMu.orEmpty()) }
    var folderExpanded by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Surface950,
        unfocusedContainerColor = Surface950,
        focusedBorderColor = Indigo500,
        unfocusedBorderColor = Zinc800,
        focusedTextColor = Zinc100,
        unfocusedTextColor = Zinc100,
        cursorColor = Indigo500
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Surface900,
            border = BorderStroke(1.dp, Zinc800),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("edit_manga_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            if (isNew) R.string.edit_modal_add_title else R.string.edit_modal_edit_title
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = Zinc100
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("edit_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = Zinc400,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Title
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = stringResource(R.string.edit_title_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = Zinc400
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        placeholder = { Text("e.g. Solo Leveling", color = Zinc600, fontSize = 13.sp) },
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_title_input")
                    )
                }

                // Manual Origin Category Override Pills (2 balanced rows of 3)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.edit_category_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = Zinc400
                    )
                    val categoryRows = remember { OriginCategory.entries.chunked(3) }
                    categoryRows.forEach { rowCats ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowCats.forEach { cat ->
                                val selected = category == cat
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) Indigo600 else Surface950)
                                        .border(
                                            1.dp,
                                            if (selected) Indigo500 else Zinc800,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { category = cat }
                                        .testTag("edit_category_${cat.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cat.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) Color.White else Zinc400,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Chapter + Folder Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.edit_chapter_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = Zinc400
                        )
                        OutlinedTextField(
                            value = chapterText,
                            onValueChange = { chapterText = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_chapter_input")
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.edit_folder_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = Zinc400
                        )
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Surface950)
                                    .border(1.dp, Zinc800, RoundedCornerShape(12.dp))
                                    .clickable { folderExpanded = true }
                                    .padding(horizontal = 12.dp)
                                    .testTag("edit_folder_selector"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = folder.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Zinc100,
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = Zinc500,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = folderExpanded,
                                onDismissRequest = { folderExpanded = false },
                                containerColor = Surface900
                            ) {
                                FolderType.entries.forEach { f ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = f.label,
                                                color = if (f == folder) Indigo300 else Zinc200,
                                                fontWeight = if (f == folder) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            folder = f
                                            folderExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // URLs
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = urlAl,
                        onValueChange = { urlAl = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                stringResource(R.string.edit_al_placeholder),
                                color = Zinc600,
                                fontSize = 12.sp
                            )
                        },
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = Zinc200),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_url_al_input")
                    )
                    OutlinedTextField(
                        value = urlMal,
                        onValueChange = { urlMal = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                stringResource(R.string.edit_mal_placeholder),
                                color = Zinc600,
                                fontSize = 12.sp
                            )
                        },
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = Zinc200),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_url_mal_input")
                    )
                    OutlinedTextField(
                        value = urlMu,
                        onValueChange = { urlMu = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                stringResource(R.string.edit_mu_placeholder),
                                color = Zinc600,
                                fontSize = 12.sp
                            )
                        },
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = Zinc200),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_url_mu_input")
                    )
                }

                // Footer Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isNew) {
                        OutlinedButton(
                            onClick = {
                                onDelete(item!!.id)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Red500.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Red500.copy(alpha = 0.12f),
                                contentColor = Red400
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("edit_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.action_delete),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Zinc800),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Zinc300),
                            modifier = Modifier.testTag("edit_cancel_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Button(
                            onClick = {
                                val trimmed = title.trim()
                                if (trimmed.isEmpty()) return@Button
                                val parsedCh = chapterText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                                val categoryChanged = item != null && category != item.category
                                val resolvedTabId = item?.tabId ?: activeTabId.ifBlank { DEFAULT_TAB_ID }
                                val saved = MangaItem(
                                    id = item?.id ?: "${resolvedTabId}__manual_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
                                    tabId = resolvedTabId,
                                    title = trimmed,
                                    chapter = parsedCh,
                                    totalChapters = item?.totalChapters,
                                    folder = folder,
                                    category = category,
                                    isManualCategory = if (item != null) item.isManualCategory || categoryChanged else true,
                                    urlAl = urlAl.trim(),
                                    urlMal = urlMal.trim(),
                                    urlMu = urlMu.trim(),
                                    anilistId = CsvService.extractAniListId(urlAl.trim()),
                                    malId = CsvService.extractMalId(urlMal.trim()),
                                    coverUrl = item?.coverUrl.orEmpty(),
                                    coverColor = item?.coverColor,
                                    genres = item?.genres ?: emptyList(),
                                    publishingStatus = item?.publishingStatus,
                                    countryOfOrigin = item?.countryOfOrigin,
                                    syncSource = if (categoryChanged || isNew) "manual" else item?.syncSource ?: "manual",
                                    updatedAt = System.currentTimeMillis()
                                )
                                onSave(saved)
                                onDismiss()
                            },
                            enabled = title.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Indigo600,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("edit_save_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_save),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
