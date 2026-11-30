package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.Amber300
import com.example.ui.theme.Amber500
import com.example.ui.theme.Emerald300
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Indigo400
import com.example.ui.theme.Indigo500
import com.example.ui.theme.Indigo600
import com.example.ui.theme.Pink500
import com.example.ui.theme.Sky300
import com.example.ui.theme.Sky500
import com.example.ui.theme.Surface900
import com.example.ui.theme.Surface950
import com.example.ui.theme.Zinc100
import com.example.ui.theme.Zinc300
import com.example.ui.theme.Zinc400
import com.example.ui.theme.Zinc500
import com.example.ui.theme.Zinc800

@Composable
fun KomaHeader(
    totalCount: Int,
    isSyncing: Boolean,
    isOnline: Boolean,
    cloudConnected: Boolean,
    hasAppUpdate: Boolean,
    onOpenImportModal: () -> Unit,
    onOpenCloudModal: () -> Unit,
    onOpenUpdateModal: () -> Unit,
    onExportCsv: () -> Unit,
    onResyncUnknowns: () -> Unit,
    onAddNew: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sync_spin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sync_angle"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Surface950.copy(alpha = 0.96f))
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Indigo500, Pink500)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoStories,
                            contentDescription = stringResource(R.string.app_name),
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                color = Zinc100,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = CircleShape,
                                color = Zinc800
                            ) {
                                Text(
                                    text = totalCount.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Zinc400,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            if (!isOnline) {
                                Surface(
                                    shape = CircleShape,
                                    color = Amber500.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, Amber500.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = stringResource(R.string.status_offline),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Amber300,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.app_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = Zinc500,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = onOpenImportModal,
                    enabled = !isSyncing,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Indigo600,
                        contentColor = Color.White,
                        disabledContainerColor = Indigo600.copy(alpha = 0.45f)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("header_import_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPasteGo,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.action_import),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Secondary Action Strip (Cloud, Updates, Export, Sync, Add)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeaderActionButton(
                    icon = if (cloudConnected) Icons.Rounded.CloudDone else Icons.Rounded.Cloud,
                    contentDescription = stringResource(R.string.action_cloud_sync),
                    highlighted = cloudConnected,
                    highlightBorder = Sky500.copy(alpha = 0.45f),
                    highlightContainer = Sky500.copy(alpha = 0.16f),
                    highlightTint = Sky300,
                    onClick = onOpenCloudModal,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("header_cloud_button")
                )

                HeaderActionButton(
                    icon = Icons.Rounded.SystemUpdateAlt,
                    contentDescription = stringResource(R.string.action_updates),
                    highlighted = hasAppUpdate,
                    highlightBorder = Emerald500.copy(alpha = 0.55f),
                    highlightContainer = Emerald500.copy(alpha = 0.16f),
                    highlightTint = Emerald300,
                    showBadgeDot = hasAppUpdate,
                    onClick = onOpenUpdateModal,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("header_update_button")
                )

                HeaderActionButton(
                    icon = Icons.Rounded.Download,
                    contentDescription = stringResource(R.string.action_export),
                    enabled = totalCount > 0,
                    onClick = onExportCsv,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("header_export_button")
                )

                HeaderActionButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.action_resync),
                    enabled = !isSyncing && totalCount > 0 && isOnline,
                    iconModifier = if (isSyncing) Modifier.rotate(spinAngle) else Modifier,
                    iconTintOverride = if (isSyncing) Indigo400 else null,
                    onClick = onResyncUnknowns,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("header_resync_button")
                )

                HeaderActionButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.action_add_title),
                    onClick = onAddNew,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("header_add_button")
                )
            }
        }

        HorizontalDivider(color = Zinc800.copy(alpha = 0.85f), thickness = 1.dp)
    }
}

@Composable
private fun HeaderActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    highlightBorder: Color = Zinc800,
    highlightContainer: Color = Surface900,
    highlightTint: Color = Zinc300,
    showBadgeDot: Boolean = false,
    iconModifier: Modifier = Modifier,
    iconTintOverride: Color? = null
) {
    val containerColor = if (highlighted) highlightContainer else Surface900
    val borderColor = if (highlighted) highlightBorder else Zinc800
    val tintColor = iconTintOverride ?: if (highlighted) highlightTint else Zinc300

    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) containerColor else containerColor.copy(alpha = 0.5f))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tintColor else tintColor.copy(alpha = 0.35f),
            modifier = iconModifier.size(19.dp)
        )
        if (showBadgeDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 7.dp, end = 9.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Emerald400)
            )
        }
    }
}
