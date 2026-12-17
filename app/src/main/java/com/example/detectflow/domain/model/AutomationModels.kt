package com.example.detectflow.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TimingConfig(
    val delayBeforeMs: Long = 300L,
    val delayAfterMs: Long = 250L,
    val randomDelayEnabled: Boolean = false,
    val randomDelayMinMs: Long = 100L,
    val randomDelayMaxMs: Long = 450L,
    val randomDurationEnabled: Boolean = false,
    val randomDurationVarianceMs: Long = 40L
)

@Serializable
data class NormalizedRect(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

@Serializable
data class NormalizedPoint(val x: Float, val y: Float)

@Serializable
data class TemplateMetadata(
    val relativePath: String, // Stored strictly in context.filesDir/templates/
    val sha256Prefix: String,
    val widthPx: Int,
    val heightPx: Int,
    val cropRect: NormalizedRect
)

@Serializable
enum class BranchBehavior { CONTINUE, SKIP_NEXT, STOP_SCRIPT, JUMP_TO_INDEX }

@Serializable
enum class DetectionMode { PRESENT, ABSENT, REGION_CHECK, VISUAL_CHANGE }

@Serializable
enum class TextDetectionMatchMode { EXACT, CONTAINS, CASE_INSENSITIVE }

@Serializable
enum class DetectionSearchScope { FULL_SCREEN, SELECTED_AREA }

@Serializable
enum class BatteryMode(val label: String, val pollingMs: Long, val summary: String) {
    PERFORMANCE("Performance (Fast)", 150L, "Lowest detection latency (~150ms polling) with higher battery draw."),
    BALANCED("Balanced (Recommended)", 450L, "Optimal responsiveness (~450ms polling) and daily battery efficiency."),
    BATTERY_SAVER("Battery Saver", 1100L, "Conserves battery (~1100ms polling) and reduces screen frame reads.")
}

@Serializable
enum class OverlayPanelSize { SMALL, MEDIUM, LARGE }

@Serializable
enum class OverlaySnapEdge { NONE, LEFT, RIGHT }

@Serializable
enum class OverlayThemeMode { FOLLOW_APP, DARK_GLASS, HIGH_CONTRAST }

@Serializable
data class OverlaySettings(
    val positionX: Int = 24,
    val positionY: Int = 180,
    val snapEdge: OverlaySnapEdge = OverlaySnapEdge.NONE,
    val lockPosition: Boolean = false,
    val size: OverlayPanelSize = OverlayPanelSize.MEDIUM,
    val opacity: Float = 0.94f,
    val themeMode: OverlayThemeMode = OverlayThemeMode.DARK_GLASS,
    val autoCollapse: Boolean = false,
    val showLabels: Boolean = true,
    val showPlayPauseButton: Boolean = true,
    val showSettingsButton: Boolean = true,
    val showAddActionButton: Boolean = true,
    val showTestOnceButton: Boolean = true,
    val showSaveButton: Boolean = true,
    val alwaysShowStopButton: Boolean = true
)

@Serializable
data class DetectionSettings(
    val matchConfidence: Float = 0.85f,
    val textMatchMode: TextDetectionMatchMode = TextDetectionMatchMode.CASE_INSENSITIVE,
    val grayscaleImageMatch: Boolean = false,
    val searchScope: DetectionSearchScope = DetectionSearchScope.FULL_SCREEN,
    val defaultSearchRegion: NormalizedRect = NormalizedRect(0.1f, 0.15f, 0.8f, 0.7f),
    val timeoutMs: Long = 8000L,
    val retryCount: Int = 2,
    val waitAfterMatchMs: Long = 200L
)

@Serializable
data class SafeModeConfig(
    val maxRuntimeMinutes: Int = 15,
    val maxLoopCount: Int = 50,
    val maxActionCount: Int = 250,
    val stopOnUserTouch: Boolean = true,
    val stopOnTargetAppClose: Boolean = true,
    val stopOnTargetAppChange: Boolean = true,
    val stopOnAccessibilityDisconnect: Boolean = true,
    val pauseOnRotate: Boolean = true,
    val emergencyStopEnabled: Boolean = true,
    val confirmBeforeDestructiveActions: Boolean = true
)

@Serializable
data class AppSettings(
    val darkTheme: Boolean = true,
    val compactCards: Boolean = false,
    val hapticFeedback: Boolean = true,
    val keepScreenAwake: Boolean = false,
    val defaultDelayMs: Long = 300L,
    val defaultSwipeDurationMs: Long = 320L,
    val defaultLongPressDurationMs: Long = 650L,
    val maxRetryAttempts: Int = 2,
    val batteryMode: BatteryMode = BatteryMode.BALANCED,
    val overlaySettings: OverlaySettings = OverlaySettings(),
    val detectionSettings: DetectionSettings = DetectionSettings(),
    val safeMode: SafeModeConfig = SafeModeConfig(),
    val activeProfileId: String? = null,
    // Update settings
    val githubOwner: String = "OWNER",
    val githubRepository: String = "REPOSITORY",
    val releaseChannel: String = "STABLE",
    val checkUpdatesOnStart: Boolean = true,
    val wifiOnlyUpdates: Boolean = true,
    val autoDownloadUpdates: Boolean = false,
    val lastUpdateCheckAt: Long? = null,
    val latestCheckedVersionName: String? = null,
    val latestCheckedVersionCode: Int? = null,
    val lastDismissedUpdateCode: Int = 0
)

/**
 * All 14 supported Detect Flow action types + optional utility actions.
 */
@Serializable
sealed interface AutomationAction {
    val id: String
    val enabled: Boolean
    val title: String
    val timing: TimingConfig

    // 1. Tap
    @Serializable
    @SerialName("tap")
    data class TapAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Tap",
        override val timing: TimingConfig = TimingConfig(),
        val point: NormalizedPoint = NormalizedPoint(0.5f, 0.5f),
        val durationMs: Long = 80L,
        val repeatCount: Int = 1,
        val orientation: String = "portrait"
    ) : AutomationAction

    // 2. Long Press
    @Serializable
    @SerialName("long_press")
    data class LongPressAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Long Press",
        override val timing: TimingConfig = TimingConfig(),
        val point: NormalizedPoint = NormalizedPoint(0.5f, 0.5f),
        val durationMs: Long = 650L,
        val repeatCount: Int = 1,
        val orientation: String = "portrait"
    ) : AutomationAction

    // 3. Double Tap
    @Serializable
    @SerialName("double_tap")
    data class DoubleTapAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Double Tap",
        override val timing: TimingConfig = TimingConfig(),
        val point: NormalizedPoint = NormalizedPoint(0.5f, 0.5f),
        val intervalMs: Long = 140L,
        val repeatCount: Int = 1,
        val orientation: String = "portrait"
    ) : AutomationAction

    // 4. Swipe
    @Serializable
    @SerialName("swipe")
    data class SwipeAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Swipe",
        override val timing: TimingConfig = TimingConfig(),
        val start: NormalizedPoint = NormalizedPoint(0.5f, 0.72f),
        val end: NormalizedPoint = NormalizedPoint(0.5f, 0.28f),
        val durationMs: Long = 320L,
        val repeatCount: Int = 1,
        val direction: String = "Up",
        val orientation: String = "portrait"
    ) : AutomationAction

    // 5. Drag
    @Serializable
    @SerialName("drag")
    data class DragAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Drag",
        override val timing: TimingConfig = TimingConfig(),
        val start: NormalizedPoint = NormalizedPoint(0.3f, 0.5f),
        val end: NormalizedPoint = NormalizedPoint(0.75f, 0.5f),
        val durationMs: Long = 600L,
        val direction: String = "Right",
        val orientation: String = "portrait"
    ) : AutomationAction

    // 6. Wait / Delay
    @Serializable
    @SerialName("wait")
    data class WaitAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Wait / Delay",
        override val timing: TimingConfig = TimingConfig(),
        val durationMs: Long = 1000L
    ) : AutomationAction

    // 7. Image Area Detection
    @Serializable
    @SerialName("image_detection")
    data class ImageDetectionAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Image Area Detection",
        override val timing: TimingConfig = TimingConfig(),
        val mode: DetectionMode = DetectionMode.PRESENT,
        val template: TemplateMetadata? = null,
        val threshold: Float = 0.85f,
        val searchRegion: NormalizedRect? = null,
        val pollingIntervalMs: Long = 450L,
        val timeoutMs: Long = 8000L,
        val requiredConsecutiveMatches: Int = 1,
        val grayscale: Boolean = false,
        val tapMatchedCenter: Boolean = true,
        val screenOrientation: String = "portrait",
        val onFound: BranchBehavior = BranchBehavior.CONTINUE,
        val onNotFound: BranchBehavior = BranchBehavior.STOP_SCRIPT
    ) : AutomationAction

    // 8. Text Detection (Local On-Device OCR)
    @Serializable
    @SerialName("text_detection")
    data class TextDetectionAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Text Detection",
        override val timing: TimingConfig = TimingConfig(),
        val targetText: String = "Confirm",
        val matchMode: TextDetectionMatchMode = TextDetectionMatchMode.CASE_INSENSITIVE,
        val threshold: Float = 0.80f,
        val searchRegion: NormalizedRect? = null,
        val timeoutMs: Long = 6000L,
        val tapMatchedCenter: Boolean = true,
        val onFound: BranchBehavior = BranchBehavior.CONTINUE,
        val onNotFound: BranchBehavior = BranchBehavior.STOP_SCRIPT
    ) : AutomationAction

    // 9. Coordinate Tap (Explicit calibrated pixel/normalized coordinate tap)
    @Serializable
    @SerialName("coordinate_tap")
    data class CoordinateTapAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Coordinate Tap",
        override val timing: TimingConfig = TimingConfig(),
        val point: NormalizedPoint = NormalizedPoint(0.5f, 0.5f),
        val durationMs: Long = 75L,
        val referenceWidthPx: Int = 1080,
        val referenceHeightPx: Int = 2400,
        val orientation: String = "portrait"
    ) : AutomationAction

    // 10. Back (Global Accessibility Back)
    @Serializable
    @SerialName("global_back")
    data class GlobalBackAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Back",
        override val timing: TimingConfig = TimingConfig()
    ) : AutomationAction

    // 11. Home (Global Accessibility Home)
    @Serializable
    @SerialName("global_home")
    data class GlobalHomeAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Home",
        override val timing: TimingConfig = TimingConfig()
    ) : AutomationAction

    // 12. Open App
    @Serializable
    @SerialName("open_app")
    data class OpenAppAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Open App",
        override val timing: TimingConfig = TimingConfig(),
        val packageName: String = "",
        val appLabel: String = "Select Target App"
    ) : AutomationAction

    // 13. Repeat / Loop
    @Serializable
    @SerialName("loop")
    data class LoopAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Repeat",
        override val timing: TimingConfig = TimingConfig(),
        val iterations: Int = 3,
        val startActionIndex: Int = 0
    ) : AutomationAction

    // 14. Conditional Action
    @Serializable
    @SerialName("condition")
    data class ConditionAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Conditional Action",
        override val timing: TimingConfig = TimingConfig(),
        val requireLastMatchFound: Boolean = true,
        val minConfidence: Float = 0.80f,
        val onTrue: BranchBehavior = BranchBehavior.CONTINUE,
        val onFalse: BranchBehavior = BranchBehavior.SKIP_NEXT
    ) : AutomationAction

    @Serializable
    @SerialName("pinch")
    data class PinchAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Pinch / Zoom",
        override val timing: TimingConfig = TimingConfig(),
        val center: NormalizedPoint = NormalizedPoint(0.5f, 0.5f),
        val scaleFactor: Float = 1.4f,
        val durationMs: Long = 400L,
        val orientation: String = "portrait"
    ) : AutomationAction
}

enum class ActionTypeOption(
    val key: String,
    val label: String,
    val category: String,
    val description: String
) {
    TAP("tap", "Tap", "Touch", "Single touch at normalized screen coordinate"),
    LONG_PRESS("long_press", "Long Press", "Touch", "Press and hold at screen point"),
    DOUBLE_TAP("double_tap", "Double Tap", "Touch", "Two rapid consecutive taps"),
    SWIPE("swipe", "Swipe", "Touch", "Directional swipe from start to end"),
    DRAG("drag", "Drag", "Touch", "Controlled drag and drop movement"),
    WAIT("wait", "Wait / Delay", "Flow", "Pause automation for fixed duration"),
    IMAGE_DETECTION("image_detection", "Image Area Detection", "Vision", "Match cropped screen region locally"),
    TEXT_DETECTION("text_detection", "Text Detection", "Vision", "Find text inside screen or selected area"),
    COORDINATE_TAP("coordinate_tap", "Coordinate Tap", "Touch", "Calibrated X/Y coordinate tap"),
    BACK("global_back", "Back", "System", "Android system Back action via Accessibility"),
    HOME("global_home", "Home", "System", "Android system Home action via Accessibility"),
    OPEN_APP("open_app", "Open App", "System", "Switch foreground window to chosen app"),
    REPEAT("loop", "Repeat", "Flow", "Repeat preceding or indexed actions"),
    CONDITIONAL("condition", "Conditional Action", "Flow", "Branch based on previous detection confidence")
}

@Serializable
data class AutomationScript(
    val id: String,
    val name: String,
    val description: String? = null,
    val enabled: Boolean = true,
    val iconKey: String = "target",
    val colorKey: String = "violet",
    val profileId: String? = null,
    val targetPackageName: String? = null,
    val targetAppName: String? = null,
    val batteryMode: BatteryMode = BatteryMode.BALANCED,
    val createdAt: Long,
    val updatedAt: Long,
    val actions: List<AutomationAction> = emptyList()
)

@Serializable
data class TestOnceResult(
    val actionId: String,
    val actionTitle: String,
    val success: Boolean,
    val message: String,
    val detectedPoint: NormalizedPoint? = null,
    val matchedText: String? = null,
    val confidence: Float? = null,
    val elapsedMs: Long = 0L,
    val executedAt: Long = System.currentTimeMillis()
)

@Serializable
data class CalibrationPoint(
    val xNorm: Float,
    val yNorm: Float,
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val orientation: String
)

enum class PlaybackState {
    IDLE, RUNNING, PAUSED, COMPLETED, STOPPED, FAILED
}

data class PlaybackSnapshot(
    val state: PlaybackState = PlaybackState.IDLE,
    val scriptId: String? = null,
    val scriptName: String = "",
    val currentStepIndex: Int = 0,
    val totalSteps: Int = 0,
    val currentActionTitle: String = "",
    val statusMessage: String = "Ready",
    val lastConfidence: Float? = null,
    val elapsedMs: Long = 0L
)

@Serializable
data class DetectFlowPackage(
    val formatVersion: String = "1.1.0",
    val appVersion: String = "1.0.0",
    val exportedAt: Long,
    val checksum: String,
    val scripts: List<AutomationScript>
)
