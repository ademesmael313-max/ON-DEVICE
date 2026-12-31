package com.snapsort.app.core.data.classify

import com.snapsort.app.domain.model.ExtractedFieldType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Extractor tests: amounts/currencies, dates, IDs, phones, URLs, addresses. */
class FieldExtractorTest {

    private val extractor = RegexFieldExtractor()

    private fun values(text: String, type: ExtractedFieldType): List<String> =
        extractor.extract(text).filter { it.type == type }.map { it.value }

    @Test
    fun amountsNormalizeCurrencyCodes() {
        val amounts = values(
            "Total: $42.50 paid. ETB 5,000.00 sent. Price 120.75 USD. ብር 300 received. 5000 birr cash.",
            ExtractedFieldType.AMOUNT
        )
        assertTrue("42.50 USD" in amounts)
        assertTrue("5000.00 ETB" in amounts)
        assertTrue("120.75 USD" in amounts)
        assertTrue("300 ETB" in amounts)
        assertTrue("5000 ETB" in amounts)
    }

    @Test
    fun everyAmountFormatWithCurrencyBeforeOrAfter() {
        // Regression table: comma-grouped amounts used to lose
        // everything after the first comma ("ETB 5,000" -> 5).
        val cases = listOf(
            "ETB 5,000" to "5000 ETB",
            "5,000 ETB" to "5000 ETB",
            "ETB 5000" to "5000 ETB",
            "5000 ETB" to "5000 ETB",
            "ETB 1,200.50" to "1200.50 ETB",
            "1,200.50 ETB" to "1200.50 ETB",
            "ETB 12,500" to "12500 ETB",
            "12,500 ETB" to "12500 ETB",
            "5000 ብር" to "5000 ETB",
            "12,500 ብር" to "12500 ETB",
            "5000ብር" to "5000 ETB",
            "\$1,200" to "1200 USD",
            "\$5000" to "5000 USD",
            "\$42.50" to "42.50 USD",
            "USD 42.50" to "42.50 USD",
            "42.50 USD" to "42.50 USD",
            "Total: 12,500" to "12500",
            "Total: 5000" to "5000",
            "Total: 1,200.50" to "1200.50"
        )
        for ((input, expected) in cases) {
            val amounts = values(input, ExtractedFieldType.AMOUNT)
            assertTrue("$input should yield $expected, was $amounts", expected in amounts)
        }
    }

    @Test
    fun commaAmountsDoNotTruncateAtTheComma() {
        // The exact reported misreads:
        assertTrue(values("ETB 5,000", ExtractedFieldType.AMOUNT).none { it == "5 ETB" })
        assertTrue(values("5,000 ETB", ExtractedFieldType.AMOUNT).none { it == "000 ETB" })
        assertTrue(values("5,000 ብር", ExtractedFieldType.AMOUNT).none { it == "000 ETB" })
        assertTrue(values("\$1,200", ExtractedFieldType.AMOUNT).none { it == "1 USD" })
    }

    @Test
    fun labeledAmountsWithoutCurrencyAreKept() {
        val amounts = values("Total: 4250.50\nBalance: 100", ExtractedFieldType.AMOUNT)
        assertTrue("4250.50" in amounts)
        assertTrue("100" in amounts)
    }

    @Test
    fun datesNormalizeToIsoDayFirst() {
        val dates = values(
            "Invoice date 15/01/2024, due 01/15/2024, filed 2024-02-03, meeting Jan 5, 2024 and 5 February 2024.",
            ExtractedFieldType.DATE
        )
        assertTrue("2024-01-15" in dates) // both numeric forms resolve to Jan 15
        assertTrue("2024-02-03" in dates)
        assertTrue("2024-01-05" in dates)
        assertTrue("2024-02-05" in dates)
    }

    @Test
    fun invalidDatesAreRejected() {
        val dates = values("Date: 99/99/2024 and 2024-13-40", ExtractedFieldType.DATE)
        assertTrue(dates.isEmpty())
    }

    @Test
    fun transactionIdsNeedALabel() {
        val ids = values(
            "Transaction ID: FT24ABC12345 please quote Ref: 99887766. Order 42 shipped.",
            ExtractedFieldType.TRANSACTION_ID
        )
        assertTrue("FT24ABC12345" in ids)
        assertTrue("99887766" in ids)
        assertTrue(ids.none { it == "42" })
    }

    @Test
    fun phoneNumbersNormalize() {
        val phones = values(
            "Call +1 415 555 0132 or +251 911 234 567, office (415) 555-0132.",
            ExtractedFieldType.PHONE_NUMBER
        )
        assertTrue("+14155550132" in phones)
        assertTrue("+251911234567" in phones)
        assertTrue("4155550132" in phones)
    }

    @Test
    fun urlsTrimTrailingPunctuationAndEmailsExtract() {
        val text = "Visit www.example.com/path. Details at " +
            "https://shop.example.et/order?id=42, email support@example.com."
        assertTrue("www.example.com/path" in values(text, ExtractedFieldType.URL))
        assertTrue(
            "https://shop.example.et/order?id=42" in values(text, ExtractedFieldType.URL)
        )
        assertEquals(listOf("support@example.com"), values(text, ExtractedFieldType.EMAIL))
    }

    @Test
    fun addressesFromLabelStreetAndPoBox() {
        val addresses = values(
            "Address: 123 Main Street, Addis Ababa\nP.O. Box 4321",
            ExtractedFieldType.ADDRESS
        )
        assertTrue(addresses.any { it.startsWith("123 Main Street") })
        assertTrue(addresses.any { it.contains("4321") })
    }

    @Test
    fun blankTextYieldsNoFieldsAndDuplicatesCollapse() {
        assertTrue(extractor.extract("").isEmpty())
        assertTrue(extractor.extract("   \n  ").isEmpty())
        val amounts = values("$10.00 and again $10.00", ExtractedFieldType.AMOUNT)
        assertEquals(listOf("10.00 USD"), amounts)
    }
}
