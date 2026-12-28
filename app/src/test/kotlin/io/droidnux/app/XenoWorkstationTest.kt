package io.droidnux.app

import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.components.XenoExpandableSection
import io.droidnux.app.ui.components.XenoOperationRibbon
import io.droidnux.app.ui.components.XenoTelemetryConstellation
import io.droidnux.app.ui.theme.DroidNuxTheme
import io.droidnux.app.ui.theme.shouldAnimateXeno
import io.droidnux.core.model.ThemeMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
class XenoWorkstationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun motionPolicyOnlyAnimatesWhenAllowedAndRequested() {
        assertTrue(shouldAnimateXeno(animate = true, reducedMotion = false))
        assertFalse(shouldAnimateXeno(animate = true, reducedMotion = true))
        assertFalse(shouldAnimateXeno(animate = false, reducedMotion = false))
    }

    @Test
    fun missingTelemetrySnapshotsRemainExplicitlyUnsampled() {
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                XenoTelemetryConstellation(
                    state = MainUiState(effectiveModelQuotaBytes = 0L),
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("NOT SAMPLED").assertCountEquals(3)
    }

    @Test
    fun operationRibbonUsesRealGeneratingState() {
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                XenoOperationRibbon(state = MainUiState(isGeneratingText = true))
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Assistant generation in progress").assertIsDisplayed()
    }

    @Test
    fun expandableEvidenceRegionOpensWithoutChangingItsContent() {
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                XenoExpandableSection(title = "Evidence") {
                    Text(
                        text = "Measured details",
                        modifier = Modifier.testTag("xeno_test_details"),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("xeno_test_details").assertDoesNotExist()

        composeRule.onNodeWithTag("xeno_expandable_header").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("xeno_test_details").assertIsDisplayed()
        composeRule.onNodeWithTag("xeno_expandable_header").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("xeno_test_details").assertDoesNotExist()
    }
}
