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
import org.json.JSONObject
import java.io.File

class GithubUpdaterService(private val client: OkHttpClient) {

    companion object {
        const val GITHUB_REPO = "debnathrahul18182112-lab/KomaTrack"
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

    suspend fun checkGithubUpdate(): UpdateCheckState = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$GITHUB_REPO/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext UpdateCheckState.UpToDate
                }
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckState.Error(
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

                val assets = data.optJSONArray("assets")
                var apkUrl = ""
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name").lowercase()
                        if (name.endsWith(".apk")) {
                            apkUrl = asset.optString("browser_download_url").trim()
                            break
                        }
                    }
                }

                if (version.isEmpty() || apkUrl.isEmpty()) {
                    return@withContext UpdateCheckState.Error(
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
}
