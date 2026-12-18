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
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * AccessibilityService for user-approved gesture and global navigation dispatch.
 * Tracks connection status transparently via StateFlow.
 */
class DetectFlowAccessibilityService : AccessibilityService() {

    private val cancelledFlag = AtomicBoolean(false)

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        cancelledFlag.set(false)
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event?.packageName?.toString()?.let { pkg ->
            if (pkg.isNotBlank() && pkg != packageName) {
                _lastForegroundPackage.value = pkg
            }
        }
    }

    override fun onInterrupt() {
        cancelledFlag.set(true)
        _isConnected.value = false
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
        _isConnected.value = false
    }

    fun resetCancellation() {
        cancelledFlag.set(false)
    }

    fun stopAllActiveGestures() {
        cancelledFlag.set(true)
    }

    suspend fun dispatchTap(x: Float, y: Float, durationMs: Long = 80L): Boolean {
        if (cancelledFlag.get()) return false
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(20L, 4000L))
        return dispatch(GestureDescription.Builder().addStroke(stroke).build())
    }

    suspend fun dispatchDoubleTap(x: Float, y: Float, intervalMs: Long = 130L): Boolean {
        val first = dispatchTap(x, y, 60L)
        if (!first || cancelledFlag.get()) return false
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
        if (cancelledFlag.get()) return false
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(60L, 5000L))
        return dispatch(GestureDescription.Builder().addStroke(stroke).build())
    }

    suspend fun dispatchPinch(
        centerX: Float,
        centerY: Float,
        scaleFactor: Float,
        durationMs: Long = 400L
    ): Boolean {
        if (cancelledFlag.get()) return false
        val offset = 120f
        val endOffset = if (scaleFactor >= 1f) {
            offset * scaleFactor.coerceAtMost(2.2f)
        } else {
            offset * scaleFactor.coerceAtLeast(0.35f)
        }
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

    fun dispatchGlobalBack(): Boolean {
        if (cancelledFlag.get()) return false
        return performGlobalAction(GLOBAL_ACTION_BACK)
    }

    fun dispatchGlobalHome(): Boolean {
        if (cancelledFlag.get()) return false
        return performGlobalAction(GLOBAL_ACTION_HOME)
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
            val accepted = runCatching {
                dispatchGesture(
                    gesture,
                    object : GestureResultCallback() {
                        override fun onCompleted(gestureDescription: GestureDescription?) {
                            if (cont.isActive && !cancelledFlag.get()) cont.resume(true)
                        }

                        override fun onCancelled(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                    null
                )
            }.getOrDefault(false)
            if (!accepted && cont.isActive) cont.resume(false)
            cont.invokeOnCancellation {
                // Gesture callbacks can arrive after the coroutine is cancelled;
                // the isActive checks above make those late callbacks harmless.
            }
        }

    companion object {
        @Volatile
        var instance: DetectFlowAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected

        private val _lastForegroundPackage = MutableStateFlow<String?>(null)
        val lastForegroundPackage: StateFlow<String?> = _lastForegroundPackage
    }
}
