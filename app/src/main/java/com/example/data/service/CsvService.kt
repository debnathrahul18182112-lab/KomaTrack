package com.example.data.service

import com.example.model.CsvRow
import com.example.model.FolderType
import com.example.model.MangaItem
import com.example.model.OriginCategory
import com.example.model.formatChapterNumber
import org.json.JSONArray
import org.json.JSONObject

object CsvService {

    private val ANILIST_ID_REGEX = Regex("""anilist\.co/(?:manga|anime)/(\d+)""", RegexOption.IGNORE_CASE)
    private val MAL_ID_REGEX = Regex("""myanimelist\.net/(?:manga|anime)/(\d+)""", RegexOption.IGNORE_CASE)
    private val NON_NUMERIC_CHAPTER_REGEX = Regex("""[^0-9.]""")

    private val TITLE_ALIASES = setOf(
        "title", "name", "series", "seriestitle", "mangatitle", "animetitle",
        "mediatitle", "manga", "anime", "worktitle", "entrytitle"
    )
    private val CHAPTER_ALIASES = setOf(
        "chapter", "chapters", "episode", "episodes", "progress", "ch", "ep",
        "currentchapter", "currentepisode", "chaptersread", "episodeswatched",
        "numchaptersread", "numepisodeswatched", "lastchapter", "lastepisode",
        "read", "watched", "myreadchapters", "mywatchedepisodes"
    )
    private val FOLDER_ALIASES = setOf(
        "folder", "status", "list", "liststatus", "readingstatus", "watchstatus",
        "mystatus", "state", "shelf", "collectionstatus"
    )
    private val MAL_URL_ALIASES = setOf(
        "urlmal", "malurl", "myanimelisturl", "myanimelist", "mallink", "mal"
    )
    private val AL_URL_ALIASES = setOf(
        "urlal", "alurl", "anilisturl", "anilist", "allink", "al"
    )
    private val MU_URL_ALIASES = setOf(
        "urlmu", "muurl", "mangaupdatesurl", "mangaupdates", "mulink", "mu"
    )
    private val CATEGORY_ALIASES = setOf(
        "category", "type", "mediatype", "origin", "format", "kind", "medium"
    )
    private val MAL_ID_ALIASES = setOf("malid", "myanimelistid", "seriesmangadb_id", "seriesanimedb_id")
    private val AL_ID_ALIASES = setOf("anilistid", "alid")

    private val JSON_ARRAY_WRAPPER_KEYS = listOf(
        "items", "data", "list", "entries", "history", "manga", "anime", "library", "records", "results"
    )

    val SAMPLE_MANGA_CSV: String = """
        title,chapter,folder,url_mal,url_al,url_mu
        Solo Leveling,179,Completed,https://myanimelist.net/manga/121496,https://anilist.co/manga/105398,https://www.mangaupdates.com/series/151349
        One Piece,1132,Reading,https://myanimelist.net/manga/13,https://anilist.co/manga/30013,https://www.mangaupdates.com/series/33
        Tales of Demons and Gods,470,Reading,https://myanimelist.net/manga/98361,https://anilist.co/manga/86707,https://www.mangaupdates.com/series/125072
        Omniscient Reader's Viewpoint,230,Reading,https://myanimelist.net/manga/132214,https://anilist.co/manga/119257,https://www.mangaupdates.com/series/167681
        Frieren: Beyond Journey's End,135,On-Hold,https://myanimelist.net/manga/126287,https://anilist.co/manga/118586,https://www.mangaupdates.com/series/165944
        Vagabond,0,Plan to Read,https://myanimelist.net/manga/656,,https://www.mangaupdates.com/series/387
    """.trimIndent()

    fun extractAniListId(url: String): Int? {
        if (url.isBlank()) return null
        return ANILIST_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    fun extractMalId(url: String): Int? {
        if (url.isBlank()) return null
        return MAL_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun normalizeKey(key: String): String =
        key.trim().lowercase().replace(Regex("[_\\-\\s]+"), "")

    private fun parseChapterValue(raw: String?): Double {
        if (raw.isNullOrBlank()) return 0.0
        val cleaned = raw.replace(NON_NUMERIC_CHAPTER_REGEX, "")
        val parsed = cleaned.toDoubleOrNull()
        return if (parsed != null && parsed.isFinite() && parsed >= 0.0) parsed else 0.0
    }

    private fun parseCategoryHint(raw: String?): OriginCategory? {
        if (raw.isNullOrBlank()) return null
        val parsed = OriginCategory.fromLabel(raw)
        return if (parsed != OriginCategory.UNKNOWN) parsed else null
    }

    /**
     * Auto-detects JSON vs CSV format and parses exported reading/watching history
     * from comix.to, MAL, AniList, Mihon, or generic tracker CSV/JSON exports.
     */
    fun parseImportText(rawText: String): List<CsvRow> {
        val trimmed = rawText.removePrefix("\uFEFF").trim()
        if (trimmed.isEmpty()) return emptyList()
        return if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            parseReadingListJson(trimmed)
        } else {
            parseReadingListCsv(trimmed)
        }
    }

    /**
     * RFC-4180 compliant CSV parser that safely handles quoted commas,
     * escaped quotes (""), CRLF/LF line endings, UTF-8 BOM, and semicolon fallback.
     */
    private fun parseCsvMatrix(text: String, delimiter: Char = ','): List<List<String>> {
        val cleaned = text.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false

        var i = 0
        while (i < cleaned.length) {
            val ch = cleaned[i]
            val next = if (i + 1 < cleaned.length) cleaned[i + 1] else '\u0000'

            if (inQuotes) {
                if (ch == '"' && next == '"') {
                    field.append('"')
                    i++
                } else if (ch == '"') {
                    inQuotes = false
                } else {
                    field.append(ch)
                }
            } else {
                when {
                    ch == '"' -> inQuotes = true
                    ch == delimiter -> {
                        row.add(field.toString().trim())
                        field.clear()
                    }
                    ch == '\r' && next == '\n' -> {
                        row.add(field.toString().trim())
                        rows.add(row)
                        row = mutableListOf()
                        field.clear()
                        i++
                    }
                    ch == '\n' || ch == '\r' -> {
                        row.add(field.toString().trim())
                        rows.add(row)
                        row = mutableListOf()
                        field.clear()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }

        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString().trim())
            rows.add(row)
        }

        return rows.filter { r -> r.any { cell -> cell.isNotEmpty() } }
    }

    private fun findHeaderIndex(normalizedHeaders: List<String>, aliases: Set<String>): Int {
        for (alias in aliases) {
            val idx = normalizedHeaders.indexOf(alias)
            if (idx >= 0) return idx
        }
        return -1
    }

    fun parseReadingListCsv(csvText: String): List<CsvRow> {
        var matrix = parseCsvMatrix(csvText, ',')
        if (matrix.isNotEmpty() && matrix[0].size == 1 && matrix[0][0].contains(';')) {
            matrix = parseCsvMatrix(csvText, ';')
        }
        if (matrix.size < 2) return emptyList()

        val normalizedHeaders = matrix[0].map { normalizeKey(it) }
        val idxTitle = findHeaderIndex(normalizedHeaders, TITLE_ALIASES)
        val idxChapter = findHeaderIndex(normalizedHeaders, CHAPTER_ALIASES)
        val idxFolder = findHeaderIndex(normalizedHeaders, FOLDER_ALIASES)
        val idxMal = findHeaderIndex(normalizedHeaders, MAL_URL_ALIASES)
        val idxAl = findHeaderIndex(normalizedHeaders, AL_URL_ALIASES)
        val idxMu = findHeaderIndex(normalizedHeaders, MU_URL_ALIASES)
        val idxCategory = findHeaderIndex(normalizedHeaders, CATEGORY_ALIASES)
        val idxMalId = findHeaderIndex(normalizedHeaders, MAL_ID_ALIASES)
        val idxAlId = findHeaderIndex(normalizedHeaders, AL_ID_ALIASES)

        if (idxTitle == -1) {
            throw IllegalArgumentException(
                "CSV is missing a recognized title column (e.g., \"title\" or \"name\")."
            )
        }

        val results = mutableListOf<CsvRow>()
        for (i in 1 until matrix.size) {
            val cols = matrix[i]
            val title = cols.getOrNull(idxTitle)?.trim().orEmpty()
            if (title.isEmpty()) continue

            val chapter = parseChapterValue(if (idxChapter >= 0) cols.getOrNull(idxChapter) else null)
            val folder = FolderType.fromLabel(if (idxFolder >= 0) cols.getOrNull(idxFolder) else null)
            val categoryHint = if (idxCategory >= 0) parseCategoryHint(cols.getOrNull(idxCategory)) else null
            val mediaSegment = if (categoryHint == OriginCategory.ANIME) "anime" else "manga"

            var urlMal = if (idxMal >= 0) cols.getOrNull(idxMal)?.trim().orEmpty() else ""
            if (urlMal.isBlank() && idxMalId >= 0) {
                val malIdNum = cols.getOrNull(idxMalId)?.trim()?.toIntOrNull()
                if (malIdNum != null && malIdNum > 0) {
                    urlMal = "https://myanimelist.net/$mediaSegment/$malIdNum"
                }
            }

            var urlAl = if (idxAl >= 0) cols.getOrNull(idxAl)?.trim().orEmpty() else ""
            if (urlAl.isBlank() && idxAlId >= 0) {
                val alIdNum = cols.getOrNull(idxAlId)?.trim()?.toIntOrNull()
                if (alIdNum != null && alIdNum > 0) {
                    urlAl = "https://anilist.co/$mediaSegment/$alIdNum"
                }
            }

            val urlMu = if (idxMu >= 0) cols.getOrNull(idxMu)?.trim().orEmpty() else ""

            results.add(
                CsvRow(
                    title = title,
                    chapter = chapter,
                    folder = folder,
                    urlMal = urlMal,
                    urlAl = urlAl,
                    urlMu = urlMu,
                    categoryHint = categoryHint
                )
            )
        }

        return results
    }

    fun parseReadingListJson(jsonText: String): List<CsvRow> {
        val cleaned = jsonText.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return emptyList()

        val objects = mutableListOf<JSONObject>()
        try {
            if (cleaned.startsWith("[")) {
                val arr = JSONArray(cleaned)
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { objects.add(it) }
                }
            } else {
                val root = JSONObject(cleaned)
                var extracted = false

                // Support common wrapper keys (items, data, list, entries, history, etc.)
                for (wrapperKey in JSON_ARRAY_WRAPPER_KEYS) {
                    val arr = root.optJSONArray(wrapperKey)
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            arr.optJSONObject(i)?.let { objects.add(it) }
                        }
                        extracted = true
                        break
                    }
                }

                // Support nested lists -> entries (e.g. AniList MediaListCollection exports)
                if (!extracted) {
                    val listsArr = root.optJSONArray("lists")
                        ?: root.optJSONObject("data")?.optJSONObject("MediaListCollection")?.optJSONArray("lists")
                    if (listsArr != null) {
                        for (i in 0 until listsArr.length()) {
                            val listObj = listsArr.optJSONObject(i) ?: continue
                            val listName = listObj.optString("name", "")
                            val entries = listObj.optJSONArray("entries") ?: continue
                            for (j in 0 until entries.length()) {
                                val entry = entries.optJSONObject(j) ?: continue
                                if (listName.isNotBlank() && !entry.has("status") && !entry.has("folder")) {
                                    entry.put("folder", listName)
                                }
                                objects.add(entry)
                            }
                        }
                        extracted = true
                    }
                }

                // Single object fallback
                if (!extracted) {
                    objects.add(root)
                }
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid JSON format: ${e.message ?: "could not parse JSON"}")
        }

        val results = mutableListOf<CsvRow>()
        for (rawObj in objects) {
            parseJsonObjectToRow(rawObj)?.let { results.add(it) }
        }
        return results
    }

    private fun parseJsonObjectToRow(obj: JSONObject): CsvRow? {
        val mediaObj = obj.optJSONObject("media")
        val normalizedMap = buildNormalizedJsonMap(obj)
        val mediaMap = if (mediaObj != null) buildNormalizedJsonMap(mediaObj) else emptyMap()

        fun findValue(aliases: Set<String>): Any? {
            for (alias in aliases) {
                val direct = normalizedMap[alias]
                if (direct != null && direct != JSONObject.NULL) return direct
            }
            for (alias in aliases) {
                val nested = mediaMap[alias]
                if (nested != null && nested != JSONObject.NULL) return nested
            }
            return null
        }

        fun findString(aliases: Set<String>): String {
            val value = findValue(aliases) ?: return ""
            return when (value) {
                is JSONObject -> {
                    value.optString("english").takeIf { it.isNotBlank() }
                        ?: value.optString("userPreferred").takeIf { it.isNotBlank() }
                        ?: value.optString("romaji").takeIf { it.isNotBlank() }
                        ?: value.optString("native").takeIf { it.isNotBlank() }
                        ?: ""
                }
                else -> value.toString().trim()
            }
        }

        val title = findString(TITLE_ALIASES)
        if (title.isBlank()) return null

        val chapterVal = findValue(CHAPTER_ALIASES)
        val chapter = when (chapterVal) {
            is Number -> chapterVal.toDouble().takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            else -> parseChapterValue(chapterVal?.toString())
        }

        val folderRaw = findString(FOLDER_ALIASES)
        val folder = FolderType.fromLabel(folderRaw.ifBlank { null })

        val categoryRaw = findString(CATEGORY_ALIASES)
        val categoryHint = parseCategoryHint(categoryRaw)
        val mediaSegment = if (categoryHint == OriginCategory.ANIME) "anime" else "manga"

        var urlMal = findString(MAL_URL_ALIASES)
        if (urlMal.isBlank()) {
            val malIdNum = findString(MAL_ID_ALIASES).toIntOrNull()
            if (malIdNum != null && malIdNum > 0) {
                urlMal = "https://myanimelist.net/$mediaSegment/$malIdNum"
            }
        }

        var urlAl = findString(AL_URL_ALIASES)
        if (urlAl.isBlank()) {
            val alIdNum = findString(AL_ID_ALIASES).toIntOrNull()
            if (alIdNum != null && alIdNum > 0) {
                urlAl = "https://anilist.co/$mediaSegment/$alIdNum"
            }
        }
        if (urlAl.isBlank()) {
            val siteUrl = mediaObj?.optString("siteUrl").orEmpty().trim()
            if (siteUrl.contains("anilist.co", ignoreCase = true)) {
                urlAl = siteUrl
            }
        }

        val urlMu = findString(MU_URL_ALIASES)

        return CsvRow(
            title = title,
            chapter = chapter,
            folder = folder,
            urlMal = urlMal,
            urlAl = urlAl,
            urlMu = urlMu,
            categoryHint = categoryHint
        )
    }

    private fun buildNormalizedJsonMap(obj: JSONObject): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[normalizeKey(k)] = obj.opt(k)
        }
        return map
    }

    private fun escapeCsvCell(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    fun exportLibraryToCsv(items: List<MangaItem>): String {
        val header = listOf("title", "chapter", "folder", "url_mal", "url_al", "url_mu", "category")
        val lines = mutableListOf(header.joinToString(","))

        for (item in items) {
            lines.add(
                listOf(
                    escapeCsvCell(item.title),
                    escapeCsvCell(formatChapterNumber(item.chapter)),
                    escapeCsvCell(item.folder.label),
                    escapeCsvCell(item.urlMal),
                    escapeCsvCell(item.urlAl),
                    escapeCsvCell(item.urlMu),
                    escapeCsvCell(item.category.label)
                ).joinToString(",")
            )
        }

        return lines.joinToString("\n")
    }
}
