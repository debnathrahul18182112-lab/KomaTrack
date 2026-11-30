package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.service.GithubUpdaterService
import com.example.model.UpdateCheckState
import com.example.ui.theme.Amber300
import com.example.ui.theme.Amber500
import com.example.ui.theme.Emerald200
import com.example.ui.theme.Emerald300
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Indigo600
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Surface900
import com.example.ui.theme.Surface950
import com.example.ui.theme.Zinc100
import com.example.ui.theme.Zinc200
import com.example.ui.theme.Zinc300
import com.example.ui.theme.Zinc400
import com.example.ui.theme.Zinc600
import com.example.ui.theme.Zinc800

@Composable
fun UpdateDialog(
    savedRepo: String,
    updateState: UpdateCheckState,
    onCheckNow: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var repo by remember(savedRepo) { mutableStateOf(savedRepo) }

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
                .testTag("update_dialog")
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Emerald400,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.update_modal_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = Zinc100
                            )
                            Text(
                                text = "Current version: v${GithubUpdaterService.APP_VERSION}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Zinc400
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("update_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = Zinc400,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = stringResource(R.string.update_repo_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = Zinc400
                    )
                    OutlinedTextField(
                        value = repo,
                        onValueChange = { repo = it },
                        singleLine = true,
                        placeholder = { Text("username/komatrack", color = Zinc600, fontSize = 12.sp) },
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = MonoFontFamily,
                            color = Zinc100
                        ),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Surface950,
                            unfocusedContainerColor = Surface950,
                            focusedBorderColor = Emerald500,
                            unfocusedBorderColor = Zinc800,
                            cursorColor = Emerald500
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_repo_input")
                    )
                }

                when (updateState) {
                    is UpdateCheckState.Available -> {
                        val release = updateState.release
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Emerald500.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Update Available: v${release.version}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Emerald300
                                    )
                                    if (release.releasePageUrl.isNotBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .clickable { onOpenUrl(release.releasePageUrl) }
                                                .padding(4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.update_release_notes),
                                                fontSize = 11.sp,
                                                color = Emerald200,
                                                textDecoration = TextDecoration.Underline
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                contentDescription = null,
                                                tint = Emerald200,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = release.changelog,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Zinc200
                                )

                                Button(
                                    onClick = { onOpenUrl(release.apkUrl) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Emerald500,
                                        contentColor = Surface950
                                    ),
                                    contentPadding = PaddingValues(vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("update_download_apk_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${stringResource(R.string.update_download_apk)} (v${release.version})",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Text(
                                    text = stringResource(R.string.update_keystore_note),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald200.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }

                    UpdateCheckState.UpToDate -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Surface950,
                            border = BorderStroke(1.dp, Zinc800),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = Emerald300,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "You're on the latest version (v${GithubUpdaterService.APP_VERSION}).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Emerald300
                                )
                            }
                        }
                    }

                    is UpdateCheckState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Amber500.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Amber500.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = updateState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = Amber300,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    UpdateCheckState.Idle, UpdateCheckState.Checking -> Unit
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Zinc800),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Zinc300),
                        modifier = Modifier.testTag("update_dismiss_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_close),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    val checking = updateState is UpdateCheckState.Checking
                    Button(
                        onClick = { onCheckNow(repo) },
                        enabled = !checking,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Indigo600,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("update_check_button")
                    ) {
                        if (checking) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.update_checking),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.update_check_now),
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
