package io.droidnux.app

import android.content.Context
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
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

    @Test
    fun cancelActionHasTalkBackLabelAndRemainsClickable() {
        var cancelled = false
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                AssistantCore(
                    state = MainUiState(),
                    onCancelGeneration = { cancelled = true },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Stop generation").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_cancel_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(cancelled)
    }

    @Test
    fun reducedMotionSettingUsesStaticAssistantVisual() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val resolver = context.contentResolver
        val originalScale = Settings.Global.getFloat(
            resolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        try {
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
            composeRule.setContent {
                DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                    AssistantCore(state = MainUiState(isLoadingLlama = true))
                }
            }
            composeRule.waitForIdle()

            // The assistant row merges descendants for TalkBack. Inspect the unmerged tree so
            // these assertions observe the visual itself and cannot pass against the parent row.
            composeRule.onNodeWithTag(
                "assistant_core_visual_reduced_motion",
                useUnmergedTree = true,
            ).assertIsDisplayed()
            composeRule.onNodeWithTag(
                "assistant_core_visual_motion",
                useUnmergedTree = true,
            ).assertDoesNotExist()
        } finally {
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, originalScale)
        }
    }
}
