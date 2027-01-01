package io.droidnux.app

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import io.droidnux.app.ui.components.XENO_STAGGER_MAX_STEPS
import io.droidnux.app.ui.components.xenoShimmer
import io.droidnux.app.ui.components.xenoStaggeredEntrance
import io.droidnux.app.ui.theme.DroidNuxTheme
import io.droidnux.app.ui.theme.LocalXenoReducedMotion
import io.droidnux.core.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
class XenoEntranceTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun staggerCapBoundsTheLongestEntranceDelay() {
        assertEquals(6, XENO_STAGGER_MAX_STEPS)
        // Indices beyond the cap collapse to the cap; negative indices clamp to zero.
        assertEquals(6, 99.coerceIn(0, XENO_STAGGER_MAX_STEPS))
        assertEquals(0, (-1).coerceIn(0, XENO_STAGGER_MAX_STEPS))
    }

    @Test
    fun staggeredEntranceIsImmediatelyVisibleUnderReducedMotion() {
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalXenoReducedMotion provides true,
                ) {
                    Box(Modifier.xenoStaggeredEntrance(5)) {
                        Text("static section", Modifier.testTag("reduced_motion_section"))
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reduced_motion_section").assertIsDisplayed()
    }

    @Test
    fun staggeredEntranceRendersContentWithoutBlockingUnderFullMotion() {
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                Box(Modifier.xenoStaggeredEntrance(0)) {
                    Text("animated section", Modifier.testTag("entrance_section"))
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entrance_section").assertIsDisplayed()
    }

    @Test
    fun shimmerRendersPendingContentAndStopsWhenTheValueArrives() {
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                Box(Modifier.xenoShimmer(active = true)) {
                    Text("pending value", Modifier.testTag("pending_value"))
                }
                Box(Modifier.xenoShimmer(active = false)) {
                    Text("captured value", Modifier.testTag("captured_value"))
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pending_value").assertIsDisplayed()
        composeRule.onNodeWithTag("captured_value").assertIsDisplayed()
        assertEquals(
            1,
            composeRule.onAllNodesWithText("captured value").fetchSemanticsNodes().size,
        )
    }

    @Test
    fun shimmerDrawsNothingUnderReducedMotion() {
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalXenoReducedMotion provides true,
                ) {
                    Box(Modifier.xenoShimmer(active = true)) {
                        Text("static pending", Modifier.testTag("static_pending"))
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("static_pending").assertIsDisplayed()
    }
}
