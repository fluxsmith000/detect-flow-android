package com.example.detectflow.update

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.example.detectflow.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val bytesDownloaded: Long, val totalBytes: Long, val downloadId: Long) : UpdateDownloadState
    data class Paused(val bytesDownloaded: Long, val totalBytes: Long, val downloadId: Long) : UpdateDownloadState
    data object VerifyingChecksum : UpdateDownloadState
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadState
    data class UnknownAppsPermissionRequired(val apkFile: File) : UpdateDownloadState
    data class Failed(val reason: String) : UpdateDownloadState
    data object Cancelled : UpdateDownloadState
}

class GitHubReleaseUpdater(private val context: Context) {

    private val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    private val _downloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val downloadState: StateFlow<UpdateDownloadState> = _downloadState

    @Volatile
    private var activeDownloadId: Long? = null

    suspend fun fetchRemoteManifest(config: UpdateConfig): Result<RemoteVersionManifest?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val urlStr = config.versionJsonUrl
                require(UpdateValidator.isValidHttpsUrl(urlStr)) {
                    "Rejected non-HTTPS version.json URL."
                }
                val conn = (URL(urlStr).openConnection() as HttpsURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    val code = conn.responseCode
                    require(code in 200..299) { "GitHub Releases returned HTTP $code." }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val manifest = UpdateValidator.parseAndValidateManifest(body).getOrThrow()
                    if (UpdateValidator.isNewerVersion(BuildConfig.VERSION_CODE, manifest)) {
                        manifest
                    } else {
                        null
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }

    suspend fun downloadAndVerifyApk(
        manifest: RemoteVersionManifest,
        wifiOnly: Boolean
    ) = withContext(Dispatchers.IO) {
        if (!UpdateValidator.isValidHttpsUrl(manifest.apkUrl, requireApkExtension = true)) {
            _downloadState.value = UpdateDownloadState.Failed("Rejected unsafe APK download URL.")
            return@withContext
        }

        val updatesDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "updates").apply {
            mkdirs()
        }
        val destFile = File(updatesDir, "DetectFlow-v${manifest.versionName}.apk")
        if (destFile.exists()) destFile.delete()

        val request = DownloadManager.Request(Uri.parse(manifest.apkUrl)).apply {
            setTitle("Detect Flow v${manifest.versionName}")
            setDescription("Downloading verified GitHub Release APK")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            setDestinationUri(Uri.fromFile(destFile))
            if (wifiOnly) {
                setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI)
            }
        }

        val id = downloadManager.enqueue(request)
        activeDownloadId = id

        while (activeDownloadId == id) {
            val query = DownloadManager.Query().setFilterById(id)
            downloadManager.query(query).use { cursor ->
                if (cursor == null || !cursor.moveToFirst()) {
                    _downloadState.value = UpdateDownloadState.Cancelled
                    return@withContext
                }
                val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val bytesDone = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val bytesTotal = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    .coerceAtLeast(manifest.fileSize)

                when (status) {
                    DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PENDING -> {
                        _downloadState.value = UpdateDownloadState.Downloading(bytesDone, bytesTotal, id)
                    }
                    DownloadManager.STATUS_PAUSED -> {
                        _downloadState.value = UpdateDownloadState.Paused(bytesDone, bytesTotal, id)
                    }
                    DownloadManager.STATUS_FAILED -> {
                        _downloadState.value = UpdateDownloadState.Failed("Download failed. Tap Retry.")
                        return@withContext
                    }
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        verifyDownloadedApk(destFile, manifest)
                        return@withContext
                    }
                }
            }
            delay(350L)
        }
    }

    private fun verifyDownloadedApk(apkFile: File, manifest: RemoteVersionManifest) {
        _downloadState.value = UpdateDownloadState.VerifyingChecksum
        val expected = manifest.sha256Checksum.trim().lowercase()
        if (UpdateValidator.isValidSha256Hex(expected)) {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(apkFile).use { input ->
                val buffer = ByteArray(8192)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                }
            }
            val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
            if (actualHex != expected) {
                apkFile.delete()
                _downloadState.value = UpdateDownloadState.Failed(
                    "SHA-256 checksum mismatch. Downloaded APK deleted for safety."
                )
                return
            }
        }

        _downloadState.value = if (ApkInstallHelper.canRequestPackageInstalls(context)) {
            UpdateDownloadState.ReadyToInstall(apkFile)
        } else {
            UpdateDownloadState.UnknownAppsPermissionRequired(apkFile)
        }
    }

    fun recheckInstallPermission() {
        val curr = _downloadState.value
        if (curr is UpdateDownloadState.UnknownAppsPermissionRequired &&
            ApkInstallHelper.canRequestPackageInstalls(context)
        ) {
            _downloadState.value = UpdateDownloadState.ReadyToInstall(curr.apkFile)
        }
    }

    fun resetState() {
        activeDownloadId = null
        _downloadState.value = UpdateDownloadState.Idle
    }

    fun cancelDownload() {
        activeDownloadId?.let { downloadManager.remove(it) }
        activeDownloadId = null
        _downloadState.value = UpdateDownloadState.Cancelled
    }
}
