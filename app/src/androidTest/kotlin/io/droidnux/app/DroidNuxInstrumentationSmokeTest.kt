package io.droidnux.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
        composeRule.onNodeWithText("M2 Independent Execution & Terminal").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_terminal").performClick()
        composeRule.onNodeWithTag("terminal_env_button").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_capabilities").performClick()
        composeRule.onNodeWithText("Capabilities & Permissions").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_diagnostics").performClick()
        composeRule.onNodeWithText("Preview & Export").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.onNodeWithText("Appearance & Language").assertIsDisplayed()
    }
}
