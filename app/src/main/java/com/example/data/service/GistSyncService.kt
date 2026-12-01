package com.example.data.service

import com.example.data.local.LibraryTabEntity
import com.example.model.DEFAULT_TAB_ID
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

data class GistPullResult(
    val tabs: List<LibraryTabEntity>,
    val items: List<MangaItem>,
    val syncedAt: Long
)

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

    /**
     * Merges remote cloud tabs and local tabs while preserving ordering,
     * ensuring the default tab exists when needed, and creating fallback tabs
     * for any orphaned tabId referenced by merged items.
     */
    fun mergeCloudAndLocalTabs(
        localTabs: List<LibraryTabEntity>,
        remoteTabs: List<LibraryTabEntity>,
        mergedItems: List<MangaItem>
    ): List<LibraryTabEntity> {
        val map = LinkedHashMap<String, LibraryTabEntity>()
        for (tab in remoteTabs) {
            map[tab.id] = tab
        }
        for (tab in localTabs) {
            val remote = map[tab.id]
            if (remote == null) {
                map[tab.id] = tab
            } else {
                // Keep local custom edits if tab exists in both, preserving earlier createdAt
                map[tab.id] = tab.copy(
                    createdAt = minOf(tab.createdAt, remote.createdAt)
                )
            }
        }

        val referencedTabIds = mergedItems.map { it.tabId.ifBlank { DEFAULT_TAB_ID } }.toSet()
        if (map.isEmpty() || DEFAULT_TAB_ID in referencedTabIds) {
            map.putIfAbsent(DEFAULT_TAB_ID, LibraryTabEntity.defaultMain())
        }

        var nextOrder = (map.values.maxOfOrNull { it.sortOrder } ?: 0) + 1
        for (tabId in referencedTabIds) {
            if (tabId !in map) {
                map[tabId] = LibraryTabEntity(
                    id = tabId,
                    name = "Collection",
                    description = "",
                    createdAt = System.currentTimeMillis(),
                    sortOrder = nextOrder++
                )
            }
        }

        return map.values.sortedWith(compareBy<LibraryTabEntity> { it.sortOrder }.thenBy { it.createdAt })
    }

    fun serializeLibraryPayload(
        tabs: List<LibraryTabEntity>,
        items: List<MangaItem>,
        updatedAt: Long = System.currentTimeMillis()
    ): String {
        val tabsArray = JSONArray()
        for (tab in tabs) {
            tabsArray.put(tabToJson(tab))
        }

        val itemsArray = JSONArray()
        for (item in items) {
            itemsArray.put(itemToJson(item))
        }

        return JSONObject().apply {
            put("app", "KomaTrack")
            put("version", 2)
            put("updatedAt", updatedAt)
            put("tabs", tabsArray)
            put("items", itemsArray)
        }.toString(2)
    }

    fun parseLibraryPayload(content: String, syncedAt: Long = System.currentTimeMillis()): GistPullResult {
        val trimmed = content.trimStart()
        val tabs = mutableListOf<LibraryTabEntity>()
        val itemsArray: JSONArray

        if (trimmed.startsWith("[")) {
            itemsArray = JSONArray(trimmed)
        } else {
            val rootObj = JSONObject(trimmed)
            val tabsArr = rootObj.optJSONArray("tabs")
            if (tabsArr != null) {
                for (i in 0 until tabsArr.length()) {
                    val tabObj = tabsArr.optJSONObject(i) ?: continue
                    jsonToTab(tabObj, fallbackOrder = i)?.let { tabs.add(it) }
                }
            }
            itemsArray = rootObj.optJSONArray("items") ?: JSONArray()
        }

        val items = mutableListOf<MangaItem>()
        for (i in 0 until itemsArray.length()) {
            val obj = itemsArray.optJSONObject(i) ?: continue
            jsonToItem(obj)?.let { items.add(it) }
        }

        return GistPullResult(
            tabs = tabs,
            items = items,
            syncedAt = syncedAt
        )
    }

    suspend fun pushLibraryToGist(
        config: GistSyncConfig,
        tabs: List<LibraryTabEntity>,
        items: List<MangaItem>
    ): GistPushResult = withContext(Dispatchers.IO) {
        val token = config.token.trim()
        require(token.isNotEmpty()) { "GitHub Personal Access Token is required." }

        val fileContent = serializeLibraryPayload(tabs = tabs, items = items)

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

                parseLibraryPayload(content)
            }
        }

    private fun tabToJson(tab: LibraryTabEntity): JSONObject = JSONObject().apply {
        put("id", tab.id)
        put("name", tab.name)
        put("description", tab.description)
        put("createdAt", tab.createdAt)
        put("sortOrder", tab.sortOrder)
    }

    private fun jsonToTab(obj: JSONObject, fallbackOrder: Int): LibraryTabEntity? {
        val id = obj.optString("id").trim()
        val name = obj.optString("name").trim()
        if (id.isEmpty() || name.isEmpty()) return null
        return LibraryTabEntity(
            id = id,
            name = name,
            description = obj.optString("description", "").trim(),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            sortOrder = obj.optInt("sortOrder", fallbackOrder)
        )
    }

    private fun itemToJson(item: MangaItem): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("tabId", item.tabId.ifBlank { DEFAULT_TAB_ID })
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

        val tabId = obj.optString("tabId", "").trim().ifBlank { DEFAULT_TAB_ID }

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
            tabId = tabId,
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
