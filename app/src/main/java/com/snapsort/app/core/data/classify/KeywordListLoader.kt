package com.snapsort.app.core.data.classify

import android.content.Context
import com.snapsort.app.core.common.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject

/**
 * Loads editable keyword lists from `assets/keywords/` for the
 * device locale: generic English fallback, then the language file,
 * then the language+region file, each overlaying the previous.
 * Missing files are skipped; a total miss yields empty lists and
 * the classifier simply files everything under Needs review.
 */
class KeywordListLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    suspend fun load(locale: Locale = Locale.getDefault()): KeywordLists =
        withContext(ioDispatcher) {
            val language = locale.language.lowercase()
            val region = locale.country.uppercase()
            val candidates = buildList {
                if (language != "en") add("$KEYWORD_DIR/en.json")
                if (language.isNotEmpty()) add("$KEYWORD_DIR/$language.json")
                if (language.isNotEmpty() && region.isNotEmpty()) {
                    add("$KEYWORD_DIR/${language}_$region.json")
                }
            }.distinct()

            var merged = KeywordLists(emptyMap())
            for (path in candidates) {
                val text = runCatching {
                    context.assets.open(path).bufferedReader().use { it.readText() }
                }.getOrNull() ?: continue
                runCatching { KeywordLists.parse(text) }.getOrNull()?.let { parsed ->
                    merged = KeywordLists.merge(merged, parsed)
                }
            }
            merged
        }

    companion object {
        const val KEYWORD_DIR = "keywords"
    }
}
