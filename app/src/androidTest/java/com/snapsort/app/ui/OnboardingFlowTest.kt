package com.snapsort.app.ui

import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.snapsort.app.MainActivity
import com.snapsort.app.R
import com.snapsort.app.core.common.MediaPermission
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Onboarding under each photo-access state. The system dialogs
 * are driven with UiAutomator; permissions are pre-set through
 * the shell in [UiTestSupport.resetAppState].
 *
 * The activity is launched manually (not createAndroidComposeRule)
 * so state can be reset before the first frame.
 */
@RunWith(AndroidJUnit4::class)
class OnboardingFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        UiTestSupport.resetAppState(notificationsGranted = true)
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
    }

    private fun launchActivity() {
        scenario = launchMainActivity()
    }

    @Test
    fun deniedAccess_showsNoAccessState_thenBrowseToHome() {
        launchActivity()

        composeRule
            .onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_chaos_title))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_skip))
            .performClick()
        composeRule.waitUntilTextExists(R.string.onboarding_privacy_title)
        composeRule
            .onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_privacy_continue))
            .performClick()

        // System permission dialog (fresh flags): deny it.
        UiTestSupport.clickSystemDialogButton("Don't allow", "Deny", timeoutMs = 12_000)

        composeRule.waitUntilTextExists(R.string.onboarding_scan_no_access)
        composeRule
            .onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_browse))
            .performClick()
        composeRule.waitUntilDescExists(R.string.nav_home_content_description)
    }

    @Test
    fun notNow_skipsPermissionRequest() {
        launchActivity()

        composeRule
            .onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_skip))
            .performClick()
        composeRule.waitUntilTextExists(R.string.onboarding_privacy_title)
        composeRule
            .onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_privacy_not_now))
            .performClick()

        composeRule.waitUntilTextExists(R.string.onboarding_scan_no_access)
        composeRule
            .onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_browse))
            .performClick()
        composeRule.waitUntilDescExists(R.string.nav_home_content_description)
    }

    @Test
    fun fullAccess_scanStepHasAccess() {
        UiTestSupport.resetAppState(
            mediaPermission = MediaPermission.requiredPermission(),
            notificationsGranted = true
        )
        launchActivity()

        composeRule
            .onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_skip))
            .performClick()
        composeRule.waitUntilTextExists(R.string.onboarding_privacy_title)
        composeRule
            .onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_privacy_continue))
            .performClick()

        // Already granted: the launcher answers immediately and the
        // first-scan step runs with access (no no-access message).
        composeRule.waitUntilTextExists(R.string.onboarding_scan_title)
        composeRule
            .onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_scan_no_access))
            .assertDoesNotExist()
    }

    @Test
    fun partialAccess_scanStepHasAccess() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
        UiTestSupport.resetAppState(
            mediaPermission = null,
            partialAccess = true,
            notificationsGranted = true
        )
        launchActivity()

        composeRule
            .onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_skip))
            .performClick()
        composeRule.waitUntilTextExists(R.string.onboarding_privacy_title)
        composeRule
            .onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_privacy_continue))
            .performClick()

        // API 34+ may still show the access picker; choosing limited
        // access (or an immediate partial grant) both leave the app
        // with access, which is what the scan step keys on.
        UiTestSupport.clickSystemDialogButton(
            "Select photos",
            "Select photo",
            "Allow all",
            timeoutMs = 6_000
        )

        composeRule.waitUntilTextExists(R.string.onboarding_scan_title)
        assertFalse(
            composeRule
                .onAllNodesWithText(
                    UiTestSupport.stringRes(R.string.onboarding_scan_no_access),
                    substring = true
                )
                .fetchSemanticsNodes()
                .isNotEmpty()
        )
    }
}
