package fi.tuska.beerclock.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import fi.tuska.beerclock.MainActivity
import org.junit.Rule
import org.junit.Test

/**
 * TEST-04 UI smoke flows: pins basic navigation behavior before the ARCH-01
 * (ViewModel) and ARCH-02 (snackbar host) refactors.
 *
 * Assumes an English system locale.
 * Run manually: ./gradlew :composeApp:connectedDebugAndroidTest
 */
class UiSmokeTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    /**
     * The connected-test run reinstalls the app with fresh data, so the
     * first screen is the disclosure agreement.
     */
    private fun dismissDisclosureIfShown() {
        rule.waitForIdle()
        if (rule.onAllNodesWithText("Understood").fetchSemanticsNodes().isNotEmpty()) {
            rule.onNodeWithText("Understood").performClick()
            rule.waitForIdle()
        }
    }

    @Test
    fun bottomBarTabsNavigateWithoutCrash() {
        dismissDisclosureIfShown()
        rule.onNodeWithText("Today").assertIsDisplayed()

        rule.onNodeWithText("History").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("History").assertIsDisplayed()

        rule.onNodeWithText("Statistics").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Statistics").assertIsDisplayed()

        rule.onNodeWithText("Today").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Today").assertIsDisplayed()
    }

    @Test
    fun tabSwitchRoundTripKeepsHomeAlive() {
        dismissDisclosureIfShown()
        // Home → History → Home twice; catches crashes from ViewModel
        // recreation on replaceAll navigation
        repeat(2) {
            rule.onNodeWithText("History").performClick()
            rule.waitForIdle()
            rule.onNodeWithText("Today").performClick()
            rule.waitForIdle()
        }
        rule.onNodeWithText("Today").assertIsDisplayed()
    }
}
