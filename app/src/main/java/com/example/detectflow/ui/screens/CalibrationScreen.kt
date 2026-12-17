package com.example.detectflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.detectflow.domain.calibration.ActionCalibrator
import com.example.detectflow.domain.model.CalibrationPoint
import com.example.detectflow.domain.model.NormalizedPoint
import com.example.detectflow.ui.theme.DetectFlowTokens

/**
 * Interactive Coordinate Calibration Screen:
 * Lets the user tap/drag to select X/Y, inspects live px + normalized coordinates,
 * and saves calibrated coordinates directly to the script or global calibration preset.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(
    calibrationPoint: CalibrationPoint,
    hasTargetAction: Boolean,
    onBack: () -> Unit,
    onUpdatePoint: (NormalizedPoint) -> Unit,
    onSaveCalibration: (NormalizedPoint) -> Unit
) {
    val context = LocalContext.current
    val dm = context.resources.displayMetrics
    var selected by remember(calibrationPoint) {
        mutableStateOf(NormalizedPoint(calibrationPoint.xNorm, calibrationPoint.yNorm))
    }
    val pixelPair = remember(selected) {
        ActionCalibrator.toPixelPoint(selected, dm.widthPixels, dm.heightPixels)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Coordinate Calibration") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val reset = NormalizedPoint(0.5f, 0.5f)
                        selected = reset
                        onUpdatePoint(reset)
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Recalibrate")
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
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Live Coordinate: ${pixelPair.first}px, ${pixelPair.second}px",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Normalized: X = ${"%.3f".format(selected.x)} · Y = ${"%.3f".format(selected.y)} (${dm.widthPixels}x${dm.heightPixels})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // Interactive Calibration Canvas
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = DetectFlowTokens.DarkBackground,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val next = ActionCalibrator.fromPixelPoint(
                                    offset.x, offset.y, size.width, size.height
                                )
                                selected = next
                                onUpdatePoint(next)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val next = ActionCalibrator.fromPixelPoint(
                                    change.position.x, change.position.y, size.width, size.height
                                )
                                selected = next
                                onUpdatePoint(next)
                            }
                        }
                ) {
                    val gridColor = Color(0xFF26324A)
                    for (i in 1..3) {
                        val gx = size.width * (i / 4f)
                        val gy = size.height * (i / 4f)
                        drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1.5f)
                        drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.5f)
                    }
                    val cx = selected.x * size.width
                    val cy = selected.y * size.height
                    drawLine(DetectFlowTokens.DarkSecondary.copy(alpha = 0.45f), Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 2f)
                    drawLine(DetectFlowTokens.DarkSecondary.copy(alpha = 0.45f), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2f)
                    drawCircle(
                        color = DetectFlowTokens.DarkPrimary,
                        radius = 28f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 4f)
                    )
                    drawCircle(
                        color = DetectFlowTokens.DarkSecondary,
                        radius = 8f,
                        center = Offset(cx, cy)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val center = NormalizedPoint(0.5f, 0.5f)
                        selected = center
                        onUpdatePoint(center)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Recalibrate")
                }
                Button(
                    onClick = { onSaveCalibration(selected) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (hasTargetAction) "Save to Action" else "Save Coordinate")
                }
            }
        }
    }
}
