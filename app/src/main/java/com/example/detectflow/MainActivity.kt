package com.example.detectflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.detectflow.ui.navigation.DetectFlowRoutes
import com.example.detectflow.ui.screens.*
import com.example.detectflow.ui.theme.DetectFlowTheme
import com.example.detectflow.ui.update.UpdateDialog
import com.example.detectflow.ui.viewmodel.DetectFlowViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        setContent {
            val vm: DetectFlowViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val scripts by vm.scripts.collectAsStateWithLifecycle()
            val profiles by vm.profiles.collectAsStateWithLifecycle()
            val installedApps by vm.installedApps.collectAsStateWithLifecycle()
            val installedVersionLabel by vm.installedVersionLabel.collectAsStateWithLifecycle()
            val accessibilityConnected by vm.accessibilityConnected.collectAsStateWithLifecycle()
            val checkingUpdates by vm.checkingUpdates.collectAsStateWithLifecycle()
            val updateStatusMessage by vm.updateStatusMessage.collectAsStateWithLifecycle()
            val remoteManifest by vm.remoteManifest.collectAsStateWithLifecycle()
            val downloadState by vm.downloadState.collectAsStateWithLifecycle()
            val calibrationPoint by vm.calibrationPoint.collectAsStateWithLifecycle()
            val lastTestResult by vm.lastTestResult.collectAsStateWithLifecycle()
            val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()

            var overlayGranted by remember { mutableStateOf(vm.hasOverlayPermission()) }
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val obs = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        overlayGranted = vm.hasOverlayPermission()
                        vm.refreshVersionAndPermissions()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
            }

            val snackbarHostState = remember { SnackbarHostState() }
            LaunchedEffect(statusBanner) {
                statusBanner?.let { msg ->
                    snackbarHostState.showSnackbar(msg)
                    vm.clearStatusBanner()
                }
            }

            DetectFlowTheme(darkTheme = settings.darkTheme) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route
                val isWide = LocalConfiguration.current.screenWidthDp >= 600
                val showTopLevelNav = currentRoute in setOf(
                    DetectFlowRoutes.HOME,
                    DetectFlowRoutes.PROFILES,
                    DetectFlowRoutes.SETTINGS,
                    DetectFlowRoutes.ABOUT
                )

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (showTopLevelNav && !isWide) {
                                NavigationBar {
                                    NavigationBarItem(
                                        selected = currentRoute == DetectFlowRoutes.HOME,
                                        onClick = { navController.navigate(DetectFlowRoutes.HOME) { launchSingleTop = true } },
                                        icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                                        label = { Text("Home") }
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == DetectFlowRoutes.PROFILES,
                                        onClick = { navController.navigate(DetectFlowRoutes.PROFILES) { launchSingleTop = true } },
                                        icon = { Icon(Icons.Rounded.Layers, contentDescription = "Profiles") },
                                        label = { Text("Profiles") }
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == DetectFlowRoutes.SETTINGS,
                                        onClick = { navController.navigate(DetectFlowRoutes.SETTINGS) { launchSingleTop = true } },
                                        icon = { Icon(Icons.Rounded.Settings, contentDescription = "Settings") },
                                        label = { Text("Settings") }
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == DetectFlowRoutes.ABOUT,
                                        onClick = { navController.navigate(DetectFlowRoutes.ABOUT) { launchSingleTop = true } },
                                        icon = { Icon(Icons.Rounded.Info, contentDescription = "About") },
                                        label = { Text("About") }
                                    )
                                }
                            }
                        }
                    ) { outerPadding ->
                        Row(modifier = Modifier.fillMaxSize().padding(outerPadding)) {
                            if (showTopLevelNav && isWide) {
                                NavigationRail {
                                    NavigationRailItem(
                                        selected = currentRoute == DetectFlowRoutes.HOME,
                                        onClick = { navController.navigate(DetectFlowRoutes.HOME) { launchSingleTop = true } },
                                        icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                                        label = { Text("Home") }
                                    )
                                    NavigationRailItem(
                                        selected = currentRoute == DetectFlowRoutes.PROFILES,
                                        onClick = { navController.navigate(DetectFlowRoutes.PROFILES) { launchSingleTop = true } },
                                        icon = { Icon(Icons.Rounded.Layers, contentDescription = "Profiles") },
                                        label = { Text("Profiles") }
                                    )
                                    NavigationRailItem(
                                        selected = currentRoute == DetectFlowRoutes.SETTINGS,
                                        onClick = { navController.navigate(DetectFlowRoutes.SETTINGS) { launchSingleTop = true } },
                                        icon = { Icon(Icons.Rounded.Settings, contentDescription = "Settings") },
                                        label = { Text("Settings") }
                                    )
                                    NavigationRailItem(
                                        selected = currentRoute == DetectFlowRoutes.ABOUT,
                                        onClick = { navController.navigate(DetectFlowRoutes.ABOUT) { launchSingleTop = true } },
                                        icon = { Icon(Icons.Rounded.Info, contentDescription = "About") },
                                        label = { Text("About") }
                                    )
                                }
                            }

                            NavHost(
                                navController = navController,
                                startDestination = DetectFlowRoutes.HOME,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            ) {
                                // 1. Home Dashboard
                                composable(DetectFlowRoutes.HOME) {
                                    HomeDashboardScreen(
                                        scripts = scripts,
                                        profiles = profiles,
                                        settings = settings,
                                        installedVersionLabel = installedVersionLabel,
                                        overlayGranted = overlayGranted,
                                        accessibilityConnected = accessibilityConnected,
                                        checkingUpdates = checkingUpdates,
                                        updateStatusMessage = updateStatusMessage,
                                        onCreateScript = { navController.navigate(DetectFlowRoutes.CREATE_SCRIPT) },
                                        onOpenScriptDetails = { id -> navController.navigate(DetectFlowRoutes.scriptDetails(id)) },
                                        onPlayScript = { script -> vm.launchScriptOverlay(script) },
                                        onQuickRecord = { script -> vm.launchQuickRecordOverlay(script) },
                                        onDuplicateScript = { id -> vm.duplicateScript(id) },
                                        onDeleteScript = { s -> vm.deleteScript(s.id) },
                                        onOpenSettings = { navController.navigate(DetectFlowRoutes.SETTINGS) },
                                        onOpenProfiles = { navController.navigate(DetectFlowRoutes.PROFILES) },
                                        onOpenOverlaySettings = { navController.navigate(DetectFlowRoutes.OVERLAY_SETTINGS) },
                                        onRequestOverlayPermission = { vm.openOverlayPermissionSettings() },
                                        onOpenAccessibilitySettings = { vm.openAccessibilitySettings() },
                                        onCheckUpdates = { vm.checkForUpdates(isManual = true) }
                                    )
                                }

                                // 2. Script Creation Screen
                                composable(DetectFlowRoutes.CREATE_SCRIPT) {
                                    CreateScriptScreen(
                                        profiles = profiles,
                                        defaultProfileId = settings.activeProfileId,
                                        defaultBatteryMode = settings.batteryMode,
                                        onSave = { name, desc, profileId, mode ->
                                            vm.createScript(name, desc, profileId, mode) { newId ->
                                                navController.navigate(DetectFlowRoutes.scriptDetails(newId)) {
                                                    popUpTo(DetectFlowRoutes.CREATE_SCRIPT) { inclusive = true }
                                                }
                                            }
                                        },
                                        onCancel = { navController.popBackStack() }
                                    )
                                }

                                // 3. Script Details Screen
                                composable(
                                    route = DetectFlowRoutes.SCRIPT_DETAILS,
                                    arguments = listOf(navArgument("scriptId") { type = NavType.StringType })
                                ) { entry ->
                                    val scriptId = entry.arguments?.getString("scriptId").orEmpty()
                                    val script = scripts.firstOrNull { it.id == scriptId }
                                    val versions by remember(scriptId) {
                                        vm.observeVersionsForScript(scriptId)
                                    }.collectAsStateWithLifecycle(initialValue = emptyList())

                                    ScriptDetailsScreen(
                                        script = script,
                                        profiles = profiles,
                                        versions = versions,
                                        installedApps = installedApps,
                                        confirmDelete = settings.safeMode.confirmBeforeDestructiveActions,
                                        onBack = { navController.popBackStack() },
                                        onUpdateScript = { updated -> vm.updateScript(updated, "Updated details") },
                                        onPlayOverApp = { s -> vm.launchScriptOverlay(s) },
                                        onQuickRecord = { s -> vm.launchQuickRecordOverlay(s) },
                                        onOpenTimeline = { navController.navigate(DetectFlowRoutes.visualTimeline(scriptId)) },
                                        onOpenAddAction = { navController.navigate(DetectFlowRoutes.addAction(scriptId)) },
                                        onOpenTestOnce = { idx -> navController.navigate(DetectFlowRoutes.testOnce(scriptId, idx)) },
                                        onOpenVersionHistory = { navController.navigate(DetectFlowRoutes.versionHistory(scriptId)) },
                                        onOpenCalibration = { navController.navigate(DetectFlowRoutes.calibration(scriptId)) },
                                        onDuplicate = {
                                            vm.duplicateScript(scriptId) { copyId ->
                                                navController.navigate(DetectFlowRoutes.scriptDetails(copyId))
                                            }
                                        },
                                        onDelete = {
                                            vm.deleteScript(scriptId) {
                                                navController.popBackStack(DetectFlowRoutes.HOME, inclusive = false)
                                            }
                                        }
                                    )
                                }

                                // 4. Settings Hub
                                composable(DetectFlowRoutes.SETTINGS) {
                                    SettingsScreen(
                                        settings = settings,
                                        installedVersionLabel = installedVersionLabel,
                                        checkingUpdates = checkingUpdates,
                                        updateStatusMessage = updateStatusMessage,
                                        overlayGranted = overlayGranted,
                                        accessibilityConnected = accessibilityConnected,
                                        onBack = { navController.popBackStack() },
                                        onUpdateSettings = { fn -> vm.updateSettings(fn) },
                                        onOpenOverlaySettings = { navController.navigate(DetectFlowRoutes.OVERLAY_SETTINGS) },
                                        onOpenDetectionSettings = { navController.navigate(DetectFlowRoutes.DETECTION_SETTINGS) },
                                        onOpenSafeMode = { navController.navigate(DetectFlowRoutes.SAFE_MODE) },
                                        onOpenBatteryMode = { navController.navigate(DetectFlowRoutes.BATTERY_MODE) },
                                        onOpenAbout = { navController.navigate(DetectFlowRoutes.ABOUT) },
                                        onCheckUpdates = { vm.checkForUpdates(isManual = true) },
                                        onOpenOverlayPermission = { vm.openOverlayPermissionSettings() },
                                        onOpenAccessibilitySettings = { vm.openAccessibilitySettings() }
                                    )
                                }

                                // 5. Profiles Screen
                                composable(DetectFlowRoutes.PROFILES) {
                                    ProfilesScreen(
                                        profiles = profiles,
                                        scripts = scripts,
                                        installedApps = installedApps,
                                        activeProfileId = settings.activeProfileId,
                                        confirmDelete = settings.safeMode.confirmBeforeDestructiveActions,
                                        onBack = { navController.popBackStack() },
                                        onSelectActive = { id -> vm.selectActiveProfile(id) },
                                        onSaveProfile = { p -> vm.saveProfile(p) },
                                        onDuplicateProfile = { p -> vm.duplicateProfile(p) },
                                        onDeleteProfile = { id -> vm.deleteProfile(id) }
                                    )
                                }

                                // 7. Overlay Settings
                                composable(DetectFlowRoutes.OVERLAY_SETTINGS) {
                                    OverlaySettingsScreen(
                                        overlay = settings.overlaySettings,
                                        onBack = { navController.popBackStack() },
                                        onSave = { ov -> vm.updateSettings { it.copy(overlaySettings = ov) } }
                                    )
                                }

                                // 8. Add Action Screen (14 types)
                                composable(
                                    route = DetectFlowRoutes.ADD_ACTION,
                                    arguments = listOf(
                                        navArgument("scriptId") { type = NavType.StringType },
                                        navArgument("insertIndex") { type = NavType.IntType; defaultValue = -1 }
                                    )
                                ) { entry ->
                                    val scriptId = entry.arguments?.getString("scriptId").orEmpty()
                                    val insertIndex = entry.arguments?.getInt("insertIndex") ?: -1
                                    AddActionScreen(
                                        settings = settings,
                                        onBack = { navController.popBackStack() },
                                        onSelectAction = { action ->
                                            val currCount = scripts.firstOrNull { it.id == scriptId }?.actions?.size ?: 0
                                            val targetIndex = if (insertIndex >= 0) insertIndex else currCount
                                            vm.addOrInsertAction(scriptId, action, insertIndex)
                                            navController.navigate(DetectFlowRoutes.editAction(scriptId, targetIndex)) {
                                                popUpTo(DetectFlowRoutes.ADD_ACTION) { inclusive = true }
                                            }
                                        }
                                    )
                                }

                                // 8b. Edit Action Screen
                                composable(
                                    route = DetectFlowRoutes.EDIT_ACTION,
                                    arguments = listOf(
                                        navArgument("scriptId") { type = NavType.StringType },
                                        navArgument("actionIndex") { type = NavType.IntType }
                                    )
                                ) { entry ->
                                    val scriptId = entry.arguments?.getString("scriptId").orEmpty()
                                    val actionIndex = entry.arguments?.getInt("actionIndex") ?: 0
                                    val script = scripts.firstOrNull { it.id == scriptId }
                                    val action = script?.actions?.getOrNull(actionIndex)
                                    ActionEditorScreen(
                                        action = action,
                                        installedApps = installedApps,
                                        onBack = { navController.popBackStack() },
                                        onCalibrateCoordinate = {
                                            navController.navigate(DetectFlowRoutes.calibration(scriptId, actionIndex))
                                        },
                                        onTestOnce = {
                                            navController.navigate(DetectFlowRoutes.testOnce(scriptId, actionIndex))
                                        },
                                        onSave = { updated ->
                                            vm.updateActionAt(scriptId, actionIndex, updated)
                                            navController.popBackStack()
                                        }
                                    )
                                }

                                // 9. Visual Script Timeline
                                composable(
                                    route = DetectFlowRoutes.VISUAL_TIMELINE,
                                    arguments = listOf(navArgument("scriptId") { type = NavType.StringType })
                                ) { entry ->
                                    val scriptId = entry.arguments?.getString("scriptId").orEmpty()
                                    val script = scripts.firstOrNull { it.id == scriptId }
                                    VisualTimelineScreen(
                                        script = script,
                                        confirmDelete = settings.safeMode.confirmBeforeDestructiveActions,
                                        onBack = { navController.popBackStack() },
                                        onAddActionAt = { idx -> navController.navigate(DetectFlowRoutes.addAction(scriptId, idx)) },
                                        onEditAction = { idx -> navController.navigate(DetectFlowRoutes.editAction(scriptId, idx)) },
                                        onDuplicateAction = { idx -> vm.duplicateActionAt(scriptId, idx) },
                                        onDeleteAction = { idx -> vm.deleteActionAt(scriptId, idx) },
                                        onMoveAction = { from, to -> vm.moveAction(scriptId, from, to) },
                                        onToggleEnabled = { idx -> vm.toggleActionEnabled(scriptId, idx) },
                                        onTestOnce = { idx -> navController.navigate(DetectFlowRoutes.testOnce(scriptId, idx)) },
                                        onLaunchOverlay = { s -> vm.launchScriptOverlay(s) }
                                    )
                                }

                                // 10. Detection Settings
                                composable(DetectFlowRoutes.DETECTION_SETTINGS) {
                                    DetectionSettingsScreen(
                                        detection = settings.detectionSettings,
                                        onBack = { navController.popBackStack() },
                                        onSave = { det -> vm.updateSettings { it.copy(detectionSettings = det) } }
                                    )
                                }

                                // 11. Coordinate Calibration Screen
                                composable(
                                    route = DetectFlowRoutes.CALIBRATION,
                                    arguments = listOf(
                                        navArgument("scriptId") { type = NavType.StringType },
                                        navArgument("actionIndex") { type = NavType.IntType; defaultValue = -1 }
                                    )
                                ) { entry ->
                                    val scriptId = entry.arguments?.getString("scriptId").orEmpty()
                                    val actionIndex = entry.arguments?.getInt("actionIndex") ?: -1
                                    CalibrationScreen(
                                        calibrationPoint = calibrationPoint,
                                        hasTargetAction = actionIndex >= 0,
                                        onBack = { navController.popBackStack() },
                                        onUpdatePoint = { pt -> vm.updateCalibrationPoint(pt) },
                                        onSaveCalibration = { pt ->
                                            vm.updateCalibrationPoint(pt)
                                            if (actionIndex >= 0) {
                                                vm.applyCalibrationToAction(scriptId, actionIndex, pt)
                                            }
                                            navController.popBackStack()
                                        }
                                    )
                                }

                                // 12. Safe Mode Screen
                                composable(DetectFlowRoutes.SAFE_MODE) {
                                    SafeModeScreen(
                                        safeMode = settings.safeMode,
                                        onBack = { navController.popBackStack() },
                                        onSave = { sm -> vm.updateSettings { it.copy(safeMode = sm) } }
                                    )
                                }

                                // 13. Battery Mode Screen
                                composable(DetectFlowRoutes.BATTERY_MODE) {
                                    BatteryModeScreen(
                                        selectedMode = settings.batteryMode,
                                        onBack = { navController.popBackStack() },
                                        onSelect = { mode -> vm.updateSettings { it.copy(batteryMode = mode) } }
                                    )
                                }

                                // 14. Test Once Workflow
                                composable(
                                    route = DetectFlowRoutes.TEST_ONCE,
                                    arguments = listOf(
                                        navArgument("scriptId") { type = NavType.StringType },
                                        navArgument("actionIndex") { type = NavType.IntType }
                                    )
                                ) { entry ->
                                    val scriptId = entry.arguments?.getString("scriptId").orEmpty()
                                    val actionIndex = entry.arguments?.getInt("actionIndex") ?: 0
                                    val script = scripts.firstOrNull { it.id == scriptId }
                                    TestOnceScreen(
                                        script = script,
                                        actionIndex = actionIndex,
                                        lastResult = lastTestResult,
                                        accessibilityConnected = accessibilityConnected,
                                        onBack = { navController.popBackStack() },
                                        onRunTestOnce = { act -> vm.runTestOnce(act) },
                                        onOpenAccessibilitySettings = { vm.openAccessibilitySettings() },
                                        onSaveResultToAction = { updated ->
                                            vm.updateActionAt(scriptId, actionIndex, updated)
                                            vm.showStatus("Saved Test Once result to action")
                                            navController.popBackStack()
                                        }
                                    )
                                }

                                // 15. Version History Screen
                                composable(
                                    route = DetectFlowRoutes.VERSION_HISTORY,
                                    arguments = listOf(navArgument("scriptId") { type = NavType.StringType })
                                ) { entry ->
                                    val scriptId = entry.arguments?.getString("scriptId").orEmpty()
                                    val script = scripts.firstOrNull { it.id == scriptId }
                                    val versions by remember(scriptId) {
                                        vm.observeVersionsForScript(scriptId)
                                    }.collectAsStateWithLifecycle(initialValue = emptyList())

                                    VersionHistoryScreen(
                                        script = script,
                                        versions = versions,
                                        onBack = { navController.popBackStack() },
                                        onRestoreVersion = { ver ->
                                            vm.restoreScriptVersion(ver) { navController.popBackStack() }
                                        },
                                        onDuplicateOldVersion = { ver ->
                                            vm.duplicateScriptVersion(ver) { newId ->
                                                navController.navigate(DetectFlowRoutes.scriptDetails(newId))
                                            }
                                        }
                                    )
                                }

                                // 17. About Screen
                                composable(DetectFlowRoutes.ABOUT) {
                                    AboutScreen(
                                        settings = settings,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }
                        }
                    }

                    // 16. Update Dialog / Screen
                    remoteManifest?.let { manifest ->
                        UpdateDialog(
                            manifest = manifest,
                            downloadState = downloadState,
                            onUpdateNow = { vm.startUpdateDownload() },
                            onLater = { vm.dismissUpdateDialogLater() },
                            onCancelDownload = { vm.cancelUpdateDownload() },
                            onRetryDownload = { vm.startUpdateDownload() },
                            onOpenUnknownAppsSettings = { vm.openUnknownAppsSettings() },
                            onLaunchInstaller = { vm.installVerifiedApk() }
                        )
                    }
                }
            }
        }
    }
}
