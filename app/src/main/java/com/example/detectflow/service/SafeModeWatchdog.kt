package com.example.detectflow.service

data class SafeModeLimits(
    val maxRuntimeMinutes: Int = 15,
    val maxLoopCount: Int = 50,
    val maxActionCount: Int = 250,
    val stopOnUserTouch: Boolean = true,
    val stopOnTargetAppClose: Boolean = true,
    val stopOnTargetAppChange: Boolean = true,
    val stopOnAccessibilityDisconnect: Boolean = true,
    val pauseOnRotate: Boolean = true
)

class SafeModeWatchdog(private val limits: SafeModeLimits) {
    fun checkRuntimeExceeded(elapsedMs: Long): Boolean =
        elapsedMs >= limits.maxRuntimeMinutes * 60_000L

    fun checkActionCountExceeded(executedSteps: Int): Boolean =
        executedSteps > limits.maxActionCount
}
