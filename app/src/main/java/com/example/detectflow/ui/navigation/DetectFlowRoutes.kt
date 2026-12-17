package com.example.detectflow.ui.navigation

/**
 * Complete navigation map covering all Detect Flow screens & sub-workflows.
 */
object DetectFlowRoutes {
    const val HOME = "home"
    const val CREATE_SCRIPT = "create_script"
    const val SCRIPT_DETAILS = "script_details/{scriptId}"
    const val VISUAL_TIMELINE = "visual_timeline/{scriptId}"
    const val ADD_ACTION = "add_action/{scriptId}?insertIndex={insertIndex}"
    const val EDIT_ACTION = "edit_action/{scriptId}/{actionIndex}"
    const val CALIBRATION = "calibration/{scriptId}?actionIndex={actionIndex}"
    const val TEST_ONCE = "test_once/{scriptId}/{actionIndex}"
    const val VERSION_HISTORY = "version_history/{scriptId}"
    const val PROFILES = "profiles"
    const val SETTINGS = "settings"
    const val OVERLAY_SETTINGS = "overlay_settings"
    const val DETECTION_SETTINGS = "detection_settings"
    const val SAFE_MODE = "safe_mode"
    const val BATTERY_MODE = "battery_mode"
    const val ABOUT = "about"

    fun scriptDetails(scriptId: String): String = "script_details/$scriptId"
    fun visualTimeline(scriptId: String): String = "visual_timeline/$scriptId"
    fun addAction(scriptId: String, insertIndex: Int = -1): String =
        "add_action/$scriptId?insertIndex=$insertIndex"
    fun editAction(scriptId: String, actionIndex: Int): String =
        "edit_action/$scriptId/$actionIndex"
    fun calibration(scriptId: String, actionIndex: Int = -1): String =
        "calibration/$scriptId?actionIndex=$actionIndex"
    fun testOnce(scriptId: String, actionIndex: Int): String =
        "test_once/$scriptId/$actionIndex"
    fun versionHistory(scriptId: String): String = "version_history/$scriptId"
}
