package com.example.detectflow.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.detectflow.BuildConfig
import com.example.detectflow.DetectFlowApp
import com.example.detectflow.data.local.ExecutionHistoryEntity
import com.example.detectflow.data.local.ProfileEntity
import com.example.detectflow.data.local.ScriptVersionEntity
import com.example.detectflow.domain.model.*
import com.example.detectflow.service.DetectFlowAccessibilityService
import com.example.detectflow.service.LaunchableApp
import com.example.detectflow.service.OverlayControllerService
import com.example.detectflow.service.TargetAppLauncher
import com.example.detectflow.update.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DetectFlowViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DetectFlowApp
    private val repo = app.repository
    private val updater = app.updater

    val scripts: StateFlow<List<AutomationScript>> = repo.scripts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val profiles: StateFlow<List<ProfileEntity>> = repo.profiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<ExecutionHistoryEntity>> = repo.executionHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = repo.settings
    val playback: StateFlow<PlaybackSnapshot> = repo.playback
    val calibrationPoint: StateFlow<CalibrationPoint> = repo.calibrationPoint
    val lastTestResult: StateFlow<TestOnceResult?> = repo.lastTestResult
    val accessibilityConnected: StateFlow<Boolean> = DetectFlowAccessibilityService.isConnected
    val downloadState: StateFlow<UpdateDownloadState> = updater.downloadState

    private val _installedApps = MutableStateFlow<List<LaunchableApp>>(emptyList())
    val installedApps: StateFlow<List<LaunchableApp>> = _installedApps.asStateFlow()

    private val _remoteManifest = MutableStateFlow<RemoteVersionManifest?>(null)
    val remoteManifest: StateFlow<RemoteVersionManifest?> = _remoteManifest.asStateFlow()

    private val _checkingUpdates = MutableStateFlow(false)
    val checkingUpdates: StateFlow<Boolean> = _checkingUpdates.asStateFlow()

    private val _updateStatusMessage = MutableStateFlow<String?>(null)
    val updateStatusMessage: StateFlow<String?> = _updateStatusMessage.asStateFlow()

    private val _installedVersionLabel = MutableStateFlow(
        "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
    )
    val installedVersionLabel: StateFlow<String> = _installedVersionLabel.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var promptedThisSession = false
    private var startupCheckDone = false

    init {
        refreshInstalledApps()
        runStartupUpdateCheckIfEnabled()
    }

    fun refreshVersionAndPermissions() {
        _installedVersionLabel.value = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
        updater.recheckInstallPermission()
        // If the active remote manifest version is already installed now, clear prompt automatically
        val currManifest = _remoteManifest.value
        if (currManifest != null && BuildConfig.VERSION_CODE >= currManifest.versionCode) {
            _remoteManifest.value = null
            updater.resetState()
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = TargetAppLauncher(app).listLaunchableApps()
        }
    }

    fun hasOverlayPermission(): Boolean = Settings.canDrawOverlays(app)

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showStatus(msg: String) {
        _statusBanner.value = msg
    }

    fun observeVersionsForScript(scriptId: String): Flow<List<ScriptVersionEntity>> =
        repo.observeVersionsForScript(scriptId)

    fun createScript(
        name: String,
        description: String,
        profileId: String?,
        batteryMode: BatteryMode,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val profile = profiles.value.firstOrNull { it.id == profileId }
            val created = repo.createScript(
                name = name,
                description = description,
                profileId = profileId,
                batteryMode = batteryMode,
                targetPackageName = profile?.targetPackageName?.takeIf { it.isNotBlank() },
                targetAppName = profile?.targetAppName?.takeIf { it.isNotBlank() }
            )
            _statusBanner.value = "Saved '${created.name}'"
            onCreated(created.id)
        }
    }

    fun updateScript(script: AutomationScript, summary: String = "Updated script") {
        viewModelScope.launch {
            repo.saveScript(script, summary)
        }
    }

    fun duplicateScript(scriptId: String, onDone: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val copy = repo.duplicateScript(scriptId)
            if (copy != null) {
                _statusBanner.value = "Duplicated '${copy.name}'"
                onDone?.invoke(copy.id)
            }
        }
    }

    fun deleteScript(scriptId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repo.deleteScript(scriptId)
            _statusBanner.value = "Script deleted"
            onDeleted()
        }
    }

    fun addOrInsertAction(scriptId: String, action: AutomationAction, insertIndex: Int = -1) {
        viewModelScope.launch {
            if (insertIndex >= 0) {
                repo.insertActionInScript(scriptId, insertIndex, action)
            } else {
                repo.appendActionToScript(scriptId, action)
            }
        }
    }

    fun updateActionAt(scriptId: String, index: Int, action: AutomationAction) {
        viewModelScope.launch {
            val script = repo.getScriptById(scriptId) ?: return@launch
            if (index !in script.actions.indices) return@launch
            val mutable = script.actions.toMutableList()
            mutable[index] = action
            repo.saveScript(script.copy(actions = mutable), "Edited step ${index + 1}")
        }
    }

    fun duplicateActionAt(scriptId: String, index: Int) {
        viewModelScope.launch {
            val script = repo.getScriptById(scriptId) ?: return@launch
            if (index !in script.actions.indices) return@launch
            val src = script.actions[index]
            val clone = cloneActionWithNewId(src)
            val mutable = script.actions.toMutableList()
            mutable.add(index + 1, clone)
            repo.saveScript(script.copy(actions = mutable), "Duplicated step ${index + 1}")
        }
    }

    fun deleteActionAt(scriptId: String, index: Int) {
        viewModelScope.launch {
            val script = repo.getScriptById(scriptId) ?: return@launch
            if (index !in script.actions.indices) return@launch
            val mutable = script.actions.toMutableList()
            val removed = mutable.removeAt(index)
            repo.saveScript(script.copy(actions = mutable), "Removed ${removed.title}")
        }
    }

    fun moveAction(scriptId: String, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            val script = repo.getScriptById(scriptId) ?: return@launch
            if (fromIndex !in script.actions.indices || toIndex !in script.actions.indices) return@launch
            val mutable = script.actions.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            repo.saveScript(script.copy(actions = mutable), "Reordered timeline")
        }
    }

    fun toggleActionEnabled(scriptId: String, index: Int) {
        viewModelScope.launch {
            val script = repo.getScriptById(scriptId) ?: return@launch
            if (index !in script.actions.indices) return@launch
            val target = script.actions[index]
            val updated = updateActionEnabledFlag(target, !target.enabled)
            val mutable = script.actions.toMutableList()
            mutable[index] = updated
            repo.saveScript(script.copy(actions = mutable), null)
        }
    }

    fun restoreScriptVersion(version: ScriptVersionEntity, onRestored: () -> Unit = {}) {
        viewModelScope.launch {
            repo.restoreVersion(version)
            _statusBanner.value = "Restored version v${version.versionNumber}"
            onRestored()
        }
    }

    fun duplicateScriptVersion(version: ScriptVersionEntity, onDuplicated: (String) -> Unit = {}) {
        viewModelScope.launch {
            val copy = repo.duplicateVersionAsNewScript(version)
            if (copy != null) {
                _statusBanner.value = "Saved '${copy.name}' from v${version.versionNumber}"
                onDuplicated(copy.id)
            }
        }
    }

    fun saveProfile(profile: ProfileEntity) {
        viewModelScope.launch {
            repo.upsertProfile(profile)
            _statusBanner.value = "Saved profile '${profile.name}'"
        }
    }

    fun duplicateProfile(profile: ProfileEntity) {
        viewModelScope.launch {
            repo.duplicateProfile(profile)
            _statusBanner.value = "Duplicated profile '${profile.name}'"
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            repo.deleteProfile(profileId)
            _statusBanner.value = "Profile deleted"
        }
    }

    fun selectActiveProfile(profileId: String?) {
        repo.selectActiveProfile(profileId)
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        repo.updateSettings(transform)
    }

    fun updateCalibrationPoint(point: NormalizedPoint) {
        repo.updateCalibrationPoint(point)
    }

    fun applyCalibrationToAction(scriptId: String, actionIndex: Int, point: NormalizedPoint) {
        viewModelScope.launch {
            val script = repo.getScriptById(scriptId) ?: return@launch
            if (actionIndex !in script.actions.indices) return@launch
            val dm = app.resources.displayMetrics
            val ori = if (dm.widthPixels > dm.heightPixels) "landscape" else "portrait"
            val updated = when (val curr = script.actions[actionIndex]) {
                is AutomationAction.TapAction -> curr.copy(point = point, orientation = ori)
                is AutomationAction.LongPressAction -> curr.copy(point = point, orientation = ori)
                is AutomationAction.DoubleTapAction -> curr.copy(point = point, orientation = ori)
                is AutomationAction.CoordinateTapAction -> curr.copy(
                    point = point,
                    referenceWidthPx = dm.widthPixels,
                    referenceHeightPx = dm.heightPixels,
                    orientation = ori
                )
                is AutomationAction.SwipeAction -> curr.copy(start = point, orientation = ori)
                is AutomationAction.DragAction -> curr.copy(start = point, orientation = ori)
                is AutomationAction.PinchAction -> curr.copy(center = point, orientation = ori)
                else -> curr
            }
            updateActionAt(scriptId, actionIndex, updated)
            _statusBanner.value = "Saved calibrated coordinate"
        }
    }

    fun runTestOnce(action: AutomationAction) {
        viewModelScope.launch {
            repo.runSingleActionTest(action)
        }
    }

    fun launchScriptOverlay(script: AutomationScript, openTargetApp: Boolean = true) {
        if (!Settings.canDrawOverlays(app)) {
            openOverlayPermissionSettings()
            return
        }
        val profile = profiles.value.firstOrNull { it.id == script.profileId }
        val pkg = script.targetPackageName ?: profile?.targetPackageName
        if (openTargetApp && !pkg.isNullOrBlank()) {
            TargetAppLauncher.openTargetAppOrFallback(app, pkg)
        }
        app.startService(
            Intent(app, OverlayControllerService::class.java).apply {
                action = OverlayControllerService.ACTION_SHOW_BANNER
                putExtra(OverlayControllerService.EXTRA_SCRIPT_ID, script.id)
            }
        )
    }

    fun launchQuickRecordOverlay(script: AutomationScript) {
        if (!Settings.canDrawOverlays(app)) {
            openOverlayPermissionSettings()
            return
        }
        val profile = profiles.value.firstOrNull { it.id == script.profileId }
        val pkg = script.targetPackageName ?: profile?.targetPackageName
        if (!pkg.isNullOrBlank()) {
            TargetAppLauncher.openTargetAppOrFallback(app, pkg)
        }
        app.startService(
            Intent(app, OverlayControllerService::class.java).apply {
                action = OverlayControllerService.ACTION_START_QUICK_RECORD
                putExtra(OverlayControllerService.EXTRA_SCRIPT_ID, script.id)
            }
        )
    }

    fun openOverlayPermissionSettings() {
        app.startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${app.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openAccessibilitySettings() {
        app.startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun checkForUpdates(isManual: Boolean) {
        if (_checkingUpdates.value) return
        val cfg = currentUpdateConfig()
        if (!isManual && cfg.isPlaceholder) return

        viewModelScope.launch {
            _checkingUpdates.value = true
            _updateStatusMessage.value = "Checking GitHub Releases..."
            val result = updater.fetchRemoteManifest(cfg)
            _checkingUpdates.value = false
            val now = System.currentTimeMillis()
            repo.updateSettings { it.copy(lastUpdateCheckAt = now) }

            result.onSuccess { manifest ->
                if (manifest != null) {
                    repo.updateSettings {
                        it.copy(
                            latestCheckedVersionName = manifest.versionName,
                            latestCheckedVersionCode = manifest.versionCode
                        )
                    }
                    val show = UpdateValidator.shouldShowUpdateDialog(
                        installedCode = BuildConfig.VERSION_CODE,
                        remote = manifest,
                        lastDismissedCode = settings.value.lastDismissedUpdateCode,
                        alreadyPromptedInSession = promptedThisSession,
                        isManualCheck = isManual
                    )
                    if (show) {
                        promptedThisSession = true
                        _remoteManifest.value = manifest
                        _updateStatusMessage.value = "Update available: v${manifest.versionName}"
                    } else {
                        _updateStatusMessage.value = "Update v${manifest.versionName} available (deferred)."
                    }
                } else {
                    repo.updateSettings {
                        it.copy(
                            latestCheckedVersionName = BuildConfig.VERSION_NAME,
                            latestCheckedVersionCode = BuildConfig.VERSION_CODE
                        )
                    }
                    _updateStatusMessage.value = "Detect Flow v${BuildConfig.VERSION_NAME} is up to date."
                }
            }.onFailure { err ->
                _updateStatusMessage.value = if (isManual) {
                    err.message ?: "Unable to reach GitHub Releases."
                } else {
                    null
                }
            }
        }
    }

    fun startUpdateDownload() {
        val manifest = _remoteManifest.value ?: return
        viewModelScope.launch {
            updater.downloadAndVerifyApk(manifest, settings.value.wifiOnlyUpdates)
        }
    }

    fun dismissUpdateDialogLater() {
        val manifest = _remoteManifest.value ?: return
        if (!manifest.mandatoryUpdate) {
            repo.updateSettings { it.copy(lastDismissedUpdateCode = manifest.versionCode) }
            _remoteManifest.value = null
            updater.resetState()
        }
    }

    fun cancelUpdateDownload() {
        updater.cancelDownload()
    }

    fun openUnknownAppsSettings() {
        app.startActivity(ApkInstallHelper.createUnknownAppsSettingsIntent(app))
    }

    fun installVerifiedApk() {
        val ready = downloadState.value as? UpdateDownloadState.ReadyToInstall ?: return
        ApkInstallHelper.launchOfficialPackageInstaller(app, ready.apkFile)
            .onSuccess {
                _remoteManifest.value = null
            }
            .onFailure { err ->
                _statusBanner.value = err.message ?: "Unable to launch package installer."
            }
    }

    private fun runStartupUpdateCheckIfEnabled() {
        if (startupCheckDone) return
        startupCheckDone = true
        if (settings.value.checkUpdatesOnStart) {
            checkForUpdates(isManual = false)
        }
    }

    private fun currentUpdateConfig(): UpdateConfig {
        val s = settings.value
        val channel = if (s.releaseChannel.equals("BETA", ignoreCase = true)) {
            ReleaseChannel.BETA
        } else {
            ReleaseChannel.STABLE
        }
        return UpdateConfig(
            githubOwner = s.githubOwner.ifBlank { "fluxsmith000" },
            githubRepository = s.githubRepository.ifBlank { "detect-flow-android" },
            releaseChannel = channel
        )
    }

    private fun cloneActionWithNewId(action: AutomationAction): AutomationAction {
        val newId = "act_${System.currentTimeMillis()}"
        return when (action) {
            is AutomationAction.TapAction -> action.copy(id = newId, title = "${action.title} (Copy)")
            is AutomationAction.LongPressAction -> action.copy(id = newId, title = "${action.title} (Copy)")
            is AutomationAction.DoubleTapAction -> action.copy(id = newId, title = "${action.title} (Copy)")
            is AutomationAction.SwipeAction -> action.copy(id = newId, title = "${action.title} (Copy)")
            is AutomationAction.DragAction -> action.copy(id = newId, title = "${action.title} (Copy)")
            is AutomationAction.WaitAction -> action.copy(id = newId, title = "${action.title} (Copy)")
            is AutomationAction.ImageDetectionAction -> action.copy(id = newId, title = "${action.title} (Copy)")
            is AutomationAction.TextDetectionAction -> action.copy(id = newId, title = "${action.title} (Copy)")
            is AutomationAction.CoordinateTapAction -> action.copy(id = newId, title = "${action.title} (Copy)")
            is AutomationAction.GlobalBackAction -> action.copy(id = newId)
            is AutomationAction.GlobalHomeAction -> action.copy(id = newId)
            is AutomationAction.OpenAppAction -> action.copy(id = newId)
            is AutomationAction.LoopAction -> action.copy(id = newId)
            is AutomationAction.ConditionAction -> action.copy(id = newId)
            is AutomationAction.PinchAction -> action.copy(id = newId)
        }
    }

    private fun updateActionEnabledFlag(action: AutomationAction, enabled: Boolean): AutomationAction =
        when (action) {
            is AutomationAction.TapAction -> action.copy(enabled = enabled)
            is AutomationAction.LongPressAction -> action.copy(enabled = enabled)
            is AutomationAction.DoubleTapAction -> action.copy(enabled = enabled)
            is AutomationAction.SwipeAction -> action.copy(enabled = enabled)
            is AutomationAction.DragAction -> action.copy(enabled = enabled)
            is AutomationAction.WaitAction -> action.copy(enabled = enabled)
            is AutomationAction.ImageDetectionAction -> action.copy(enabled = enabled)
            is AutomationAction.TextDetectionAction -> action.copy(enabled = enabled)
            is AutomationAction.CoordinateTapAction -> action.copy(enabled = enabled)
            is AutomationAction.GlobalBackAction -> action.copy(enabled = enabled)
            is AutomationAction.GlobalHomeAction -> action.copy(enabled = enabled)
            is AutomationAction.OpenAppAction -> action.copy(enabled = enabled)
            is AutomationAction.LoopAction -> action.copy(enabled = enabled)
            is AutomationAction.ConditionAction -> action.copy(enabled = enabled)
            is AutomationAction.PinchAction -> action.copy(enabled = enabled)
        }
}
