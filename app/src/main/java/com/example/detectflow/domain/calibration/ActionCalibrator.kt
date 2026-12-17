package com.example.detectflow.domain.calibration

import com.example.detectflow.domain.model.NormalizedPoint
import kotlin.math.abs
import kotlin.math.roundToInt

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
        NormalizedPoint(pt.x.coerceIn(0.01f, 0.99f), pt.y.coerceIn(0.01f, 0.99f))

    fun toPixelPoint(pt: NormalizedPoint, widthPx: Int, heightPx: Int): Pair<Int, Int> {
        val clamped = scalePoint(pt)
        return (clamped.x * widthPx.coerceAtLeast(1)).roundToInt() to
            (clamped.y * heightPx.coerceAtLeast(1)).roundToInt()
    }

    fun fromPixelPoint(xPx: Float, yPx: Float, widthPx: Int, heightPx: Int): NormalizedPoint {
        val w = widthPx.coerceAtLeast(1).toFloat()
        val h = heightPx.coerceAtLeast(1).toFloat()
        return scalePoint(NormalizedPoint(xPx / w, yPx / h))
    }
}
