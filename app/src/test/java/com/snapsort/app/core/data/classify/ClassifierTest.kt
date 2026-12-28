package com.snapsort.app.core.data.classify

import com.snapsort.app.domain.model.ScreenshotCategory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Classifier tests against the real editable asset lists in
 * `app/src/main/assets/keywords/` — one sample text per category,
 * plus ambiguous/weak cases that must land in Needs review.
 */
class ClassifierTest {

    private fun assetText(name: String): String {
        val candidates = listOf(
            File("src/main/assets/keywords/$name"),
            File("app/src/main/assets/keywords/$name")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("keyword asset not found: $name (cwd=${File(".").absolutePath})")
        return file.readText()
    }

    private suspend fun englishClassifier() = RuleBasedClassifier.fromLists(
        KeywordLists.parse(assetText("en.json"))
    )

    @Test
    fun receiptSampleClassifiesAsReceipt() = runTest {
        val result = englishClassifier().classify(
            """
            Coffee House
            Receipt #1042
            Date: 15/01/2024
            Latte 4.50
            Cappuccino 5.00
            Subtotal 9.50
            Tax 0.95
            Total: $10.45
            Paid by card
            Cashier: Hanna
            Invoice No: 7781
            Thank you for your purchase
            """.trimIndent()
        )
        assertEquals(ScreenshotCategory.RECEIPT, result.category)
        assertTrue(result.confidence >= 0.5f)
    }

    @Test
    fun moneyTransferSampleClassifiesAsMoneyTransfer() = runTest {
        val result = englishClassifier().classify(
            """
            Telebirr Money Transfer Confirmed
            You sent ETB 5,000.00 to Hanna Alemu
            Transaction ID: FT24ABC12345
            Reference number: 99887766
            Successful. Thank you for using mobile money.
            """.trimIndent()
        )
        assertEquals(ScreenshotCategory.MONEY_TRANSFER, result.category)
    }

    @Test
    fun addressSampleClassifiesAsAddress() = runTest {
        val result = englishClassifier().classify(
            """
            Delivery Address
            Name: Abebe Kebede
            House number 214, Bole Road
            Addis Ababa, Woreda 03
            P.O. Box 1234
            Postal code: 1000
            123 Main Street, Springfield
            """.trimIndent()
        )
        assertEquals(ScreenshotCategory.ADDRESS, result.category)
    }

    @Test
    fun noteSampleClassifiesAsNote() = runTest {
        val result = englishClassifier().classify(
            """
            Meeting Notes - Monday
            Agenda: product launch
            To-do list:
            - Book venue
            - Remember to call the printer
            Checklist: slides, budget
            Don't forget the charger
            """.trimIndent()
        )
        assertEquals(ScreenshotCategory.NOTE, result.category)
    }

    @Test
    fun chatSampleClassifiesAsChat() = runTest {
        val result = englishClassifier().classify(
            """
            WhatsApp - Family group chat
            Hanna: Are you coming at 7:30 PM?
            Abebe: Yes, leaving now. See you soon!
            Last seen today at 9:15 pm
            Typing...
            """.trimIndent()
        )
        assertEquals(ScreenshotCategory.CHAT, result.category)
    }

    @Test
    fun ticketSampleClassifiesAsCodeTicket() = runTest {
        val result = englishClassifier().classify(
            """
            Ethiopian Airlines Boarding Pass
            Passenger: Sara Tesfaye
            Flight ET 302  Gate 7  Seat 14A
            Confirmation code: XK7P2Q
            Booking reference: BKG482913
            Date: 20/02/2024  Departure 08:45
            """.trimIndent()
        )
        assertEquals(ScreenshotCategory.CODE_TICKET, result.category)
    }

    @Test
    fun settingsSampleClassifiesAsOther() = runTest {
        val result = englishClassifier().classify(
            """
            Settings
            Wi-Fi: HomeNet connected
            Bluetooth: on
            Airplane mode off
            Battery 82%
            Dark mode enabled
            Software update available
            """.trimIndent()
        )
        assertEquals(ScreenshotCategory.OTHER, result.category)
    }

    @Test
    fun ambiguousReceiptVsTransferGoesToNeedsReview() = runTest {
        // Receipt and money-transfer signals are nearly tied:
        // the classifier must refuse to guess.
        val result = englishClassifier().classify(
            """
            Transfer receipt invoice
            Money sent confirmation
            You sent the money today
            Total amount paid
            """.trimIndent()
        )
        assertNull(result.category)
        assertTrue(result.needsReview)
        assertTrue(result.confidence <= 0.49f)
        val receipt = result.scores.getValue(ScreenshotCategory.RECEIPT)
        val transfer = result.scores.getValue(ScreenshotCategory.MONEY_TRANSFER)
        assertTrue(receipt >= 10 && transfer >= 10)
        assertTrue(kotlin.math.abs(receipt - transfer) < 4)
    }

    @Test
    fun weakSingleHintGoesToNeedsReview() = runTest {
        val result = englishClassifier().classify("This is a ticket to ride and enjoy the music tonight")
        assertNull(result.category)
        assertTrue(result.needsReview)
    }

    @Test
    fun blankAndShortTextsGoToNeedsReview() = runTest {
        val classifier = englishClassifier()
        assertNull(classifier.classify("").category)
        assertNull(classifier.classify("Hello there!").category)
        assertEquals(0f, classifier.classify("   ").confidence)
    }

    @Test
    fun regionOverlayReweightsAndAddsTerms() {
        val merged = KeywordLists.merge(
            KeywordLists.parse(assetText("en.json")),
            KeywordLists.parse(assetText("en_US.json"))
        )
        val transferTerms = merged.byCategory.getValue(ScreenshotCategory.MONEY_TRANSFER)
            .keywords.associate { it.term to it.weight }
        assertEquals(4, transferTerms["venmo"])
        val addressTerms = merged.byCategory.getValue(ScreenshotCategory.ADDRESS)
            .keywords.associate { it.term to it.weight }
        assertEquals(4, addressTerms["zip code"]) // en_US overrides en weight 3
    }

    @Test
    fun amharicReceiptClassifiesAsReceipt() = runTest {
        val merged = KeywordLists.merge(
            KeywordLists.parse(assetText("en.json")),
            KeywordLists.parse(assetText("am_ET.json"))
        )
        val result = RuleBasedClassifier.fromLists(merged).classify(
            """
            የክፍያ ደረሰኝ
            ሱቅ አዲስ አበባ
            ድምር 450 ብር
            """.trimIndent()
        )
        assertEquals(ScreenshotCategory.RECEIPT, result.category)
        assertNotNull(result.scores[ScreenshotCategory.RECEIPT])
    }
}
