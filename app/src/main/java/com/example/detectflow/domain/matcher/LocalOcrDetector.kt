package com.example.detectflow.domain.matcher

import com.example.detectflow.domain.model.NormalizedRect

enum class TextMatchMode { EXACT, CONTAINS, CASE_INSENSITIVE }

data class OcrTextCandidate(
    val text: String,
    val bounds: NormalizedRect,
    val confidence: Float = 0.95f
)

data class OcrMatchResult(
    val found: Boolean,
    val matchedText: String?,
    val confidence: Float,
    val matchRect: NormalizedRect?,
    val failureReason: String? = null
)

/**
 * 100% local on-device text matcher (zero cloud APIs, zero network uploads).
 * Pairs with bundled on-device ML Kit TextRecognition or local OCR recognizer.
 */
object LocalOcrDetector {
    fun match(
        candidates: List<OcrTextCandidate>,
        targetText: String,
        mode: TextMatchMode,
        threshold: Float,
        searchRegion: NormalizedRect?
    ): OcrMatchResult {
        val needle = targetText.trim()
        if (needle.isEmpty()) {
            return OcrMatchResult(false, null, 0f, null, "Target text cannot be empty.")
        }
        val scoped = if (searchRegion == null) candidates else candidates.filter { c ->
            val cx = c.bounds.x + c.bounds.width / 2f
            val cy = c.bounds.y + c.bounds.height / 2f
            cx >= searchRegion.x && cx <= searchRegion.x + searchRegion.width &&
                cy >= searchRegion.y && cy <= searchRegion.y + searchRegion.height
        }
        for (c in scoped) {
            val hit = when (mode) {
                TextMatchMode.EXACT -> c.text.trim() == needle
                TextMatchMode.CONTAINS -> c.text.contains(needle, ignoreCase = false)
                TextMatchMode.CASE_INSENSITIVE -> c.text.contains(needle, ignoreCase = true)
            }
            if (hit && c.confidence >= threshold) {
                return OcrMatchResult(true, c.text, c.confidence, c.bounds)
            }
        }
        return OcrMatchResult(
            found = false,
            matchedText = null,
            confidence = 0f,
            matchRect = null,
            failureReason = "Text \"$needle\" not matched locally inside region."
        )
    }
}
