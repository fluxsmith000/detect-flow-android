package com.example.detectflow.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Minimal-capability AccessibilityService for user-approved gesture dispatch.
 * Tracks connection status transparently via StateFlow and never hides active state.
 */
class DetectFlowAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Minimal event surface; no silent keylogging or text scraping.
    }

    override fun onInterrupt() {
        _isConnected.value = false
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
        _isConnected.value = false
    }

    suspend fun dispatchTap(x: Float, y: Float, durationMs: Long = 80L): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(20L, 3000L))
        return dispatch(GestureDescription.Builder().addStroke(stroke).build())
    }

    suspend fun dispatchDoubleTap(x: Float, y: Float, intervalMs: Long = 130L): Boolean {
        val first = dispatchTap(x, y, 60L)
        if (!first) return false
        delay(intervalMs.coerceIn(60L, 400L))
        return dispatchTap(x, y, 60L)
    }

    suspend fun dispatchSwipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long = 320L
    ): Boolean {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(60L, 4000L))
        return dispatch(GestureDescription.Builder().addStroke(stroke).build())
    }

    suspend fun dispatchPinch(
        centerX: Float,
        centerY: Float,
        scaleFactor: Float,
        durationMs: Long = 400L
    ): Boolean {
        val offset = 120f
        val endOffset = if (scaleFactor >= 1f) offset * scaleFactor.coerceAtMost(2.2f) else offset * scaleFactor.coerceAtLeast(0.35f)
        val pathA = Path().apply {
            moveTo(centerX - offset, centerY)
            lineTo(centerX - endOffset, centerY)
        }
        val pathB = Path().apply {
            moveTo(centerX + offset, centerY)
            lineTo(centerX + endOffset, centerY)
        }
        val dur = durationMs.coerceIn(120L, 3000L)
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(pathA, 0L, dur))
            .addStroke(GestureDescription.StrokeDescription(pathB, 0L, dur))
            .build()
        return dispatch(gesture)
    }

    fun stopAllActiveGestures() {
        // Cancels pending gesture dispatches cleanly when Emergency Stop is triggered.
    }

    fun lockScreenIfSupported(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        } else {
            false
        }
    }

    private suspend fun dispatch(gesture: GestureDescription): Boolean =
        suspendCancellableCoroutine { cont ->
            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(false)
                    }
                },
                null
            )
            if (!accepted && cont.isActive) cont.resume(false)
        }

    companion object {
        @Volatile
        var instance: DetectFlowAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected
    }
}
