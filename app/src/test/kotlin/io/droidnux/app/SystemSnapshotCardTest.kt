package io.droidnux.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.droidnux.app.ui.components.SystemSnapshotCard
import io.droidnux.app.ui.theme.DroidNuxTheme
import io.droidnux.core.model.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w480dp-h1600dp")
class SystemSnapshotCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun snapshotExposesHonestGraphicsStateAndActions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var refreshed = false
        var opened = false
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                SystemSnapshotCard(
                    activeSessions = 0,
                    loadedModelName = null,
                    runtimeAvailable = false,
                    device = null,
                    hardwareSnapshot = null,
                    onOpenRuntime = { opened = true },
                    onRefresh = { refreshed = true },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(context.getString(R.string.home_pulse_hardware))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.home_pulse_checking))
            .assertIsDisplayed()
        composeRule.onNodeWithText("Compute GPU", substring = true).assertDoesNotExist()

        composeRule.onNodeWithTag("system_snapshot_refresh_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("system_snapshot_hardware_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertTrue("Snapshot refresh action was not invoked", refreshed)
        assertTrue("Hardware details action was not invoked", opened)
    }
}
