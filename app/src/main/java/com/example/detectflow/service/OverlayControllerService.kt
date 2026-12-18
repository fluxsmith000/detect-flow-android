package com.example.detectflow.service

import android.app.Service
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.*
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.detectflow.DetectFlowApp
import com.example.detectflow.domain.model.*
import com.example.detectflow.ui.overlay.FloatingOverlayRoot
import com.example.detectflow.ui.theme.DetectFlowTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs
import kotlin.math.roundToInt

enum class FloatingPanelState {
    COLLAPSED, EXPANDED, SETTINGS, ADD_ACTION, RECORDING, RUNNING, PAUSED, ERROR
}

private class OverlayComposeLifecycleOwner :
    LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    fun onAttach() {
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun onDetach() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }
}

/**
 * SYSTEM_ALERT_WINDOW service rendering the full Jetpack Compose floating panel above target apps
 * plus transparent full-screen live coordinate / region capture & Quick Record overlay.
 */
class OverlayControllerService : Service() {

    private lateinit var windowManager: WindowManager
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var bannerHostView: ComposeView? = null
    private var bannerParams: WindowManager.LayoutParams? = null
    private var lifecycleOwner: OverlayComposeLifecycleOwner? = null
    private var selectionLayerView: FrameLayout? = null

    private val panelStateFlow = MutableStateFlow(FloatingPanelState.EXPANDED)
    private val pendingActionFlow = MutableStateFlow<AutomationAction?>(null)
    private val quickRecordCountFlow = MutableStateFlow(0)
    private var activeScriptId: String? = null
    private var lastQuickRecordAt: Long = 0L
    private val persistenceMutex = Mutex()

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val repo = DetectFlowApp.instance.repository
        when (intent?.action) {
            ACTION_STOP_ALL -> {
                repo.emergencyStop()
                stopAllAndCleanup()
                return START_NOT_STICKY
            }
            ACTION_ENTER_SELECTION -> {
                val mode = intent.getStringExtra(EXTRA_SELECTION_MODE) ?: "tap"
                attachTemporarySelectionLayer(mode)
            }
            ACTION_EXIT_SELECTION -> {
                removeSelectionLayer()
            }
            ACTION_START_QUICK_RECORD -> {
                activeScriptId = intent.getStringExtra(EXTRA_SCRIPT_ID) ?: activeScriptId
                repo.setOverlayScriptId(activeScriptId)
                repo.setQuickRecording(true)
                quickRecordCountFlow.value = 0
                lastQuickRecordAt = System.currentTimeMillis()
                showFloatingBanner()
                attachTemporarySelectionLayer("quick_record")
            }
            else -> {
                val incomingScriptId = intent?.getStringExtra(EXTRA_SCRIPT_ID)
                if (!incomingScriptId.isNullOrBlank()) {
                    activeScriptId = incomingScriptId
                    repo.setOverlayScriptId(incomingScriptId)
                }
                showFloatingBanner()
            }
        }
        return START_NOT_STICKY
    }

    private fun showFloatingBanner() {
        if (bannerHostView != null) return
        val repo = DetectFlowApp.instance.repository
        val initialOverlay = repo.settings.value.overlaySettings

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialOverlay.positionX
            y = initialOverlay.positionY
        }
        bannerParams = params

        val owner = OverlayComposeLifecycleOwner().apply { onAttach() }
        lifecycleOwner = owner

        val composeView = ComposeView(this).apply {
            // Selection layer ke neeche/uper z-order change par view temporarily
            // detach ho sakta hai; lifecycle owner destroy hone tak composition
            // preserve rahe, warna controls blank/frozen ho jate hain.
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent {
                val settings by repo.settings.collectAsState()
                val scripts by repo.scripts.collectAsState(initial = emptyList())
                val playback by repo.playback.collectAsState()
                val panelState by panelStateFlow.collectAsState()
                val pendingAction by pendingActionFlow.collectAsState()
                val quickRecording by repo.isQuickRecording.collectAsState()
                val recCount by quickRecordCountFlow.collectAsState()
                val testResult by repo.lastTestResult.collectAsState()
                val activeScript = scripts.firstOrNull { it.id == activeScriptId } ?: scripts.firstOrNull()

                DetectFlowTheme(darkTheme = settings.darkTheme) {
                    FloatingOverlayRoot(
                        script = activeScript,
                        panelState = panelState,
                        playback = playback,
                        overlaySettings = settings.overlaySettings,
                        quickRecordActive = quickRecording,
                        recordedCount = recCount,
                        pendingAction = pendingAction,
                        lastTestResult = testResult,
                        onDragDelta = { dx, dy ->
                            val lp = bannerParams ?: return@FloatingOverlayRoot
                            lp.x += dx.roundToInt()
                            lp.y += dy.roundToInt()
                            runCatching {
                                if (isAttachedToWindow) windowManager.updateViewLayout(this@apply, lp)
                            }
                            repo.updateSettings { s ->
                                s.copy(overlaySettings = s.overlaySettings.copy(positionX = lp.x, positionY = lp.y))
                            }
                        },
                        onSetPanelState = { next -> panelStateFlow.value = next },
                        onPlayOrPause = {
                            if (playback.state == PlaybackState.RUNNING || playback.state == PlaybackState.PAUSED) {
                                repo.togglePausePlayback()
                            } else if (activeScript != null) {
                                if (settings.overlaySettings.autoCollapse) {
                                    panelStateFlow.value = FloatingPanelState.COLLAPSED
                                }
                                repo.startScriptPlayback(activeScript)
                            }
                        },
                        onStop = {
                            repo.emergencyStop()
                            if (quickRecording) {
                                repo.setQuickRecording(false)
                                removeSelectionLayer()
                            }
                            panelStateFlow.value = FloatingPanelState.EXPANDED
                        },
                        onSelectActionType = { option ->
                            handleActionTypeSelection(option, activeScript)
                        },
                        onConfirmPendingAction = {
                            val pending = pendingActionFlow.value ?: return@FloatingOverlayRoot
                            val targetId = activeScript?.id ?: return@FloatingOverlayRoot
                            serviceScope.launch {
                                repo.appendActionToScript(targetId, pending, "Added ${pending.title} over app")
                                pendingActionFlow.value = null
                                panelStateFlow.value = FloatingPanelState.EXPANDED
                            }
                        },
                        onCancelPendingAction = {
                            pendingActionFlow.value = null
                        },
                        onTestOnceLatest = {
                            val actionToTest = pendingAction ?: activeScript?.actions?.lastOrNull()
                            if (actionToTest != null) {
                                serviceScope.launch { repo.runSingleActionTest(actionToTest) }
                            }
                        },
                        onToggleQuickRecord = {
                            if (quickRecording) {
                                repo.setQuickRecording(false)
                                removeSelectionLayer()
                                panelStateFlow.value = FloatingPanelState.EXPANDED
                            } else {
                                repo.setQuickRecording(true)
                                quickRecordCountFlow.value = 0
                                lastQuickRecordAt = System.currentTimeMillis()
                                attachTemporarySelectionLayer("quick_record")
                            }
                        },
                        onUpdateOverlaySettings = { updated ->
                            repo.updateSettings { it.copy(overlaySettings = updated) }
                        },
                        onUpdateScriptDelay = { ms ->
                            val target = activeScript ?: return@FloatingOverlayRoot
                            val waitAction = AutomationAction.WaitAction(
                                id = "act_${System.currentTimeMillis()}",
                                title = "Wait ${ms}ms",
                                durationMs = ms
                            )
                            serviceScope.launch {
                                repo.appendActionToScript(target.id, waitAction, "Added Wait ${ms}ms")
                            }
                        },
                        onSaveAndDone = {
                            stopAllAndCleanup()
                        }
                    )
                }
            }
        }

        try {
            windowManager.addView(composeView, params)
            bannerHostView = composeView
        } catch (_: RuntimeException) {
            owner.onDetach()
            lifecycleOwner = null
            bannerParams = null
        }
    }

    private fun handleActionTypeSelection(option: ActionTypeOption, activeScript: AutomationScript?) {
        val repo = DetectFlowApp.instance.repository
        val targetId = activeScript?.id
        when (option) {
            ActionTypeOption.TAP,
            ActionTypeOption.LONG_PRESS,
            ActionTypeOption.DOUBLE_TAP,
            ActionTypeOption.SWIPE,
            ActionTypeOption.DRAG,
            ActionTypeOption.COORDINATE_TAP,
            ActionTypeOption.IMAGE_DETECTION,
            ActionTypeOption.TEXT_DETECTION -> {
                panelStateFlow.value = FloatingPanelState.COLLAPSED
                attachTemporarySelectionLayer(option.key)
            }
            ActionTypeOption.WAIT -> {
                pendingActionFlow.value = AutomationAction.WaitAction(
                    id = "act_${System.currentTimeMillis()}",
                    durationMs = repo.settings.value.defaultDelayMs.coerceAtLeast(500L)
                )
                panelStateFlow.value = FloatingPanelState.EXPANDED
            }
            ActionTypeOption.BACK -> {
                pendingActionFlow.value = AutomationAction.GlobalBackAction(
                    id = "act_${System.currentTimeMillis()}"
                )
                panelStateFlow.value = FloatingPanelState.EXPANDED
            }
            ActionTypeOption.HOME -> {
                pendingActionFlow.value = AutomationAction.GlobalHomeAction(
                    id = "act_${System.currentTimeMillis()}"
                )
                panelStateFlow.value = FloatingPanelState.EXPANDED
            }
            ActionTypeOption.OPEN_APP -> {
                pendingActionFlow.value = AutomationAction.OpenAppAction(
                    id = "act_${System.currentTimeMillis()}",
                    packageName = activeScript?.targetPackageName.orEmpty(),
                    appLabel = activeScript?.targetAppName ?: "Target App"
                )
                panelStateFlow.value = FloatingPanelState.EXPANDED
            }
            ActionTypeOption.REPEAT -> {
                pendingActionFlow.value = AutomationAction.LoopAction(
                    id = "act_${System.currentTimeMillis()}",
                    iterations = 3,
                    startActionIndex = 0
                )
                panelStateFlow.value = FloatingPanelState.EXPANDED
            }
            ActionTypeOption.CONDITIONAL -> {
                pendingActionFlow.value = AutomationAction.ConditionAction(
                    id = "act_${System.currentTimeMillis()}"
                )
                panelStateFlow.value = FloatingPanelState.EXPANDED
            }
        }
        if (targetId == null) {
            panelStateFlow.value = FloatingPanelState.EXPANDED
        }
    }

    private fun attachTemporarySelectionLayer(mode: String) {
        removeSelectionLayer()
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

            init {
                setBackgroundColor(AndroidColor.argb(42, 124, 92, 255))
            }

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
                        val duration = (System.currentTimeMillis() - downTime).coerceAtLeast(70L)
                        val normStart = NormalizedPoint((downX / screenW).coerceIn(0f, 1f), (downY / screenH).coerceIn(0f, 1f))
                        val normEnd = NormalizedPoint((upX / screenW).coerceIn(0f, 1f), (upY / screenH).coerceIn(0f, 1f))
                        val distSq = (upX - downX) * (upX - downX) + (upY - downY) * (upY - downY)
                        val direction = if (abs(upX - downX) > abs(upY - downY)) {
                            if (upX >= downX) "Right" else "Left"
                        } else {
                            if (upY >= downY) "Down" else "Up"
                        }
                        onGestureCaptured(mode, normStart, normEnd, duration, distSq > 900f, direction, orientation, width, height)
                        return true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        downTime = 0L
                        return true
                    }
                }
                return super.onTouchEvent(event)
            }
        }

        try {
            windowManager.addView(captureLayer, params)
            selectionLayerView = captureLayer
            // Capture layer target app ke touches capture kare, lekin floating
            // controls hamesha usable rahen.
            bringBannerAboveSelection()
        } catch (_: RuntimeException) {
            selectionLayerView = null
        }
    }

    private fun bringBannerAboveSelection() {
        val banner = bannerHostView ?: return
        val params = bannerParams ?: return
        runCatching {
            if (banner.isAttachedToWindow) windowManager.removeViewImmediate(banner)
            windowManager.addView(banner, params)
        }
    }

    private fun onGestureCaptured(
        mode: String,
        start: NormalizedPoint,
        end: NormalizedPoint,
        durationMs: Long,
        movedFar: Boolean,
        direction: String,
        orientation: String,
        screenW: Int,
        screenH: Int
    ) {
        val repo = DetectFlowApp.instance.repository
        val now = System.currentTimeMillis()

        if (mode == "quick_record") {
            val delayBefore = (now - lastQuickRecordAt).coerceIn(150L, 4000L)
            lastQuickRecordAt = now
            val recorded: AutomationAction = when {
                movedFar -> AutomationAction.SwipeAction(
                    id = "rec_$now",
                    title = "Swipe $direction",
                    timing = TimingConfig(delayBeforeMs = delayBefore),
                    start = start,
                    end = end,
                    durationMs = durationMs.coerceIn(120L, 3000L),
                    direction = direction,
                    orientation = orientation
                )
                durationMs >= 450L -> AutomationAction.LongPressAction(
                    id = "rec_$now",
                    title = "Long Press",
                    timing = TimingConfig(delayBeforeMs = delayBefore),
                    point = start,
                    durationMs = durationMs,
                    orientation = orientation
                )
                else -> AutomationAction.TapAction(
                    id = "rec_$now",
                    title = "Tap (${(start.x * 100).toInt()}%, ${(start.y * 100).toInt()}%)",
                    timing = TimingConfig(delayBeforeMs = delayBefore),
                    point = start,
                    orientation = orientation
                )
            }
            val scriptId = activeScriptId ?: return
            quickRecordCountFlow.value += 1
            serviceScope.launch {
                persistenceMutex.withLock {
                    repo.appendActionToScript(scriptId, recorded, "Quick Record: ${recorded.title}")
                }
            }
            return
        }

        val action: AutomationAction = when (mode) {
            "long_press" -> AutomationAction.LongPressAction(
                id = "act_$now",
                point = start,
                durationMs = durationMs.coerceAtLeast(600L),
                orientation = orientation
            )
            "double_tap" -> AutomationAction.DoubleTapAction(
                id = "act_$now",
                point = start,
                orientation = orientation
            )
            "swipe" -> AutomationAction.SwipeAction(
                id = "act_$now",
                start = start,
                end = end,
                durationMs = durationMs.coerceAtLeast(220L),
                direction = direction,
                orientation = orientation
            )
            "drag" -> AutomationAction.DragAction(
                id = "act_$now",
                start = start,
                end = end,
                durationMs = durationMs.coerceAtLeast(500L),
                direction = direction,
                orientation = orientation
            )
            "coordinate_tap" -> AutomationAction.CoordinateTapAction(
                id = "act_$now",
                point = start,
                referenceWidthPx = screenW,
                referenceHeightPx = screenH,
                orientation = orientation
            )
            "image_detection" -> {
                val left = minOf(start.x, end.x)
                val top = minOf(start.y, end.y)
                val width = abs(end.x - start.x).coerceAtLeast(0.18f)
                val height = abs(end.y - start.y).coerceAtLeast(0.10f)
                AutomationAction.ImageDetectionAction(
                    id = "act_$now",
                    searchRegion = NormalizedRect(left, top, width.coerceAtMost(1f - left), height.coerceAtMost(1f - top)),
                    threshold = repo.settings.value.detectionSettings.matchConfidence,
                    grayscale = repo.settings.value.detectionSettings.grayscaleImageMatch,
                    screenOrientation = orientation
                )
            }
            "text_detection" -> {
                val left = minOf(start.x, end.x)
                val top = minOf(start.y, end.y)
                val width = abs(end.x - start.x).coerceAtLeast(0.24f)
                val height = abs(end.y - start.y).coerceAtLeast(0.10f)
                AutomationAction.TextDetectionAction(
                    id = "act_$now",
                    targetText = "Confirm",
                    searchRegion = NormalizedRect(left, top, width.coerceAtMost(1f - left), height.coerceAtMost(1f - top)),
                    matchMode = repo.settings.value.detectionSettings.textMatchMode,
                    threshold = repo.settings.value.detectionSettings.matchConfidence
                )
            }
            else -> AutomationAction.TapAction(
                id = "act_$now",
                point = start,
                orientation = orientation
            )
        }

        pendingActionFlow.value = action
        removeSelectionLayer()
        panelStateFlow.value = FloatingPanelState.EXPANDED
    }

    fun removeSelectionLayer() {
        selectionLayerView?.let { view ->
            runCatching {
                if (view.isAttachedToWindow) windowManager.removeViewImmediate(view)
            }
        }
        selectionLayerView = null
    }

    fun stopAllAndCleanup() {
        val repo = DetectFlowApp.instance.repository
        repo.setQuickRecording(false)
        removeSelectionLayer()
        bannerHostView?.let { view ->
            runCatching {
                view.disposeComposition()
                if (view.isAttachedToWindow) windowManager.removeViewImmediate(view)
            }
        }
        bannerHostView = null
        bannerParams = null
        lifecycleOwner?.onDetach()
        lifecycleOwner = null
        pendingActionFlow.value = null
        panelStateFlow.value = FloatingPanelState.EXPANDED
        quickRecordCountFlow.value = 0
        activeScriptId = null
        DetectFlowAccessibilityService.instance?.stopAllActiveGestures()
        stopService(Intent(this, AutomationForegroundService::class.java))
        // Service ko STOP ke baad bhi same instance par command mil sakta hai;
        // scope sirf onDestroy me cancel hoga.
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
        removeSelectionLayer()
        bannerHostView?.let { view ->
            runCatching {
                view.disposeComposition()
                if (view.isAttachedToWindow) windowManager.removeViewImmediate(view)
            }
        }
        bannerHostView = null
        bannerParams = null
        lifecycleOwner?.onDetach()
        lifecycleOwner = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_SHOW_BANNER = "com.example.detectflow.OVERLAY_SHOW_BANNER"
        const val ACTION_ENTER_SELECTION = "com.example.detectflow.OVERLAY_ENTER_SELECTION"
        const val ACTION_EXIT_SELECTION = "com.example.detectflow.OVERLAY_EXIT_SELECTION"
        const val ACTION_START_QUICK_RECORD = "com.example.detectflow.OVERLAY_QUICK_RECORD"
        const val ACTION_STOP_ALL = "com.example.detectflow.OVERLAY_STOP_ALL"
        const val EXTRA_SCRIPT_ID = "script_id"
        const val EXTRA_SELECTION_MODE = "selection_mode"
    }
}
