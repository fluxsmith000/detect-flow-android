package com.example.detectflow

import com.example.detectflow.domain.calibration.ActionCalibrator
import com.example.detectflow.domain.calibration.ScreenGeometry
import com.example.detectflow.domain.matcher.LocalOcrDetector
import com.example.detectflow.domain.matcher.OcrTextCandidate
import com.example.detectflow.domain.model.*
import com.example.detectflow.service.SafeModeWatchdog
import com.example.detectflow.update.RemoteVersionManifest
import com.example.detectflow.update.UpdateValidator
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class DetectFlowUnitTests {

    private val json = Json { ignoreUnknownKeys = false; encodeDefaults = true }

    @Test
    fun scriptSerializationRoundTripPreservesAllActionTypes() {
        val script = AutomationScript(
            id = "s_full",
            name = "Full Flow",
            description = "Verify all 14 core action types",
            createdAt = 1700000000000L,
            updatedAt = 1700000001000L,
            actions = listOf(
                AutomationAction.TapAction(id = "a1", point = NormalizedPoint(0.2f, 0.3f)),
                AutomationAction.LongPressAction(id = "a2", point = NormalizedPoint(0.4f, 0.5f)),
                AutomationAction.DoubleTapAction(id = "a3", point = NormalizedPoint(0.6f, 0.4f)),
                AutomationAction.SwipeAction(id = "a4"),
                AutomationAction.DragAction(id = "a5"),
                AutomationAction.WaitAction(id = "a6", durationMs = 500L),
                AutomationAction.ImageDetectionAction(id = "a7", threshold = 0.88f, grayscale = true),
                AutomationAction.TextDetectionAction(id = "a8", targetText = "Confirm"),
                AutomationAction.CoordinateTapAction(id = "a9", point = NormalizedPoint(0.5f, 0.8f)),
                AutomationAction.GlobalBackAction(id = "a10"),
                AutomationAction.GlobalHomeAction(id = "a11"),
                AutomationAction.OpenAppAction(id = "a12", packageName = "com.example.target", appLabel = "Target"),
                AutomationAction.LoopAction(id = "a13", iterations = 4, startActionIndex = 0),
                AutomationAction.ConditionAction(id = "a14", minConfidence = 0.82f)
            )
        )
        val encoded = json.encodeToString(script)
        val decoded = json.decodeFromString<AutomationScript>(encoded)
        assertEquals(script, decoded)
        assertEquals(14, decoded.actions.size)
        assertEquals(14, ActionTypeOption.entries.size)
    }

    @Test
    fun safeModeWatchdogDetectsRuntimeAndActionCaps() {
        val watchdog = SafeModeWatchdog(SafeModeConfig(maxRuntimeMinutes = 5, maxActionCount = 100))
        assertTrue(watchdog.checkRuntimeExceeded(5 * 60_000L))
        assertFalse(watchdog.checkActionCountExceeded(100))
        assertTrue(watchdog.checkActionCountExceeded(101))
    }

    @Test
    fun batteryModePollingIntervalsScaleCorrectly() {
        assertTrue(BatteryMode.PERFORMANCE.pollingMs < BatteryMode.BALANCED.pollingMs)
        assertTrue(BatteryMode.BALANCED.pollingMs < BatteryMode.BATTERY_SAVER.pollingMs)
    }

    @Test
    fun localOcrRespectsMatchModesAndRegion() {
        val candidates = listOf(
            OcrTextCandidate(
                text = "Approve Batch",
                bounds = NormalizedRect(0.2f, 0.3f, 0.4f, 0.1f),
                confidence = 0.94f
            )
        )
        val hit = LocalOcrDetector.match(
            candidates = candidates,
            targetText = "approve",
            mode = TextDetectionMatchMode.CASE_INSENSITIVE,
            threshold = 0.80f,
            searchRegion = NormalizedRect(0.1f, 0.2f, 0.7f, 0.5f)
        )
        assertTrue(hit.found)
    }

    @Test
    fun calibrationDetectsOrientationMismatchAndClampsBounds() {
        val recorded = ScreenGeometry(1080, 2400, 2.75f, "portrait")
        val rotated = ScreenGeometry(2400, 1080, 2.75f, "landscape")
        assertTrue(ActionCalibrator.needsAspectWarning(recorded, rotated))
        val clamped = ActionCalibrator.scalePoint(NormalizedPoint(-0.5f, 1.5f))
        assertEquals(0.01f, clamped.x, 0.0001f)
        assertEquals(0.99f, clamped.y, 0.0001f)
    }

    @Test
    fun updateValidatorSuppressesInstalledOrDismissedPrompts() {
        val manifest = RemoteVersionManifest(
            versionCode = 2,
            versionName = "1.1.0",
            releaseNotes = listOf("Improved overlay"),
            apkUrl = "https://github.com/OWNER/REPOSITORY/releases/download/v1.1.0/DetectFlow-v1.1.0.apk",
            mandatoryUpdate = false,
            fileSize = 42_000_000L
        )
        assertFalse(
            UpdateValidator.shouldShowUpdateDialog(
                installedCode = 2,
                remote = manifest,
                lastDismissedCode = 0,
                alreadyPromptedInSession = false,
                isManualCheck = true
            )
        )
        assertFalse(
            UpdateValidator.shouldShowUpdateDialog(
                installedCode = 1,
                remote = manifest,
                lastDismissedCode = 2,
                alreadyPromptedInSession = false,
                isManualCheck = false
            )
        )
        assertTrue(
            UpdateValidator.shouldShowUpdateDialog(
                installedCode = 1,
                remote = manifest,
                lastDismissedCode = 2,
                alreadyPromptedInSession = true,
                isManualCheck = true
            )
        )
    }
}
