package com.example.detectflow.domain.calibration

import com.example.detectflow.domain.model.NormalizedPoint
import kotlin.math.abs

data class ScreenGeometry(
    val widthPx: Int,
    val heightPx: Int,
    val density: Float,
    val orientation: String
) {
    val aspectRatio: Float get() = widthPx.toFloat() / heightPx.coerceAtLeast(1).toFloat()
}

object ActionCalibrator {
    fun needsAspectWarning(recorded: ScreenGeometry, current: ScreenGeometry): Boolean {
        if (recorded.orientation != current.orientation) return true
        val delta = abs(recorded.aspectRatio - current.aspectRatio) / recorded.aspectRatio.coerceAtLeast(0.01f)
        return delta >= 0.15f
    }

    fun scalePoint(pt: NormalizedPoint): NormalizedPoint =
        NormalizedPoint(pt.x.coerceIn(0.02f, 0.98f), pt.y.coerceIn(0.02f, 0.98f))
}
