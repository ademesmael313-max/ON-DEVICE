package com.snapsort.app.ui

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
 * Search over real OCR: seeds screenshots into MediaStore, lets
 * the genuine scan → OCR pipeline index them during onboarding,
 * then searches for a word only present in the seeded receipt.
 */
@RunWith(AndroidJUnit4::class)
class SearchFlowTest {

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
        UiTestSupport.seedScreenshot(
            "Screenshot_seed_receipt.png",
            listOf("ZEBRA MARKET", "RECEIPT", "TOTAL ETB 5000", "Thank you for shopping")
        )
        UiTestSupport.seedScreenshot(
            "Screenshot_seed_coffee.png",
            listOf("Coffee shop", "Latte 450")
        )
        UiTestSupport.seedScreenshot(
            "Screenshot_seed_bus.png",
            listOf("Bus ticket", "Route 12")
        )
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
    }

    @Test
    fun searchFindsSeededOcrText() {
        scenario = launchMainActivity()
        composeRule.driveOnboardingToHomeAfterScan()

        // Bottom-bar Search tab (the Home app-bar search button shares
        // the same content description, so take the first match).
        composeRule
            .onAllNodesWithContentDescription(
                UiTestSupport.stringRes(R.string.nav_search_content_description)
            )[0]
            .performClick()

        composeRule.waitUntilTextExists(R.string.search_hint)
        composeRule.onNode(hasSetTextAction()).performTextInput("zebra")

        // OCR ran over the seeded bitmap; its snippet contains the word.
        composeRule.waitUntilTextExists("ZEBRA", timeoutMs = 30_000)
    }
}
