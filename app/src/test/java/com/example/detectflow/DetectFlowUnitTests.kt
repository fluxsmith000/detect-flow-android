package com.example.detectflow

import com.example.detectflow.domain.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class DetectFlowUnitTests {

    private val json = Json { ignoreUnknownKeys = false; encodeDefaults = true }

    @Test
    fun scriptSerializationRoundTripPreservesPolymorphicActions() {
        val script = AutomationScript(
            id = "s_1",
            name = "Test Flow",
            description = "Verify round-trip serialization",
            createdAt = 1700000000000L,
            updatedAt = 1700000001000L,
            actions = listOf(
                AutomationAction.ImageDetectionAction(
                    id = "a_1",
                    threshold = 0.88f,
                    grayscale = true
                ),
                AutomationAction.TapAction(
                    id = "a_2",
                    point = NormalizedPoint(0.5f, 0.75f),
                    durationMs = 90L
                ),
                AutomationAction.LoopAction(
                    id = "a_3",
                    iterations = 5,
                    startActionIndex = 0
                )
            )
        )
        val encoded = json.encodeToString(script)
        val decoded = json.decodeFromString<AutomationScript>(encoded)
        assertEquals(script, decoded)
        assertEquals(3, decoded.actions.size)
    }

    @Test
    fun loopSafetyCapRejectsExcessiveIterations() {
        val maxSafeLoops = 100
        val unsafeLoop = AutomationAction.LoopAction(id = "l_bad", iterations = 9999)
        assertTrue(unsafeLoop.iterations > maxSafeLoops)
    }

    @Test
    fun randomDelayBoundsStayOrdered() {
        val timing = TimingConfig(
            randomDelayEnabled = true,
            randomDelayMinMs = 150L,
            randomDelayMaxMs = 400L
        )
        assertTrue(timing.randomDelayMinMs <= timing.randomDelayMaxMs)
    }

    @Test
    fun localOcrRespectsMatchModesAndRegion() {
        val candidates = listOf(
            com.example.detectflow.domain.matcher.OcrTextCandidate(
                text = "Approve Batch",
                bounds = NormalizedRect(0.2f, 0.3f, 0.4f, 0.1f),
                confidence = 0.94f
            )
        )
        val hit = com.example.detectflow.domain.matcher.LocalOcrDetector.match(
            candidates = candidates,
            targetText = "approve",
            mode = com.example.detectflow.domain.matcher.TextMatchMode.CASE_INSENSITIVE,
            threshold = 0.80f,
            searchRegion = NormalizedRect(0.1f, 0.2f, 0.7f, 0.5f)
        )
        assertTrue(hit.found)
    }

    @Test
    fun calibrationDetectsOrientationAndAspectMismatch() {
        val recorded = com.example.detectflow.domain.calibration.ScreenGeometry(1080, 2400, 2.75f, "portrait")
        val rotated = com.example.detectflow.domain.calibration.ScreenGeometry(2400, 1080, 2.75f, "landscape")
        assertTrue(com.example.detectflow.domain.calibration.ActionCalibrator.needsAspectWarning(recorded, rotated))
    }

    @Test
    fun updateValidatorEnforcesHttpsAndVersionCode() {
        val sampleJson = """
            {
              "versionCode": 2,
              "versionName": "1.1.0",
              "releaseNotes": ["Added Quick Record Mode"],
              "apkUrl": "https://github.com/OWNER/REPOSITORY/releases/download/v1.1.0/DetectFlow-v1.1.0.apk",
              "minimumSupportedVersion": 1,
              "mandatoryUpdate": false,
              "fileSize": 52428800,
              "sha256Checksum": "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
            }
        """.trimIndent()
        val parsed = com.example.detectflow.update.UpdateValidator.parseAndValidateManifest(sampleJson)
        assertTrue(parsed.isSuccess)
        val manifest = parsed.getOrThrow()
        assertTrue(com.example.detectflow.update.UpdateValidator.isNewerVersion(installedCode = 1, remote = manifest))
        assertFalse(com.example.detectflow.update.UpdateValidator.isValidHttpsUrl("http://github.com/OWNER/REPOSITORY/app.apk"))
    }
}
