package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.SyncPhase
import com.example.model.SyncProgress
import com.example.ui.theme.Amber300
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Indigo400
import com.example.ui.theme.Indigo500
import com.example.ui.theme.Pink500
import com.example.ui.theme.Sky500
import com.example.ui.theme.Surface900
import com.example.ui.theme.Zinc200
import com.example.ui.theme.Zinc300
import com.example.ui.theme.Zinc400
import com.example.ui.theme.Zinc500
import com.example.ui.theme.Zinc800

@Composable
fun SyncProgressBanner(
    progress: SyncProgress,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = progress.phase != SyncPhase.IDLE,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        val rawFraction = when {
            progress.total > 0 -> (progress.completed.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f)
            progress.phase == SyncPhase.DONE -> 1f
            else -> 0f
        }
        val animatedFraction by animateFloatAsState(targetValue = rawFraction, label = "sync_bar")
        val pct = (rawFraction * 100).toInt()

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Surface900,
            border = BorderStroke(1.dp, Indigo500.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sync_progress_banner")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (progress.active) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = Indigo400,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Emerald400,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = progress.message,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = Zinc200,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (progress.active) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Zinc800)
                                .clickable(onClick = onCancel)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("sync_stop_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                tint = Zinc300,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = stringResource(R.string.action_stop),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Zinc300
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("sync_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_dismiss),
                                tint = Zinc500,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Gradient Progress Track
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(Zinc800)
                ) {
                    val fillModifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedFraction)
                        .clip(CircleShape)
                    if (progress.active) {
                        Box(
                            modifier = fillModifier.background(
                                Brush.horizontalGradient(listOf(Indigo500, Sky500, Pink500))
                            )
                        )
                    } else {
                        Box(modifier = fillModifier.background(Emerald500))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${progress.completed} / ${progress.total} titles ($pct%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Zinc400
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "AniList: ${progress.matchedAniList}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Zinc400
                        )
                        Text(
                            text = "Jikan: ${progress.matchedJikan}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Zinc400
                        )
                        if (progress.unresolved > 0) {
                            Text(
                                text = "Manual: ${progress.unresolved}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Amber300
                            )
                        }
                    }
                }
            }
        }
    }
}
