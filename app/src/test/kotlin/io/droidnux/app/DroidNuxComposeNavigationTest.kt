package io.droidnux.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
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

        composeRule.onNodeWithText("M2 Independent Execution & Terminal").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_terminal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("terminal_env_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Registered Execution Engines").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()

        composeRule.onNodeWithTag("nav_workspace").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("New Note").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_capabilities").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Capabilities & Permissions").assertIsDisplayed()
        composeRule.onNodeWithText("Workstation").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("capabilities_list")
            .performScrollToNode(hasText("Native Terminal & PTY (L0 Bionic)"))
        composeRule.onNodeWithText("Native Terminal & PTY (L0 Bionic)").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_diagnostics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostics_copy_full_report").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostics_checklist_header").assertIsDisplayed()
        composeRule.onNodeWithText("Preview & Export").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Strictly excluded").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Appearance & Language").assertIsDisplayed()
    }
}
