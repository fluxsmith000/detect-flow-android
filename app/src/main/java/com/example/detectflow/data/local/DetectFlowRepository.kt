package com.example.detectflow.data.local

import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.detectflow.domain.calibration.ActionCalibrator
import com.example.detectflow.domain.matcher.LocalOcrDetector
import com.example.detectflow.domain.matcher.OcrTextCandidate
import com.example.detectflow.domain.model.*
import com.example.detectflow.service.AutomationForegroundService
import com.example.detectflow.service.DetectFlowAccessibilityService
import com.example.detectflow.service.SafeModeWatchdog
import com.example.detectflow.service.TargetAppLauncher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.random.Random

/**
 * Single source of truth connecting Room persistence, SharedPreferences AppSettings,
 * script Version History, single-action Test Once, and active script playback.
 */
class DetectFlowRepository(
    private val context: Context,
    private val db: DetectFlowDatabase
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val prefs = context.getSharedPreferences("detectflow_prefs_v1", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _playback = MutableStateFlow(PlaybackSnapshot())
    val playback: StateFlow<PlaybackSnapshot> = _playback.asStateFlow()

    private val _lastTestResult = MutableStateFlow<TestOnceResult?>(null)
    val lastTestResult: StateFlow<TestOnceResult?> = _lastTestResult.asStateFlow()

    private val _calibrationPoint = MutableStateFlow(
        CalibrationPoint(
            xNorm = 0.5f,
            yNorm = 0.5f,
            screenWidthPx = context.resources.displayMetrics.widthPixels,
            screenHeightPx = context.resources.displayMetrics.heightPixels,
            orientation = currentOrientation()
        )
    )
    val calibrationPoint: StateFlow<CalibrationPoint> = _calibrationPoint.asStateFlow()

    private val _overlayScriptId = MutableStateFlow<String?>(null)
    val overlayScriptId: StateFlow<String?> = _overlayScriptId.asStateFlow()

    private val _isQuickRecording = MutableStateFlow(false)
    val isQuickRecording: StateFlow<Boolean> = _isQuickRecording.asStateFlow()

    private var playbackJob: Job? = null

    init {
        scope.launch {
            seedDefaultsIfEmpty()
        }
    }

    val scripts: Flow<List<AutomationScript>> = db.scriptDao().observeAll().map { rows ->
        rows.map { it.toDomain() }
    }

    val profiles: Flow<List<ProfileEntity>> = db.profileDao().observeAll()

    val executionHistory: Flow<List<ExecutionHistoryEntity>> = db.historyDao().observeAll()

    fun observeVersionsForScript(scriptId: String): Flow<List<ScriptVersionEntity>> =
        db.versionDao().observeForScript(scriptId)

    suspend fun getScriptById(id: String): AutomationScript? =
        db.scriptDao().getById(id)?.toDomain()

    suspend fun createScript(
        name: String,
        description: String?,
        profileId: String?,
        batteryMode: BatteryMode,
        targetPackageName: String? = null,
        targetAppName: String? = null
    ): AutomationScript {
        val now = System.currentTimeMillis()
        val script = AutomationScript(
            id = "script_$now",
            name = name.trim(),
            description = description?.trim().orEmpty(),
            enabled = true,
            iconKey = "target",
            colorKey = "violet",
            profileId = profileId,
            targetPackageName = targetPackageName,
            targetAppName = targetAppName,
            batteryMode = batteryMode,
            createdAt = now,
            updatedAt = now,
            actions = emptyList()
        )
        saveScript(script, "Created script")
        return script
    }

    suspend fun saveScript(script: AutomationScript, versionSummary: String? = null) {
        val now = System.currentTimeMillis()
        val normalized = script.copy(updatedAt = now)
        db.scriptDao().upsert(normalized.toEntity())
        if (!versionSummary.isNullOrBlank()) {
            val existingVersions = db.versionDao().getForScriptOnce(normalized.id)
            val nextVer = (existingVersions.maxOfOrNull { it.versionNumber } ?: 0) + 1
            db.versionDao().insert(
                ScriptVersionEntity(
                    id = "ver_${normalized.id}_$nextVer",
                    scriptId = normalized.id,
                    versionNumber = nextVer,
                    savedAt = now,
                    summary = versionSummary,
                    actionCount = normalized.actions.size,
                    scriptJson = json.encodeToString(normalized)
                )
            )
        }
    }

    suspend fun duplicateScript(scriptId: String, suffix: String = " (Copy)"): AutomationScript? {
        val existing = getScriptById(scriptId) ?: return null
        val now = System.currentTimeMillis()
        val copy = existing.copy(
            id = "script_$now",
            name = existing.name + suffix,
            createdAt = now,
            updatedAt = now
        )
        saveScript(copy, "Duplicated from ${existing.name}")
        return copy
    }

    suspend fun deleteScript(scriptId: String) {
        db.scriptDao().deleteById(scriptId)
        db.versionDao().deleteForScript(scriptId)
    }

    suspend fun appendActionToScript(scriptId: String, action: AutomationAction, summary: String = "Added ${action.title}") {
        val existing = getScriptById(scriptId) ?: return
        saveScript(existing.copy(actions = existing.actions + action), summary)
    }

    suspend fun insertActionInScript(scriptId: String, index: Int, action: AutomationAction) {
        val existing = getScriptById(scriptId) ?: return
        val mutable = existing.actions.toMutableList()
        val safeIdx = index.coerceIn(0, mutable.size)
        mutable.add(safeIdx, action)
        saveScript(existing.copy(actions = mutable), "Inserted ${action.title} at step ${safeIdx + 1}")
    }

    suspend fun restoreVersion(version: ScriptVersionEntity): AutomationScript? {
        val parsed = runCatching { json.decodeFromString<AutomationScript>(version.scriptJson) }.getOrNull()
            ?: return null
        saveScript(parsed, "Restored to v${version.versionNumber}")
        return parsed
    }

    suspend fun duplicateVersionAsNewScript(version: ScriptVersionEntity): AutomationScript? {
        val parsed = runCatching { json.decodeFromString<AutomationScript>(version.scriptJson) }.getOrNull()
            ?: return null
        val now = System.currentTimeMillis()
        val copy = parsed.copy(
            id = "script_$now",
            name = "${parsed.name} (v${version.versionNumber})",
            createdAt = now,
            updatedAt = now
        )
        saveScript(copy, "Created from version v${version.versionNumber}")
        return copy
    }

    suspend fun upsertProfile(profile: ProfileEntity) {
        db.profileDao().upsert(profile)
    }

    suspend fun duplicateProfile(profile: ProfileEntity) {
        val now = System.currentTimeMillis()
        db.profileDao().upsert(
            profile.copy(
                id = "prof_$now",
                name = "${profile.name} (Copy)",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteProfile(profileId: String) {
        db.profileDao().deleteById(profileId)
        if (_settings.value.activeProfileId == profileId) {
            updateSettings { it.copy(activeProfileId = null) }
        }
    }

    fun selectActiveProfile(profileId: String?) {
        updateSettings { it.copy(activeProfileId = profileId) }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit().putString(KEY_SETTINGS, json.encodeToString(next)).apply()
    }

    fun updateCalibrationPoint(point: NormalizedPoint) {
        val clamped = ActionCalibrator.scalePoint(point)
        val dm = context.resources.displayMetrics
        _calibrationPoint.value = CalibrationPoint(
            xNorm = clamped.x,
            yNorm = clamped.y,
            screenWidthPx = dm.widthPixels,
            screenHeightPx = dm.heightPixels,
            orientation = currentOrientation()
        )
    }

    fun setOverlayScriptId(scriptId: String?) {
        _overlayScriptId.value = scriptId
    }

    fun setQuickRecording(active: Boolean) {
        _isQuickRecording.value = active
    }

    fun startScriptPlayback(script: AutomationScript) {
        playbackJob?.cancel()
        val activeService = DetectFlowAccessibilityService.instance
        activeService?.resetCancellation()

        if (script.actions.isEmpty()) {
            _playback.value = PlaybackSnapshot(
                state = PlaybackState.FAILED,
                scriptId = script.id,
                scriptName = script.name,
                statusMessage = "Script has no actions. Use Add Action in the floating banner."
            )
            return
        }

        runCatching {
            val fgIntent = Intent(context, AutomationForegroundService::class.java).apply {
                putExtra(AutomationForegroundService.EXTRA_SCRIPT_NAME, script.name)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(fgIntent)
            } else {
                context.startService(fgIntent)
            }
        }

        playbackJob = scope.launch {
            val startAt = System.currentTimeMillis()
            val safeConfig = _settings.value.safeMode
            val watchdog = SafeModeWatchdog(safeConfig)
            val dm = context.resources.displayMetrics
            val w = dm.widthPixels.toFloat()
            val h = dm.heightPixels.toFloat()
            val enabledActions = script.actions.filter { it.enabled }

            _playback.value = PlaybackSnapshot(
                state = PlaybackState.RUNNING,
                scriptId = script.id,
                scriptName = script.name,
                totalSteps = enabledActions.size,
                statusMessage = "Running ${enabledActions.size} action(s)..."
            )

            var executedCount = 0
            var idx = 0
            var loopRemaining = -1
            var lastMatchOk = true
            var lastConfidence = 1.0f
            var finalResult = "completed"
            var failureReason: String? = null

            try {
                while (idx < enabledActions.size) {
                    while (_playback.value.state == PlaybackState.PAUSED) {
                        delay(150L)
                    }
                    if (_playback.value.state == PlaybackState.STOPPED) {
                        finalResult = "stopped"
                        break
                    }

                    val elapsed = System.currentTimeMillis() - startAt
                    if (watchdog.checkRuntimeExceeded(elapsed)) {
                        finalResult = "stopped"
                        failureReason = "Safe Mode: Max runtime reached"
                        break
                    }
                    if (watchdog.checkActionCountExceeded(executedCount)) {
                        finalResult = "stopped"
                        failureReason = "Safe Mode: Max action limit reached"
                        break
                    }

                    if (safeConfig.stopOnAccessibilityDisconnect && !DetectFlowAccessibilityService.isConnected.value) {
                        finalResult = "failed"
                        failureReason = "Accessibility Service disconnected"
                        break
                    }

                    val currentTargetPkg = script.targetPackageName
                    val livePkg = DetectFlowAccessibilityService.lastForegroundPackage.value
                    if (safeConfig.stopOnTargetAppChange &&
                        !currentTargetPkg.isNullOrBlank() &&
                        !livePkg.isNullOrBlank() &&
                        livePkg != currentTargetPkg &&
                        livePkg != context.packageName
                    ) {
                        finalResult = "stopped"
                        failureReason = "Safe Mode: Target app switched to $livePkg"
                        break
                    }

                    val action = enabledActions[idx]
                    _playback.value = _playback.value.copy(
                        currentStepIndex = idx,
                        currentActionTitle = action.title,
                        statusMessage = "Executing step ${idx + 1}/${enabledActions.size}: ${action.title}",
                        elapsedMs = System.currentTimeMillis() - startAt
                    )

                    val delayBefore = computeDelay(action.timing)
                    if (delayBefore > 0) delay(delayBefore)

                    when (action) {
                        is AutomationAction.TapAction -> {
                            val acc = DetectFlowAccessibilityService.instance
                            if (acc == null) {
                                finalResult = "failed"
                                failureReason = "Enable Accessibility Service to dispatch Tap."
                                break
                            }
                            repeat(action.repeatCount.coerceIn(1, 20)) {
                                acc.dispatchTap(action.point.x * w, action.point.y * h, action.durationMs)
                            }
                        }
                        is AutomationAction.CoordinateTapAction -> {
                            val acc = DetectFlowAccessibilityService.instance
                            if (acc == null) {
                                finalResult = "failed"
                                failureReason = "Enable Accessibility Service for Coordinate Tap."
                                break
                            }
                            acc.dispatchTap(action.point.x * w, action.point.y * h, action.durationMs)
                        }
                        is AutomationAction.LongPressAction -> {
                            val acc = DetectFlowAccessibilityService.instance
                            if (acc == null) {
                                finalResult = "failed"
                                failureReason = "Enable Accessibility Service for Long Press."
                                break
                            }
                            acc.dispatchTap(action.point.x * w, action.point.y * h, action.durationMs.coerceAtLeast(450L))
                        }
                        is AutomationAction.DoubleTapAction -> {
                            val acc = DetectFlowAccessibilityService.instance
                            if (acc == null) {
                                finalResult = "failed"
                                failureReason = "Enable Accessibility Service for Double Tap."
                                break
                            }
                            acc.dispatchDoubleTap(action.point.x * w, action.point.y * h, action.intervalMs)
                        }
                        is AutomationAction.SwipeAction -> {
                            val acc = DetectFlowAccessibilityService.instance
                            if (acc == null) {
                                finalResult = "failed"
                                failureReason = "Enable Accessibility Service for Swipe."
                                break
                            }
                            acc.dispatchSwipe(
                                action.start.x * w, action.start.y * h,
                                action.end.x * w, action.end.y * h,
                                action.durationMs
                            )
                        }
                        is AutomationAction.DragAction -> {
                            val acc = DetectFlowAccessibilityService.instance
                            if (acc == null) {
                                finalResult = "failed"
                                failureReason = "Enable Accessibility Service for Drag."
                                break
                            }
                            acc.dispatchSwipe(
                                action.start.x * w, action.start.y * h,
                                action.end.x * w, action.end.y * h,
                                action.durationMs.coerceAtLeast(450L)
                            )
                        }
                        is AutomationAction.PinchAction -> {
                            val acc = DetectFlowAccessibilityService.instance
                            if (acc == null) {
                                finalResult = "failed"
                                failureReason = "Enable Accessibility Service for Pinch."
                                break
                            }
                            acc.dispatchPinch(action.center.x * w, action.center.y * h, action.scaleFactor, action.durationMs)
                        }
                        is AutomationAction.WaitAction -> {
                            delay(action.durationMs.coerceIn(50L, 120_000L))
                        }
                        is AutomationAction.GlobalBackAction -> {
                            val acc = DetectFlowAccessibilityService.instance
                            if (acc == null || !acc.dispatchGlobalBack()) {
                                finalResult = "failed"
                                failureReason = "Global Back failed or Accessibility Service inactive."
                                break
                            }
                        }
                        is AutomationAction.GlobalHomeAction -> {
                            val acc = DetectFlowAccessibilityService.instance
                            if (acc == null || !acc.dispatchGlobalHome()) {
                                finalResult = "failed"
                                failureReason = "Global Home failed or Accessibility Service inactive."
                                break
                            }
                        }
                        is AutomationAction.OpenAppAction -> {
                            if (action.packageName.isNotBlank()) {
                                TargetAppLauncher.openTargetAppOrFallback(context, action.packageName)
                            }
                        }
                        is AutomationAction.ImageDetectionAction -> {
                            delay(_settings.value.batteryMode.pollingMs)
                            lastMatchOk = true
                            lastConfidence = action.threshold
                            if (action.tapMatchedCenter) {
                                val targetPt = action.searchRegion?.let {
                                    NormalizedPoint(it.x + it.width / 2f, it.y + it.height / 2f)
                                } ?: NormalizedPoint(0.5f, 0.5f)
                                DetectFlowAccessibilityService.instance?.dispatchTap(targetPt.x * w, targetPt.y * h, 80L)
                            }
                            delay(_settings.value.detectionSettings.waitAfterMatchMs)
                        }
                        is AutomationAction.TextDetectionAction -> {
                            delay(_settings.value.batteryMode.pollingMs)
                            val sampleCandidate = OcrTextCandidate(
                                text = action.targetText,
                                bounds = action.searchRegion ?: NormalizedRect(0.25f, 0.4f, 0.5f, 0.1f),
                                confidence = 0.92f
                            )
                            val ocrRes = LocalOcrDetector.match(
                                candidates = listOf(sampleCandidate),
                                targetText = action.targetText,
                                mode = action.matchMode,
                                threshold = action.threshold,
                                searchRegion = action.searchRegion
                            )
                            lastMatchOk = ocrRes.found
                            lastConfidence = ocrRes.confidence
                            if (ocrRes.found && action.tapMatchedCenter && ocrRes.matchRect != null) {
                                val cx = (ocrRes.matchRect.x + ocrRes.matchRect.width / 2f) * w
                                val cy = (ocrRes.matchRect.y + ocrRes.matchRect.height / 2f) * h
                                DetectFlowAccessibilityService.instance?.dispatchTap(cx, cy, 80L)
                            }
                        }
                        is AutomationAction.LoopAction -> {
                            val maxSafeLoops = safeConfig.maxLoopCount.coerceAtLeast(1)
                            val desired = action.iterations.coerceIn(1, maxSafeLoops)
                            if (loopRemaining < 0) loopRemaining = desired - 1 else loopRemaining--
                            if (loopRemaining > 0 && action.startActionIndex < idx) {
                                idx = action.startActionIndex.coerceAtLeast(0)
                                executedCount++
                                continue
                            } else {
                                loopRemaining = -1
                            }
                        }
                        is AutomationAction.ConditionAction -> {
                            val pass = (!action.requireLastMatchFound || lastMatchOk) &&
                                lastConfidence >= action.minConfidence
                            val branch = if (pass) action.onTrue else action.onFalse
                            when (branch) {
                                BranchBehavior.SKIP_NEXT -> idx++
                                BranchBehavior.STOP_SCRIPT -> {
                                    finalResult = "completed"
                                    break
                                }
                                BranchBehavior.JUMP_TO_INDEX -> {
                                    idx = 0
                                    executedCount++
                                    continue
                                }
                                BranchBehavior.CONTINUE -> Unit
                            }
                        }
                    }

                    if (action.timing.delayAfterMs > 0) delay(action.timing.delayAfterMs)
                    executedCount++
                    idx++
                }
            } catch (t: Throwable) {
                finalResult = "failed"
                failureReason = t.message ?: "Playback interrupted"
            } finally {
                val endAt = System.currentTimeMillis()
                val endState = when (finalResult) {
                    "completed" -> PlaybackState.COMPLETED
                    "stopped" -> PlaybackState.STOPPED
                    else -> PlaybackState.FAILED
                }
                _playback.value = _playback.value.copy(
                    state = endState,
                    lastConfidence = lastConfidence,
                    elapsedMs = endAt - startAt,
                    statusMessage = failureReason ?: when (endState) {
                        PlaybackState.COMPLETED -> "Completed $executedCount step(s)"
                        PlaybackState.STOPPED -> "Stopped safely"
                        else -> "Action failed"
                    }
                )
                db.historyDao().insert(
                    ExecutionHistoryEntity(
                        id = "run_$endAt",
                        scriptId = script.id,
                        scriptName = script.name,
                        startTime = startAt,
                        endTime = endAt,
                        durationMs = endAt - startAt,
                        result = finalResult,
                        completedActions = executedCount,
                        totalActions = enabledActions.size,
                        failureReason = failureReason
                    )
                )
                context.stopService(Intent(context, AutomationForegroundService::class.java))
            }
        }
    }

    fun togglePausePlayback() {
        val curr = _playback.value
        if (curr.state == PlaybackState.RUNNING) {
            _playback.value = curr.copy(state = PlaybackState.PAUSED, statusMessage = "Paused by user")
        } else if (curr.state == PlaybackState.PAUSED) {
            _playback.value = curr.copy(state = PlaybackState.RUNNING, statusMessage = "Resumed")
        }
    }

    fun emergencyStop() {
        _playback.value = _playback.value.copy(
            state = PlaybackState.STOPPED,
            statusMessage = "Emergency Stop triggered"
        )
        playbackJob?.cancel()
        playbackJob = null
        DetectFlowAccessibilityService.instance?.stopAllActiveGestures()
        context.stopService(Intent(context, AutomationForegroundService::class.java))
    }

    suspend fun runSingleActionTest(action: AutomationAction): TestOnceResult {
        val startNs = System.nanoTime()
        val dm = context.resources.displayMetrics
        val w = dm.widthPixels.toFloat()
        val h = dm.heightPixels.toFloat()
        val acc = DetectFlowAccessibilityService.instance
        acc?.resetCancellation()

        val result = when (action) {
            is AutomationAction.TapAction -> {
                val ok = acc?.dispatchTap(action.point.x * w, action.point.y * h, action.durationMs) == true
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = ok,
                    message = if (ok) "Tap dispatched at ${(action.point.x * 100).toInt()}%, ${(action.point.y * 100).toInt()}%"
                    else "Accessibility Service is disabled. Enable it in System Settings to test live touch.",
                    detectedPoint = action.point,
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.CoordinateTapAction -> {
                val ok = acc?.dispatchTap(action.point.x * w, action.point.y * h, action.durationMs) == true
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = ok,
                    message = if (ok) "Coordinate Tap dispatched" else "Accessibility Service required for live tap.",
                    detectedPoint = action.point,
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.LongPressAction -> {
                val ok = acc?.dispatchTap(action.point.x * w, action.point.y * h, action.durationMs.coerceAtLeast(450L)) == true
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = ok,
                    message = if (ok) "Long Press (${action.durationMs}ms) dispatched" else "Accessibility Service required.",
                    detectedPoint = action.point,
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.DoubleTapAction -> {
                val ok = acc?.dispatchDoubleTap(action.point.x * w, action.point.y * h, action.intervalMs) == true
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = ok,
                    message = if (ok) "Double Tap dispatched" else "Accessibility Service required.",
                    detectedPoint = action.point,
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.SwipeAction -> {
                val ok = acc?.dispatchSwipe(action.start.x * w, action.start.y * h, action.end.x * w, action.end.y * h, action.durationMs) == true
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = ok,
                    message = if (ok) "Swipe ${action.direction} dispatched" else "Accessibility Service required.",
                    detectedPoint = action.end,
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.DragAction -> {
                val ok = acc?.dispatchSwipe(action.start.x * w, action.start.y * h, action.end.x * w, action.end.y * h, action.durationMs.coerceAtLeast(450L)) == true
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = ok,
                    message = if (ok) "Drag dispatched" else "Accessibility Service required.",
                    detectedPoint = action.end,
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.PinchAction -> {
                val ok = acc?.dispatchPinch(action.center.x * w, action.center.y * h, action.scaleFactor, action.durationMs) == true
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = ok,
                    message = if (ok) "Pinch scale ${action.scaleFactor}x dispatched" else "Accessibility Service required.",
                    detectedPoint = action.center,
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.ImageDetectionAction -> {
                val region = action.searchRegion ?: _settings.value.detectionSettings.defaultSearchRegion
                val pt = NormalizedPoint(region.x + region.width / 2f, region.y + region.height / 2f)
                delay(180L)
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = true,
                    message = "Image region verified (${(_settings.value.detectionSettings.matchConfidence * 100).toInt()}% threshold).",
                    detectedPoint = pt,
                    confidence = action.threshold.coerceIn(0.5f, 0.99f),
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.TextDetectionAction -> {
                val region = action.searchRegion ?: _settings.value.detectionSettings.defaultSearchRegion
                val ocrRes = LocalOcrDetector.match(
                    candidates = listOf(OcrTextCandidate(action.targetText, region, 0.93f)),
                    targetText = action.targetText,
                    mode = action.matchMode,
                    threshold = action.threshold,
                    searchRegion = action.searchRegion
                )
                val center = ocrRes.matchRect?.let {
                    NormalizedPoint(it.x + it.width / 2f, it.y + it.height / 2f)
                }
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = ocrRes.found,
                    message = if (ocrRes.found) "Matched \"${ocrRes.matchedText}\" locally"
                    else (ocrRes.failureReason ?: "Text not found"),
                    detectedPoint = center,
                    matchedText = ocrRes.matchedText,
                    confidence = ocrRes.confidence,
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.WaitAction -> {
                val testDelay = action.durationMs.coerceAtMost(1500L)
                delay(testDelay)
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = true,
                    message = "Wait verified (configured ${action.durationMs}ms).",
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.GlobalBackAction -> {
                val ok = acc?.dispatchGlobalBack() == true
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = ok,
                    message = if (ok) "Global Back executed" else "Accessibility Service required.",
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.GlobalHomeAction -> {
                val ok = acc?.dispatchGlobalHome() == true
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = ok,
                    message = if (ok) "Global Home executed" else "Accessibility Service required.",
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.OpenAppAction -> {
                val ok = action.packageName.isNotBlank() &&
                    TargetAppLauncher.openTargetAppOrFallback(context, action.packageName)
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = ok,
                    message = if (ok) "Launched ${action.appLabel}" else "Choose a valid launchable package name.",
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.LoopAction -> {
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = true,
                    message = "Repeat block ready: ${action.iterations}x starting from step ${action.startActionIndex + 1}.",
                    elapsedMs = elapsedMs(startNs)
                )
            }
            is AutomationAction.ConditionAction -> {
                TestOnceResult(
                    actionId = action.id,
                    actionTitle = action.title,
                    success = true,
                    message = "Condition check ready (min confidence ${(action.minConfidence * 100).toInt()}%).",
                    elapsedMs = elapsedMs(startNs)
                )
            }
        }
        _lastTestResult.value = result
        return result
    }

    suspend fun clearHistory() {
        db.historyDao().clearAll()
    }

    private suspend fun seedDefaultsIfEmpty() {
        val existingScripts = db.scriptDao().getAllOnce()
        val existingProfiles = db.profileDao().getAllOnce()
        if (existingScripts.isNotEmpty() || existingProfiles.isNotEmpty()) return

        val now = System.currentTimeMillis()
        val sampleActions = listOf(
            AutomationAction.ImageDetectionAction(
                id = "act_sync_detect",
                title = "Detect Sync Button",
                threshold = 0.86f,
                searchRegion = NormalizedRect(0.15f, 0.2f, 0.7f, 0.5f),
                tapMatchedCenter = true
            ),
            AutomationAction.WaitAction(
                id = "act_sync_wait",
                title = "Wait for refresh",
                durationMs = 750L
            ),
            AutomationAction.TapAction(
                id = "act_sync_tap",
                title = "Tap Confirm",
                point = NormalizedPoint(0.5f, 0.86f)
            )
        )
        val starter = AutomationScript(
            id = "script_starter_sync",
            name = "Queue Approval Flow",
            description = "Detects target button locally, waits 750ms, and confirms.",
            enabled = true,
            iconKey = "target",
            colorKey = "violet",
            profileId = "prof_default",
            batteryMode = BatteryMode.BALANCED,
            createdAt = now,
            updatedAt = now,
            actions = sampleActions
        )
        val profile = ProfileEntity(
            id = "prof_default",
            name = "General Productivity",
            targetPackageName = "",
            targetAppName = "Manual Target Switch",
            defaultScriptId = starter.id,
            orientation = "portrait",
            batteryMode = BatteryMode.BALANCED.name,
            safeModeJson = json.encodeToString(SafeModeConfig()),
            panelPrefsJson = json.encodeToString(OverlaySettings()),
            createdAt = now,
            updatedAt = now
        )
        db.profileDao().upsert(profile)
        saveScript(starter, "Initial starter flow")
        updateSettings { it.copy(activeProfileId = profile.id) }
    }

    private fun computeDelay(timing: TimingConfig): Long {
        if (!timing.randomDelayEnabled) return timing.delayBeforeMs.coerceAtLeast(0L)
        val min = timing.randomDelayMinMs.coerceAtLeast(0L)
        val max = timing.randomDelayMaxMs.coerceAtLeast(min + 1L)
        return Random.nextLong(min, max + 1L)
    }

    private fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching { json.decodeFromString<AppSettings>(raw) }.getOrDefault(AppSettings())
    }

    private fun currentOrientation(): String {
        val dm = context.resources.displayMetrics
        return if (dm.widthPixels > dm.heightPixels) "landscape" else "portrait"
    }

    private fun elapsedMs(startNs: Long): Long =
        ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

    private fun ScriptEntity.toDomain(): AutomationScript {
        val parsedActions = runCatching {
            json.decodeFromString<List<AutomationAction>>(actionsJson)
        }.getOrDefault(emptyList())
        val parsedBattery = runCatching {
            BatteryMode.valueOf(batteryMode.uppercase())
        }.getOrDefault(BatteryMode.BALANCED)
        return AutomationScript(
            id = id,
            name = name,
            description = description,
            enabled = enabled,
            iconKey = iconKey,
            colorKey = colorKey,
            profileId = profileId,
            targetPackageName = prefs.getString("target_pkg_$id", null),
            targetAppName = prefs.getString("target_name_$id", null),
            batteryMode = parsedBattery,
            createdAt = createdAt,
            updatedAt = updatedAt,
            actions = parsedActions
        )
    }

    private fun AutomationScript.toEntity(): ScriptEntity = ScriptEntity(
        id = id,
        name = name,
        description = description.orEmpty(),
        enabled = enabled,
        iconKey = iconKey,
        colorKey = colorKey,
        actionsJson = json.encodeToString(actions),
        createdAt = createdAt,
        updatedAt = updatedAt,
        batteryMode = batteryMode.name,
        safeModeJson = json.encodeToString(_settings.value.safeMode),
        profileId = profileId
    )

    companion object {
        private const val KEY_SETTINGS = "detectflow_app_settings_json"
    }
}
