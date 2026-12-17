package com.example.detectflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.detectflow.domain.model.*
import com.example.detectflow.service.LaunchableApp
import com.example.detectflow.ui.theme.DetectFlowTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisualTimelineScreen(
    script: AutomationScript?,
    confirmDelete: Boolean,
    onBack: () -> Unit,
    onAddActionAt: (Int) -> Unit,
    onEditAction: (Int) -> Unit,
    onDuplicateAction: (Int) -> Unit,
    onDeleteAction: (Int) -> Unit,
    onMoveAction: (Int, Int) -> Unit,
    onToggleEnabled: (Int) -> Unit,
    onTestOnce: (Int) -> Unit,
    onLaunchOverlay: (AutomationScript) -> Unit
) {
    if (script == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Visual Script Timeline") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { p ->
            Box(Modifier.fillMaxSize().padding(p), contentAlignment = Alignment.Center) {
                Text("Script not found.")
            }
        }
        return
    }

    var deleteIndexCandidate by remember { mutableStateOf<Int?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Timeline · ${script.name}", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { onLaunchOverlay(script) }) {
                        Text("Overlay")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onAddActionAt(-1) },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Action")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    "Execution flows top-to-bottom. Reorder, toggle, test once, or insert steps anywhere.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (script.actions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Timeline is empty", style = MaterialTheme.typography.titleMedium)
                            Button(onClick = { onAddActionAt(0) }) {
                                Text("Add First Action")
                            }
                        }
                    }
                }
            } else {
                items(script.actions.mapIndexed { i, act -> i to act }, key = { "${it.first}_${it.second.id}" }) { (idx, action) ->
                    TimelineActionCard(
                        index = idx,
                        total = script.actions.size,
                        action = action,
                        onToggle = { onToggleEnabled(idx) },
                        onMoveUp = { if (idx > 0) onMoveAction(idx, idx - 1) },
                        onMoveDown = { if (idx < script.actions.lastIndex) onMoveAction(idx, idx + 1) },
                        onEdit = { onEditAction(idx) },
                        onDuplicate = { onDuplicateAction(idx) },
                        onDelete = {
                            if (confirmDelete) deleteIndexCandidate = idx else onDeleteAction(idx)
                        },
                        onTestOnce = { onTestOnce(idx) }
                    )
                    // Insert Between Actions affordance
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { onAddActionAt(idx + 1) }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Insert action below step ${idx + 1}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    deleteIndexCandidate?.let { idx ->
        AlertDialog(
            onDismissRequest = { deleteIndexCandidate = null },
            title = { Text("Delete Step ${idx + 1}?") },
            text = { Text("Remove this action from the timeline?") },
            confirmButton = {
                Button(
                    onClick = {
                        deleteIndexCandidate = null
                        onDeleteAction(idx)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteIndexCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TimelineActionCard(
    index: Int,
    total: Int,
    action: AutomationAction,
    onToggle: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onTestOnce: () -> Unit
) {
    val confidenceText = when (action) {
        is AutomationAction.ImageDetectionAction -> " · Conf ${(action.threshold * 100).toInt()}%"
        is AutomationAction.TextDetectionAction -> " · OCR ${(action.threshold * 100).toInt()}%"
        is AutomationAction.ConditionAction -> " · Min ${(action.minConfidence * 100).toInt()}%"
        else -> ""
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (action.enabled) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (action.enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        iconForAction(action),
                        contentDescription = null,
                        tint = if (action.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column {
                        Text("${index + 1}. ${action.title}", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Wait ${action.timing.delayBeforeMs}ms$confidenceText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(checked = action.enabled, onCheckedChange = { onToggle() })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onMoveUp, enabled = index > 0, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onMoveDown, enabled = index < total - 1, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDuplicate, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = onTestOnce, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("Test Once", style = MaterialTheme.typography.bodySmall)
                    }
                    FilledTonalButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("Edit", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddActionScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onSelectAction: (AutomationAction) -> Unit
) {
    var categoryFilter by remember { mutableStateOf("All") }
    val categories = listOf("All", "Touch", "Vision", "System", "Flow")
    val options = remember(categoryFilter) {
        if (categoryFilter == "All") ActionTypeOption.entries
        else ActionTypeOption.entries.filter { it.category == categoryFilter }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Action (14 Types)") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = cat },
                        label = { Text(cat) }
                    )
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(options, key = { it.key }) { opt ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth().clickable {
                            onSelectAction(createDefaultAction(opt, settings))
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(iconForOption(opt), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(opt.label, style = MaterialTheme.typography.titleMedium)
                                Text(opt.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(opt.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionEditorScreen(
    action: AutomationAction?,
    installedApps: List<LaunchableApp>,
    onBack: () -> Unit,
    onCalibrateCoordinate: () -> Unit,
    onTestOnce: () -> Unit,
    onSave: (AutomationAction) -> Unit
) {
    if (action == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Edit Action") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { p ->
            Box(Modifier.fillMaxSize().padding(p), contentAlignment = Alignment.Center) {
                Text("Action not found.")
            }
        }
        return
    }

    var title by remember(action.id) { mutableStateOf(action.title) }
    var delayBeforeText by remember(action.id) { mutableStateOf(action.timing.delayBeforeMs.toString()) }
    var delayAfterText by remember(action.id) { mutableStateOf(action.timing.delayAfterMs.toString()) }

    // Type-specific editable states
    var pointX by remember(action.id) { mutableStateOf(extractPoint(action)?.x ?: 0.5f) }
    var pointY by remember(action.id) { mutableStateOf(extractPoint(action)?.y ?: 0.5f) }
    var durationText by remember(action.id) { mutableStateOf(extractDuration(action).toString()) }
    var threshold by remember(action.id) {
        mutableStateOf(
            when (action) {
                is AutomationAction.ImageDetectionAction -> action.threshold
                is AutomationAction.TextDetectionAction -> action.threshold
                is AutomationAction.ConditionAction -> action.minConfidence
                else -> 0.85f
            }
        )
    }
    var ocrText by remember(action.id) {
        mutableStateOf((action as? AutomationAction.TextDetectionAction)?.targetText ?: "Confirm")
    }
    var textMode by remember(action.id) {
        mutableStateOf((action as? AutomationAction.TextDetectionAction)?.matchMode ?: TextDetectionMatchMode.CASE_INSENSITIVE)
    }
    var loopIterationsText by remember(action.id) {
        mutableStateOf(((action as? AutomationAction.LoopAction)?.iterations ?: 3).toString())
    }
    var selectedPkg by remember(action.id) {
        mutableStateOf((action as? AutomationAction.OpenAppAction)?.packageName ?: "")
    }
    var selectedAppName by remember(action.id) {
        mutableStateOf((action as? AutomationAction.OpenAppAction)?.appLabel ?: "Select App")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configure ${action.title}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = onTestOnce) { Text("Test Once") }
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
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Action Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = delayBeforeText,
                    onValueChange = { delayBeforeText = it.filter(Char::isDigit) },
                    label = { Text("Delay Before (ms)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = delayAfterText,
                    onValueChange = { delayAfterText = it.filter(Char::isDigit) },
                    label = { Text("Delay After (ms)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (extractPoint(action) != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Screen Coordinate", fontWeight = FontWeight.SemiBold)
                        Text("X = ${(pointX * 100).toInt()}% (${"%.3f".format(pointX)}) · Y = ${(pointY * 100).toInt()}% (${"%.3f".format(pointY)})")
                        Text("X Coordinate")
                        Slider(value = pointX, onValueChange = { pointX = it }, valueRange = 0.02f..0.98f)
                        Text("Y Coordinate")
                        Slider(value = pointY, onValueChange = { pointY = it }, valueRange = 0.02f..0.98f)
                        OutlinedButton(onClick = onCalibrateCoordinate, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Open Visual Calibration Pad")
                        }
                    }
                }
            }

            when (action) {
                is AutomationAction.WaitAction,
                is AutomationAction.TapAction,
                is AutomationAction.LongPressAction,
                is AutomationAction.SwipeAction,
                is AutomationAction.DragAction -> {
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter(Char::isDigit) },
                        label = { Text("Duration (ms)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is AutomationAction.ImageDetectionAction -> {
                    Text("Match Confidence: ${(threshold * 100).toInt()}%", fontWeight = FontWeight.SemiBold)
                    Slider(value = threshold, onValueChange = { threshold = it }, valueRange = 0.50f..0.99f)
                }
                is AutomationAction.TextDetectionAction -> {
                    OutlinedTextField(
                        value = ocrText,
                        onValueChange = { ocrText = it },
                        label = { Text("Target Text to Match") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Text Match Mode", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextDetectionMatchMode.entries.forEach { mode ->
                            FilterChip(
                                selected = textMode == mode,
                                onClick = { textMode = mode },
                                label = { Text(mode.name.replace("_", " ")) }
                            )
                        }
                    }
                    Text("Confidence Threshold: ${(threshold * 100).toInt()}%")
                    Slider(value = threshold, onValueChange = { threshold = it }, valueRange = 0.50f..0.99f)
                }
                is AutomationAction.LoopAction -> {
                    OutlinedTextField(
                        value = loopIterationsText,
                        onValueChange = { loopIterationsText = it.filter(Char::isDigit) },
                        label = { Text("Repeat Iterations") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is AutomationAction.ConditionAction -> {
                    Text("Minimum Previous Confidence: ${(threshold * 100).toInt()}%")
                    Slider(value = threshold, onValueChange = { threshold = it }, valueRange = 0.50f..0.99f)
                }
                is AutomationAction.OpenAppAction -> {
                    Text("Selected App: $selectedAppName", fontWeight = FontWeight.SemiBold)
                    installedApps.take(12).forEach { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedPkg = app.packageName
                                    selectedAppName = app.label
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedPkg == app.packageName, onClick = {
                                selectedPkg = app.packageName
                                selectedAppName = app.label
                            })
                            Spacer(Modifier.width(6.dp))
                            Text(app.label)
                        }
                    }
                }
                else -> Unit
            }

            Button(
                onClick = {
                    val timing = action.timing.copy(
                        delayBeforeMs = delayBeforeText.toLongOrNull() ?: action.timing.delayBeforeMs,
                        delayAfterMs = delayAfterText.toLongOrNull() ?: action.timing.delayAfterMs
                    )
                    val safeTitle = title.trim().ifEmpty { action.title }
                    val dur = durationText.toLongOrNull()?.coerceAtLeast(30L) ?: extractDuration(action)
                    val pt = NormalizedPoint(pointX, pointY)

                    val saved = when (action) {
                        is AutomationAction.TapAction -> action.copy(title = safeTitle, timing = timing, point = pt, durationMs = dur)
                        is AutomationAction.LongPressAction -> action.copy(title = safeTitle, timing = timing, point = pt, durationMs = dur)
                        is AutomationAction.DoubleTapAction -> action.copy(title = safeTitle, timing = timing, point = pt)
                        is AutomationAction.CoordinateTapAction -> action.copy(title = safeTitle, timing = timing, point = pt, durationMs = dur)
                        is AutomationAction.SwipeAction -> action.copy(title = safeTitle, timing = timing, start = pt, durationMs = dur)
                        is AutomationAction.DragAction -> action.copy(title = safeTitle, timing = timing, start = pt, durationMs = dur)
                        is AutomationAction.WaitAction -> action.copy(title = safeTitle, timing = timing, durationMs = dur)
                        is AutomationAction.ImageDetectionAction -> action.copy(title = safeTitle, timing = timing, threshold = threshold)
                        is AutomationAction.TextDetectionAction -> action.copy(
                            title = safeTitle,
                            timing = timing,
                            targetText = ocrText.trim(),
                            matchMode = textMode,
                            threshold = threshold
                        )
                        is AutomationAction.LoopAction -> action.copy(
                            title = safeTitle,
                            timing = timing,
                            iterations = (loopIterationsText.toIntOrNull() ?: 3).coerceIn(1, 500)
                        )
                        is AutomationAction.ConditionAction -> action.copy(title = safeTitle, timing = timing, minConfidence = threshold)
                        is AutomationAction.OpenAppAction -> action.copy(
                            title = safeTitle,
                            timing = timing,
                            packageName = selectedPkg,
                            appLabel = selectedAppName
                        )
                        is AutomationAction.GlobalBackAction -> action.copy(title = safeTitle, timing = timing)
                        is AutomationAction.GlobalHomeAction -> action.copy(title = safeTitle, timing = timing)
                        is AutomationAction.PinchAction -> action.copy(title = safeTitle, timing = timing, center = pt, durationMs = dur)
                    }
                    onSave(saved)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Action Changes")
            }
        }
    }
}

private fun createDefaultAction(option: ActionTypeOption, settings: AppSettings): AutomationAction {
    val id = "act_${System.currentTimeMillis()}"
    val timing = TimingConfig(delayBeforeMs = settings.defaultDelayMs)
    return when (option) {
        ActionTypeOption.TAP -> AutomationAction.TapAction(id = id, timing = timing)
        ActionTypeOption.LONG_PRESS -> AutomationAction.LongPressAction(id = id, timing = timing, durationMs = settings.defaultLongPressDurationMs)
        ActionTypeOption.DOUBLE_TAP -> AutomationAction.DoubleTapAction(id = id, timing = timing)
        ActionTypeOption.SWIPE -> AutomationAction.SwipeAction(id = id, timing = timing, durationMs = settings.defaultSwipeDurationMs)
        ActionTypeOption.DRAG -> AutomationAction.DragAction(id = id, timing = timing)
        ActionTypeOption.WAIT -> AutomationAction.WaitAction(id = id, timing = timing, durationMs = 1000L)
        ActionTypeOption.IMAGE_DETECTION -> AutomationAction.ImageDetectionAction(
            id = id,
            timing = timing,
            threshold = settings.detectionSettings.matchConfidence,
            grayscale = settings.detectionSettings.grayscaleImageMatch,
            pollingIntervalMs = settings.batteryMode.pollingMs,
            timeoutMs = settings.detectionSettings.timeoutMs
        )
        ActionTypeOption.TEXT_DETECTION -> AutomationAction.TextDetectionAction(
            id = id,
            timing = timing,
            matchMode = settings.detectionSettings.textMatchMode,
            threshold = settings.detectionSettings.matchConfidence,
            timeoutMs = settings.detectionSettings.timeoutMs
        )
        ActionTypeOption.COORDINATE_TAP -> AutomationAction.CoordinateTapAction(id = id, timing = timing)
        ActionTypeOption.BACK -> AutomationAction.GlobalBackAction(id = id, timing = timing)
        ActionTypeOption.HOME -> AutomationAction.GlobalHomeAction(id = id, timing = timing)
        ActionTypeOption.OPEN_APP -> AutomationAction.OpenAppAction(id = id, timing = timing)
        ActionTypeOption.REPEAT -> AutomationAction.LoopAction(id = id, timing = timing, iterations = 3)
        ActionTypeOption.CONDITIONAL -> AutomationAction.ConditionAction(id = id, timing = timing)
    }
}

private fun extractPoint(action: AutomationAction): NormalizedPoint? = when (action) {
    is AutomationAction.TapAction -> action.point
    is AutomationAction.LongPressAction -> action.point
    is AutomationAction.DoubleTapAction -> action.point
    is AutomationAction.CoordinateTapAction -> action.point
    is AutomationAction.SwipeAction -> action.start
    is AutomationAction.DragAction -> action.start
    is AutomationAction.PinchAction -> action.center
    else -> null
}

private fun extractDuration(action: AutomationAction): Long = when (action) {
    is AutomationAction.TapAction -> action.durationMs
    is AutomationAction.LongPressAction -> action.durationMs
    is AutomationAction.CoordinateTapAction -> action.durationMs
    is AutomationAction.SwipeAction -> action.durationMs
    is AutomationAction.DragAction -> action.durationMs
    is AutomationAction.WaitAction -> action.durationMs
    is AutomationAction.PinchAction -> action.durationMs
    else -> 300L
}

private fun iconForAction(action: AutomationAction): ImageVector = when (action) {
    is AutomationAction.TapAction, is AutomationAction.CoordinateTapAction -> Icons.Rounded.TouchApp
    is AutomationAction.LongPressAction, is AutomationAction.DoubleTapAction -> Icons.Rounded.TouchApp
    is AutomationAction.SwipeAction, is AutomationAction.DragAction, is AutomationAction.PinchAction -> Icons.Rounded.SwipeUp
    is AutomationAction.WaitAction -> Icons.Rounded.Timer
    is AutomationAction.ImageDetectionAction -> Icons.Rounded.ImageSearch
    is AutomationAction.TextDetectionAction -> Icons.Rounded.TextFields
    is AutomationAction.GlobalBackAction -> Icons.AutoMirrored.Rounded.ArrowBack
    is AutomationAction.GlobalHomeAction -> Icons.Rounded.Home
    is AutomationAction.OpenAppAction -> Icons.Rounded.Apps
    is AutomationAction.LoopAction -> Icons.Rounded.Repeat
    is AutomationAction.ConditionAction -> Icons.Rounded.Tune
}

private fun iconForOption(opt: ActionTypeOption): ImageVector = when (opt) {
    ActionTypeOption.TAP, ActionTypeOption.LONG_PRESS, ActionTypeOption.DOUBLE_TAP, ActionTypeOption.COORDINATE_TAP -> Icons.Rounded.TouchApp
    ActionTypeOption.SWIPE, ActionTypeOption.DRAG -> Icons.Rounded.SwipeUp
    ActionTypeOption.WAIT -> Icons.Rounded.Timer
    ActionTypeOption.IMAGE_DETECTION -> Icons.Rounded.ImageSearch
    ActionTypeOption.TEXT_DETECTION -> Icons.Rounded.TextFields
    ActionTypeOption.BACK -> Icons.AutoMirrored.Rounded.ArrowBack
    ActionTypeOption.HOME -> Icons.Rounded.Home
    ActionTypeOption.OPEN_APP -> Icons.Rounded.Apps
    ActionTypeOption.REPEAT -> Icons.Rounded.Repeat
    ActionTypeOption.CONDITIONAL -> Icons.Rounded.Tune
}
