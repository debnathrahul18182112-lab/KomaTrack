# Eclipse Core Remote Control & Dynamic Labs — KomaTrack Integration (`APP_ID = "komatrack"`)

Lightweight, offline-first remote control module for **KomaTrack** (`com.rahul.komatrack`, package `com.example`). Zero extra Gradle dependencies—uses built-in `HttpURLConnection`, `org.json`, `SharedPreferences`, Kotlin Coroutines, and Android `WebView` (API 26–35+).

## 1. `app/src/main/java/com/example/remote/EclipseRemoteConfig.kt`

```kotlin
package com.example.remote

data class RemoteBanner(
    val enabled: Boolean = false,
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "info", // "info" | "warning" | "error" | "success"
    val actionLabel: String = "",
    val actionUrl: String = "",
    val dismissible: Boolean = true
)

data class DynamicLabModule(
    val id: String,
    val title: String,
    val description: String = "",
    val enabled: Boolean = true,
    val mode: String = "url", // "url" | "inline_html"
    val url: String = "",
    val inlineHtml: String = ""
)

data class EclipseRemoteConfig(
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "KomaTrack is currently undergoing scheduled maintenance. Please check back shortly.",
    val banner: RemoteBanner = RemoteBanner(),
    val featureFlags: Map<String, Boolean> = emptyMap(),
    val remoteVars: Map<String, String> = emptyMap(),
    val dynamicModules: List<DynamicLabModule> = emptyList(),
    val lastUpdatedMs: Long = 0L
) {
    val enabledLabs: List<DynamicLabModule>
        get() = dynamicModules.filter { it.enabled && (it.url.isNotBlank() || it.inlineHtml.isNotBlank()) }

    fun isFeatureEnabled(key: String, defaultValue: Boolean = true): Boolean =
        featureFlags[key] ?: defaultValue

    fun getRemoteVar(key: String, defaultValue: String = ""): String =
        remoteVars[key]?.takeIf { it.isNotBlank() } ?: defaultValue
}
```

## 2. `app/src/main/java/com/example/remote/EclipseRemoteManager.kt`

```kotlin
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

    private fun parseAppNode(appObj: JSONObject, timestampMs: Long): EclipseRemoteConfig {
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
```

## 3. `app/src/main/java/com/example/remote/EclipseRemoteUi.kt`

```kotlin
package com.example.remote

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch

@Composable
fun MaintenanceGate(
    content: @Composable () -> Unit
) {
    val config by EclipseRemoteManager.config.collectAsState()
    val isRefreshing by EclipseRemoteManager.isRefreshing.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (!config.maintenanceMode) {
        content()
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF09090B))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF141418)),
            border = BorderStroke(1.dp, Color(0xFF27272A)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Construction,
                    contentDescription = "Maintenance",
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Under Maintenance",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = config.maintenanceMessage,
                    color = Color(0xFFA1A1AA),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = {
                        scope.launch { EclipseRemoteManager.refresh(context, force = true) }
                    },
                    enabled = !isRefreshing,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.Black
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Checking Status...", fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Retry", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun RemoteBannerCard(
    modifier: Modifier = Modifier
) {
    val config by EclipseRemoteManager.config.collectAsState()
    val banner = config.banner
    val context = LocalContext.current
    var dismissedId by remember { mutableStateOf<String?>(null) }

    if (!banner.enabled || (banner.title.isBlank() && banner.message.isBlank())) return
    if (banner.dismissible && dismissedId == banner.id) return

    val accent = when (banner.type) {
        "warning" -> Color(0xFFF59E0B)
        "error" -> Color(0xFFEF4444)
        "success" -> Color(0xFF10B981)
        else -> Color(0xFF6366F1)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.12f)),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (banner.type == "warning" || banner.type == "error") {
                        Icons.Rounded.Warning
                    } else {
                        Icons.Rounded.Info
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    if (banner.title.isNotBlank()) {
                        Text(
                            text = banner.title,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (banner.message.isNotBlank()) {
                        if (banner.title.isNotBlank()) Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = banner.message,
                            color = Color(0xFFD4D4D8),
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
                if (banner.dismissible) {
                    IconButton(
                        onClick = { dismissedId = banner.id },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss banner",
                            tint = Color(0xFFA1A1AA),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (banner.actionLabel.isNotBlank() && banner.actionUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.22f),
                    modifier = Modifier.clickable {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(banner.actionUrl))
                            context.startActivity(intent)
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = banner.actionLabel,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DynamicLabsScreen(
    onBack: () -> Unit
) {
    val config by EclipseRemoteManager.config.collectAsState()
    val labs = config.enabledLabs
    var activeModule by remember { mutableStateOf<DynamicLabModule?>(null) }

    BackHandler {
        if (activeModule != null) {
            activeModule = null
        } else {
            onBack()
        }
    }

    Scaffold(
        containerColor = Color(0xFF09090B),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = activeModule?.title ?: "Labs",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (activeModule != null) activeModule = null else onBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF09090B))
            )
        }
    ) { padding ->
        val selected = activeModule
        if (selected != null) {
            SandboxedLabWebView(
                module = selected,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            )
        } else if (labs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No Labs modules are currently enabled.",
                    color = Color(0xFF71717A),
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(labs, key = { it.id }) { module ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF141418)),
                        border = BorderStroke(1.dp, Color(0xFF27272A)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeModule = module }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Science,
                                contentDescription = null,
                                tint = Color(0xFF818CF8),
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = module.title,
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (module.description.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = module.description,
                                        color = Color(0xFFA1A1AA),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedLabWebView(
    module: DynamicLabModule,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.parseColor("#09090B"))
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    cacheMode = WebSettings.LOAD_DEFAULT
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val scheme = request?.url?.scheme?.lowercase() ?: return true
                        return scheme != "http" && scheme != "https"
                    }
                }

                if (module.mode == "inline_html" && module.inlineHtml.isNotBlank()) {
                    loadDataWithBaseURL(
                        "https://eclipse.local/",
                        module.inlineHtml,
                        "text/html",
                        "UTF-8",
                        null
                    )
                } else if (module.url.isNotBlank()) {
                    loadUrl(module.url)
                }
            }
        }
    )
}
```

## 4. Wiring into `MainActivity.kt`, `KomaTrackScreen.kt`, and `app/build.gradle.kts`

### A. `app/src/main/java/com/example/MainActivity.kt`
Initialize offline cache on startup, refresh on `onCreate()` and `onResume()` (15s throttle handled internally), and wrap the root UI with `MaintenanceGate`:

```kotlin
// Inside MainActivity:
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    com.example.remote.EclipseRemoteManager.init(applicationContext)
    lifecycleScope.launch {
        com.example.remote.EclipseRemoteManager.refresh(applicationContext)
    }

    setContent {
        KomaTrackTheme {
            com.example.remote.MaintenanceGate {
                KomaTrackScreen()
            }
        }
    }
}

override fun onResume() {
    super.onResume()
    lifecycleScope.launch {
        com.example.remote.EclipseRemoteManager.refresh(applicationContext)
    }
}
```

### B. `app/src/main/java/com/example/ui/KomaTrackScreen.kt` (Home Banner + Settings "Labs" Button)
1. Add state:
   ```kotlin
   val remoteConfig by com.example.remote.EclipseRemoteManager.config.collectAsState()
   var showLabsScreen by remember { mutableStateOf(false) }
   ```
2. If `showLabsScreen` is `true`, render `com.example.remote.DynamicLabsScreen(onBack = { showLabsScreen = false })` and return.
3. Place `com.example.remote.RemoteBannerCard(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))` right above the filter bar on the home screen.
4. Inside the Settings modal/dialog, conditionally render the **"Labs"** button when `remoteConfig.enabledLabs.isNotEmpty()`:
   ```kotlin
   if (remoteConfig.enabledLabs.isNotEmpty()) {
       Spacer(modifier = Modifier.height(10.dp))
       OutlinedButton(
           onClick = {
               showSettingsDialog = false
               showLabsScreen = true
           },
           modifier = Modifier.fillMaxWidth()
       ) {
           Icon(
               imageVector = Icons.Rounded.Science,
               contentDescription = null,
               modifier = Modifier.size(18.dp)
           )
           Spacer(modifier = Modifier.width(8.dp))
           Text("Labs (${remoteConfig.enabledLabs.size})")
       }
   }
   ```

### C. `app/build.gradle.kts`
- Increment `versionCode` by `+1` ONLY.
- Do **not** touch `signingConfigs`, `release`/`debug` `signingConfig`, `namespace`, `applicationId`, plugins, or dependencies.
