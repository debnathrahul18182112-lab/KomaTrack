package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.service.GithubUpdaterService
import com.example.model.AppVersionConfig
import com.example.model.UpdateCheckState
import com.example.ui.theme.Amber300
import com.example.ui.theme.Amber500
import com.example.ui.theme.Emerald200
import com.example.ui.theme.Emerald300
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Indigo400
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Surface900
import com.example.ui.theme.Surface950
import com.example.ui.theme.Zinc100
import com.example.ui.theme.Zinc200
import com.example.ui.theme.Zinc300
import com.example.ui.theme.Zinc400
import com.example.ui.theme.Zinc500
import com.example.ui.theme.Zinc700
import com.example.ui.theme.Zinc800

@Composable
fun UpdateDialog(
    updateState: UpdateCheckState,
    enabledLabsCount: Int = 0,
    onCheckNow: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenLabs: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val isChecking = updateState is UpdateCheckState.Checking
    val lockedRepoDesc = stringResource(R.string.update_repo_locked_desc)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Surface950,
            border = BorderStroke(1.dp, Zinc800),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("settings_updates_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Settings Modal Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = Zinc200,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.settings_modal_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = Zinc100
                        )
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

                // Uppercase APP UPDATES Section Header
                Text(
                    text = stringResource(R.string.settings_section_app_updates),
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Zinc500,
                    modifier = Modifier.padding(start = 4.dp)
                )

                // Obsidian Dark Rounded-2xl APP UPDATES Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Surface900,
                    border = BorderStroke(1.dp, Zinc800),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_updates_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Installed Version Header + Subtitle
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = stringResource(R.string.update_installed_version_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = Zinc100
                            )
                            Text(
                                text = "v${AppVersionConfig.APP_VERSION} (Build ${AppVersionConfig.APP_BUILD}) • GitHub Releases Auto-Updater",
                                style = MaterialTheme.typography.bodySmall,
                                color = Zinc400
                            )
                        }

                        // Permanently Locked Read-Only GitHub Repo Box
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.update_repo_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = Zinc400
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Surface950.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, Zinc800),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics {
                                        contentDescription = "${GithubUpdaterService.GITHUB_REPO}. $lockedRepoDesc"
                                    }
                                    .testTag("update_repo_locked_display")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = Zinc500,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = GithubUpdaterService.GITHUB_REPO,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = MonoFontFamily,
                                            color = Zinc300
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Full-Width High-Contrast White Pill Button
                        Button(
                            onClick = onCheckNow,
                            enabled = !isChecking,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black,
                                disabledContainerColor = Color.White.copy(alpha = 0.65f),
                                disabledContentColor = Color.Black
                            ),
                            contentPadding = PaddingValues(vertical = 13.dp, horizontal = 20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_check_button")
                        ) {
                            if (isChecking) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = Color.Black,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.update_checking),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.InstallMobile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.update_check_now),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        // Expanded Update Available Panel
                        AnimatedVisibility(
                            visible = updateState is UpdateCheckState.Available,
                            enter = expandVertically() + fadeIn()
                        ) {
                            val available = updateState as? UpdateCheckState.Available ?: return@AnimatedVisibility
                            val release = available.release
                            Surface(
                                shape = RoundedCornerShape(16.dp),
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
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Emerald500,
                                            contentColor = Surface950
                                        ),
                                        contentPadding = PaddingValues(vertical = 12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("update_download_apk_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = stringResource(R.string.update_download_apk),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        // Up-to-date State
                        if (updateState is UpdateCheckState.UpToDate) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Surface950,
                                border = BorderStroke(1.dp, Zinc700),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("update_up_to_date_banner")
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
                                        text = "${stringResource(R.string.update_up_to_date)} (v${AppVersionConfig.APP_VERSION})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Emerald300
                                    )
                                }
                            }
                        }

                        // Error State
                        if (updateState is UpdateCheckState.Error) {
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
                    }
                }

                if (enabledLabsCount > 0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenLabs()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Zinc700),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Surface900,
                            contentColor = Zinc100
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_labs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = null,
                            tint = Indigo400,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.settings_labs_button, enabledLabsCount),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
