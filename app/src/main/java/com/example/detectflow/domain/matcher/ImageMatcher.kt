package com.example.detectflow.domain.matcher

import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.Rect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class MatchResult(
    val found: Boolean,
    val confidence: Float,
    val matchRect: Rect?,
    val centerPoint: PointF?,
    val processingTimeMs: Long,
    val failureReason: String? = null
)

interface ImageMatcher {
    suspend fun findMatch(
        screenshot: Bitmap,
        template: Bitmap,
        region: Rect?,
        threshold: Float,
        grayscale: Boolean = false
    ): MatchResult
}

/**
 * Local, zero-dependency, cancellable two-pass template matcher.
 * Coarse stride scan followed by fine pixel refinement to minimize CPU load on mobile devices.
 */
class LocalPixelImageMatcher : ImageMatcher {
    override suspend fun findMatch(
        screenshot: Bitmap,
        template: Bitmap,
        region: Rect?,
        threshold: Float,
        grayscale: Boolean
    ): MatchResult = withContext(Dispatchers.Default) {
        val startNs = System.nanoTime()
        val sW = screenshot.width
        val sH = screenshot.height
        val tW = template.width
        val tH = template.height

        if (tW < 12 || tH < 12) {
            return@withContext MatchResult(false, 0f, null, null, elapsedMs(startNs), "Template image too small (<12px)")
        }
        if (tW > sW || tH > sH) {
            return@withContext MatchResult(false, 0f, null, null, elapsedMs(startNs), "Template exceeds screen dimensions")
        }

        val minX = region?.left?.coerceIn(0, sW - tW) ?: 0
        val minY = region?.top?.coerceIn(0, sH - tH) ?: 0
        val maxX = region?.let { (it.right - tW).coerceIn(minX, sW - tW) } ?: (sW - tW)
        val maxY = region?.let { (it.bottom - tH).coerceIn(minY, sH - tH) } ?: (sH - tH)

        val screenPixels = IntArray(sW * sH)
        val templatePixels = IntArray(tW * tH)
        screenshot.getPixels(screenPixels, 0, sW, 0, 0, sW, sH)
        template.getPixels(templatePixels, 0, tW, 0, 0, tW, tH)

        val coarseStride = max(2, min(tW, tH) / 6)
        val stepX = max(1, tW / 14)
        val stepY = max(1, tH / 14)

        fun scoreAt(ox: Int, oy: Int, sx: Int, sy: Int): Float {
            var diff = 0L
            var count = 0
            var ty = 0
            while (ty < tH) {
                val sRow = (oy + ty) * sW
                val tRow = ty * tW
                var tx = 0
                while (tx < tW) {
                    val sp = screenPixels[sRow + ox + tx]
                    val tp = templatePixels[tRow + tx]
                    val sr = (sp ushr 16) and 0xFF
                    val sg = (sp ushr 8) and 0xFF
                    val sb = sp and 0xFF
                    val tr = (tp ushr 16) and 0xFF
                    val tg = (tp ushr 8) and 0xFF
                    val tb = tp and 0xFF

                    diff += if (grayscale) {
                        val sLum = (299 * sr + 587 * sg + 114 * sb) / 1000
                        val tLum = (299 * tr + 587 * tg + 114 * tb) / 1000
                        abs(sLum - tLum)
                    } else {
                        (abs(sr - tr) + abs(sg - tg) + abs(sb - tb)) / 3
                    }
                    count++
                    tx += sx
                }
                ty += sy
            }
            val mad = diff.toFloat() / max(1, count)
            return (1f - mad / 255f).coerceIn(0f, 1f)
        }

        var bestX = minX
        var bestY = minY
        var bestScore = -1f

        var y = minY
        while (y <= maxY) {
            coroutineContext.ensureActive()
            var x = minX
            while (x <= maxX) {
                val sc = scoreAt(x, y, stepX, stepY)
                if (sc > bestScore) {
                    bestScore = sc
                    bestX = x
                    bestY = y
                }
                x += coarseStride
            }
            y += coarseStride
        }

        val fineStepX = max(1, tW / 24)
        val fineStepY = max(1, tH / 24)
        for (fy in max(minY, bestY - coarseStride)..min(maxY, bestY + coarseStride)) {
            coroutineContext.ensureActive()
            for (fx in max(minX, bestX - coarseStride)..min(maxX, bestX + coarseStride)) {
                val sc = scoreAt(fx, fy, fineStepX, fineStepY)
                if (sc > bestScore) {
                    bestScore = sc
                    bestX = fx
                    bestY = fy
                }
            }
        }

        val rect = Rect(bestX, bestY, bestX + tW, bestY + tH)
        val found = bestScore >= threshold
        MatchResult(
            found = found,
            confidence = bestScore,
            matchRect = rect,
            centerPoint = PointF(rect.exactCenterX(), rect.exactCenterY()),
            processingTimeMs = elapsedMs(startNs),
            failureReason = if (found) null else "Confidence below threshold"
        )
    }

    private fun elapsedMs(startNs: Long): Long = max(1L, (System.nanoTime() - startNs) / 1_000_000L)
}
