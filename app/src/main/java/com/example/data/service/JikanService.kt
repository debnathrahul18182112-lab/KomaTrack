package com.example.data.service

import com.example.model.OriginCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

data class JikanMediaInfo(
    val malId: Int,
    val category: OriginCategory,
    val coverUrl: String,
    val genres: List<String>,
    val totalChapters: Int?,
    val publishingStatus: String?,
    val url: String?
)

class JikanService(private val client: OkHttpClient) {

    companion object {
        private const val JIKAN_BASE = "https://api.jikan.moe/v4"
        private const val JIKAN_MIN_DELAY_MS = 1100L

        fun mapJikanTypeToCategory(type: String?): OriginCategory {
            return when (type?.trim()?.lowercase()) {
                "manhwa" -> OriginCategory.MANHWA
                "manhua" -> OriginCategory.MANHUA
                "manga", "one-shot", "doujinshi" -> OriginCategory.MANGA
                else -> OriginCategory.UNKNOWN
            }
        }
    }

    private suspend fun fetchJikanJson(url: String, attempt: Int = 0): JSONObject? =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 429 && attempt < 3) {
                    delay(2000L * (attempt + 1))
                    return@withContext fetchJikanJson(url, attempt + 1)
                }
                if (response.code == 404) {
                    return@withContext null
                }
                if (!response.isSuccessful) {
                    throw IllegalStateException("Jikan API returned HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) null else JSONObject(body)
            }
        }

    private fun parseJikanPayload(data: JSONObject?): JikanMediaInfo? {
        if (data == null) return null
        val malId = data.optInt("mal_id", -1)
        if (malId <= 0) return null

        val genresArr = data.optJSONArray("genres")
        val genres = mutableListOf<String>()
        if (genresArr != null) {
            val limit = minOf(genresArr.length(), 4)
            for (i in 0 until limit) {
                val name = genresArr.optJSONObject(i)?.optString("name").orEmpty()
                if (name.isNotBlank()) genres.add(name)
            }
        }

        val images = data.optJSONObject("images")
        val jpg = images?.optJSONObject("jpg")
        val webp = images?.optJSONObject("webp")
        val coverUrl = jpg?.optString("large_image_url").takeUnless { it.isNullOrBlank() }
            ?: jpg?.optString("image_url").takeUnless { it.isNullOrBlank() }
            ?: webp?.optString("large_image_url").orEmpty()

        val chapters = if (data.isNull("chapters")) null else data.optInt("chapters")
        val status = if (data.isNull("status")) null else data.optString("status")
        val url = if (data.isNull("url")) null else data.optString("url")

        return JikanMediaInfo(
            malId = malId,
            category = mapJikanTypeToCategory(data.optString("type")),
            coverUrl = coverUrl,
            genres = genres,
            totalChapters = chapters,
            publishingStatus = status,
            url = url
        )
    }

    suspend fun fetchJikanFallback(
        malId: Int?,
        title: String
    ): JikanMediaInfo? {
        delay(JIKAN_MIN_DELAY_MS)

        // 1. Direct MAL ID lookup if available
        if (malId != null && malId > 0) {
            val byId = fetchJikanJson("$JIKAN_BASE/manga/$malId")
            val dataObj = byId?.optJSONObject("data")
            if (dataObj != null) {
                return parseJikanPayload(dataObj)
            }
            delay(JIKAN_MIN_DELAY_MS)
        }

        // 2. Title search fallback
        val encoded = withContext(Dispatchers.IO) {
            URLEncoder.encode(title.trim(), "UTF-8")
        }
        val bySearch = fetchJikanJson("$JIKAN_BASE/manga?q=$encoded&limit=3")
        val candidates = bySearch?.optJSONArray("data") ?: return null
        if (candidates.length() == 0) return null

        val lowerTitle = title.trim().lowercase()
        var bestMatch: JSONObject? = null
        for (i in 0 until candidates.length()) {
            val c = candidates.optJSONObject(i) ?: continue
            val t = c.optString("title").lowercase()
            val tEn = c.optString("title_english").lowercase()
            if (t == lowerTitle || tEn == lowerTitle) {
                bestMatch = c
                break
            }
        }

        return parseJikanPayload(bestMatch ?: candidates.optJSONObject(0))
    }
}
