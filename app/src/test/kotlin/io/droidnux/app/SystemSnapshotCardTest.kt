package io.droidnux.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import io.droidnux.app.ui.components.SystemSnapshotCard
import io.droidnux.app.ui.theme.DroidNuxTheme
import io.droidnux.core.model.ThemeMode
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
    fun snapshotExposesHonestGraphicsAndUnavailableStates() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                SystemSnapshotCard(
                    activeSessions = 0,
                    loadedModelName = null,
                    runtimeAvailable = false,
                    device = null,
                    hardwareSnapshot = null,
                    onOpenRuntime = {},
                    onRefresh = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(context.getString(R.string.home_pulse_hardware))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.home_pulse_checking))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.home_pulse_refresh))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.home_open_hardware))
            .assertIsDisplayed()
        composeRule.onNodeWithText("Compute GPU", substring = true).assertDoesNotExist()
    }
}
