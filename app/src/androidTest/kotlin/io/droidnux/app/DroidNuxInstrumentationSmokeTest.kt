package io.droidnux.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DroidNuxInstrumentationSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appLaunchesAndNavigatesTopLevelDestinations() {
        composeRule.onNodeWithTag("home_hero_card").assertIsDisplayed()
        // Home is a LazyColumn: the Quick Actions header is an off-screen lazy item and
        // is not composed (let alone displayed) until scrolled into view — asserting
        // visibility without scrolling fails on real device/emulator viewports
        // (observed on API 36 emulator CI; same scroll-aware pattern as settings_list below).
        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasText("Quick Actions"))
        composeRule.onNodeWithText("Quick Actions").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_terminal").performClick()
        composeRule.onNodeWithTag("terminal_env_button").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_ai").performClick()
        composeRule.onNodeWithText("Chat").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_workspace").performClick()
        composeRule.onNodeWithText("New Note").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.onNodeWithTag("settings_run_selftest_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasText("Capabilities"))
        composeRule.onNodeWithText("Capabilities").performClick()
        composeRule.onNodeWithText("Capabilities & Permissions").assertIsDisplayed()
    }
}
