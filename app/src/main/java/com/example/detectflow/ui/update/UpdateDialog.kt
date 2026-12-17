package com.example.detectflow.ui.update

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.detectflow.BuildConfig
import com.example.detectflow.update.RemoteVersionManifest
import com.example.detectflow.update.UpdateDownloadState

@Composable
fun UpdateDialog(
    manifest: RemoteVersionManifest,
    downloadState: UpdateDownloadState,
    onUpdateNow: () -> Unit,
    onLater: () -> Unit,
    onCancelDownload: () -> Unit,
    onRetryDownload: () -> Unit,
    onOpenUnknownAppsSettings: () -> Unit,
    onLaunchInstaller: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!manifest.mandatoryUpdate) onLater() },
        title = {
            Text(
                text = if (manifest.mandatoryUpdate) "Required Update Available" else "Update Available",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Current version: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})")
                Text(
                    "New version: v${manifest.versionName} (Code ${manifest.versionCode})",
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text("File size: %.1f MB".format(manifest.fileSize / (1024f * 1024f)))

                if (manifest.mandatoryUpdate) {
                    Text(
                        text = "Mandatory update required — this update cannot be permanently dismissed.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Text("Release notes:", fontWeight = FontWeight.Medium)
                manifest.releaseNotes.forEach { line ->
                    Text("• $line", style = MaterialTheme.typography.bodySmall)
                }

                when (downloadState) {
                    is UpdateDownloadState.Downloading -> {
                        val pct = (downloadState.bytesDownloaded.toFloat() / downloadState.totalBytes.coerceAtLeast(1L))
                        LinearProgressIndicator(progress = { pct.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        Text("Downloading APK… ${(pct * 100).toInt()}%")
                    }
                    is UpdateDownloadState.Paused -> Text("Download paused.")
                    UpdateDownloadState.VerifyingChecksum -> Text("Verifying SHA-256 checksum…")
                    is UpdateDownloadState.UnknownAppsPermissionRequired -> {
                        Text(
                            "Detect Flow needs permission to install unknown apps to launch Android's package installer.",
                            color = MaterialTheme.colorScheme.error
                        )
                        Button(onClick = onOpenUnknownAppsSettings) {
                            Text("Allow Install Unknown Apps")
                        }
                    }
                    is UpdateDownloadState.ReadyToInstall -> {
                        Text("SHA-256 verified. Scripts, profiles, settings, and version history stay preserved.")
                        Button(onClick = onLaunchInstaller, modifier = Modifier.fillMaxWidth()) {
                            Text("Install Update (v${manifest.versionName})")
                        }
                    }
                    is UpdateDownloadState.Failed -> {
                        Text(downloadState.reason, color = MaterialTheme.colorScheme.error)
                    }
                    UpdateDownloadState.Cancelled -> Text("Download cancelled.")
                    UpdateDownloadState.Idle -> Unit
                }
            }
        },
        confirmButton = {
            when (downloadState) {
                UpdateDownloadState.Idle -> Button(onClick = onUpdateNow) { Text("Update Now") }
                is UpdateDownloadState.Failed, UpdateDownloadState.Cancelled ->
                    Button(onClick = onRetryDownload) { Text("Retry") }
                is UpdateDownloadState.Downloading, is UpdateDownloadState.Paused ->
                    OutlinedButton(onClick = onCancelDownload) { Text("Cancel") }
                else -> Unit
            }
        },
        dismissButton = {
            if (!manifest.mandatoryUpdate) {
                TextButton(onClick = onLater) { Text("Later") }
            }
        }
    )
}
