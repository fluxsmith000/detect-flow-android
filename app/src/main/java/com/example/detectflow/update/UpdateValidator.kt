package com.example.detectflow.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URI
import java.security.MessageDigest

@Serializable
data class RemoteVersionManifest(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: List<String>,
    val apkUrl: String,
    val minimumSupportedVersion: Int = 1,
    val mandatoryUpdate: Boolean = false,
    val fileSize: Long,
    val sha256Checksum: String = ""
)

object UpdateValidator {
    private val json = Json { ignoreUnknownKeys = true }
    private val shaRegex = Regex("^[a-fA-F0-9]{64}$")

    fun isValidHttpsUrl(rawUrl: String, requireApkExtension: Boolean = false): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.contains("ghp_") || trimmed.contains("github_pat_")) return false
        return try {
            val uri = URI(trimmed)
            val schemeOk = uri.scheme?.equals("https", ignoreCase = true) == true
            val hostOk = !uri.host.isNullOrBlank() && uri.userInfo.isNullOrBlank()
            val pathOk = !requireApkExtension || (uri.path?.lowercase()?.endsWith(".apk") == true)
            schemeOk && hostOk && pathOk
        } catch (_: Exception) {
            false
        }
    }

    fun isValidSha256Hex(value: String): Boolean = shaRegex.matches(value.trim())

    fun parseAndValidateManifest(rawJson: String): Result<RemoteVersionManifest> = runCatching {
        val parsed = json.decodeFromString<RemoteVersionManifest>(rawJson)
        require(parsed.versionCode > 0) { "versionCode must be positive." }
        require(parsed.versionName.isNotBlank()) { "versionName must not be blank." }
        require(parsed.releaseNotes.isNotEmpty()) { "releaseNotes must not be empty." }
        require(parsed.fileSize > 0L) { "fileSize must be positive." }
        require(parsed.minimumSupportedVersion >= 0) { "minimumSupportedVersion invalid." }
        require(isValidHttpsUrl(parsed.apkUrl, requireApkExtension = true)) {
            "Unsafe or invalid HTTPS APK download URL."
        }
        val cs = parsed.sha256Checksum.trim()
        if (cs.isNotEmpty() && cs != "SHA256_CHECKSUM") {
            require(isValidSha256Hex(cs)) { "Invalid sha256Checksum hex digest." }
        }
        parsed
    }

    fun isNewerVersion(installedCode: Int, remote: RemoteVersionManifest): Boolean =
        remote.versionCode > installedCode

    /**
     * Ensures already-installed versions never re-trigger update prompts,
     * and non-mandatory dismissed updates are not repeatedly shown on startup.
     */
    fun shouldShowUpdateDialog(
        installedCode: Int,
        remote: RemoteVersionManifest,
        lastDismissedCode: Int,
        alreadyPromptedInSession: Boolean,
        isManualCheck: Boolean
    ): Boolean {
        if (!isNewerVersion(installedCode, remote)) return false
        if (isManualCheck) return true
        if (!remote.mandatoryUpdate && lastDismissedCode >= remote.versionCode) return false
        if (alreadyPromptedInSession) return false
        return true
    }

    fun sha256OfBytes(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
