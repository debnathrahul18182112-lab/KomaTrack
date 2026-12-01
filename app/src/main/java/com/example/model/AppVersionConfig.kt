package com.example.model

import com.example.BuildConfig

object AppVersionConfig {
    val APP_VERSION: String = BuildConfig.VERSION_NAME
    val APP_BUILD: Int = BuildConfig.VERSION_CODE
    const val DEFAULT_GITHUB_REPO_PLACEHOLDER: String = "your-username/your-komatrack-repo"
}
