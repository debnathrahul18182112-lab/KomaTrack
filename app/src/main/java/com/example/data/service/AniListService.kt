package com.example.data.service

import com.example.model.OriginCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class AniListMediaInfo(
    val id: Int,
    val category: OriginCategory,
    val countryOfOrigin: String?,
    val coverUrl: String,
    val coverColor: String?,
    val genres: List<String>,
    val totalChapters: Int?,
    val publishingStatus: String?,
    val siteUrl: String?
)

class AniListService(private val client: OkHttpClient) {

    companion object {
        private const val ANILIST_ENDPOINT = "https://graphql.anilist.co"
        const val ANILIST_BATCH_SIZE = 50
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private val BATCH_QUERY = """
            query (${'$'}ids: [Int], ${'$'}page: Int, ${'$'}perPage: Int) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                media(id_in: ${'$'}ids, type: MANGA) {
                  id
                  countryOfOrigin
                  chapters
                  status
                  genres
                  siteUrl
                  coverImage {
                    large
                    medium
                    color
                  }
                }
              }
            }
        """.trimIndent()

        fun mapCountryToCategory(country: String?): OriginCategory {
            return when (country?.uppercase()) {
                "JP" -> OriginCategory.MANGA
                "KR" -> OriginCategory.MANHWA
                "CN", "TW" -> OriginCategory.MANHUA
                else -> OriginCategory.UNKNOWN
            }
        }
    }

    suspend fun fetchAniListBatch(
        ids: List<Int>,
        attempt: Int = 0
    ): Map<Int, AniListMediaInfo> = withContext(Dispatchers.IO) {
        val resultMap = mutableMapOf<Int, AniListMediaInfo>()
        if (ids.isEmpty()) return@withContext resultMap

        val variables = JSONObject().apply {
            put("ids", JSONArray(ids))
            put("page", 1)
            put("perPage", ANILIST_BATCH_SIZE)
        }
        val payload = JSONObject().apply {
            put("query", BATCH_QUERY)
            put("variables", variables)
        }

        val request = Request.Builder()
            .url(ANILIST_ENDPOINT)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).execute().use { response ->
            if (response.code == 429 && attempt < 3) {
                val retryAfterSec = response.header("Retry-After")?.toLongOrNull() ?: 5L
                delay(retryAfterSec * 1000L)
                return@withContext fetchAniListBatch(ids, attempt + 1)
            }

            if (!response.isSuccessful) {
                throw IllegalStateException("AniList API returned HTTP ${response.code}")
            }

            val bodyString = response.body?.string().orEmpty()
            if (bodyString.isBlank()) return@withContext resultMap

            val root = JSONObject(bodyString)
            val mediaArray = root
                .optJSONObject("data")
                ?.optJSONObject("Page")
                ?.optJSONArray("media")
                ?: return@withContext resultMap

            for (i in 0 until mediaArray.length()) {
                val m = mediaArray.optJSONObject(i) ?: continue
                val id = m.optInt("id", -1)
                if (id <= 0) continue

                val country = if (m.isNull("countryOfOrigin")) null else m.optString("countryOfOrigin")
                val chapters = if (m.isNull("chapters")) null else m.optInt("chapters")
                val status = if (m.isNull("status")) null else m.optString("status")
                val siteUrl = if (m.isNull("siteUrl")) null else m.optString("siteUrl")

                val coverObj = m.optJSONObject("coverImage")
                val coverUrl = coverObj?.optString("large").takeUnless { it.isNullOrBlank() }
                    ?: coverObj?.optString("medium").orEmpty()
                val coverColor = coverObj?.optString("color").takeUnless { it.isNullOrBlank() }

                val genresArr = m.optJSONArray("genres")
                val genres = mutableListOf<String>()
                if (genresArr != null) {
                    val limit = minOf(genresArr.length(), 4)
                    for (g in 0 until limit) {
                        val name = genresArr.optString(g)
                        if (name.isNotBlank()) genres.add(name)
                    }
                }

                resultMap[id] = AniListMediaInfo(
                    id = id,
                    category = mapCountryToCategory(country),
                    countryOfOrigin = country,
                    coverUrl = coverUrl,
                    coverColor = coverColor,
                    genres = genres,
                    totalChapters = chapters,
                    publishingStatus = status,
                    siteUrl = siteUrl
                )
            }
        }

        resultMap
    }
}
