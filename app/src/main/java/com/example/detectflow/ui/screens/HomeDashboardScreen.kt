package com.example.detectflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.detectflow.R
import com.example.detectflow.data.local.ProfileEntity
import com.example.detectflow.domain.model.AutomationScript
import com.example.detectflow.domain.model.AppSettings
import com.example.detectflow.ui.theme.DetectFlowTokens

@Composable
fun HomeDashboardScreen(
    scripts: List<AutomationScript>,
    profiles: List<ProfileEntity>,
    settings: AppSettings,
    installedVersionLabel: String,
    overlayGranted: Boolean,
    accessibilityConnected: Boolean,
    checkingUpdates: Boolean,
    updateStatusMessage: String?,
    onCreateScript: () -> Unit,
    onOpenScriptDetails: (String) -> Unit,
    onPlayScript: (AutomationScript) -> Unit,
    onQuickRecord: (AutomationScript) -> Unit,
    onDuplicateScript: (String) -> Unit,
    onDeleteScript: (AutomationScript) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onCheckUpdates: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var deleteCandidate by remember { mutableStateOf<AutomationScript?>(null) }

    val activeProfile = profiles.firstOrNull { it.id == settings.activeProfileId }
    val filtered = remember(scripts, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) scripts else scripts.filter {
            it.name.lowercase().contains(q) || (it.description?.lowercase()?.contains(q) == true)
        }
    }
    val recentScripts = remember(scripts) { scripts.sortedByDescending { it.updatedAt }.take(4) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Version + Settings Shortcut
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_detectflow_logo),
                        contentDescription = "Detect Flow",
                        modifier = Modifier.size(42.dp)
                    )
                    Column {
                        Text(
                            text = "Detect Flow",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$installedVersionLabel · ${settings.batteryMode.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                }
            }
        }

        // Update Status Banner
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Updates & Release Channel (${settings.releaseChannel})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = updateStatusMessage ?: "Latest checked: ${settings.latestCheckedVersionName ?: installedVersionLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onCheckUpdates,
                        enabled = !checkingUpdates
                    ) {
                        Text(if (checkingUpdates) "Checking..." else "Check Updates")
                    }
                }
            }
        }

        // Quick Actions Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Quick Actions", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onCreateScript,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Script", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenProfiles,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(activeProfile?.name ?: "Profiles", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenOverlaySettings,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Overlay Config", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            if (!overlayGranted) onRequestOverlayPermission()
                            else if (!accessibilityConnected) onOpenAccessibilitySettings()
                            else scripts.firstOrNull()?.let(onQuickRecord) ?: onCreateScript()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (overlayGranted && accessibilityConnected) Icons.Rounded.FiberManualRecord else Icons.Rounded.Security,
                            contentDescription = null,
                            tint = if (overlayGranted && accessibilityConnected) DetectFlowTokens.DarkError else DetectFlowTokens.DarkWarning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                !overlayGranted -> "Allow Overlay"
                                !accessibilityConnected -> "Enable Service"
                                else -> "Quick Record"
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Recent Scripts Horizontal Carousel
        if (recentScripts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Recent Scripts", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(recentScripts, key = { "recent_${it.id}" }) { script ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .width(210.dp)
                                    .clickable { onOpenScriptDetails(script.id) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        script.name,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${script.actions.size} actions · ${script.batteryMode.name.lowercase()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FilledTonalButton(
                                        onClick = { onPlayScript(script) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Play Over App")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Search Bar & Scripts Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("My Scripts (${scripts.size})", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search scripts...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("No scripts found", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Create a script with just a name and add actions directly over your target app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onCreateScript) {
                            Text("Create New Script")
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { script ->
                ScriptDashboardCard(
                    script = script,
                    compact = settings.compactCards,
                    onClick = { onOpenScriptDetails(script.id) },
                    onPlay = { onPlayScript(script) },
                    onDuplicate = { onDuplicateScript(script.id) },
                    onDelete = {
                        if (settings.safeMode.confirmBeforeDestructiveActions) {
                            deleteCandidate = script
                        } else {
                            onDeleteScript(script)
                        }
                    }
                )
            }
        }
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete Script?") },
            text = { Text("Delete '${target.name}' and its saved snapshots? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        deleteCandidate = null
                        onDeleteScript(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ScriptDashboardCard(
    script: AutomationScript,
    compact: Boolean,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(script.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        script.description?.takeIf { it.isNotBlank() } ?: "Configure live over target app",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(onClick = onPlay) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Play")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${script.actions.size} action(s) · ${script.targetAppName ?: "Any Target App"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row {
                    IconButton(onClick = onDuplicate, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
