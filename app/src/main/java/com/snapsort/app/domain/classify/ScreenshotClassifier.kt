package com.snapsort.app.domain.classify

import com.snapsort.app.domain.model.ScreenshotCategory

/**
 * Classifier verdict for one screenshot's OCR text.
 *
 * [category] is null when the result needs review (too little
 * signal, or two categories too close to call): [confidence] is
 * the classifier's confidence in its top guess (0..1) and
 * [scores] the raw per-category weights behind the decision.
 */
data class ClassificationResult(
    val category: ScreenshotCategory?,
    val confidence: Float,
    val scores: Map<ScreenshotCategory, Int>
) {
    val needsReview: Boolean get() = category == null
}

/**
 * On-device, rule-based screenshot classifier. Implementations
 * score weighted keywords/patterns (editable per-language asset
 * lists) and must return a "needs review" verdict rather than
 * guessing when confidence is low.
 */
interface ScreenshotClassifier {
    suspend fun classify(text: String): ClassificationResult
}
