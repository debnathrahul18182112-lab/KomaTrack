package com.example.data.service

import com.example.model.CsvRow
import com.example.model.FolderType
import com.example.model.MangaItem
import com.example.model.OriginCategory
import com.example.model.formatChapterNumber

object CsvService {

    private val ANILIST_ID_REGEX = Regex("""anilist\.co/manga/(\d+)""", RegexOption.IGNORE_CASE)
    private val MAL_ID_REGEX = Regex("""myanimelist\.net/manga/(\d+)""", RegexOption.IGNORE_CASE)
    private val NON_NUMERIC_CHAPTER_REGEX = Regex("""[^0-9.]""")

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

    /**
     * RFC-4180 compliant CSV parser that safely handles quoted commas,
     * escaped quotes (""), CRLF/LF line endings, and UTF-8 BOM.
     */
    private fun parseCsvMatrix(text: String): List<List<String>> {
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
                    ch == ',' -> {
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

    fun parseReadingListCsv(csvText: String): List<CsvRow> {
        val matrix = parseCsvMatrix(csvText)
        if (matrix.size < 2) return emptyList()

        val headers = matrix[0].map { it.lowercase().trim() }
        val idxTitle = headers.indexOf("title")
        val idxChapter = headers.indexOf("chapter")
        val idxFolder = headers.indexOf("folder")
        val idxMal = headers.indexOf("url_mal")
        val idxAl = headers.indexOf("url_al")
        val idxMu = headers.indexOf("url_mu")
        val idxCategory = headers.indexOf("category")

        if (idxTitle == -1) {
            throw IllegalArgumentException("CSV is missing the required \"title\" column.")
        }

        val results = mutableListOf<CsvRow>()
        for (i in 1 until matrix.size) {
            val cols = matrix[i]
            val title = cols.getOrNull(idxTitle)?.trim().orEmpty()
            if (title.isEmpty()) continue

            val rawChap = if (idxChapter >= 0) cols.getOrNull(idxChapter) ?: "0" else "0"
            val cleanedChap = rawChap.replace(NON_NUMERIC_CHAPTER_REGEX, "")
            val parsedChap = cleanedChap.toDoubleOrNull()
            val chapter = if (parsedChap != null && parsedChap.isFinite() && parsedChap >= 0.0) {
                parsedChap
            } else {
                0.0
            }

            val folder = FolderType.fromLabel(if (idxFolder >= 0) cols.getOrNull(idxFolder) else null)
            val urlMal = if (idxMal >= 0) cols.getOrNull(idxMal)?.trim().orEmpty() else ""
            val urlAl = if (idxAl >= 0) cols.getOrNull(idxAl)?.trim().orEmpty() else ""
            val urlMu = if (idxMu >= 0) cols.getOrNull(idxMu)?.trim().orEmpty() else ""
            val categoryHint = if (idxCategory >= 0) {
                val parsed = OriginCategory.fromLabel(cols.getOrNull(idxCategory))
                if (parsed != OriginCategory.UNKNOWN) parsed else null
            } else {
                null
            }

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
