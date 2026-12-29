package io.droidnux.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.droidnux.app.ui.components.ResponsiveTrailingRow
import io.droidnux.app.ui.components.ResponsiveTwoColumn
import io.droidnux.app.ui.components.StatusBadge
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
class ResponsiveComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun twoColumnStacksWhenLargeFontNeedsMoreWidth() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                    ResponsiveTwoColumn(
                        minColumnWidth = 100.dp,
                        spacing = 8.dp,
                        first = {
                            Text(
                                text = "First column",
                                modifier = Modifier.testTag("responsive_first_column"),
                            )
                        },
                        second = {
                            Text(
                                text = "Second column",
                                modifier = Modifier.testTag("responsive_second_column"),
                            )
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val first = composeRule.onNodeWithTag("responsive_first_column").getBoundsInRoot()
        val second = composeRule.onNodeWithTag("responsive_second_column").getBoundsInRoot()
        assertTrue("Large-font columns should stack vertically", second.top >= first.bottom)
    }

    @Test
    fun stackedTrailingActionsRemainVisibleAndClickable() {
        var firstClicked = false
        var secondClicked = false
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                DroidNuxTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                    ResponsiveTrailingRow(
                        minLeadingWidth = 100.dp,
                        minTrailingWidth = 80.dp,
                        leading = {
                            Text(
                                text = "A long leading label that wraps without hiding the action",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("responsive_leading_content"),
                            )
                        },
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { firstClicked = true },
                                    modifier = Modifier.testTag("responsive_trailing_action"),
                                ) {
                                    Text("A")
                                }
                                Button(
                                    onClick = { secondClicked = true },
                                    modifier = Modifier.testTag("responsive_second_trailing_action"),
                                ) {
                                    Text("B")
                                }
                            }
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val leading = composeRule.onNodeWithTag("responsive_leading_content").getBoundsInRoot()
        val firstAction = composeRule.onNodeWithTag("responsive_trailing_action")
        val secondAction = composeRule.onNodeWithTag("responsive_second_trailing_action")
        val firstBounds = firstAction.getBoundsInRoot()
        val secondBounds = secondAction.getBoundsInRoot()
        assertTrue("Trailing actions should move below the leading content", firstBounds.top >= leading.bottom)
        assertTrue("Both trailing actions should remain in the stacked group", secondBounds.top >= leading.bottom)
        firstAction.assertIsDisplayed().performClick()
        secondAction.assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(firstClicked)
        assertTrue(secondClicked)
    }

    @Test
    fun statusBadgeExposesOneMergedTalkBackLabel() {
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    StatusBadge(
                        label = "READY",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("READY").assertIsDisplayed()
    }
}
