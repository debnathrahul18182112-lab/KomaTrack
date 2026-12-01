package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.LibraryTabEntity
import com.example.ui.theme.Indigo300
import com.example.ui.theme.Indigo500
import com.example.ui.theme.Indigo600
import com.example.ui.theme.Red300
import com.example.ui.theme.Red400
import com.example.ui.theme.Red500
import com.example.ui.theme.Surface900
import com.example.ui.theme.Surface950
import com.example.ui.theme.Zinc100
import com.example.ui.theme.Zinc300
import com.example.ui.theme.Zinc400
import com.example.ui.theme.Zinc500
import com.example.ui.theme.Zinc600
import com.example.ui.theme.Zinc800

@Composable
fun ManageTabDialog(
    tab: LibraryTabEntity?,
    itemCount: Int,
    canDelete: Boolean,
    fallbackTab: LibraryTabEntity?,
    onDismiss: () -> Unit,
    onCreateTab: (name: String, description: String) -> Unit,
    onUpdateTab: (id: String, name: String, description: String) -> Unit,
    onDeleteTab: (tabId: String, moveItemsToTabId: String?) -> Unit
) {
    val isNew = tab == null
    var name by remember(tab) { mutableStateOf(tab?.name.orEmpty()) }
    var description by remember(tab) { mutableStateOf(tab?.description.orEmpty()) }
    var showDeleteConfirm by remember(tab) { mutableStateOf(false) }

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
                .testTag("manage_tab_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            if (isNew) R.string.tab_dialog_create_title else R.string.tab_dialog_manage_title
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = Zinc100
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("tab_dialog_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = Zinc400,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Tab Name Input
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = stringResource(R.string.tab_name_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = Zinc400
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.tab_name_placeholder),
                                color = Zinc600,
                                fontSize = 13.sp
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tab_name_input")
                    )
                }

                // Tab Description Input
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = stringResource(R.string.tab_description_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = Zinc400
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        minLines = 2,
                        maxLines = 3,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.tab_description_placeholder),
                                color = Zinc600,
                                fontSize = 12.sp
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tab_description_input")
                    )
                }

                // Delete Confirmation Panel (Existing Tab only)
                AnimatedVisibility(visible = !isNew && showDeleteConfirm && canDelete) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Red500.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, Red500.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tab_delete_confirm_box")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = Red400,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.tab_delete_warning_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Red300
                                )
                            }

                            Text(
                                text = if (itemCount > 0) {
                                    "\"${tab?.name}\" contains $itemCount saved ${if (itemCount == 1) "title" else "titles"}. Choose whether to move them or permanently delete them with this tab."
                                } else {
                                    "This empty tab will be permanently removed."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Zinc300
                            )

                            if (itemCount > 0 && fallbackTab != null) {
                                OutlinedButton(
                                    onClick = {
                                        onDeleteTab(tab!!.id, fallbackTab.id)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Indigo500.copy(alpha = 0.45f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Indigo500.copy(alpha = 0.14f),
                                        contentColor = Indigo300
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tab_delete_move_items_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DriveFileMove,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Move $itemCount to \"${fallbackTab.name}\" & Delete",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    onDeleteTab(tab!!.id, null)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Red500,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tab_delete_confirm_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (itemCount > 0) {
                                        "Delete Tab & All $itemCount Titles"
                                    } else {
                                        "Confirm Delete Tab"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                if (!isNew && !canDelete) {
                    Text(
                        text = stringResource(R.string.tab_delete_last_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = Zinc500
                    )
                }

                // Footer Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isNew && canDelete) {
                        OutlinedButton(
                            onClick = { showDeleteConfirm = !showDeleteConfirm },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Red500.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Red500.copy(alpha = 0.12f),
                                contentColor = Red400
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("tab_delete_toggle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.tab_delete_button),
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
                            modifier = Modifier.testTag("tab_dialog_cancel_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Button(
                            onClick = {
                                val trimmedName = name.trim()
                                if (trimmedName.isEmpty()) return@Button
                                if (isNew) {
                                    onCreateTab(trimmedName, description.trim())
                                } else {
                                    onUpdateTab(tab!!.id, trimmedName, description.trim())
                                }
                                onDismiss()
                            },
                            enabled = name.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Indigo600,
                                contentColor = Color.White,
                                disabledContainerColor = Indigo600.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.testTag("tab_dialog_save_button")
                        ) {
                            Text(
                                text = stringResource(
                                    if (isNew) R.string.tab_create_confirm else R.string.action_save
                                ),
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
