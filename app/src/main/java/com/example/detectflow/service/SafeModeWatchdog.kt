package com.example.detectflow.service

import com.example.detectflow.domain.model.SafeModeConfig

class SafeModeWatchdog(private val config: SafeModeConfig) {
    fun checkRuntimeExceeded(elapsedMs: Long): Boolean =
        elapsedMs >= config.maxRuntimeMinutes.coerceAtLeast(1) * 60_000L

    fun checkActionCountExceeded(executedSteps: Int): Boolean =
        executedSteps > config.maxActionCount.coerceAtLeast(1)

    fun checkLoopCountExceeded(loopIteration: Int): Boolean =
        loopIteration > config.maxLoopCount.coerceAtLeast(1)
}
