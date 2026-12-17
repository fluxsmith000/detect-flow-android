package com.example.detectflow.ui.screens

import androidx.compose.foundation.BorderStroke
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
import com.example.detectflow.data.local.ScriptVersionEntity
import com.example.detectflow.domain.model.*
import com.example.detectflow.ui.theme.DetectFlowTokens
import com.example.detectflow.ui.theme.formatTimestamp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestOnceScreen(
    script: AutomationScript?,
    actionIndex: Int,
    lastResult: TestOnceResult?,
    accessibilityConnected: Boolean,
    onBack: () -> Unit,
    onRunTestOnce: (AutomationAction) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onSaveResultToAction: (AutomationAction) -> Unit
) {
    val action = script?.actions?.getOrNull(actionIndex)

    LaunchedEffect(action?.id) {
        if (action != null && (lastResult == null || lastResult.actionId != action.id)) {
            onRunTestOnce(action)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Test Once") },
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (action == null) {
                Text("Action not found for Test Once.")
                return@Column
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Testing Step ${actionIndex + 1} Only", style = MaterialTheme.typography.titleMedium)
                    Text(action.title, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Accessibility Service: ${if (accessibilityConnected) "Connected" else "Disconnected"}",
                        color = if (accessibilityConnected) DetectFlowTokens.DarkSuccess else DetectFlowTokens.DarkWarning,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!accessibilityConnected) {
                        OutlinedButton(onClick = onOpenAccessibilitySettings) {
                            Text("Enable Accessibility Service")
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.5.dp,
                    when {
                        lastResult == null -> MaterialTheme.colorScheme.outline
                        lastResult.success -> DetectFlowTokens.DarkSuccess
                        else -> DetectFlowTokens.DarkError
                    }
                )
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            when {
                                lastResult == null -> Icons.Rounded.Replay
                                lastResult.success -> Icons.Rounded.CheckCircle
                                else -> Icons.Rounded.ErrorOutline
                            },
                            contentDescription = null,
                            tint = when {
                                lastResult == null -> MaterialTheme.colorScheme.secondary
                                lastResult.success -> DetectFlowTokens.DarkSuccess
                                else -> DetectFlowTokens.DarkError
                            }
                        )
                        Text(
                            when {
                                lastResult == null -> "Running single action check..."
                                lastResult.success -> "Success (${lastResult.elapsedMs}ms)"
                                else -> "Action Failed (${lastResult.elapsedMs}ms)"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    lastResult?.let { res ->
                        Text(res.message)
                        res.detectedPoint?.let { pt ->
                            Text(
                                "Detected coordinates: X=${"%.3f".format(pt.x)}, Y=${"%.3f".format(pt.y)}",
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        res.matchedText?.let { txt ->
                            Text(
                                "Matched text: \"$txt\"",
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        res.confidence?.let { conf ->
                            Text(
                                "Confidence: ${(conf * 100).toInt()}%",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onRunTestOnce(action) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry Action")
                }
                Button(
                    onClick = {
                        val updated = when {
                            lastResult?.detectedPoint != null && action is AutomationAction.TapAction ->
                                action.copy(point = lastResult.detectedPoint)
                            lastResult?.confidence != null && action is AutomationAction.ImageDetectionAction ->
                                action.copy(threshold = lastResult.confidence.coerceIn(0.50f, 0.99f))
                            else -> action
                        }
                        onSaveResultToAction(updated)
                    },
                    enabled = lastResult?.success == true,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Result")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionHistoryScreen(
    script: AutomationScript?,
    versions: List<ScriptVersionEntity>,
    onBack: () -> Unit,
    onRestoreVersion: (ScriptVersionEntity) -> Unit,
    onDuplicateOldVersion: (ScriptVersionEntity) -> Unit
) {
    var restoreConfirmCandidate by remember { mutableStateOf<ScriptVersionEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Version History · ${script?.name ?: ""}", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (versions.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("No saved versions yet for this script.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(versions, key = { it.id }) { ver ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Version v${ver.versionNumber}", style = MaterialTheme.typography.titleMedium)
                                Text("${ver.actionCount} steps", color = MaterialTheme.colorScheme.secondary)
                            }
                            Text(ver.summary, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Saved: ${formatTimestamp(ver.savedAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { restoreConfirmCandidate = ver }) {
                                    Text("Restore")
                                }
                                OutlinedButton(onClick = { onDuplicateOldVersion(ver) }) {
                                    Text("Duplicate Old Version")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    restoreConfirmCandidate?.let { ver ->
        AlertDialog(
            onDismissRequest = { restoreConfirmCandidate = null },
            title = { Text("Restore v${ver.versionNumber}?") },
            text = { Text("Restore script steps from ${formatTimestamp(ver.savedAt)}? A new snapshot will be saved automatically.") },
            confirmButton = {
                Button(onClick = {
                    restoreConfirmCandidate = null
                    onRestoreVersion(ver)
                }) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { restoreConfirmCandidate = null }) { Text("Cancel") }
            }
        )
    }
}
