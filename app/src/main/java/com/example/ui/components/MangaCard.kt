package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.model.MangaItem
import com.example.model.OriginCategory
import com.example.model.formatChapterNumber
import com.example.ui.theme.Amber300
import com.example.ui.theme.Amber500
import com.example.ui.theme.Blue300
import com.example.ui.theme.Blue500
import com.example.ui.theme.Emerald300
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Indigo300
import com.example.ui.theme.Indigo500
import com.example.ui.theme.Indigo600
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Pink500
import com.example.ui.theme.Sky300
import com.example.ui.theme.Sky500
import com.example.ui.theme.Surface700
import com.example.ui.theme.Surface800
import com.example.ui.theme.Surface900
import com.example.ui.theme.Surface950
import com.example.ui.theme.Zinc100
import com.example.ui.theme.Zinc300
import com.example.ui.theme.Zinc400
import com.example.ui.theme.Zinc500
import com.example.ui.theme.Zinc600
import com.example.ui.theme.Zinc700
import com.example.ui.theme.Zinc800

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MangaCard(
    item: MangaItem,
    onChapterDelta: (String, Int) -> Unit,
    onEdit: (MangaItem) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val initialLetter = remember(item.title) {
        item.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    }
    val parsedAccentColor = remember(item.coverColor) {
        parseHexColorOrNull(item.coverColor)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Surface900,
        border = BorderStroke(1.dp, Zinc800.copy(alpha = 0.85f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("manga_card_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Cover Art Thumbnail (80x114dp) with disk-cached Coil image & tinted initial fallback
            Box(
                modifier = Modifier
                    .width(80.dp)
                    .height(114.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Surface800)
                    .clickable { onEdit(item) }
                    .semantics { contentDescription = "Edit ${item.title}" }
            ) {
                if (item.coverUrl.isNotBlank()) {
                    SubcomposeAsyncImage(
                        model = item.coverUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        loading = {
                            CoverFallback(initialLetter, parsedAccentColor)
                        },
                        error = {
                            CoverFallback(initialLetter, parsedAccentColor)
                        }
                    )
                } else {
                    CoverFallback(initialLetter, parsedAccentColor)
                }
            }

            // Content Column
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Title + Edit button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Zinc100,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onEdit(item) }
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onEdit(item) }
                                .semantics { contentDescription = "Edit ${item.title}" }
                                .testTag("edit_button_${item.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = Zinc500,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    // Badges Row (Tappable Category Badge + Folder + up to 2 Genres)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val badgeColors = categoryBadgeColors(item.category)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeColors.first,
                            border = BorderStroke(1.dp, badgeColors.third),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onEdit(item) }
                                .testTag("category_badge_${item.id}")
                        ) {
                            Text(
                                text = item.category.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeColors.second,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Surface800
                        ) {
                            Text(
                                text = item.folder.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = Zinc400,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }

                        item.genres.take(2).forEach { genre ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Zinc800.copy(alpha = 0.55f)
                            ) {
                                Text(
                                    text = genre,
                                    fontSize = 10.sp,
                                    color = Zinc500,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Bottom Controls: Chapter/Episode -1/+1 Stepper and 1-tap AL/MAL/MU Links
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Chapter Stepper
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Surface950)
                            .border(1.dp, Zinc800, RoundedCornerShape(12.dp))
                            .padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val canDecrement = item.chapter > 0.0
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable(enabled = canDecrement) { onChapterDelta(item.id, -1) }
                                .semantics {
                                    contentDescription = "Decrease chapter for ${item.title}"
                                }
                                .testTag("chapter_minus_${item.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = stringResource(R.string.decrease_chapter),
                                tint = if (canDecrement) Zinc300 else Zinc600,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        val unitPrefix = if (item.category == OriginCategory.ANIME) "Ep. " else "Ch. "
                        val chapText = buildString {
                            append(unitPrefix)
                            append(formatChapterNumber(item.chapter))
                            if (item.totalChapters != null && item.totalChapters > 0) {
                                append("/")
                                append(item.totalChapters)
                            }
                        }
                        Text(
                            text = chapText,
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Zinc100,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .widthIn(min = 66.dp)
                                .padding(horizontal = 6.dp)
                        )

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Indigo600)
                                .clickable { onChapterDelta(item.id, 1) }
                                .semantics {
                                    contentDescription = "Increase chapter for ${item.title}"
                                }
                                .testTag("chapter_plus_${item.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.increase_chapter),
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // 1-tap External Links (AL / MAL / MU)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.urlAl.isNotBlank()) {
                            ExternalLinkBadge(
                                label = "AL",
                                bg = Sky500.copy(alpha = 0.12f),
                                border = Sky500.copy(alpha = 0.30f),
                                content = Sky300,
                                onClick = { onOpenUrl(item.urlAl) },
                                modifier = Modifier.testTag("link_al_${item.id}")
                            )
                        }
                        if (item.urlMal.isNotBlank()) {
                            ExternalLinkBadge(
                                label = "MAL",
                                bg = Blue500.copy(alpha = 0.12f),
                                border = Blue500.copy(alpha = 0.30f),
                                content = Blue300,
                                onClick = { onOpenUrl(item.urlMal) },
                                modifier = Modifier.testTag("link_mal_${item.id}")
                            )
                        }
                        if (item.urlMu.isNotBlank()) {
                            ExternalLinkBadge(
                                label = "MU",
                                bg = Emerald500.copy(alpha = 0.12f),
                                border = Emerald500.copy(alpha = 0.30f),
                                content = Emerald300,
                                onClick = { onOpenUrl(item.urlMu) },
                                modifier = Modifier.testTag("link_mu_${item.id}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverFallback(initialLetter: String, accentColor: Color?) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (accentColor != null) {
                    Brush.linearGradient(
                        listOf(accentColor.copy(alpha = 0.25f), Surface700)
                    )
                } else {
                    Brush.linearGradient(listOf(Surface800, Surface700))
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initialLetter,
            style = MaterialTheme.typography.titleLarge,
            color = Zinc500
        )
    }
}

@Composable
private fun ExternalLinkBadge(
    label: String,
    bg: Color,
    border: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = content
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "Open $label",
                tint = content,
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

private fun categoryBadgeColors(category: OriginCategory): Triple<Color, Color, Color> {
    return when (category) {
        OriginCategory.MANGA -> Triple(
            Indigo500.copy(alpha = 0.16f),
            Indigo300,
            Indigo500.copy(alpha = 0.35f)
        )
        OriginCategory.MANHWA -> Triple(
            Sky500.copy(alpha = 0.16f),
            Sky300,
            Sky500.copy(alpha = 0.35f)
        )
        OriginCategory.MANHUA -> Triple(
            Amber500.copy(alpha = 0.16f),
            Amber300,
            Amber500.copy(alpha = 0.35f)
        )
        OriginCategory.ANIME -> Triple(
            Pink500.copy(alpha = 0.16f),
            Pink500,
            Pink500.copy(alpha = 0.38f)
        )
        OriginCategory.OTHER -> Triple(
            Emerald500.copy(alpha = 0.16f),
            Emerald300,
            Emerald500.copy(alpha = 0.35f)
        )
        OriginCategory.UNKNOWN -> Triple(
            Zinc700.copy(alpha = 0.45f),
            Zinc300,
            Zinc600.copy(alpha = 0.45f)
        )
    }
}

private fun parseHexColorOrNull(raw: String?): Color? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        Color(android.graphics.Color.parseColor(raw.trim()))
    }.getOrNull()
}
