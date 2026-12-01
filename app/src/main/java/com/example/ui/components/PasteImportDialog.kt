package com.example.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.LibraryTabEntity
import com.example.model.ImportTarget
import com.example.ui.theme.Amber300
import com.example.ui.theme.Indigo300
import com.example.ui.theme.Indigo400
import com.example.ui.theme.Indigo500
import com.example.ui.theme.Indigo600
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Surface800
import com.example.ui.theme.Surface900
import com.example.ui.theme.Surface950
import com.example.ui.theme.Zinc100
import com.example.ui.theme.Zinc200
import com.example.ui.theme.Zinc300
import com.example.ui.theme.Zinc400
import com.example.ui.theme.Zinc600
import com.example.ui.theme.Zinc700
import com.example.ui.theme.Zinc800

@Composable
fun PasteImportDialog(
    tabs: List<LibraryTabEntity>,
    activeTabId: String,
    onDismiss: () -> Unit,
    onImportText: (String, ImportTarget) -> Unit,
    onPickFile: (ImportTarget) -> Unit
) {
    val context = LocalContext.current
    var rawText by remember { mutableStateOf("") }
    var pasteHint by remember { mutableStateOf<String?>(null) }
    var createNewTabMode by remember { mutableStateOf(false) }
    var selectedTabId by remember(activeTabId) { mutableStateOf(activeTabId) }
    var newTabName by remember { mutableStateOf("") }
    var newTabDescription by remember { mutableStateOf("") }

    val resolvedTarget: ImportTarget? = if (createNewTabMode) {
        val trimmed = newTabName.trim()
        if (trimmed.isNotEmpty()) {
            ImportTarget.CreateNewTab(name = trimmed, description = newTabDescription.trim())
        } else {
            null
        }
    } else {
        ImportTarget.ExistingTab(selectedTabId)
    }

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
                .testTag("paste_import_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.import_modal_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = Zinc100
                        )
                        Text(
                            text = stringResource(R.string.import_modal_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = Zinc400
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("import_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = Zinc400,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Target Tab Selector Section
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = stringResource(R.string.import_target_tab_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = Zinc400
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEach { tab ->
                            val isSelected = !createNewTabMode && selectedTabId == tab.id
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) Indigo500.copy(alpha = 0.2f) else Surface950,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) Indigo500.copy(alpha = 0.6f) else Zinc800
                                ),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        createNewTabMode = false
                                        selectedTabId = tab.id
                                    }
                                    .testTag("import_target_tab_${tab.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Indigo300,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = tab.name,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) Zinc100 else Zinc400,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Inline "+ Create New Tab & Import" chip
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (createNewTabMode) Indigo600 else Surface950,
                            border = BorderStroke(
                                1.dp,
                                if (createNewTabMode) Indigo400 else Indigo500.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { createNewTabMode = true }
                                .testTag("import_create_new_tab_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = if (createNewTabMode) Color.White else Indigo300,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.import_create_new_tab_option),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (createNewTabMode) Color.White else Indigo300,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = createNewTabMode) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Surface950.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, Indigo500.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newTabName,
                                    onValueChange = { newTabName = it },
                                    singleLine = true,
                                    placeholder = {
                                        Text(
                                            text = stringResource(R.string.import_new_tab_name_placeholder),
                                            color = Zinc600,
                                            fontSize = 12.sp
                                        )
                                    },
                                    textStyle = MaterialTheme.typography.bodySmall.copy(color = Zinc100),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("import_new_tab_name_input")
                                )
                                OutlinedTextField(
                                    value = newTabDescription,
                                    onValueChange = { newTabDescription = it },
                                    singleLine = true,
                                    placeholder = {
                                        Text(
                                            text = stringResource(R.string.import_new_tab_desc_placeholder),
                                            color = Zinc600,
                                            fontSize = 12.sp
                                        )
                                    },
                                    textStyle = MaterialTheme.typography.bodySmall.copy(color = Zinc200),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("import_new_tab_desc_input")
                                )
                            }
                        }
                    }
                }

                // 1-Tap Clipboard Paste & File Picker Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            pasteHint = null
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isBlank()) {
                                pasteHint = "Clipboard is empty. Copy your CSV or JSON first or paste below."
                            } else {
                                rawText = clip
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Indigo500.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Indigo500.copy(alpha = 0.14f),
                            contentColor = Indigo300
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_paste_clipboard_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.import_paste_clipboard),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val target = resolvedTarget
                            if (target == null) {
                                pasteHint = "Enter a name for the new tab before picking a file."
                            } else {
                                onDismiss()
                                onPickFile(target)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Zinc700),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Surface800,
                            contentColor = Zinc200
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_pick_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.import_pick_csv),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                if (pasteHint != null) {
                    Text(
                        text = pasteHint!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = Amber300
                    )
                }

                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = {
                        Text(
                            text = "CSV:\ntitle,chapter,folder,type,url_mal,url_al\nSolo Leveling,179,Completed,Manhwa,https://myanimelist.net/manga/121496,...\n\nOr JSON array:\n[{\"title\":\"Frieren\",\"episode\":28,\"status\":\"Completed\",\"type\":\"Anime\"}]",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            color = Zinc600
                        )
                    },
                    textStyle = TextStyle(
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = Zinc200
                    ),
                    minLines = 6,
                    maxLines = 10,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Surface950,
                        unfocusedContainerColor = Surface950,
                        focusedBorderColor = Indigo500,
                        unfocusedBorderColor = Zinc800,
                        cursorColor = Indigo500
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 148.dp)
                        .testTag("import_csv_textfield")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Zinc800),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Zinc300),
                        modifier = Modifier.testTag("import_cancel_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Button(
                        onClick = {
                            val target = resolvedTarget
                            if (target == null) {
                                pasteHint = "Enter a name for the new tab before importing."
                                return@Button
                            }
                            if (rawText.isNotBlank()) {
                                onImportText(rawText, target)
                                onDismiss()
                            }
                        },
                        enabled = rawText.isNotBlank() && resolvedTarget != null,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Indigo600,
                            contentColor = Color.White,
                            disabledContainerColor = Indigo600.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.testTag("import_submit_button")
                    ) {
                        Text(
                            text = stringResource(R.string.import_submit),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
