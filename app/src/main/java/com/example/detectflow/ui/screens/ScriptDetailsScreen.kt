package com.example.detectflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.detectflow.data.local.ProfileEntity
import com.example.detectflow.data.local.ScriptVersionEntity
import com.example.detectflow.domain.model.AutomationScript
import com.example.detectflow.service.LaunchableApp
import com.example.detectflow.ui.theme.DetectFlowTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScriptDetailsScreen(
    script: AutomationScript?,
    profiles: List<ProfileEntity>,
    versions: List<ScriptVersionEntity>,
    installedApps: List<LaunchableApp>,
    confirmDelete: Boolean,
    onBack: () -> Unit,
    onUpdateScript: (AutomationScript) -> Unit,
    onPlayOverApp: (AutomationScript) -> Unit,
    onQuickRecord: (AutomationScript) -> Unit,
    onOpenTimeline: () -> Unit,
    onOpenAddAction: () -> Unit,
    onOpenTestOnce: (Int) -> Unit,
    onOpenVersionHistory: () -> Unit,
    onOpenCalibration: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    if (script == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Script Details") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Script not found.")
            }
        }
        return
    }

    var showEditDialog by remember { mutableStateOf(false) }
    var showTargetAppPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val linkedProfile = profiles.firstOrNull { it.id == script.profileId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(script.name, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Info")
                    }
                    IconButton(onClick = onDuplicate) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate")
                    }
                    IconButton(
                        onClick = {
                            if (confirmDelete) showDeleteConfirm = true else onDelete()
                        }
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(script.name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            script.description?.takeIf { it.isNotBlank() } ?: "No description provided.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Actions: ${script.actions.size}", fontWeight = FontWeight.SemiBold)
                            Text("History: ${versions.size} version(s)", color = MaterialTheme.colorScheme.secondary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Target App: ${script.targetAppName ?: linkedProfile?.targetAppName ?: "Ask / Manual Switch"}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                (script.targetPackageName ?: linkedProfile?.targetPackageName)?.takeIf { it.isNotBlank() }?.let { pkg ->
                                    Text(pkg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            TextButton(onClick = { showTargetAppPicker = true }) {
                                Text("Change App")
                            }
                        }
                    }
                }
            }

            // Primary Controls
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = { onPlayOverApp(script) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Play Over App")
                        }
                        FilledTonalButton(
                            onClick = { if (script.actions.isNotEmpty()) onOpenTestOnce(0) else onOpenAddAction() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (script.actions.isNotEmpty()) "Test Once" else "Add Action")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onOpenTimeline, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit Timeline")
                        }
                        OutlinedButton(onClick = { onQuickRecord(script) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.FiberManualRecord, contentDescription = null, tint = DetectFlowTokens.DarkError, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Quick Record")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onOpenVersionHistory, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Versions (${versions.size})")
                        }
                        OutlinedButton(onClick = onOpenCalibration, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Calibrate X/Y")
                        }
                    }
                }
            }

            // Preview of Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Action Sequence (${script.actions.size})", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onOpenAddAction) { Text("+ Add Action") }
                }
            }

            if (script.actions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("No actions yet", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Tap 'Play Over App' to add actions directly above your target app, or tap '+ Add Action' here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(script.actions.mapIndexed { idx, act -> idx to act }, key = { "${it.first}_${it.second.id}" }) { (index, action) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth().clickable { onOpenTimeline() }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${index + 1}. ${action.title}", fontWeight = FontWeight.Medium)
                                Text(
                                    "Delay: ${action.timing.delayBeforeMs}ms · ${if (action.enabled) "Enabled" else "Paused"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { onOpenTestOnce(index) }) {
                                Text("Test")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        var editName by remember { mutableStateOf(script.name) }
        var editDesc by remember { mutableStateOf(script.description.orEmpty()) }
        var nameErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Script Info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it; nameErr = null },
                        label = { Text("Script Name") },
                        isError = nameErr != null,
                        supportingText = nameErr?.let { { Text(it) } },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editDesc,
                        onValueChange = { editDesc = it },
                        label = { Text("Description") },
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val trimmed = editName.trim()
                    if (trimmed.isEmpty()) {
                        nameErr = "Script name cannot be empty."
                    } else {
                        onUpdateScript(script.copy(name = trimmed, description = editDesc.trim()))
                        showEditDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showTargetAppPicker) {
        var appFilter by remember { mutableStateOf("") }
        val filteredApps = remember(installedApps, appFilter) {
            val q = appFilter.trim().lowercase()
            if (q.isEmpty()) installedApps else installedApps.filter {
                it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
        AlertDialog(
            onDismissRequest = { showTargetAppPicker = false },
            title = { Text("Choose Target App") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = appFilter,
                        onValueChange = { appFilter = it },
                        placeholder = { Text("Search installed apps...") },
                        singleLine = true
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                        items(filteredApps) { app ->
                            ListItem(
                                headlineContent = { Text(app.label) },
                                supportingContent = { Text(app.packageName) },
                                modifier = Modifier.clickable {
                                    onUpdateScript(
                                        script.copy(
                                            targetPackageName = app.packageName,
                                            targetAppName = app.label
                                        )
                                    )
                                    showTargetAppPicker = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTargetAppPicker = false }) { Text("Close") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete '${script.name}'?") },
            text = { Text("This deletes the script and its version snapshots permanently.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
