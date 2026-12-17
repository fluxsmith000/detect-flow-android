package com.example.detectflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.detectflow.BuildConfig
import com.example.detectflow.R
import com.example.detectflow.domain.model.*
import com.example.detectflow.ui.theme.DetectFlowTokens
import com.example.detectflow.ui.theme.formatTimestamp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    installedVersionLabel: String,
    checkingUpdates: Boolean,
    updateStatusMessage: String?,
    overlayGranted: Boolean,
    accessibilityConnected: Boolean,
    onBack: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenDetectionSettings: () -> Unit,
    onOpenSafeMode: () -> Unit,
    onOpenBatteryMode: () -> Unit,
    onOpenAbout: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    var ownerInput by remember(settings.githubOwner) { mutableStateOf(settings.githubOwner) }
    var repoInput by remember(settings.githubRepository) { mutableStateOf(settings.githubRepository) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sub-screens Navigation Hub
            Text("Feature Settings", style = MaterialTheme.typography.titleMedium)
            SettingsNavRow(
                icon = Icons.Rounded.Tune,
                title = "Overlay & Floating Panel Settings",
                subtitle = "Position, ${settings.overlaySettings.size.name.lowercase()} size, opacity ${(settings.overlaySettings.opacity * 100).toInt()}%, labels",
                onClick = onOpenOverlaySettings
            )
            SettingsNavRow(
                icon = Icons.Rounded.ImageSearch,
                title = "Detection Settings",
                subtitle = "Confidence ${(settings.detectionSettings.matchConfidence * 100).toInt()}% · ${settings.detectionSettings.searchScope.name.replace("_", " ")}",
                onClick = onOpenDetectionSettings
            )
            SettingsNavRow(
                icon = Icons.Rounded.Security,
                title = "Safe Mode",
                subtitle = "Max ${settings.safeMode.maxRuntimeMinutes}m · Emergency Stop ${if (settings.safeMode.emergencyStopEnabled) "ON" else "OFF"}",
                onClick = onOpenSafeMode
            )
            SettingsNavRow(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "Battery Mode",
                subtitle = settings.batteryMode.label,
                onClick = onOpenBatteryMode
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // General & Permissions
            Text("General & Permissions", style = MaterialTheme.typography.titleMedium)
            SwitchRow(
                title = "Dark Theme",
                subtitle = "Use dark automation workspace theme",
                checked = settings.darkTheme,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(darkTheme = checked) } }
            )
            SwitchRow(
                title = "Compact Script Cards",
                subtitle = "Denser card padding on Home Dashboard",
                checked = settings.compactCards,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(compactCards = checked) } }
            )
            SwitchRow(
                title = "Haptic Feedback",
                subtitle = "Vibrate subtly on action capture & completion",
                checked = settings.hapticFeedback,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(hapticFeedback = checked) } }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onOpenOverlayPermission, modifier = Modifier.weight(1f)) {
                    Text(if (overlayGranted) "Overlay: Granted" else "Allow Overlay")
                }
                OutlinedButton(onClick = onOpenAccessibilitySettings, modifier = Modifier.weight(1f)) {
                    Text(if (accessibilityConnected) "Accessibility: On" else "Enable Service")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Automation Defaults
            Text("Automation Defaults", style = MaterialTheme.typography.titleMedium)
            Text("Default Delay Between Actions: ${settings.defaultDelayMs}ms")
            Slider(
                value = settings.defaultDelayMs.toFloat(),
                onValueChange = { ms -> onUpdateSettings { it.copy(defaultDelayMs = ms.toLong()) } },
                valueRange = 50f..2000f
            )
            Text("Max Retry Attempts: ${settings.maxRetryAttempts}")
            Slider(
                value = settings.maxRetryAttempts.toFloat(),
                onValueChange = { v -> onUpdateSettings { it.copy(maxRetryAttempts = v.toInt()) } },
                valueRange = 0f..8f
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // GitHub Releases Update Settings
            Text("Direct APK Updates (GitHub Releases)", style = MaterialTheme.typography.titleMedium)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Installed Version: $installedVersionLabel", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Latest Checked: ${settings.latestCheckedVersionName ?: "Not checked yet"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        "Last Checked Time: ${formatTimestamp(settings.lastUpdateCheckAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    updateStatusMessage?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = DetectFlowTokens.DarkSuccess)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ownerInput,
                            onValueChange = { ownerInput = it },
                            label = { Text("GitHub Owner") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = repoInput,
                            onValueChange = { repoInput = it },
                            label = { Text("Repository") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("STABLE", "BETA").forEach { channel ->
                            FilterChip(
                                selected = settings.releaseChannel == channel,
                                onClick = { onUpdateSettings { it.copy(releaseChannel = channel) } },
                                label = { Text(channel) }
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(onClick = {
                            onUpdateSettings {
                                it.copy(
                                    githubOwner = ownerInput.trim().ifBlank { "OWNER" },
                                    githubRepository = repoInput.trim().ifBlank { "REPOSITORY" }
                                )
                            }
                        }) {
                            Text("Save Repo")
                        }
                    }
                    Button(
                        onClick = {
                            onUpdateSettings {
                                it.copy(
                                    githubOwner = ownerInput.trim().ifBlank { "OWNER" },
                                    githubRepository = repoInput.trim().ifBlank { "REPOSITORY" }
                                )
                            }
                            onCheckUpdates()
                        },
                        enabled = !checkingUpdates,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Update, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (checkingUpdates) "Checking Updates..." else "Check for Updates")
                    }
                }
            }

            SwitchRow(
                title = "Check for Updates on App Start",
                subtitle = "Check silently once per session",
                checked = settings.checkUpdatesOnStart,
                onCheckedChange = { v -> onUpdateSettings { it.copy(checkUpdatesOnStart = v) } }
            )
            SwitchRow(
                title = "Download Updates on Wi-Fi Only",
                subtitle = "Prevent mobile data downloads",
                checked = settings.wifiOnlyUpdates,
                onCheckedChange = { v -> onUpdateSettings { it.copy(wifiOnlyUpdates = v) } }
            )
            SwitchRow(
                title = "Auto-download Updates",
                subtitle = "Prepare verified APK once update detected",
                checked = settings.autoDownloadUpdates,
                onCheckedChange = { v -> onUpdateSettings { it.copy(autoDownloadUpdates = v) } }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            SettingsNavRow(
                icon = Icons.Rounded.Info,
                title = "About Detect Flow",
                subtitle = "Version, Build ${BuildConfig.VERSION_CODE}, GitHub link & Privacy notice",
                onClick = onOpenAbout
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverlaySettingsScreen(
    overlay: OverlaySettings,
    onBack: () -> Unit,
    onSave: (OverlaySettings) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Overlay & Floating Panel") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Panel Size", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverlayPanelSize.entries.forEach { sz ->
                    FilterChip(
                        selected = overlay.size == sz,
                        onClick = { onSave(overlay.copy(size = sz)) },
                        label = { Text(sz.name) }
                    )
                }
            }

            Text("Snap Edge", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverlaySnapEdge.entries.forEach { edge ->
                    FilterChip(
                        selected = overlay.snapEdge == edge,
                        onClick = { onSave(overlay.copy(snapEdge = edge)) },
                        label = { Text(edge.name) }
                    )
                }
            }

            Text("Overlay Theme", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverlayThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = overlay.themeMode == mode,
                        onClick = { onSave(overlay.copy(themeMode = mode)) },
                        label = { Text(mode.name.replace("_", " ")) }
                    )
                }
            }

            Text("Opacity: ${(overlay.opacity * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = overlay.opacity,
                onValueChange = { onSave(overlay.copy(opacity = it)) },
                valueRange = 0.45f..1.0f
            )

            Text("Initial Position X: ${overlay.positionX}px · Y: ${overlay.positionY}px", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = overlay.positionX.toFloat(),
                onValueChange = { onSave(overlay.copy(positionX = it.toInt())) },
                valueRange = 0f..900f
            )
            Slider(
                value = overlay.positionY.toFloat(),
                onValueChange = { onSave(overlay.copy(positionY = it.toInt())) },
                valueRange = 40f..1800f
            )

            SwitchRow(
                title = "Lock Panel Position",
                subtitle = "Disable dragging over target apps",
                checked = overlay.lockPosition,
                onCheckedChange = { onSave(overlay.copy(lockPosition = it)) }
            )
            SwitchRow(
                title = "Auto-collapse While Running",
                subtitle = "Shrink floating banner automatically when playback starts",
                checked = overlay.autoCollapse,
                onCheckedChange = { onSave(overlay.copy(autoCollapse = it)) }
            )
            SwitchRow(
                title = "Show Button Labels",
                subtitle = "Show or hide compact captions under icons",
                checked = overlay.showLabels,
                onCheckedChange = { onSave(overlay.copy(showLabels = it)) }
            )
            Text("Visible Controls", style = MaterialTheme.typography.titleMedium)
            SwitchRow("Play / Pause", null, overlay.showPlayPauseButton) { onSave(overlay.copy(showPlayPauseButton = it)) }
            SwitchRow("Settings", null, overlay.showSettingsButton) { onSave(overlay.copy(showSettingsButton = it)) }
            SwitchRow("Add Action", null, overlay.showAddActionButton) { onSave(overlay.copy(showAddActionButton = it)) }
            SwitchRow("Test Once", null, overlay.showTestOnceButton) { onSave(overlay.copy(showTestOnceButton = it)) }
            SwitchRow("Save / Done", null, overlay.showSaveButton) { onSave(overlay.copy(showSaveButton = it)) }
            SwitchRow("Always Show Stop", null, overlay.alwaysShowStopButton) { onSave(overlay.copy(alwaysShowStopButton = it)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetectionSettingsScreen(
    detection: DetectionSettings,
    onBack: () -> Unit,
    onSave: (DetectionSettings) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detection Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Match Confidence: ${(detection.matchConfidence * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = detection.matchConfidence,
                onValueChange = { onSave(detection.copy(matchConfidence = it)) },
                valueRange = 0.50f..0.99f
            )

            Text("Search Scope", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = detection.searchScope == DetectionSearchScope.FULL_SCREEN,
                    onClick = { onSave(detection.copy(searchScope = DetectionSearchScope.FULL_SCREEN)) },
                    label = { Text("Search Full Screen") }
                )
                FilterChip(
                    selected = detection.searchScope == DetectionSearchScope.SELECTED_AREA,
                    onClick = { onSave(detection.copy(searchScope = DetectionSearchScope.SELECTED_AREA)) },
                    label = { Text("Selected Screen Area Only") }
                )
            }

            Text("Text Detection Mode", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextDetectionMatchMode.entries.forEach { mode ->
                    FilterChip(
                        selected = detection.textMatchMode == mode,
                        onClick = { onSave(detection.copy(textMatchMode = mode)) },
                        label = { Text(mode.name.replace("_", " ")) }
                    )
                }
            }

            SwitchRow(
                title = "Grayscale Image Matching",
                subtitle = "Reduces color sensitivity across dark/light theme shifts",
                checked = detection.grayscaleImageMatch,
                onCheckedChange = { onSave(detection.copy(grayscaleImageMatch = it)) }
            )

            Text("Detection Timeout: ${detection.timeoutMs / 1000}s", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = detection.timeoutMs.toFloat(),
                onValueChange = { onSave(detection.copy(timeoutMs = it.toLong())) },
                valueRange = 1000f..30000f
            )

            Text("Retry Count on Miss: ${detection.retryCount}", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = detection.retryCount.toFloat(),
                onValueChange = { onSave(detection.copy(retryCount = it.toInt())) },
                valueRange = 0f..10f
            )

            Text("Wait After Match: ${detection.waitAfterMatchMs}ms", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = detection.waitAfterMatchMs.toFloat(),
                onValueChange = { onSave(detection.copy(waitAfterMatchMs = it.toLong())) },
                valueRange = 0f..3000f
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeModeScreen(
    safeMode: SafeModeConfig,
    onBack: () -> Unit,
    onSave: (SafeModeConfig) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Safe Mode Guards") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SwitchRow(
                title = "Stop When Target App Closes",
                subtitle = "Halt execution immediately if target exits",
                checked = safeMode.stopOnTargetAppClose,
                onCheckedChange = { onSave(safeMode.copy(stopOnTargetAppClose = it)) }
            )
            SwitchRow(
                title = "Stop When Target App Changes",
                subtitle = "Prevent unintended taps when switching apps",
                checked = safeMode.stopOnTargetAppChange,
                onCheckedChange = { onSave(safeMode.copy(stopOnTargetAppChange = it)) }
            )
            SwitchRow(
                title = "Emergency Stop Switch Always Active",
                subtitle = "Keep red Emergency Stop visible in overlay & notification",
                checked = safeMode.emergencyStopEnabled,
                onCheckedChange = { onSave(safeMode.copy(emergencyStopEnabled = it)) }
            )
            SwitchRow(
                title = "Confirm Before Destructive Actions",
                subtitle = "Ask confirmation before deleting scripts, steps, or profiles",
                checked = safeMode.confirmBeforeDestructiveActions,
                onCheckedChange = { onSave(safeMode.copy(confirmBeforeDestructiveActions = it)) }
            )
            SwitchRow(
                title = "Stop on Accessibility Disconnect",
                subtitle = "Abort cleanly if Android revokes gesture service",
                checked = safeMode.stopOnAccessibilityDisconnect,
                onCheckedChange = { onSave(safeMode.copy(stopOnAccessibilityDisconnect = it)) }
            )

            Text("Maximum Run Duration: ${safeMode.maxRuntimeMinutes} min", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = safeMode.maxRuntimeMinutes.toFloat(),
                onValueChange = { onSave(safeMode.copy(maxRuntimeMinutes = it.toInt().coerceAtLeast(1))) },
                valueRange = 1f..60f
            )

            Text("Maximum Action Count: ${safeMode.maxActionCount}", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = safeMode.maxActionCount.toFloat(),
                onValueChange = { onSave(safeMode.copy(maxActionCount = it.toInt().coerceAtLeast(10))) },
                valueRange = 10f..1000f
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatteryModeScreen(
    selectedMode: BatteryMode,
    onBack: () -> Unit,
    onSelect: (BatteryMode) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Battery Mode") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Controls frame capture frequency during image and text detection.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            BatteryMode.entries.forEach { mode ->
                val active = mode == selectedMode
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        if (active) 2.dp else 1.dp,
                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth().clickable { onSelect(mode) }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            when (mode) {
                                BatteryMode.PERFORMANCE -> Icons.Rounded.Speed
                                BatteryMode.BALANCED -> Icons.Rounded.BatteryStd
                                BatteryMode.BATTERY_SAVER -> Icons.Rounded.BatteryChargingFull
                            },
                            contentDescription = null,
                            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.label, style = MaterialTheme.typography.titleMedium)
                            Text(mode.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RadioButton(selected = active, onClick = { onSelect(mode) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    settings: AppSettings,
    onBack: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val repoUrl = "https://github.com/${settings.githubOwner}/${settings.githubRepository}"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("About Detect Flow") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.ic_detectflow_logo),
                contentDescription = "Detect Flow Logo",
                modifier = Modifier.size(72.dp)
            )
            Text("Detect Flow", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "See the screen. Trigger the action.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("App Version: v${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.SemiBold)
                    Text("Build Number: ${BuildConfig.VERSION_CODE}")
                    Text("Package ID: ${BuildConfig.APPLICATION_ID}")
                }
            }

            OutlinedButton(
                onClick = { uriHandler.openUri(repoUrl) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Open GitHub Repository")
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Privacy & Local Processing Disclosure", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "• All scripts, profiles, image detection templates, OCR checks, and history run 100% locally on your device.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• AccessibilityService is used exclusively to dispatch your chosen taps, swipes, Back, and Home actions.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• Overlay permission renders floating controls directly above your target app without collecting personal data.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
