package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.DEFAULT_TAB_ID
import com.example.model.FolderType
import com.example.model.MangaItem
import com.example.model.OriginCategory

@Entity(tableName = "library_items")
data class MangaEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(defaultValue = "'default_main'")
    val tabId: String = DEFAULT_TAB_ID,
    val title: String,
    val chapter: Double,
    val totalChapters: Int?,
    val folder: String,
    val category: String,
    val isManualCategory: Boolean,
    val urlMal: String,
    val urlAl: String,
    val urlMu: String,
    val anilistId: Int?,
    val malId: Int?,
    val coverUrl: String,
    val coverColor: String?,
    val genresCsv: String,
    val publishingStatus: String?,
    val countryOfOrigin: String?,
    val syncSource: String,
    val updatedAt: Long
) {
    fun toDomain(): MangaItem = MangaItem(
        id = id,
        tabId = tabId.ifBlank { DEFAULT_TAB_ID },
        title = title,
        chapter = chapter,
        totalChapters = totalChapters,
        folder = FolderType.fromLabel(folder),
        category = OriginCategory.fromLabel(category),
        isManualCategory = isManualCategory,
        urlMal = urlMal,
        urlAl = urlAl,
        urlMu = urlMu,
        anilistId = anilistId,
        malId = malId,
        coverUrl = coverUrl,
        coverColor = coverColor,
        genres = genresCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() },
        publishingStatus = publishingStatus,
        countryOfOrigin = countryOfOrigin,
        syncSource = syncSource,
        updatedAt = updatedAt
    )

    companion object {
        fun fromDomain(item: MangaItem): MangaEntity = MangaEntity(
            id = item.id,
            tabId = item.tabId.ifBlank { DEFAULT_TAB_ID },
            title = item.title,
            chapter = item.chapter,
            totalChapters = item.totalChapters,
            folder = item.folder.label,
            category = item.category.label,
            isManualCategory = item.isManualCategory,
            urlMal = item.urlMal,
            urlAl = item.urlAl,
            urlMu = item.urlMu,
            anilistId = item.anilistId,
            malId = item.malId,
            coverUrl = item.coverUrl,
            coverColor = item.coverColor,
            genresCsv = item.genres.joinToString("|"),
            publishingStatus = item.publishingStatus,
            countryOfOrigin = item.countryOfOrigin,
            syncSource = item.syncSource,
            updatedAt = item.updatedAt
        )
    }
}
