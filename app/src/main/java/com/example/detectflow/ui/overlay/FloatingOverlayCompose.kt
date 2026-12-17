package com.example.detectflow.ui.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.detectflow.domain.model.*
import com.example.detectflow.service.FloatingPanelState
import com.example.detectflow.ui.theme.DetectFlowTokens

/**
 * Full Jetpack Compose UI rendered directly above target apps via WindowManager + ComposeView.
 * Provides Play/Pause, Stop, Settings, Add Action (all 14 types), Test Once, Quick Record, and Save.
 */
@Composable
fun FloatingOverlayRoot(
    script: AutomationScript?,
    panelState: FloatingPanelState,
    playback: PlaybackSnapshot,
    overlaySettings: OverlaySettings,
    quickRecordActive: Boolean,
    recordedCount: Int,
    pendingAction: AutomationAction?,
    lastTestResult: TestOnceResult?,
    onDragDelta: (Float, Float) -> Unit,
    onSetPanelState: (FloatingPanelState) -> Unit,
    onPlayOrPause: () -> Unit,
    onStop: () -> Unit,
    onSelectActionType: (ActionTypeOption) -> Unit,
    onConfirmPendingAction: () -> Unit,
    onCancelPendingAction: () -> Unit,
    onTestOnceLatest: () -> Unit,
    onToggleQuickRecord: () -> Unit,
    onUpdateOverlaySettings: (OverlaySettings) -> Unit,
    onUpdateScriptDelay: (Long) -> Unit,
    onSaveAndDone: () -> Unit
) {
    val containerColor = when (overlaySettings.themeMode) {
        OverlayThemeMode.HIGH_CONTRAST -> Color(0xFF05070E)
        OverlayThemeMode.DARK_GLASS -> DetectFlowTokens.DarkSurface
        OverlayThemeMode.FOLLOW_APP -> DetectFlowTokens.DarkCard
    }

    val panelWidth = when (overlaySettings.size) {
        OverlayPanelSize.SMALL -> 248.dp
        OverlayPanelSize.MEDIUM -> 304.dp
        OverlayPanelSize.LARGE -> 346.dp
    }

    Box(
        modifier = Modifier
            .alpha(overlaySettings.opacity.coerceIn(0.45f, 1.0f))
            .wrapContentSize()
    ) {
        when (panelState) {
            FloatingPanelState.COLLAPSED -> {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = containerColor,
                    border = BorderStroke(1.5.dp, DetectFlowTokens.DarkPrimary),
                    shadowElevation = 8.dp,
                    modifier = Modifier.pointerInput(overlaySettings.lockPosition) {
                        if (!overlaySettings.lockPosition) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                onDragDelta(dragAmount.x, dragAmount.y)
                            }
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { onSetPanelState(FloatingPanelState.EXPANDED) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.ExpandMore, contentDescription = "Expand", tint = DetectFlowTokens.DarkSecondary)
                        }
                        IconButton(
                            onClick = onPlayOrPause,
                            modifier = Modifier
                                .size(36.dp)
                                .background(DetectFlowTokens.DarkPrimary, CircleShape)
                        ) {
                            Icon(
                                if (playback.state == PlaybackState.RUNNING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = Color.White
                            )
                        }
                        if (playback.state == PlaybackState.RUNNING || overlaySettings.alwaysShowStopButton) {
                            IconButton(
                                onClick = onStop,
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(DetectFlowTokens.DarkError, CircleShape)
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = "Stop", tint = Color.White)
                            }
                        }
                    }
                }
            }

            else -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = containerColor,
                    border = BorderStroke(1.dp, DetectFlowTokens.DarkDivider),
                    shadowElevation = 12.dp,
                    modifier = Modifier.width(panelWidth)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Draggable Header Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(overlaySettings.lockPosition) {
                                    if (!overlaySettings.lockPosition) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            onDragDelta(dragAmount.x, dragAmount.y)
                                        }
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.DragIndicator,
                                    contentDescription = "Drag banner",
                                    tint = DetectFlowTokens.DarkTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (quickRecordActive) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .background(DetectFlowTokens.DarkError, CircleShape)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = script?.name ?: "Detect Flow",
                                        color = DetectFlowTokens.DarkTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (quickRecordActive) "REC ($recordedCount) · Tap screen"
                                        else "${script?.actions?.size ?: 0} steps · ${playback.statusMessage}",
                                        color = if (quickRecordActive) DetectFlowTokens.DarkError else DetectFlowTokens.DarkTextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { onSetPanelState(FloatingPanelState.COLLAPSED) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.ExpandLess, contentDescription = "Collapse", tint = DetectFlowTokens.DarkTextSecondary)
                                }
                                IconButton(
                                    onClick = onSaveAndDone,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = DetectFlowTokens.DarkTextSecondary)
                                }
                            }
                        }

                        // Primary Floating Control Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (overlaySettings.showPlayPauseButton) {
                                OverlayControlTile(
                                    icon = if (playback.state == PlaybackState.RUNNING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    label = if (playback.state == PlaybackState.RUNNING) "Pause" else "Play",
                                    tint = DetectFlowTokens.DarkSuccess,
                                    showLabel = overlaySettings.showLabels,
                                    modifier = Modifier.weight(1f),
                                    onClick = onPlayOrPause
                                )
                            }
                            if (overlaySettings.alwaysShowStopButton || playback.state == PlaybackState.RUNNING) {
                                OverlayControlTile(
                                    icon = Icons.Rounded.Stop,
                                    label = "Stop",
                                    tint = DetectFlowTokens.DarkError,
                                    showLabel = overlaySettings.showLabels,
                                    modifier = Modifier.weight(1f),
                                    onClick = onStop
                                )
                            }
                            if (overlaySettings.showAddActionButton) {
                                OverlayControlTile(
                                    icon = Icons.Rounded.Add,
                                    label = "Add",
                                    tint = DetectFlowTokens.DarkPrimary,
                                    showLabel = overlaySettings.showLabels,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onSetPanelState(
                                            if (panelState == FloatingPanelState.ADD_ACTION) FloatingPanelState.EXPANDED
                                            else FloatingPanelState.ADD_ACTION
                                        )
                                    }
                                )
                            }
                            if (overlaySettings.showSettingsButton) {
                                OverlayControlTile(
                                    icon = Icons.Rounded.Settings,
                                    label = "Settings",
                                    tint = DetectFlowTokens.DarkSecondary,
                                    showLabel = overlaySettings.showLabels,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onSetPanelState(
                                            if (panelState == FloatingPanelState.SETTINGS) FloatingPanelState.EXPANDED
                                            else FloatingPanelState.SETTINGS
                                        )
                                    }
                                )
                            }
                        }

                        // Secondary Row: Test Once, Quick Record, Save/Done
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (overlaySettings.showTestOnceButton) {
                                OverlayControlTile(
                                    icon = Icons.Rounded.Replay,
                                    label = "Test Once",
                                    tint = DetectFlowTokens.DarkWarning,
                                    showLabel = overlaySettings.showLabels,
                                    modifier = Modifier.weight(1f),
                                    onClick = onTestOnceLatest
                                )
                            }
                            OverlayControlTile(
                                icon = Icons.Rounded.FiberManualRecord,
                                label = if (quickRecordActive) "Stop Rec" else "Record",
                                tint = DetectFlowTokens.DarkError,
                                showLabel = overlaySettings.showLabels,
                                modifier = Modifier.weight(1f),
                                onClick = onToggleQuickRecord
                            )
                            if (overlaySettings.showSaveButton) {
                                OverlayControlTile(
                                    icon = Icons.Rounded.Done,
                                    label = "Save",
                                    tint = DetectFlowTokens.DarkSuccess,
                                    showLabel = overlaySettings.showLabels,
                                    modifier = Modifier.weight(1f),
                                    onClick = onSaveAndDone
                                )
                            }
                        }

                        // Pending captured coordinate confirmation bar
                        if (pendingAction != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DetectFlowTokens.DarkElevated,
                                border = BorderStroke(1.dp, DetectFlowTokens.DarkPrimary)
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Captured: ${pendingAction.title}",
                                        color = DetectFlowTokens.DarkTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = onConfirmPendingAction,
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(vertical = 6.dp)
                                        ) {
                                            Text("Save Action", fontSize = 12.sp)
                                        }
                                        OutlinedButton(
                                            onClick = onCancelPendingAction,
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(vertical = 6.dp)
                                        ) {
                                            Text("Discard", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }

                        // Test Once result feedback inside overlay
                        if (lastTestResult != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = DetectFlowTokens.DarkElevated
                            ) {
                                Text(
                                    text = "${if (lastTestResult.success) "OK" else "Failed"}: ${lastTestResult.message}",
                                    color = if (lastTestResult.success) DetectFlowTokens.DarkSuccess else DetectFlowTokens.DarkError,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }

                        // Over-App Add Action Drawer (All 14 Action Types directly over target app!)
                        if (panelState == FloatingPanelState.ADD_ACTION) {
                            HorizontalDivider(color = DetectFlowTokens.DarkDivider)
                            Text(
                                "Add Action over Target App (14 types)",
                                color = DetectFlowTokens.DarkTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(ActionTypeOption.entries) { option ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = DetectFlowTokens.DarkElevated,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectActionType(option) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    option.label,
                                                    color = DetectFlowTokens.DarkTextPrimary,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    option.description,
                                                    color = DetectFlowTokens.DarkTextSecondary,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(
                                                Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = DetectFlowTokens.DarkSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Over-App Quick Settings Panel (No need to leave target app!)
                        if (panelState == FloatingPanelState.SETTINGS) {
                            HorizontalDivider(color = DetectFlowTokens.DarkDivider)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Floating Panel & Timing Settings",
                                    color = DetectFlowTokens.DarkTextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Opacity: ${(overlaySettings.opacity * 100).toInt()}%",
                                    color = DetectFlowTokens.DarkTextPrimary,
                                    fontSize = 12.sp
                                )
                                Slider(
                                    value = overlaySettings.opacity,
                                    onValueChange = { onUpdateOverlaySettings(overlaySettings.copy(opacity = it)) },
                                    valueRange = 0.45f..1.0f
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Show button labels", color = DetectFlowTokens.DarkTextPrimary, fontSize = 12.sp)
                                    Switch(
                                        checked = overlaySettings.showLabels,
                                        onCheckedChange = { onUpdateOverlaySettings(overlaySettings.copy(showLabels = it)) }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Lock panel position", color = DetectFlowTokens.DarkTextPrimary, fontSize = 12.sp)
                                    Switch(
                                        checked = overlaySettings.lockPosition,
                                        onCheckedChange = { onUpdateOverlaySettings(overlaySettings.copy(lockPosition = it)) }
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(300L to "300ms", 600L to "600ms", 1200L to "1.2s").forEach { (ms, txt) ->
                                        OutlinedButton(
                                            onClick = { onUpdateScriptDelay(ms) },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(vertical = 4.dp)
                                        ) {
                                            Text("+$txt", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayControlTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = DetectFlowTokens.DarkElevated,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
            if (showLabel) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    color = DetectFlowTokens.DarkTextPrimary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
