package com.example.model

const val DEFAULT_TAB_ID = "default_main"
const val DEFAULT_TAB_NAME = "Main Library"

enum class OriginCategory(val label: String) {
    MANGA("Manga"),
    MANHWA("Manhwa"),
    MANHUA("Manhua"),
    ANIME("Anime"),
    OTHER("Other"),
    UNKNOWN("Unknown");

    companion object {
        fun fromLabel(raw: String?): OriginCategory {
            val normalized = raw?.trim()?.lowercase() ?: return UNKNOWN
            return when (normalized) {
                "manga", "one-shot", "oneshot", "doujinshi", "jp", "japanese" -> MANGA
                "manhwa", "webtoon", "kr", "korean" -> MANHWA
                "manhua", "cn", "tw", "chinese" -> MANHUA
                "anime", "tv", "ova", "ona", "movie", "special", "tv_short" -> ANIME
                "other", "novel", "light novel", "light_novel", "web novel", "web_novel", "comic", "book" -> OTHER
                else -> UNKNOWN
            }
        }
    }
}

enum class FolderType(val label: String) {
    READING("Reading"),
    PLAN_TO_READ("Plan to Read"),
    COMPLETED("Completed"),
    ON_HOLD("On-Hold");

    companion object {
        fun fromLabel(raw: String?): FolderType {
            val normalized = raw?.trim()?.lowercase() ?: return PLAN_TO_READ
            return when (normalized) {
                "reading", "watching", "currently reading", "currently watching",
                "current", "in progress", "in_progress", "ongoing" -> READING
                "plan to read", "plantoread", "plan to watch", "plantowatch",
                "planning", "planned", "ptr", "ptw", "backlog", "wishlist" -> PLAN_TO_READ
                "completed", "complete", "finished", "done", "watched", "read" -> COMPLETED
                "on-hold", "on hold", "onhold", "paused", "pause", "hiatus", "dropped", "stalled" -> ON_HOLD
                else -> PLAN_TO_READ
            }
        }
    }
}

enum class CategoryFilter(val label: String, val category: OriginCategory?) {
    ALL("All", null),
    MANGA("Manga", OriginCategory.MANGA),
    MANHWA("Manhwa", OriginCategory.MANHWA),
    MANHUA("Manhua", OriginCategory.MANHUA),
    ANIME("Anime", OriginCategory.ANIME),
    OTHER("Other", OriginCategory.OTHER),
    UNKNOWN("Unknown", OriginCategory.UNKNOWN)
}

enum class FolderFilter(val label: String, val folder: FolderType?) {
    ALL("All", null),
    READING("Reading", FolderType.READING),
    PLAN_TO_READ("Plan to Read", FolderType.PLAN_TO_READ),
    COMPLETED("Completed", FolderType.COMPLETED),
    ON_HOLD("On-Hold", FolderType.ON_HOLD)
}

enum class SortOption(val label: String) {
    UPDATED_DESC("Recent"),
    TITLE_ASC("Title A–Z"),
    TITLE_DESC("Title Z–A"),
    CHAPTER_DESC("Ch. High–Low"),
    CHAPTER_ASC("Ch. Low–High")
}

data class MangaItem(
    val id: String,
    val tabId: String = DEFAULT_TAB_ID,
    val title: String,
    val chapter: Double,
    val totalChapters: Int? = null,
    val folder: FolderType = FolderType.READING,
    val category: OriginCategory = OriginCategory.UNKNOWN,
    val isManualCategory: Boolean = false,
    val urlMal: String = "",
    val urlAl: String = "",
    val urlMu: String = "",
    val anilistId: Int? = null,
    val malId: Int? = null,
    val coverUrl: String = "",
    val coverColor: String? = null,
    val genres: List<String> = emptyList(),
    val publishingStatus: String? = null,
    val countryOfOrigin: String? = null,
    val syncSource: String = "none",
    val updatedAt: Long = System.currentTimeMillis()
)

data class CsvRow(
    val title: String,
    val chapter: Double,
    val folder: FolderType,
    val urlMal: String,
    val urlAl: String,
    val urlMu: String,
    val categoryHint: OriginCategory? = null
)

sealed interface ImportTarget {
    data class ExistingTab(val tabId: String) : ImportTarget
    data class CreateNewTab(val name: String, val description: String = "") : ImportTarget
}

enum class SyncPhase {
    IDLE,
    PARSING,
    ANILIST,
    JIKAN,
    DONE,
    CANCELLED,
    ERROR
}

data class SyncProgress(
    val active: Boolean = false,
    val phase: SyncPhase = SyncPhase.IDLE,
    val completed: Int = 0,
    val total: Int = 0,
    val message: String = "",
    val matchedAniList: Int = 0,
    val matchedJikan: Int = 0,
    val unresolved: Int = 0
)

data class GistSyncConfig(
    val token: String = "",
    val gistId: String = "",
    val autoSync: Boolean = true,
    val lastSyncedAt: Long? = null
) {
    val isConfigured: Boolean
        get() = token.trim().isNotEmpty()
}

data class AppReleaseInfo(
    val version: String,
    val tagName: String,
    val changelog: String,
    val apkUrl: String,
    val releasePageUrl: String,
    val publishedAt: String? = null
)

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class Available(val release: AppReleaseInfo) : UpdateCheckState
    data object UpToDate : UpdateCheckState
    data class Error(val message: String) : UpdateCheckState
}

fun formatChapterNumber(chapter: Double): String {
    return if (chapter % 1.0 == 0.0) {
        chapter.toInt().toString()
    } else {
        String.format(java.util.Locale.US, "%.1f", chapter).trimEnd('0').trimEnd('.')
    }
}

fun sanitizeTabFilename(tabName: String): String {
    val slug = tabName.trim()
        .lowercase(java.util.Locale.US)
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .take(40)
    return slug.ifBlank { "library" }
}
