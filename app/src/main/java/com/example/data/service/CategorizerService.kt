package com.example.data.service

import com.example.model.CsvRow
import com.example.model.DEFAULT_TAB_ID
import com.example.model.MangaItem
import com.example.model.OriginCategory
import com.example.model.SyncPhase
import com.example.model.SyncProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.util.UUID

class CategorizerService(
    private val aniListService: AniListService,
    private val jikanService: JikanService
) {

    private fun normalizeKey(title: String): String =
        title.trim().lowercase().replace(Regex("\\s+"), " ")

    private fun makeId(row: CsvRow, tabId: String): String {
        val prefix = if (tabId == DEFAULT_TAB_ID) "" else "${tabId}__"
        val alId = CsvService.extractAniListId(row.urlAl)
        if (alId != null) return "${prefix}al_$alId"
        val malId = CsvService.extractMalId(row.urlMal)
        if (malId != null) return "${prefix}mal_$malId"
        val slug = normalizeKey(row.title)
            .replace(Regex("[^a-z0-9]"), "_")
            .take(48)
        val suffix = UUID.randomUUID().toString().take(4)
        return "${prefix}title_${slug}_$suffix"
    }

    /**
     * Merges imported CSV/JSON rows strictly into the target tab's existing items,
     * preserving manual category overrides, cached covers, and complete tab isolation.
     */
    fun mergeCsvRowsWithLibrary(
        rows: List<CsvRow>,
        existingInTab: List<MangaItem>,
        tabId: String = DEFAULT_TAB_ID
    ): List<MangaItem> {
        val scopedExisting = existingInTab.filter { it.tabId == tabId }
        val byAl = mutableMapOf<Int, MangaItem>()
        val byMal = mutableMapOf<Int, MangaItem>()
        val byTitle = mutableMapOf<String, MangaItem>()

        for (item in scopedExisting) {
            item.anilistId?.let { byAl[it] = item }
            item.malId?.let { byMal[it] = item }
            byTitle[normalizeKey(item.title)] = item
        }

        val now = System.currentTimeMillis()
        val mergedMap = LinkedHashMap<String, MangaItem>()

        for (item in scopedExisting) {
            mergedMap[item.id] = item
        }

        for (row in rows) {
            val anilistId = CsvService.extractAniListId(row.urlAl)
            val malId = CsvService.extractMalId(row.urlMal)
            val prev = (anilistId?.let { byAl[it] })
                ?: (malId?.let { byMal[it] })
                ?: byTitle[normalizeKey(row.title)]

            if (prev != null) {
                val updatedCategory = if (
                    !prev.isManualCategory &&
                    prev.category == OriginCategory.UNKNOWN &&
                    row.categoryHint != null
                ) {
                    row.categoryHint
                } else {
                    prev.category
                }
                val keepManual = prev.isManualCategory ||
                    updatedCategory == OriginCategory.ANIME ||
                    updatedCategory == OriginCategory.OTHER

                mergedMap[prev.id] = prev.copy(
                    tabId = tabId,
                    title = row.title,
                    chapter = row.chapter,
                    folder = row.folder,
                    category = updatedCategory,
                    isManualCategory = keepManual,
                    urlMal = row.urlMal.ifBlank { prev.urlMal },
                    urlAl = row.urlAl.ifBlank { prev.urlAl },
                    urlMu = row.urlMu.ifBlank { prev.urlMu },
                    anilistId = anilistId ?: prev.anilistId,
                    malId = malId ?: prev.malId,
                    updatedAt = now
                )
            } else {
                val id = makeId(row, tabId)
                val initialCategory = row.categoryHint ?: OriginCategory.UNKNOWN
                val lockNonMangaHint = initialCategory == OriginCategory.ANIME ||
                    initialCategory == OriginCategory.OTHER
                mergedMap[id] = MangaItem(
                    id = id,
                    tabId = tabId,
                    title = row.title,
                    chapter = row.chapter,
                    totalChapters = null,
                    folder = row.folder,
                    category = initialCategory,
                    isManualCategory = lockNonMangaHint,
                    urlMal = row.urlMal,
                    urlAl = row.urlAl,
                    urlMu = row.urlMu,
                    anilistId = anilistId,
                    malId = malId,
                    coverUrl = "",
                    genres = emptyList(),
                    syncSource = if (row.categoryHint != null) "manual" else "none",
                    updatedAt = now
                )
            }
        }

        return mergedMap.values.toList()
    }

    /**
     * Runs the two-tier auto-categorization pipeline:
     * 1) AniList GraphQL batched up to 50 IDs per request.
     * 2) Jikan REST API v4 fallback for entries missing AniList IDs or unresolved.
     * Manual overrides (`isManualCategory == true`) are always preserved.
     */
    suspend fun syncLibraryMetadata(
        items: List<MangaItem>,
        onlyUnknownOrMissingCover: Boolean = false,
        onProgress: (SyncProgress) -> Unit,
        onBatchUpdate: suspend (List<MangaItem>) -> Unit
    ): List<MangaItem> {
        val working = items.toMutableList()
        val indexById = working.withIndex().associate { it.value.id to it.index }

        val targetIds = working.filter { item ->
            if (item.category == OriginCategory.ANIME || item.category == OriginCategory.OTHER) {
                false
            } else if (!onlyUnknownOrMissingCover) {
                true
            } else {
                (!item.isManualCategory && item.category == OriginCategory.UNKNOWN) || item.coverUrl.isBlank()
            }
        }.map { it.id }

        if (targetIds.isEmpty()) {
            onProgress(
                SyncProgress(
                    active = false,
                    phase = SyncPhase.DONE,
                    completed = 0,
                    total = 0,
                    message = "All titles are already categorized."
                )
            )
            return working
        }

        var completed = 0
        var matchedAniList = 0
        var matchedJikan = 0
        var unresolved = 0
        val total = targetIds.size
        val resolvedIds = mutableSetOf<String>()

        val withAniList = targetIds.mapNotNull { id ->
            val item = working[indexById.getValue(id)]
            val alId = item.anilistId
            if (alId != null && alId > 0) item else null
        }

        var wasCancelled = false

        try {
            // Tier 1: AniList GraphQL batches (50 IDs per request)
            val chunks = withAniList.chunked(AniListService.ANILIST_BATCH_SIZE)
            for ((batchIdx, chunk) in chunks.withIndex()) {
                currentCoroutineContext().ensureActive()
                onProgress(
                    SyncProgress(
                        active = true,
                        phase = SyncPhase.ANILIST,
                        completed = completed,
                        total = total,
                        message = "Querying AniList batch ${batchIdx + 1}/${chunks.size} (${chunk.size} titles)…",
                        matchedAniList = matchedAniList,
                        matchedJikan = matchedJikan,
                        unresolved = unresolved
                    )
                )

                try {
                    val ids = chunk.mapNotNull { it.anilistId }
                    val map = aniListService.fetchAniListBatch(ids)

                    for (target in chunk) {
                        val info = target.anilistId?.let { map[it] } ?: continue
                        val idx = indexById[target.id] ?: continue
                        val current = working[idx]
                        val updatedCategory = if (!current.isManualCategory && info.category != OriginCategory.UNKNOWN) {
                            info.category
                        } else {
                            current.category
                        }
                        val updatedSource = if (!current.isManualCategory && info.category != OriginCategory.UNKNOWN) {
                            "anilist"
                        } else {
                            current.syncSource
                        }
                        working[idx] = current.copy(
                            category = updatedCategory,
                            syncSource = updatedSource,
                            countryOfOrigin = info.countryOfOrigin ?: current.countryOfOrigin,
                            coverUrl = info.coverUrl.ifBlank { current.coverUrl },
                            coverColor = info.coverColor ?: current.coverColor,
                            genres = if (info.genres.isNotEmpty()) info.genres else current.genres,
                            totalChapters = info.totalChapters ?: current.totalChapters,
                            publishingStatus = info.publishingStatus ?: current.publishingStatus,
                            urlAl = current.urlAl.ifBlank { info.siteUrl.orEmpty() }
                        )
                        resolvedIds.add(target.id)
                        matchedAniList++
                        completed++
                    }
                    onBatchUpdate(working.toList())
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Unresolved entries fall through cleanly to Jikan Tier 2
                }

                if (batchIdx + 1 < chunks.size) {
                    delay(1100L)
                }
            }

            // Tier 2: Jikan REST API v4 fallback
            val fallbackIds = targetIds.filter { it !in resolvedIds }
            for ((idxPos, targetId) in fallbackIds.withIndex()) {
                currentCoroutineContext().ensureActive()
                val idx = indexById[targetId] ?: continue
                val current = working[idx]

                onProgress(
                    SyncProgress(
                        active = true,
                        phase = SyncPhase.JIKAN,
                        completed = completed,
                        total = total,
                        message = "Jikan fallback (${idxPos + 1}/${fallbackIds.size}): ${current.title}",
                        matchedAniList = matchedAniList,
                        matchedJikan = matchedJikan,
                        unresolved = unresolved
                    )
                )

                try {
                    val info = jikanService.fetchJikanFallback(current.malId, current.title)
                    if (info != null) {
                        val updatedCategory = if (!current.isManualCategory && info.category != OriginCategory.UNKNOWN) {
                            info.category
                        } else {
                            current.category
                        }
                        val updatedSource = if (!current.isManualCategory && info.category != OriginCategory.UNKNOWN) {
                            "jikan"
                        } else {
                            current.syncSource
                        }
                        working[idx] = current.copy(
                            category = updatedCategory,
                            syncSource = updatedSource,
                            malId = current.malId ?: info.malId,
                            coverUrl = info.coverUrl.ifBlank { current.coverUrl },
                            genres = if (info.genres.isNotEmpty()) info.genres else current.genres,
                            totalChapters = info.totalChapters ?: current.totalChapters,
                            publishingStatus = info.publishingStatus ?: current.publishingStatus,
                            urlMal = current.urlMal.ifBlank { info.url.orEmpty() }
                        )
                        matchedJikan++
                    } else {
                        unresolved++
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    unresolved++
                }

                completed++
                onBatchUpdate(working.toList())
            }
        } catch (_: CancellationException) {
            wasCancelled = true
        }

        val finalPhase = if (wasCancelled) SyncPhase.CANCELLED else SyncPhase.DONE
        val message = if (wasCancelled) {
            "Sync paused (${matchedAniList + matchedJikan} matched so far)."
        } else {
            val manualSuffix = if (unresolved > 0) ", $unresolved need manual tag" else ""
            "Sync complete: $matchedAniList via AniList, $matchedJikan via Jikan$manualSuffix."
        }

        onProgress(
            SyncProgress(
                active = false,
                phase = finalPhase,
                completed = completed,
                total = total,
                message = message,
                matchedAniList = matchedAniList,
                matchedJikan = matchedJikan,
                unresolved = unresolved
            )
        )

        return working
    }
}
