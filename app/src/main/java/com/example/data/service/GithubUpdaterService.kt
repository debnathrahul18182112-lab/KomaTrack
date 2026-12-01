package com.example.data.service

import com.example.model.AppReleaseInfo
import com.example.model.AppVersionConfig
import com.example.model.UpdateCheckState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class GithubUpdaterService(private val client: OkHttpClient) {

    companion object {
        val APP_VERSION: String
            get() = AppVersionConfig.APP_VERSION
        val APP_BUILD: Int
            get() = AppVersionConfig.APP_BUILD

        fun isNewerSemVer(remote: String, current: String): Boolean {
            fun parse(v: String): List<Int> =
                v.trim()
                    .removePrefix("v")
                    .removePrefix("V")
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

    suspend fun checkGithubUpdate(repoInput: String): UpdateCheckState = withContext(Dispatchers.IO) {
        val repo = repoInput.trim()
        if (repo.isEmpty() || repo.contains("<") || !repo.contains("/")) {
            return@withContext UpdateCheckState.Error(
                "Enter your GitHub repo (username/repo-name) to check for updates."
            )
        }

        try {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$repo/releases/latest")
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
                val version = tagName.removePrefix("v").removePrefix("V")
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
