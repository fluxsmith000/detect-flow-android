package com.example.detectflow

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.example.detectflow.data.local.ScriptEntity
import com.example.detectflow.service.OverlayControllerService
import com.example.detectflow.service.TargetAppLauncher
import com.example.detectflow.ui.theme.DetectFlowTheme
import com.example.detectflow.ui.update.UpdateDialog
import com.example.detectflow.update.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var releaseUpdater: GitHubReleaseUpdater

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        releaseUpdater = GitHubReleaseUpdater(applicationContext)

        setContent {
            DetectFlowTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    DetectFlowHomeScreen(
                        updater = releaseUpdater,
                        onRequestOverlayPermission = {
                            startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:$packageName")
                                )
                            )
                        },
                        onLaunchScriptOverlay = { scriptId, targetPackage ->
                            if (Settings.canDrawOverlays(this)) {
                                targetPackage?.let { TargetAppLauncher(this).launchTargetApp(it) }
                                startService(
                                    Intent(this, OverlayControllerService::class.java).apply {
                                        action = OverlayControllerService.ACTION_SHOW_BANNER
                                        putExtra(OverlayControllerService.EXTRA_SCRIPT_ID, scriptId)
                                    }
                                )
                            } else {
                                startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:$packageName")
                                    )
                                )
                            }
                        },
                        onOpenUnknownAppsSettings = {
                            startActivity(ApkInstallHelper.createUnknownAppsSettingsIntent(this))
                        },
                        onInstallApk = { file ->
                            ApkInstallHelper.launchOfficialPackageInstaller(this, file)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DetectFlowHomeScreen(
    updater: GitHubReleaseUpdater,
    onRequestOverlayPermission: () -> Unit,
    onLaunchScriptOverlay: (String, String?) -> Unit,
    onOpenUnknownAppsSettings: () -> Unit,
    onInstallApk: (java.io.File) -> Unit
) {
    val db = DetectFlowApp.instance.database
    val scripts by db.scriptDao().observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val downloadState by updater.downloadState.collectAsState()

    var newScriptName by remember { mutableStateOf("") }
    var remoteUpdate by remember { mutableStateOf<RemoteVersionManifest?>(null) }
    var updateStatusMessage by remember { mutableStateOf<String?>(null) }
    val updateConfig = remember { UpdateConfig() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Detect Flow",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE}) · Local Automation",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onRequestOverlayPermission) {
                Text("Overlay Permission")
            }
            Button(
                onClick = {
                    scope.launch {
                        updater.fetchRemoteManifest(updateConfig)
                            .onSuccess { manifest ->
                                if (manifest != null) {
                                    remoteUpdate = manifest
                                } else {
                                    updateStatusMessage = "Detect Flow is up to date."
                                }
                            }
                            .onFailure { err ->
                                updateStatusMessage = err.message ?: "Update check failed."
                            }
                    }
                }
            ) {
                Text("Check Updates")
            }
        }

        updateStatusMessage?.let { msg ->
            Text(text = msg, style = MaterialTheme.typography.bodySmall)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newScriptName,
                onValueChange = { newScriptName = it },
                label = { Text("New script name") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Button(
                onClick = {
                    val trimmed = newScriptName.trim()
                    if (trimmed.isNotEmpty()) {
                        scope.launch {
                            val now = System.currentTimeMillis()
                            db.scriptDao().upsert(
                                ScriptEntity(
                                    id = "script_$now",
                                    name = trimmed,
                                    description = "Configure actions directly over target app",
                                    enabled = true,
                                    iconKey = "target",
                                    colorKey = "violet",
                                    actionsJson = "[]",
                                    createdAt = now,
                                    updatedAt = now
                                )
                            )
                            newScriptName = ""
                        }
                    }
                }
            ) {
                Text("Save")
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(scripts, key = { it.id }) { script ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(script.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                script.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(onClick = { onLaunchScriptOverlay(script.id, null) }) {
                            Text("Play")
                        }
                    }
                }
            }
        }
    }

    remoteUpdate?.let { manifest ->
        UpdateDialog(
            manifest = manifest,
            downloadState = downloadState,
            onUpdateNow = {
                scope.launch { updater.downloadAndVerifyApk(manifest, wifiOnly = true) }
            },
            onLater = { remoteUpdate = null },
            onCancelDownload = { updater.cancelDownload() },
            onRetryDownload = {
                scope.launch { updater.downloadAndVerifyApk(manifest, wifiOnly = true) }
            },
            onOpenUnknownAppsSettings = onOpenUnknownAppsSettings,
            onLaunchInstaller = {
                val ready = downloadState as? UpdateDownloadState.ReadyToInstall
                ready?.let { onInstallApk(it.apkFile) }
            }
        )
    }
}
