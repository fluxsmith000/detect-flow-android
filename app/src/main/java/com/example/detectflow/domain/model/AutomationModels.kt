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
sealed interface AutomationAction {
    val id: String
    val enabled: Boolean
    val title: String
    val timing: TimingConfig

    @Serializable
    @SerialName("image_detection")
    data class ImageDetectionAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Detect image",
        override val timing: TimingConfig = TimingConfig(),
        val mode: DetectionMode = DetectionMode.PRESENT,
        val template: TemplateMetadata? = null,
        val threshold: Float = 0.85f,
        val searchRegion: NormalizedRect? = null,
        val pollingIntervalMs: Long = 500L,
        val timeoutMs: Long = 10_000L,
        val requiredConsecutiveMatches: Int = 1,
        val grayscale: Boolean = false,
        val tapMatchedCenter: Boolean = true,
        val screenOrientation: String = "portrait",
        val onFound: BranchBehavior = BranchBehavior.CONTINUE,
        val onNotFound: BranchBehavior = BranchBehavior.STOP_SCRIPT
    ) : AutomationAction

    @Serializable
    @SerialName("tap")
    data class TapAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Tap",
        override val timing: TimingConfig = TimingConfig(),
        val point: NormalizedPoint,
        val durationMs: Long = 80L,
        val repeatCount: Int = 1,
        val orientation: String = "portrait"
    ) : AutomationAction

    @Serializable
    @SerialName("long_press")
    data class LongPressAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Long press",
        override val timing: TimingConfig = TimingConfig(),
        val point: NormalizedPoint,
        val durationMs: Long = 650L,
        val repeatCount: Int = 1,
        val orientation: String = "portrait"
    ) : AutomationAction

    @Serializable
    @SerialName("double_tap")
    data class DoubleTapAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Double tap",
        override val timing: TimingConfig = TimingConfig(),
        val point: NormalizedPoint,
        val intervalMs: Long = 140L,
        val repeatCount: Int = 1,
        val orientation: String = "portrait"
    ) : AutomationAction

    @Serializable
    @SerialName("swipe")
    data class SwipeAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Swipe",
        override val timing: TimingConfig = TimingConfig(),
        val start: NormalizedPoint,
        val end: NormalizedPoint,
        val durationMs: Long = 320L,
        val repeatCount: Int = 1,
        val direction: String = "Up",
        val orientation: String = "portrait"
    ) : AutomationAction

    @Serializable
    @SerialName("drag")
    data class DragAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Drag and drop",
        override val timing: TimingConfig = TimingConfig(),
        val start: NormalizedPoint,
        val end: NormalizedPoint,
        val durationMs: Long = 600L,
        val direction: String = "Right",
        val orientation: String = "portrait"
    ) : AutomationAction

    @Serializable
    @SerialName("pinch")
    data class PinchAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Pinch / zoom",
        override val timing: TimingConfig = TimingConfig(),
        val center: NormalizedPoint,
        val scaleFactor: Float = 1.4f,
        val durationMs: Long = 400L,
        val orientation: String = "portrait"
    ) : AutomationAction

    @Serializable
    @SerialName("wait")
    data class WaitAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Wait",
        override val timing: TimingConfig = TimingConfig(),
        val durationMs: Long = 1000L
    ) : AutomationAction

    @Serializable
    @SerialName("loop")
    data class LoopAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Loop",
        override val timing: TimingConfig = TimingConfig(),
        val iterations: Int = 3,
        val startActionIndex: Int = 0
    ) : AutomationAction

    @Serializable
    @SerialName("condition")
    data class ConditionAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Condition",
        override val timing: TimingConfig = TimingConfig(),
        val requireLastMatchFound: Boolean = true,
        val onTrue: BranchBehavior = BranchBehavior.CONTINUE,
        val onFalse: BranchBehavior = BranchBehavior.SKIP_NEXT
    ) : AutomationAction

    @Serializable
    @SerialName("sound")
    data class SoundAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Play sound",
        override val timing: TimingConfig = TimingConfig(),
        val preset: String = "chime"
    ) : AutomationAction

    @Serializable
    @SerialName("screen_off")
    data class ScreenOffAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Turn screen off",
        override val timing: TimingConfig = TimingConfig()
    ) : AutomationAction

    @Serializable
    @SerialName("notification")
    data class NotificationAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Show notification",
        override val timing: TimingConfig = TimingConfig(),
        val notificationTitle: String = "Detect Flow",
        val notificationBody: String = "Step completed"
    ) : AutomationAction

    @Serializable
    @SerialName("switch_script")
    data class SwitchScriptAction(
        override val id: String,
        override val enabled: Boolean = true,
        override val title: String = "Switch script",
        override val timing: TimingConfig = TimingConfig(),
        val targetScriptId: String
    ) : AutomationAction
}

@Serializable
enum class DetectionMode { PRESENT, ABSENT, REGION_CHECK, VISUAL_CHANGE }

@Serializable
data class AutomationScript(
    val id: String,
    val name: String,
    val description: String? = null,
    val enabled: Boolean = true,
    val iconKey: String = "target",
    val colorKey: String = "violet",
    val createdAt: Long,
    val updatedAt: Long,
    val actions: List<AutomationAction> = emptyList()
)

@Serializable
data class DetectFlowPackage(
    val formatVersion: String = "1.0.0",
    val appVersion: String = "1.0.0",
    val exportedAt: Long,
    val checksum: String,
    val scripts: List<AutomationScript>
)
