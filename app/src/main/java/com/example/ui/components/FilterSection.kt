package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CategoryFilter
import com.example.model.FolderFilter
import com.example.model.SortOption
import com.example.ui.theme.Amber300
import com.example.ui.theme.Amber500
import com.example.ui.theme.Emerald300
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Indigo300
import com.example.ui.theme.Indigo400
import com.example.ui.theme.Indigo500
import com.example.ui.theme.Pink500
import com.example.ui.theme.Sky300
import com.example.ui.theme.Sky400
import com.example.ui.theme.Sky500
import com.example.ui.theme.Surface700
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
fun FilterAndSearchSection(
    selectedCategory: CategoryFilter,
    onSelectCategory: (CategoryFilter) -> Unit,
    categoryCounts: Map<CategoryFilter, Int>,
    selectedFolder: FolderFilter,
    onSelectFolder: (FolderFilter) -> Unit,
    folderCounts: Map<FolderFilter, Int>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    sortBy: SortOption,
    onSortChange: (SortOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val animeCount = categoryCounts[CategoryFilter.ANIME] ?: 0
    val otherCount = categoryCounts[CategoryFilter.OTHER] ?: 0
    val unknownCount = categoryCounts[CategoryFilter.UNKNOWN] ?: 0
    val categoryChips = remember(animeCount, otherCount, unknownCount, selectedCategory) {
        buildList {
            add(CategoryFilter.ALL)
            add(CategoryFilter.MANGA)
            add(CategoryFilter.MANHWA)
            add(CategoryFilter.MANHUA)
            if (animeCount > 0 || selectedCategory == CategoryFilter.ANIME) {
                add(CategoryFilter.ANIME)
            }
            if (otherCount > 0 || selectedCategory == CategoryFilter.OTHER) {
                add(CategoryFilter.OTHER)
            }
            if (unknownCount > 0 || selectedCategory == CategoryFilter.UNKNOWN) {
                add(CategoryFilter.UNKNOWN)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Row 1: Origin Category Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            categoryChips.forEach { chip ->
                val active = selectedCategory == chip
                val style = categoryChipColors(chip, active)
                Surface(
                    shape = CircleShape,
                    color = style.container,
                    border = BorderStroke(1.dp, style.border),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(CircleShape)
                        .clickable { onSelectCategory(chip) }
                        .testTag("category_chip_${chip.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = chip.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = style.content
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (active) Color.Black.copy(alpha = 0.22f)
                                    else Color.White.copy(alpha = 0.1f)
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = (categoryCounts[chip] ?: 0).toString(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = style.content
                            )
                        }
                    }
                }
            }
        }

        // Row 2: Folder Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Surface900)
                .border(1.dp, Zinc800.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                .horizontalScroll(rememberScrollState())
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FolderFilter.entries.forEach { folder ->
                val active = selectedFolder == folder
                Row(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) Surface700 else Color.Transparent)
                        .clickable { onSelectFolder(folder) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("folder_tab_${folder.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = folder.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (active) Zinc100 else Zinc400
                    )
                    Text(
                        text = (folderCounts[folder] ?: 0).toString(),
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) Indigo300 else Zinc500
                    )
                }
            }
        }

        // Row 3: Search & Sort Bar
        SearchAndSortRow(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            sortBy = sortBy,
            onSortChange = onSortChange
        )
    }
}

@Composable
private fun SearchAndSortRow(
    query: String,
    onQueryChange: (String) -> Unit,
    sortBy: SortOption,
    onSortChange: (SortOption) -> Unit
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Search Input
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Surface900)
                .border(1.dp, Zinc800, RoundedCornerShape(14.dp))
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = Zinc500,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Zinc500
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Zinc100),
                    cursorBrush = SolidColor(Indigo400),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input")
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("clear_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.clear_search),
                        tint = Zinc400,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Sort Selector
        Box {
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Surface900)
                    .border(1.dp, Zinc800, RoundedCornerShape(14.dp))
                    .clickable { sortMenuExpanded = true }
                    .padding(horizontal = 10.dp)
                    .testTag("sort_dropdown_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = stringResource(R.string.sort_library),
                    tint = Zinc500,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = sortBy.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = Zinc200
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Zinc500,
                    modifier = Modifier.size(16.dp)
                )
            }

            DropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false },
                containerColor = Surface900
            ) {
                SortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.label,
                                color = if (option == sortBy) Indigo300 else Zinc200,
                                fontWeight = if (option == sortBy) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onSortChange(option)
                            sortMenuExpanded = false
                        },
                        modifier = Modifier.testTag("sort_option_${option.name.lowercase()}")
                    )
                }
            }
        }
    }
}

private data class ChipStyle(
    val container: Color,
    val content: Color,
    val border: Color
)

private fun categoryChipColors(chip: CategoryFilter, active: Boolean): ChipStyle {
    return when (chip) {
        CategoryFilter.ALL -> if (active) {
            ChipStyle(Zinc100, Surface950, Zinc100)
        } else {
            ChipStyle(Surface900, Zinc300, Zinc800)
        }
        CategoryFilter.MANGA -> if (active) {
            ChipStyle(Indigo500, Color.White, Indigo400)
        } else {
            ChipStyle(Indigo500.copy(alpha = 0.12f), Indigo300, Indigo500.copy(alpha = 0.30f))
        }
        CategoryFilter.MANHWA -> if (active) {
            ChipStyle(Sky500, Surface950, Sky400)
        } else {
            ChipStyle(Sky500.copy(alpha = 0.12f), Sky300, Sky500.copy(alpha = 0.30f))
        }
        CategoryFilter.MANHUA -> if (active) {
            ChipStyle(Amber500, Surface950, Amber300)
        } else {
            ChipStyle(Amber500.copy(alpha = 0.12f), Amber300, Amber500.copy(alpha = 0.30f))
        }
        CategoryFilter.ANIME -> if (active) {
            ChipStyle(Pink500, Color.White, Pink500)
        } else {
            ChipStyle(Pink500.copy(alpha = 0.12f), Pink500, Pink500.copy(alpha = 0.32f))
        }
        CategoryFilter.OTHER -> if (active) {
            ChipStyle(Emerald500, Surface950, Emerald400)
        } else {
            ChipStyle(Emerald500.copy(alpha = 0.12f), Emerald300, Emerald500.copy(alpha = 0.30f))
        }
        CategoryFilter.UNKNOWN -> if (active) {
            ChipStyle(Zinc500, Color.White, Zinc400)
        } else {
            ChipStyle(Zinc800.copy(alpha = 0.75f), Zinc400, Zinc700)
        }
    }
}
