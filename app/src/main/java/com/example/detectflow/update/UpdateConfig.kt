package com.example.detectflow.update

enum class ReleaseChannel { STABLE, BETA }

/**
 * Separated public GitHub Releases update configuration.
 * Security: Never embed GitHub Personal Access Tokens or private repo credentials inside the APK.
 */
data class UpdateConfig(
    val githubOwner: String = "fluxsmith000",
    val githubRepository: String = "detect-flow-android",
    val releaseChannel: ReleaseChannel = ReleaseChannel.STABLE,
    val customVersionJsonUrl: String? = null,
    val customApkDownloadUrl: String? = null
) {
    val isPlaceholder: Boolean
        get() = githubOwner == "OWNER" && githubRepository == "REPOSITORY" && customVersionJsonUrl.isNullOrBlank()

    val versionJsonUrl: String
        get() = customVersionJsonUrl?.takeIf { it.isNotBlank() } ?: when (releaseChannel) {
            ReleaseChannel.STABLE ->
                "https://github.com/$githubOwner/$githubRepository/releases/latest/download/version.json"
            ReleaseChannel.BETA ->
                "https://github.com/$githubOwner/$githubRepository/releases/download/beta/version.json"
        }

    fun apkDownloadUrl(versionName: String): String =
        customApkDownloadUrl?.takeIf { it.isNotBlank() }
            ?: "https://github.com/$githubOwner/$githubRepository/releases/download/v$versionName/DetectFlow-v$versionName.apk"
}
