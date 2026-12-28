package com.snapsort.app.core.data.classify

import com.snapsort.app.domain.model.ScreenshotCategory
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One weighted keyword/phrase in an asset list. */
@Serializable
data class WeightedTerm(
    val term: String,
    val weight: Int = 1
)

/** One weighted regex pattern in an asset list. */
@Serializable
data class WeightedPattern(
    val regex: String,
    val weight: Int = 1,
    val label: String = ""
)

/** Per-category weighted keywords + patterns from one asset file. */
@Serializable
data class CategoryKeywords(
    val keywords: List<WeightedTerm> = emptyList(),
    val patterns: List<WeightedPattern> = emptyList()
)

/** Shape of `assets/keywords/*.json` files (one per language/region). */
@Serializable
data class KeywordListFile(
    val language: String = "",
    val region: String? = null,
    val categories: Map<String, CategoryKeywords> = emptyMap()
)

/**
 * Merged, ready-to-score keyword lists: one entry per category.
 * Region files overlay language files (same term/regex replaces
 * the weight), so `en_US.json` only carries its differences.
 */
class KeywordLists(
    val byCategory: Map<ScreenshotCategory, CategoryKeywords>
) {
    val isEmpty: Boolean get() = byCategory.values.all {
        it.keywords.isEmpty() && it.patterns.isEmpty()
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Parses one asset file's JSON. Unknown categories ignored. */
        fun parse(jsonText: String): KeywordLists {
            val file = json.decodeFromString<KeywordListFile>(jsonText)
            val parsed = file.categories.mapNotNull { (name, keywords) ->
                ScreenshotCategory.fromStored(name)?.let { it to keywords }
            }.toMap()
            return KeywordLists(parsed)
        }

        /**
         * Overlays [other] onto this list: per category, terms and
         * patterns are keyed case-insensitively by term/regex, so a
         * region file can re-weight a base-language term.
         */
        fun merge(base: KeywordLists, other: KeywordLists): KeywordLists {
            val categories = ScreenshotCategory.entries.map { category ->
                val baseKeywords = base.byCategory[category]
                val otherKeywords = other.byCategory[category]
                val terms = linkedMapOf<String, WeightedTerm>()
                baseKeywords?.keywords.orEmpty().forEach { terms[it.term.lowercase()] = it }
                otherKeywords?.keywords.orEmpty().forEach { terms[it.term.lowercase()] = it }
                val patterns = linkedMapOf<String, WeightedPattern>()
                baseKeywords?.patterns.orEmpty().forEach { patterns[it.regex] = it }
                otherKeywords?.patterns.orEmpty().forEach { patterns[it.regex] = it }
                category to CategoryKeywords(
                    keywords = terms.values.toList(),
                    patterns = patterns.values.toList()
                )
            }.toMap()
            return KeywordLists(categories)
        }
    }
}
