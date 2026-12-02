package com.example.data.service

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.model.AppReleaseInfo
import com.example.model.AppVersionConfig
import com.example.model.UpdateCheckState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class GithubUpdaterService(private val client: OkHttpClient) {

    companion object {
        const val GITHUB_REPO = "debnathrahul18182112-lab/KomaTrack"
        const val LATEST_APK_NAME = "KomaTrack-latest.apk"
        const val DIRECT_LATEST_APK_URL =
            "https://github.com/$GITHUB_REPO/releases/latest/download/$LATEST_APK_NAME"
        const val REMOTE_MANIFEST_URL =
            "https://github.com/$GITHUB_REPO/releases/latest/download/remote.json"

        val APP_VERSION: String
            get() = AppVersionConfig.APP_VERSION
        val APP_BUILD: Int
            get() = AppVersionConfig.APP_BUILD

        fun fileProviderAuthority(context: Context): String =
            "${context.packageName}.fileprovider"

        fun buildApkInstallIntent(context: Context, apkFile: File): Intent {
            val contentUri = FileProvider.getUriForFile(
                context,
                fileProviderAuthority(context),
                apkFile
            )
            return Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        fun selectApkDownloadUrl(assets: JSONArray?): String {
            if (assets == null) return ""
            var firstApkUrl = ""
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name").trim()
                val downloadUrl = asset.optString("browser_download_url").trim()
                if (downloadUrl.isEmpty()) continue
                if (name.equals(LATEST_APK_NAME, ignoreCase = true)) {
                    return downloadUrl
                }
                if (firstApkUrl.isEmpty() && name.lowercase().endsWith(".apk")) {
                    firstApkUrl = downloadUrl
                }
            }
            return firstApkUrl
        }

        fun parseRemoteManifest(jsonBody: String): RemoteReleaseManifest? {
            if (jsonBody.isBlank()) return null
            val data = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return null
            val versionName = data.optString("versionName").trim()
                .removePrefix("v")
                .removePrefix("V")
                .removePrefix("-")
            val versionCode = data.optInt("versionCode", 0)
            val apkUrl = data.optString("apkUrl").trim().ifBlank { DIRECT_LATEST_APK_URL }
            val releaseNotes = data.optString("releaseNotes").trim()
                .ifBlank { "Bug fixes and improvements." }
            if (versionName.isEmpty()) return null
            return RemoteReleaseManifest(
                versionName = versionName,
                versionCode = versionCode,
                apkUrl = apkUrl,
                releaseNotes = releaseNotes
            )
        }

        fun isNewerSemVer(remote: String, current: String): Boolean {
            fun parse(v: String): List<Int> =
                v.trim()
                    .removePrefix("v")
                    .removePrefix("V")
                    .removePrefix("-")
                    .substringBefore("-")
                    .split(".")
                    .map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }

            val r = parse(remote)
            val c = parse(current)
            val len = maxOf(r.size, c.size)
            for (i in 0 until len) {
                val rv = r.getOrElse(i) { 0 }
                val cv = c.getOrElse(i) { 0 }
                if (rv != cv) return rv > cv
            }
            return false
        }
    }

    data class RemoteReleaseManifest(
        val versionName: String,
        val versionCode: Int,
        val apkUrl: String,
        val releaseNotes: String
    )

    suspend fun checkGithubUpdate(): UpdateCheckState = withContext(Dispatchers.IO) {
        val apiResult = checkReleasesApi()
        if (apiResult !is UpdateCheckState.Error) {
            return@withContext apiResult
        }

        // Fall back to remote.json on releases/latest/download (avoids GitHub API rate limits)
        checkRemoteManifest() ?: apiResult
    }

    private fun checkReleasesApi(): UpdateCheckState {
        return try {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$GITHUB_REPO/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return UpdateCheckState.UpToDate
                }
                if (!response.isSuccessful) {
                    return UpdateCheckState.Error(
                        "GitHub API returned HTTP ${response.code}."
                    )
                }

                val body = response.body?.string().orEmpty()
                val data = JSONObject(body)
                val tagName = data.optString("tag_name").trim()
                val version = tagName.removePrefix("v").removePrefix("V").removePrefix("-")
                val changelog = data.optString("body").trim().ifBlank { "Bug fixes and improvements." }
                val releasePageUrl = data.optString("html_url").trim()
                val publishedAt = data.optString("published_at").takeIf { it.isNotBlank() }

                val apkUrl = selectApkDownloadUrl(data.optJSONArray("assets"))

                if (version.isEmpty() || apkUrl.isEmpty()) {
                    return UpdateCheckState.Error(
                        "Release ${tagName.ifEmpty { "latest" }} has no .apk file attached yet."
                    )
                }

                if (isNewerSemVer(version, APP_VERSION)) {
                    UpdateCheckState.Available(
                        AppReleaseInfo(
                            version = version,
                            tagName = tagName,
                            changelog = changelog,
                            apkUrl = apkUrl,
                            releasePageUrl = releasePageUrl,
                            publishedAt = publishedAt
                        )
                    )
                } else {
                    UpdateCheckState.UpToDate
                }
            }
        } catch (e: Exception) {
            UpdateCheckState.Error(e.message ?: "Could not reach GitHub Releases.")
        }
    }

    private fun checkRemoteManifest(): UpdateCheckState? {
        return try {
            val request = Request.Builder()
                .url(REMOTE_MANIFEST_URL)
                .header("Accept", "application/json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val manifest = parseRemoteManifest(response.body?.string().orEmpty()) ?: return null
                val hasNewerVersion = isNewerSemVer(manifest.versionName, APP_VERSION) ||
                    (manifest.versionCode > APP_BUILD && manifest.versionName == APP_VERSION)

                if (hasNewerVersion) {
                    UpdateCheckState.Available(
                        AppReleaseInfo(
                            version = manifest.versionName,
                            tagName = "v${manifest.versionName}",
                            changelog = manifest.releaseNotes,
                            apkUrl = manifest.apkUrl,
                            releasePageUrl = "https://github.com/$GITHUB_REPO/releases/latest"
                        )
                    )
                } else {
                    UpdateCheckState.UpToDate
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}
