package com.example.remote

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object EclipseRemoteManager {

    private const val APP_ID = "komatrack"

    private const val PRIMARY_URL =
        "https://api.github.com/repos/debnathrahul18182112-lab/Hikari-Deck/contents/remote-control/apps-config.json"

    private const val FALLBACK_BASE_URL =
        "https://raw.githubusercontent.com/debnathrahul18182112-lab/Hikari-Deck/main/remote-control/apps-config.json"

    private const val PREFS_NAME = "eclipse_remote_config_cache"
    private const val KEY_CACHED_JSON = "cached_app_json_$APP_ID"
    private const val KEY_CACHED_TS = "cached_app_ts_$APP_ID"
    private const val TIMEOUT_MS = 6_000
    private const val THROTTLE_MS = 15_000L

    private val _config = MutableStateFlow(EclipseRemoteConfig())
    val config: StateFlow<EclipseRemoteConfig> = _config.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    @Volatile
    private var lastFetchAttemptMs: Long = 0L

    @Volatile
    private var initialized: Boolean = false

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Loads the last cached config immediately from SharedPreferences for instant offline-first startup.
     */
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val sp = prefs(context)
        val cachedRaw = sp.getString(KEY_CACHED_JSON, null)
        val cachedTs = sp.getLong(KEY_CACHED_TS, 0L)
        if (!cachedRaw.isNullOrBlank()) {
            runCatching {
                parseAppNode(JSONObject(cachedRaw), cachedTs)
            }.onSuccess { parsed ->
                _config.value = parsed
            }
        }
    }

    /**
     * Refreshes remote config on Dispatchers.IO. Throttled to once every 15 seconds unless force = true.
     */
    suspend fun refresh(context: Context, force: Boolean = false) {
        init(context)
        val now = System.currentTimeMillis()
        if (!force && (now - lastFetchAttemptMs) < THROTTLE_MS) return
        if (_isRefreshing.value) return

        lastFetchAttemptMs = now
        _isRefreshing.value = true

        try {
            val rawRoot = withContext(Dispatchers.IO) {
                fetchText(
                    urlString = PRIMARY_URL,
                    headers = mapOf(
                        "Accept" to "application/vnd.github.raw+json",
                        "Cache-Control" to "no-cache",
                        "User-Agent" to "EclipseCore-Android"
                    )
                ) ?: fetchText(
                    urlString = "$FALLBACK_BASE_URL?t=${System.currentTimeMillis()}",
                    headers = mapOf(
                        "Cache-Control" to "no-cache",
                        "User-Agent" to "EclipseCore-Android"
                    )
                )
            } ?: return

            val rootJson = JSONObject(rawRoot)
            val appsObj = rootJson.optJSONObject("apps") ?: return
            val appObj = appsObj.optJSONObject(APP_ID) ?: return

            val fetchedAt = System.currentTimeMillis()
            val parsed = parseAppNode(appObj, fetchedAt)
            _config.value = parsed

            prefs(context).edit()
                .putString(KEY_CACHED_JSON, appObj.toString())
                .putLong(KEY_CACHED_TS, fetchedAt)
                .apply()
        } catch (_: Exception) {
            // Keep cached offline config safely on any network or parse error
        } finally {
            _isRefreshing.value = false
        }
    }

    private fun fetchText(urlString: String, headers: Map<String, String>): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                useCaches = false
                for ((k, v) in headers) {
                    setRequestProperty(k, v)
                }
            }
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    internal fun parseAppNode(appObj: JSONObject, timestampMs: Long): EclipseRemoteConfig {
        val maintenanceMode = appObj.optBoolean("maintenanceMode", false)
        val maintenanceMessage = appObj.optString("maintenanceMessage", "").ifBlank {
            "KomaTrack is currently undergoing scheduled maintenance. Please check back shortly."
        }

        val bannerObj = appObj.optJSONObject("banner")
        val banner = if (bannerObj != null) {
            RemoteBanner(
                enabled = bannerObj.optBoolean("enabled", false),
                id = bannerObj.optString("id", bannerObj.optString("title", "")),
                title = bannerObj.optString("title", ""),
                message = bannerObj.optString("message", ""),
                type = bannerObj.optString("type", "info").lowercase(),
                actionLabel = bannerObj.optString("actionLabel", ""),
                actionUrl = bannerObj.optString("actionUrl", ""),
                dismissible = bannerObj.optBoolean("dismissible", true)
            )
        } else {
            RemoteBanner()
        }

        val flags = mutableMapOf<String, Boolean>()
        appObj.optJSONObject("featureFlags")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                flags[key] = obj.optBoolean(key, false)
            }
        }

        val vars = mutableMapOf<String, String>()
        appObj.optJSONObject("remoteVars")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                vars[key] = obj.optString(key, "")
            }
        }

        val modules = parseModules(appObj.optJSONArray("dynamicModules"))

        return EclipseRemoteConfig(
            maintenanceMode = maintenanceMode,
            maintenanceMessage = maintenanceMessage,
            banner = banner,
            featureFlags = flags,
            remoteVars = vars,
            dynamicModules = modules,
            lastUpdatedMs = timestampMs
        )
    }

    private fun parseModules(arr: JSONArray?): List<DynamicLabModule> {
        if (arr == null) return emptyList()
        val list = mutableListOf<DynamicLabModule>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val id = item.optString("id", "lab_$i").ifBlank { "lab_$i" }
            val title = item.optString("title", "Lab Module").ifBlank { "Lab Module" }
            val description = item.optString("description", "")
            val enabled = item.optBoolean("enabled", true)
            val url = item.optString("url", "")
            val inlineHtml = item.optString("inline_html", item.optString("inlineHtml", ""))
            val mode = item.optString("mode", if (inlineHtml.isNotBlank()) "inline_html" else "url")
            list.add(
                DynamicLabModule(
                    id = id,
                    title = title,
                    description = description,
                    enabled = enabled,
                    mode = mode,
                    url = url,
                    inlineHtml = inlineHtml
                )
            )
        }
        return list
    }
}
