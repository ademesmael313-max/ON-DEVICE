package com.snapsort.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.snapsort.app.MainActivity
import com.snapsort.app.R
import com.snapsort.app.core.common.MediaPermission
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Folders end-to-end: seeds receipt-like screenshots, runs the
 * real scan → OCR → classify pipeline during onboarding, then
 * opens the built-in Receipts folder and expects the seeded
 * screenshot inside it.
 */
@RunWith(AndroidJUnit4::class)
class FoldersFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        UiTestSupport.resetAppState(
            mediaPermission = MediaPermission.requiredPermission(),
            notificationsGranted = true
        )
        UiTestSupport.deleteSeededScreenshots()
        // Receipt keywords (assets/keywords/en.json): receipt 5 +
        // total 2 + currency pattern 2 + "thank you for shopping" 4
        // comfortably clears the classifier's accept threshold.
        UiTestSupport.seedScreenshot(
            "Screenshot_seed_receipt1.png",
            listOf("RECEIPT", "TOTAL ETB 5000", "Thank you for shopping")
        )
        UiTestSupport.seedScreenshot(
            "Screenshot_seed_receipt2.png",
            listOf("INVOICE", "Subtotal 250", "TOTAL 250", "Payment paid")
        )
        UiTestSupport.seedScreenshot(
            "Screenshot_seed_bus.png",
            listOf("Bus ticket", "Route 12", "Seat 4A")
        )
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
    }

    @Test
    fun receiptsFolderContainsSeededScreenshots() {
        scenario = launchMainActivity()
        composeRule.driveOnboardingToHomeAfterScan()

        composeRule
            .onNodeWithContentDescription(
                UiTestSupport.stringRes(R.string.nav_folders_content_description)
            )
            .performClick()

        // Built-in folder seeded by the first classification pass.
        composeRule.waitUntilTextExists("Receipts", timeoutMs = 30_000)

        // FolderCard is clickable; tap its label's center.
        composeRule
            .onNodeWithText("Receipts")
            .performTouchInput { click(center) }

        composeRule.onNodeWithText("Receipts").assertIsDisplayed()
        composeRule.waitUntilDescEquals("Screenshot_seed_receipt1.png")
    }
}
