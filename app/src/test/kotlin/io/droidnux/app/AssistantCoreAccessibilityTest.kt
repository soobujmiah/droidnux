package io.droidnux.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.AssistantCore
import io.droidnux.app.ui.theme.DroidNuxTheme
import io.droidnux.core.model.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AssistantCoreAccessibilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun stateDescriptionIsMergedAndOpenActionRemainsAccessible() {
        var opened = false
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                AssistantCore(
                    state = MainUiState(),
                    onOpenAssistant = { opened = true },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription(
            "IDLE — READY. Choose a local model or configure an opt-in provider.",
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_open_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(opened)
    }
}
