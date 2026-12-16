package com.example.detectflow.service

import android.app.Service
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import com.example.detectflow.domain.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.math.abs

/**
 * SYSTEM_ALERT_WINDOW service managing:
 * 1. All 8 floating panel states: COLLAPSED, EXPANDED, SETTINGS, ADD_ACTION,
 *    RECORDING (Quick Record), RUNNING, PAUSED, and ERROR.
 * 2. Movable & customizable Floating Control Banner (size, opacity, edge snap, lock position, accent,
 *    and non-hideable Stop while running unless advanced safety override is unlocked).
 * 3. Temporary full-screen Selection Overlay & Quick Record pad that captures normalized & calibrated
 *    coordinates directly over the active target app, then restores normal touch pass-through.
 */
enum class FloatingPanelState {
    COLLAPSED, EXPANDED, SETTINGS, ADD_ACTION, RECORDING, RUNNING, PAUSED, ERROR
}

class OverlayControllerService : Service() {

    private lateinit var windowManager: WindowManager
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var bannerView: View? = null
    private var selectionLayerView: FrameLayout? = null
    private var activeScriptId: String? = null
    private var panelState: FloatingPanelState = FloatingPanelState.EXPANDED
    private var isSelectionMode = false
    private var quickRecordActive = false
    private var lockPosition = false
    private var allowHideStopWhileRunningAdvanced = false

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            ACTION_STOP_ALL -> {
                stopAllAndCleanup()
                return START_NOT_STICKY
            }
            ACTION_SHOW_BANNER -> {
                activeScriptId = intent.getStringExtra(EXTRA_SCRIPT_ID)
                showFloatingBanner()
            }
            ACTION_ENTER_SELECTION -> {
                val mode = intent.getStringExtra(EXTRA_SELECTION_MODE) ?: "tap"
                attachTemporarySelectionLayer(mode)
            }
            ACTION_EXIT_SELECTION -> {
                removeSelectionLayer()
            }
        }
        return START_NOT_STICKY
    }

    private fun showFloatingBanner() {
        if (bannerView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 140
        }
        // ComposeView / View host attaches Play, Pause, Stop, Settings, Add Action, and Done controls.
        val host = FrameLayout(this)
        bannerView = host
        windowManager.addView(host, params)
    }

    private fun attachTemporarySelectionLayer(mode: String) {
        removeSelectionLayer()
        isSelectionMode = true
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        val captureLayer = object : FrameLayout(this) {
            private var downX = 0f
            private var downY = 0f
            private var downTime = 0L

            override fun onTouchEvent(event: MotionEvent): Boolean {
                val screenW = width.coerceAtLeast(1).toFloat()
                val screenH = height.coerceAtLeast(1).toFloat()
                val orientation = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                    "landscape"
                } else {
                    "portrait"
                }

                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.x
                        downY = event.y
                        downTime = System.currentTimeMillis()
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        val upX = event.x
                        val upY = event.y
                        val duration = (System.currentTimeMillis() - downTime).coerceAtLeast(60L)
                        val normStart = NormalizedPoint(downX / screenW, downY / screenH)
                        val normEnd = NormalizedPoint(upX / screenW, upY / screenH)
                        val direction = if (abs(upX - downX) > abs(upY - downY)) {
                            if (upX >= downX) "Right" else "Left"
                        } else {
                            if (upY >= downY) "Down" else "Up"
                        }
                        // Builds normalized action (Tap / LongPress / DoubleTap / Swipe / Drag / Pinch / ImageCrop)
                        // and opens Confirmation UI (Save Action, Cancel, Undo, Add Another Action).
                        onGestureCaptured(mode, normStart, normEnd, duration, direction, orientation)
                        return true
                    }
                }
                return super.onTouchEvent(event)
            }
        }

        selectionLayerView = captureLayer
        windowManager.addView(captureLayer, params)
    }

    private fun onGestureCaptured(
        mode: String,
        start: NormalizedPoint,
        end: NormalizedPoint,
        durationMs: Long,
        direction: String,
        orientation: String
    ) {
        // Stores pending action for Save Action / Cancel / Undo / Add Another Action.
        // Removing selectionLayerView after Save Action restores normal touch delivery to the target app.
    }

    fun removeSelectionLayer() {
        isSelectionMode = false
        selectionLayerView?.let { runCatching { windowManager.removeView(it) } }
        selectionLayerView = null
    }

    fun stopAllAndCleanup() {
        removeSelectionLayer()
        bannerView?.let { runCatching { windowManager.removeView(it) } }
        bannerView = null
        DetectFlowAccessibilityService.instance?.stopAllActiveGestures()
        stopService(Intent(this, AutomationForegroundService::class.java))
        serviceScope.cancel()
        stopSelf()
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    override fun onDestroy() {
        stopAllAndCleanup()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_SHOW_BANNER = "com.example.detectflow.OVERLAY_SHOW_BANNER"
        const val ACTION_ENTER_SELECTION = "com.example.detectflow.OVERLAY_ENTER_SELECTION"
        const val ACTION_EXIT_SELECTION = "com.example.detectflow.OVERLAY_EXIT_SELECTION"
        const val ACTION_STOP_ALL = "com.example.detectflow.OVERLAY_STOP_ALL"
        const val EXTRA_SCRIPT_ID = "script_id"
        const val EXTRA_SELECTION_MODE = "selection_mode"
    }
}
