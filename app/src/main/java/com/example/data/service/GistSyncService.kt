package com.example.data.service

import com.example.model.FolderType
import com.example.model.GistSyncConfig
import com.example.model.MangaItem
import com.example.model.OriginCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class GistPushResult(val gistId: String, val syncedAt: Long)
data class GistPullResult(val items: List<MangaItem>, val syncedAt: Long)

class GistSyncService(private val client: OkHttpClient) {

    companion object {
        private const val GIST_FILENAME = "komatrack-library.json"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    /**
     * Merges remote cloud items and local items by ID, keeping whichever entry
     * has the newer `updatedAt` timestamp so offline edits on mobile aren't lost.
     */
    fun mergeCloudAndLocal(
        localItems: List<MangaItem>,
        remoteItems: List<MangaItem>
    ): List<MangaItem> {
        val map = LinkedHashMap<String, MangaItem>()
        for (item in remoteItems) {
            map[item.id] = item
        }
        for (item in localItems) {
            val existing = map[item.id]
            if (existing == null || item.updatedAt >= existing.updatedAt) {
                map[item.id] = item
            }
        }
        return map.values.toList()
    }

    suspend fun pushLibraryToGist(
        config: GistSyncConfig,
        items: List<MangaItem>
    ): GistPushResult = withContext(Dispatchers.IO) {
        val token = config.token.trim()
        require(token.isNotEmpty()) { "GitHub Personal Access Token is required." }

        val itemsArray = JSONArray()
        for (item in items) {
            itemsArray.put(itemToJson(item))
        }

        val fileContent = JSONObject().apply {
            put("app", "KomaTrack")
            put("version", 1)
            put("updatedAt", System.currentTimeMillis())
            put("items", itemsArray)
        }.toString(2)

        val bodyJson = JSONObject().apply {
            put("description", "KomaTrack — Manga, Manhwa & Manhua Library Backup (Private)")
            put("public", false)
            put(
                "files",
                JSONObject().apply {
                    put(
                        GIST_FILENAME,
                        JSONObject().apply {
                            put("content", fileContent)
                        }
                    )
                }
            )
        }

        val gistId = config.gistId.trim()
        val isUpdate = gistId.isNotEmpty()
        val endpoint = if (isUpdate) {
            "https://api.github.com/gists/$gistId"
        } else {
            "https://api.github.com/gists"
        }

        val requestBody = bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE)
        val requestBuilder = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("Content-Type", "application/json")

        val request = if (isUpdate) {
            requestBuilder.patch(requestBody).build()
        } else {
            requestBuilder.post(requestBody).build()
        }

        client.newCall(request).execute().use { response ->
            val responseText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    "GitHub Gist push failed (HTTP ${response.code}): ${responseText.take(120)}"
                )
            }
            val parsed = JSONObject(responseText)
            val returnedId = parsed.optString("id").ifBlank { gistId }
            GistPushResult(gistId = returnedId, syncedAt = System.currentTimeMillis())
        }
    }

    suspend fun pullLibraryFromGist(config: GistSyncConfig): GistPullResult =
        withContext(Dispatchers.IO) {
            val token = config.token.trim()
            val gistId = config.gistId.trim()
            require(token.isNotEmpty() && gistId.isNotEmpty()) {
                "Both GitHub Token and Gist ID are required to pull."
            }

            val request = Request.Builder()
                .url("https://api.github.com/gists/$gistId")
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.github+json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val responseText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("GitHub Gist pull failed (HTTP ${response.code})")
                }
                val root = JSONObject(responseText)
                val fileObj = root.optJSONObject("files")?.optJSONObject(GIST_FILENAME)
                val content = fileObj?.optString("content").orEmpty()
                if (content.isBlank()) {
                    throw IllegalStateException("File \"$GIST_FILENAME\" not found in Gist.")
                }

                val itemsArray = if (content.trimStart().startsWith("[")) {
                    JSONArray(content)
                } else {
                    JSONObject(content).optJSONArray("items") ?: JSONArray()
                }

                val items = mutableListOf<MangaItem>()
                for (i in 0 until itemsArray.length()) {
                    val obj = itemsArray.optJSONObject(i) ?: continue
                    jsonToItem(obj)?.let { items.add(it) }
                }

                GistPullResult(items = items, syncedAt = System.currentTimeMillis())
            }
        }

    private fun itemToJson(item: MangaItem): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("title", item.title)
        put("chapter", item.chapter)
        if (item.totalChapters != null) put("totalChapters", item.totalChapters) else put("totalChapters", JSONObject.NULL)
        put("folder", item.folder.label)
        put("category", item.category.label)
        put("isManualCategory", item.isManualCategory)
        put("url_mal", item.urlMal)
        put("url_al", item.urlAl)
        put("url_mu", item.urlMu)
        if (item.anilistId != null) put("anilistId", item.anilistId) else put("anilistId", JSONObject.NULL)
        if (item.malId != null) put("malId", item.malId) else put("malId", JSONObject.NULL)
        put("coverUrl", item.coverUrl)
        if (item.coverColor != null) put("coverColor", item.coverColor)
        put("genres", JSONArray(item.genres))
        if (item.publishingStatus != null) put("publishingStatus", item.publishingStatus)
        if (item.countryOfOrigin != null) put("countryOfOrigin", item.countryOfOrigin)
        put("syncSource", item.syncSource)
        put("updatedAt", item.updatedAt)
    }

    private fun jsonToItem(obj: JSONObject): MangaItem? {
        val id = obj.optString("id").trim()
        val title = obj.optString("title").trim()
        if (id.isEmpty() || title.isEmpty()) return null

        val genresArr = obj.optJSONArray("genres")
        val genres = mutableListOf<String>()
        if (genresArr != null) {
            for (i in 0 until genresArr.length()) {
                val g = genresArr.optString(i)
                if (g.isNotBlank()) genres.add(g)
            }
        }

        val chapter = obj.optDouble("chapter", 0.0).let { if (it.isFinite() && it >= 0.0) it else 0.0 }
        val totalChapters = if (obj.isNull("totalChapters")) null else obj.optInt("totalChapters")
        val anilistId = if (obj.isNull("anilistId")) null else obj.optInt("anilistId")
        val malId = if (obj.isNull("malId")) null else obj.optInt("malId")

        return MangaItem(
            id = id,
            title = title,
            chapter = chapter,
            totalChapters = totalChapters,
            folder = FolderType.fromLabel(obj.optString("folder")),
            category = OriginCategory.fromLabel(obj.optString("category")),
            isManualCategory = obj.optBoolean("isManualCategory", false),
            urlMal = obj.optString("url_mal"),
            urlAl = obj.optString("url_al"),
            urlMu = obj.optString("url_mu"),
            anilistId = anilistId,
            malId = malId,
            coverUrl = obj.optString("coverUrl"),
            coverColor = if (obj.isNull("coverColor")) null else obj.optString("coverColor").takeIf { it.isNotBlank() },
            genres = genres,
            publishingStatus = if (obj.isNull("publishingStatus")) null else obj.optString("publishingStatus").takeIf { it.isNotBlank() },
            countryOfOrigin = if (obj.isNull("countryOfOrigin")) null else obj.optString("countryOfOrigin").takeIf { it.isNotBlank() },
            syncSource = obj.optString("syncSource", "none"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
        )
    }
}
