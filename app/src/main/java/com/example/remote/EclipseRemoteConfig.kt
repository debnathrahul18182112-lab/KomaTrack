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
