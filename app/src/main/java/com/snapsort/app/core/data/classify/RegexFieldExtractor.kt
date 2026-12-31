package com.snapsort.app.core.data.classify

import com.snapsort.app.domain.classify.FieldExtractor
import com.snapsort.app.domain.model.ExtractedField
import com.snapsort.app.domain.model.ExtractedFieldType
import javax.inject.Inject

/**
 * Regex-based structured-field extraction from OCR text.
 * Pure and deterministic (unit-tested); every rule is anchored
 * to currency markers, labels, or explicit shapes so lookalike
 * numbers (dates, phone parts) don't cross-contaminate types.
 *
 * Normalizations: amounts become `"<number> <CODE>"` (commas
 * stripped, symbols mapped to currency codes), dates become ISO
 * `yyyy-MM-dd` (day-first unless impossible), phones keep a
 * leading `+` with separators stripped. Results are de-duplicated
 * per (type, value) and capped per type.
 */
class RegexFieldExtractor @Inject constructor() : FieldExtractor {

    override fun extract(text: String): List<ExtractedField> {
        if (text.isBlank()) return emptyList()
        val fields = mutableListOf<ExtractedField>()
        fields += extractAmounts(text)
        fields += extractDates(text)
        fields += extractTransactionIds(text)
        fields += extractPhones(text)
        fields += extractUrls(text)
        fields += extractEmails(text)
        fields += extractAddresses(text)
        return fields.distinctBy { it.type to it.value }
    }

    // --- Amounts -------------------------------------------------

    private fun extractAmounts(text: String): List<ExtractedField> {
        val results = mutableListOf<ExtractedField>()
        for (match in SYMBOL_AMOUNT.findAll(text)) {
            val code = SYMBOL_TO_CODE[match.groupValues[1]] ?: match.groupValues[1]
            addAmount(results, match.groupValues[2], code)
        }
        for (match in SYMBOL_AFTER_AMOUNT.findAll(text)) {
            addAmount(results, match.groupValues[1], "ETB")
        }
        for (match in CODE_FIRST_AMOUNT.findAll(text)) {
            addAmount(results, match.groupValues[2], normalizeCode(match.groupValues[1]))
        }
        for (match in CODE_AFTER_AMOUNT.findAll(text)) {
            addAmount(results, match.groupValues[1], normalizeCode(match.groupValues[2]))
        }
        for (match in LABELED_AMOUNT.findAll(text)) {
            addAmount(results, match.groupValues[1], code = null)
        }
        return results.take(MAX_PER_TYPE)
    }

    private fun normalizeCode(raw: String): String {
        val code = raw.uppercase()
        return if (code == "BIRR") "ETB" else code
    }

    private fun addAmount(
        results: MutableList<ExtractedField>,
        rawNumber: String,
        code: String?
    ) {
        val number = rawNumber.replace(",", "").trim()
        if (number.isEmpty()) return
        val value = if (code.isNullOrBlank()) number else "$number $code"
        val field = ExtractedField(
            id = 0L,
            screenshotId = 0L,
            type = ExtractedFieldType.AMOUNT,
            value = value
        )
        if (results.none { it.value == value }) results += field
    }

    // --- Dates ---------------------------------------------------

    private fun extractDates(text: String): List<ExtractedField> {
        val values = linkedSetOf<String>()
        for (match in ISO_DATE.findAll(text)) {
            val (y, m, d) = match.destructured
            normalizeDate(y.toInt(), m.toInt(), d.toInt())?.let { values += it }
        }
        for (match in NUMERIC_DATE.findAll(text)) {
            val (a, b, yRaw) = match.destructured
            val y = yRaw.toInt().let { if (it < 100) it + 2000 else it }
            var first = a.toInt()
            var second = b.toInt()
            // Day-first by default; swap when only month-first parses.
            if (first > 12 && second <= 12) {
                // already day-first
            } else if (second > 12 && first <= 12) {
                val swap = first; first = second; second = swap
            }
            normalizeDate(y, second, first)?.let { values += it }
        }
        for (match in DAY_MONTH_NAME_DATE.findAll(text)) {
            val (d, monthName, y) = match.destructured
            val month = MONTHS[monthName.lowercase().take(3)] ?: continue
            normalizeDate(y.toInt(), month, d.toInt())?.let { values += it }
        }
        for (match in MONTH_NAME_DAY_DATE.findAll(text)) {
            val (monthName, d, y) = match.destructured
            val month = MONTHS[monthName.lowercase().take(3)] ?: continue
            normalizeDate(y.toInt(), month, d.toInt())?.let { values += it }
        }
        return values.take(MAX_PER_TYPE).map { iso ->
            ExtractedField(0L, 0L, ExtractedFieldType.DATE, iso)
        }
    }

    private fun normalizeDate(year: Int, month: Int, day: Int): String? {
        if (month !in 1..12 || day !in 1..31 || year !in 1900..2100) return null
        return "%04d-%02d-%02d".format(year, month, day)
    }

    // --- Transaction IDs ------------------------------------------

    private fun extractTransactionIds(text: String): List<ExtractedField> {
        val values = linkedSetOf<String>()
        for (match in LABELED_ID.findAll(text)) {
            val value = match.groupValues[1].trimEnd('.', ',', ';', ')')
            val hasLetter = value.any { it.isLetter() }
            if (value.length >= 6 && (hasLetter || value.length >= 8)) {
                values += value
            }
        }
        return values.take(MAX_PER_TYPE).map { value ->
            ExtractedField(0L, 0L, ExtractedFieldType.TRANSACTION_ID, value)
        }
    }

    // --- Phone numbers ---------------------------------------------

    private fun extractPhones(text: String): List<ExtractedField> {
        val values = linkedSetOf<String>()
        for (regex in PHONE_PATTERNS) {
            for (match in regex.findAll(text)) {
                val raw = match.value.trim()
                val digits = raw.filter { it.isDigit() }
                if (digits.length !in 7..15) continue
                // Skip ISO-date lookalikes (2024-01-15).
                if (ISO_DATE.matches(raw)) continue
                val normalized = if (raw.startsWith("+")) "+$digits" else digits
                values += normalized
            }
        }
        return values.take(MAX_PER_TYPE).map { value ->
            ExtractedField(0L, 0L, ExtractedFieldType.PHONE_NUMBER, value)
        }
    }

    // --- URLs / emails -----------------------------------------------

    private fun extractUrls(text: String): List<ExtractedField> {
        val values = linkedSetOf<String>()
        for (match in URL.findAll(text)) {
            val value = match.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']')
            if (value.length >= 8) values += value
        }
        return values.take(MAX_PER_TYPE).map { value ->
            ExtractedField(0L, 0L, ExtractedFieldType.URL, value)
        }
    }

    private fun extractEmails(text: String): List<ExtractedField> {
        val values = linkedSetOf<String>()
        for (match in EMAIL.findAll(text)) values += match.value.lowercase()
        return values.take(MAX_PER_TYPE).map { value ->
            ExtractedField(0L, 0L, ExtractedFieldType.EMAIL, value)
        }
    }

    // --- Addresses ----------------------------------------------------

    private fun extractAddresses(text: String): List<ExtractedField> {
        val values = linkedSetOf<String>()
        val lines = text.lineSequence().toList()
        for ((index, line) in lines.withIndex()) {
            val labelMatch = ADDRESS_LABEL.find(line)
            if (labelMatch != null) {
                val value = labelMatch.groupValues[1].trim()
                if (value.isNotEmpty()) {
                    values += value
                } else {
                    // Value sits on the next ( unlabeled ) line.
                    val next = lines.getOrNull(index + 1)?.trim().orEmpty()
                    if (next.isNotEmpty() && !LABEL_LIKE.containsMatchIn(next)) {
                        values += next
                    }
                }
            }
        }
        for (match in STREET_ADDRESS.findAll(text)) {
            values += match.value.trim().trimEnd('.', ',')
        }
        for (match in PO_BOX.findAll(text)) {
            values += match.value.trim()
        }
        return values.take(MAX_PER_TYPE).map { value ->
            ExtractedField(0L, 0L, ExtractedFieldType.ADDRESS, value)
        }
    }

    private companion object {
        const val MAX_PER_TYPE = 10

        val SYMBOL_TO_CODE = mapOf(
            "$" to "USD", "€" to "EUR", "£" to "GBP", "¥" to "JPY", "ብር" to "ETB"
        )

        /**
         * Amount number in every accepted shape: comma-grouped
         * ("5,000", "1,200.50", "12,500") or plain ("5000",
         * "42.50"). The comma alternative must come first AND
         * must not require a decimal part: previously the first
         * alternative required `.\d{1,2}`, so "5,000" fell
         * through to `\d+` and matched only "5" (and "5,000 ETB"
         * matched "000 ETB").
         */
        private const val AMOUNT_NUMBER =
            "\\d{1,3}(?:,\\d{3})+(?:\\.\\d{1,2})?|\\d+(?:\\.\\d{1,2})?"

        // "$42.50" / "€ 10" / "ብር 5000" / "$1,200"
        val SYMBOL_AMOUNT = Regex(
            "([$€£¥]|ብር)\\s?($AMOUNT_NUMBER)"
        )
        // "5000 ብር" written with the Ethiopic word for birr:
        // a trailing \b cannot be used here because Java regex word
        // boundaries are ASCII-only by default, so Ethiopic letters
        // count as non-word characters and \b never fires after them.
        val SYMBOL_AFTER_AMOUNT = Regex(
            "($AMOUNT_NUMBER)\\s?(ብር)"
        )
        // "ETB 5,000.00" / "USD 42" / "ETB 5000"
        val CODE_FIRST_AMOUNT = Regex(
            "\\b(USD|EUR|GBP|ETB|KES|NGN|AED|INR|JPY|CHF|CAD|AUD|birr)\\s?($AMOUNT_NUMBER)",
            RegexOption.IGNORE_CASE
        )
        // "42.50 USD" / "5000 ETB" / "5,000 ETB"
        val CODE_AFTER_AMOUNT = Regex(
            "\\b($AMOUNT_NUMBER)\\s?(USD|EUR|GBP|ETB|KES|NGN|AED|INR|JPY|CHF|CAD|AUD|birr)\\b",
            RegexOption.IGNORE_CASE
        )
        // "Total: 4250.50" / "Total: 12,500" (currency unknown)
        val LABELED_AMOUNT = Regex(
            "(?:amount|total|paid|balance|price|ወጪ)\\s*[:\\-]?\\s*($AMOUNT_NUMBER)",
            RegexOption.IGNORE_CASE
        )

        val ISO_DATE = Regex("\\b(\\d{4})-(\\d{2})-(\\d{2})\\b")
        val NUMERIC_DATE = Regex(
            "\\b(\\d{1,2})[/\\-](\\d{1,2})[/\\-](\\d{4}|\\d{2})\\b"
        )
        private const val MONTH_NAME =
            "(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*"
        val DAY_MONTH_NAME_DATE = Regex(
            "\\b(\\d{1,2})(?:st|nd|rd|th)?[\\s\\-]+$MONTH_NAME[\\s\\-,]+(\\d{4})\\b",
            RegexOption.IGNORE_CASE
        )
        val MONTH_NAME_DAY_DATE = Regex(
            "\\b$MONTH_NAME\\s+(\\d{1,2})(?:st|nd|rd|th)?,?\\s+(\\d{4})\\b",
            RegexOption.IGNORE_CASE
        )
        val MONTHS = mapOf(
            "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
            "jul" to 7, "aug" to 8, "sep" to 9, "sept" to 9, "oct" to 10,
            "nov" to 11, "dec" to 12
        )

        val LABELED_ID = Regex(
            "(?:transaction|txn|trans|reference|ref|receipt|confirmation|ticket|booking)" +
                "(?:\\s*(?:id|no\\.?|number|code|#))?\\s*[:#\\-]?\\s*" +
                "([A-Za-z0-9][A-Za-z0-9\\-]{4,})",
            RegexOption.IGNORE_CASE
        )

        val PHONE_PATTERNS = listOf(
            // International: +1 415 555 0132, +251 911 234 567
            Regex("\\+\\d{1,3}[\\s-]?\\d{2,4}[\\s-]\\d{3,4}[\\s-]\\d{3,4}"),
            // Parenthesized area code: (415) 555-0132
            Regex("\\(\\d{2,4}\\)[\\s-]?\\d{2,4}[\\s-]\\d{3,4}"),
            // Ethiopian mobile: 0911 234 567 / 911234567 (9XXXXXXXX)
            Regex("\\b(?:\\+251|251|0)?[\\s-]?9\\d{2}[\\s-]?\\d{3}[\\s-]?\\d{3}\\b"),
            // Dashed 3-3-4
            Regex("\\b\\d{3}[\\s-]\\d{3}[\\s-]\\d{4}\\b")
        )

        val URL = Regex("(?:https?://|www\\.)[^\\s<>\"']+")
        val EMAIL = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")

        val ADDRESS_LABEL = Regex(
            "address\\s*[:\\-]\\s*(.*)$",
            setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)
        )
        val LABEL_LIKE = Regex(
            "^\\s*(?:total|amount|date|time|phone|tel|email|name|price|ref|txn)\\b",
            RegexOption.IGNORE_CASE
        )
        val STREET_ADDRESS = Regex(
            "\\b\\d{1,5}\\s+[A-Z][A-Za-z .'-]+?\\b" +
                "(?:street|st|avenue|ave|road|rd|boulevard|blvd|lane|ln|drive|dr|way|place|pl)\\b\\.?",
            RegexOption.IGNORE_CASE
        )
        val PO_BOX = Regex("p\\.?o\\.?\\s*box\\s*\\d+", RegexOption.IGNORE_CASE)
    }
}
