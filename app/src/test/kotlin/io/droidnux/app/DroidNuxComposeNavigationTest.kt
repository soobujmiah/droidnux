package io.droidnux.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import io.droidnux.app.ui.DroidNuxApp
import io.droidnux.app.ui.DroidNuxViewModel
import io.droidnux.app.ui.theme.DroidNuxTheme
import io.droidnux.core.model.ThemeMode
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp", application = DroidNuxApplication::class)
class DroidNuxComposeNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var viewModel: DroidNuxViewModel

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>() as DroidNuxApplication
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        viewModel = DroidNuxViewModel(context.container)
    }

    @Test
    fun navigationAndCoreScreens_renderWithoutErrors() {
        composeRule.setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                DroidNuxApp(state = state, viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_core").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasText("Quick Actions"))
        composeRule.onNodeWithText("Quick Actions").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_terminal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("terminal_env_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Registered Execution Engines").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()

        composeRule.onNodeWithTag("nav_ai").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_assistant_presence").assertIsDisplayed()
        composeRule.onNodeWithText("Chat").assertIsDisplayed()
        composeRule.onNodeWithText("Models").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_import_model_button").assertIsDisplayed()
        composeRule.onNodeWithText("Search").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_run_rerank_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_workspace").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("New Note").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_run_selftest_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasText("Appearance & Language"))
        composeRule.onNodeWithText("Appearance & Language").assertIsDisplayed()

        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasText("Diagnostics"))
        composeRule.onNodeWithText("Diagnostics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostics_copy_full_report").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostics_checklist_header").assertIsDisplayed()
        composeRule.onNodeWithText("Preview & Export").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Strictly excluded").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()

        // Regression test: tapping Home from a nested Settings sub-screen must return directly to Home.
        composeRule.onNodeWithTag("nav_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_list")
            .performScrollToNode(hasTestTag("home_hero_card"))
        composeRule.onNodeWithTag("home_hero_card").assertIsDisplayed()
    }
}
