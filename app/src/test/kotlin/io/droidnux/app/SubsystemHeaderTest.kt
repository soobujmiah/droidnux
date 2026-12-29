package io.droidnux.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.droidnux.app.ui.components.SubsystemHeader
import io.droidnux.app.ui.theme.DroidNuxTheme
import io.droidnux.core.model.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w240dp-h640dp")
class SubsystemHeaderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun narrowLargeFontHeaderKeepsTitleAndActionAccessible() {
        var refreshed = false
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                DroidNuxTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                    SubsystemHeader(
                        title = "Runtime and hardware controls",
                        subtitle = "Measured values only; unavailable capabilities stay explicit.",
                        actionLabel = "Refresh measurements",
                        onAction = { refreshed = true },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Runtime and hardware controls").assertIsDisplayed()
        composeRule.onNodeWithText("Refresh measurements")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(refreshed)
    }
}
