package com.snapsort.app.core.data.classify

import com.snapsort.app.domain.classify.ClassificationResult
import com.snapsort.app.domain.classify.ScreenshotClassifier
import com.snapsort.app.domain.model.ScreenshotCategory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Weighted rule-based classifier over merged keyword lists.
 *
 * Scoring: each term contributes `weight × occurrences` (capped at
 * [MAX_OCCURRENCES] per term) counted case-insensitively; each
 * regex pattern likewise. A screenshot is **accepted** into its
 * top category only when the winner is strong ([MIN_WINNING_SCORE])
 * and clearly ahead ([MIN_MARGIN] over the runner-up). Anything
 * weaker — blank text, a single hint, a tie — goes to Needs
 * review with a capped confidence, never a guessed folder.
 *
 * Confidence blends dominance (winner vs runner-up), share of
 * total score, and strength (absolute score); accepted results
 * report at least 0.5, rejected ones at most 0.49.
 *
 * Lists load lazily on first use (asset I/O happens once per
 * process) — via [KeywordListLoader] on Android, or directly from
 * parsed lists in tests ([fromLists]).
 */
class RuleBasedClassifier(
    private val listsLoader: suspend () -> KeywordLists
) : ScreenshotClassifier {

    private val loadMutex = Mutex()

    @Volatile
    private var compiledLists: CompiledLists? = null

    constructor(lists: KeywordLists) : this({ lists })

    override suspend fun classify(text: String): ClassificationResult {
        val lists = compiledLists ?: loadMutex.withLock {
            compiledLists ?: CompiledLists(listsLoader()).also { compiledLists = it }
        }
        return lists.classify(text)
    }

    /** Compiled (regex-ready) view of the keyword lists. */
    private class CompiledLists(lists: KeywordLists) {
        private val termsByCategory: Map<ScreenshotCategory, List<WeightedTerm>> =
            lists.byCategory.mapValues { (_, keywords) ->
                keywords.keywords.filter { it.term.trim().length >= MIN_TERM_LENGTH }
            }
        private val patternsByCategory: Map<ScreenshotCategory, List<Pair<Regex, Int>>> =
            lists.byCategory.mapValues { (_, keywords) ->
                keywords.patterns.mapNotNull { pattern ->
                    runCatching {
                        Regex(pattern.regex, RegexOption.IGNORE_CASE) to pattern.weight
                    }.getOrNull()
                }
            }

        fun classify(text: String): ClassificationResult {
            val trimmed = text.trim()
            if (trimmed.length < MIN_TEXT_LENGTH) {
                return ClassificationResult(null, 0f, emptyMap())
            }
            val lowered = trimmed.lowercase()
            val scores = ScreenshotCategory.entries.associateWith { category ->
                scoreCategory(category, lowered, trimmed)
            }
            val ranked = scores.entries.sortedByDescending { it.value }
            val top = ranked.first()
            val secondScore = ranked.getOrNull(1)?.value ?: 0
            val total = scores.values.sum().coerceAtLeast(1)

            val dominance = if (top.value > 0) {
                (top.value - secondScore).toFloat() / top.value
            } else {
                0f
            }
            val share = top.value.toFloat() / total
            val strength = top.value / (top.value + STRENGTH_SMOOTHING)
            val raw = 0.45f * dominance + 0.30f * share + 0.25f * strength

            val accepted = top.value >= MIN_WINNING_SCORE &&
                (top.value - secondScore) >= MIN_MARGIN
            return if (accepted) {
                ClassificationResult(
                    category = top.key,
                    confidence = raw.coerceIn(0.5f, 0.99f),
                    scores = scores
                )
            } else {
                ClassificationResult(
                    category = null,
                    confidence = raw.coerceAtMost(0.49f),
                    scores = scores
                )
            }
        }

        private fun scoreCategory(
            category: ScreenshotCategory,
            loweredText: String,
            originalText: String
        ): Int {
            var score = 0
            for (term in termsByCategory[category].orEmpty()) {
                val needle = term.term.trim().lowercase()
                if (needle.isEmpty()) continue
                var occurrences = 0
                var fromIndex = 0
                while (occurrences < MAX_OCCURRENCES) {
                    val found = loweredText.indexOf(needle, fromIndex)
                    if (found < 0) break
                    occurrences++
                    fromIndex = found + needle.length
                }
                score += term.weight * occurrences
            }
            for ((regex, weight) in patternsByCategory[category].orEmpty()) {
                val matches = regex.findAll(originalText).take(MAX_OCCURRENCES).count()
                score += weight * matches
            }
            return score
        }
    }

    companion object {
        const val MIN_TERM_LENGTH = 3
        const val MIN_TEXT_LENGTH = 12
        const val MIN_WINNING_SCORE = 6
        const val MIN_MARGIN = 4
        const val MAX_OCCURRENCES = 3
        const val STRENGTH_SMOOTHING = 4f

        /** Test/production convenience: classifier over fixed lists. */
        fun fromLists(lists: KeywordLists): RuleBasedClassifier =
            RuleBasedClassifier(lists)
    }
}
