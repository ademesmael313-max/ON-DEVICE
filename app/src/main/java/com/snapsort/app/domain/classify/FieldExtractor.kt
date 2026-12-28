package com.snapsort.app.domain.classify

import com.snapsort.app.domain.model.ExtractedField

/**
 * Pulls structured values (amounts, dates, transaction IDs, phone
 * numbers, URLs, addresses…) out of recognized text. Pure and
 * synchronous: same input, same output, no I/O.
 */
interface FieldExtractor {
    fun extract(text: String): List<ExtractedField>
}
