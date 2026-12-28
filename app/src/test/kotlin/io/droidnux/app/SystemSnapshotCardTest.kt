package io.droidnux.app

import android.content.Context
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.droidnux.app.ui.components.SystemSnapshotCard
import io.droidnux.app.ui.theme.DroidNuxTheme
import io.droidnux.core.model.DeviceProfile
import io.droidnux.core.model.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h800dp")
class SystemSnapshotCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun snapshotUsesCapturedValuesAndDoesNotInferGpuCompute() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val device = DeviceProfile(
            manufacturer = "Example",
            model = "Test Device",
            androidRelease = "15",
            androidApi = 35,
            primaryAbi = "arm64-v8a",
            supportedAbis = listOf("arm64-v8a"),
            totalRamMb = 8192L,
            availableRamMb = 2048L,
            isLowMemory = false,
            thermalStatus = "NONE",
            isPowerSaveMode = true,
            workspacePartitionFreeMb = 1024L,
        )
        var refreshed = false
        var opened = false
        composeRule.setContent {
            DroidNuxTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                SystemSnapshotCard(
                    activeSessions = 0,
                    loadedModelName = null,
                    runtimeAvailable = false,
                    device = device,
                    hardwareSnapshot = null,
                    onOpenRuntime = { opened = true },
                    onRefresh = { refreshed = true },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(
            context.getString(R.string.home_pulse_ram_thermal, 2048L, 8192L, "NONE"),
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(
                R.string.home_pulse_device_signals,
                context.getString(R.string.home_pulse_on),
                context.getString(R.string.home_pulse_no),
            ),
        ).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.home_pulse_checking))
            .assertIsDisplayed()
        composeRule.onNodeWithText("Compute GPU", substring = true).assertDoesNotExist()

        composeRule.onNodeWithText(context.getString(R.string.home_pulse_refresh))
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.home_open_hardware))
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(refreshed)
        assertTrue(opened)
    }
}
