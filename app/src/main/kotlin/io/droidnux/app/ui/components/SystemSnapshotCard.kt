package io.droidnux.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.droidnux.app.R
import io.droidnux.core.model.DeviceProfile
import io.droidnux.core.hardware.HardwareCapabilitySnapshot

/** Command Center snapshot backed only by the latest values captured in [io.droidnux.app.ui.MainUiState]. */
@Composable
fun SystemSnapshotCard(
    activeSessions: Int,
    loadedModelName: String?,
    runtimeAvailable: Boolean,
    device: DeviceProfile?,
    hardwareSnapshot: HardwareCapabilitySnapshot?,
    onOpenRuntime: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val checking = stringResource(R.string.home_pulse_checking)
    val unavailable = stringResource(R.string.home_pulse_ai_unavailable)
    val graphicsValue = hardwareSnapshot?.let { snapshot ->
        when {
            snapshot.vulkan.deviceName.isNotBlank() -> snapshot.vulkan.deviceName
            snapshot.graphicsApi.probeSucceeded && snapshot.graphicsApi.glesRenderer.isNotBlank() ->
                snapshot.graphicsApi.glesRenderer
            else -> unavailable
        }
    } ?: checking
    val ramValue = if (device != null) {
        stringResource(
            R.string.home_pulse_ram_thermal,
            device.availableRamMb,
            device.totalRamMb,
            device.thermalStatus,
        )
    } else {
        unavailable
    }
    val signalsValue = if (device != null) {
        stringResource(
            R.string.home_pulse_device_signals,
            stringResource(if (device.isPowerSaveMode) R.string.home_pulse_on else R.string.home_pulse_off),
            stringResource(if (device.isLowMemory) R.string.home_pulse_yes else R.string.home_pulse_no),
        )
    } else {
        unavailable
    }

    SubsystemHeader(
        title = stringResource(R.string.home_pulse_title),
        actionLabel = stringResource(R.string.home_pulse_refresh),
        onAction = onRefresh,
        actionTestTag = "system_snapshot_refresh_button",
        modifier = modifier,
    )
    DroidNuxCard {
        KeyValueRow(
            label = stringResource(R.string.home_pulse_shell),
            value = if (activeSessions > 0) {
                stringResource(R.string.home_pulse_shell_running, activeSessions)
            } else {
                stringResource(R.string.home_pulse_shell_ready)
            },
            monospaceValue = false,
        )
        KeyValueRow(
            label = stringResource(R.string.home_pulse_ai),
            value = when {
                loadedModelName != null -> stringResource(R.string.home_pulse_ai_loaded, loadedModelName)
                runtimeAvailable -> stringResource(R.string.home_pulse_ai_ready)
                else -> unavailable
            },
            monospaceValue = false,
        )
        KeyValueRow(
            label = stringResource(R.string.home_pulse_hardware),
            value = graphicsValue,
            monospaceValue = false,
        )
        KeyValueRow(
            label = stringResource(R.string.home_pulse_device),
            value = ramValue,
            monospaceValue = false,
        )
        KeyValueRow(
            label = stringResource(R.string.home_pulse_device_signals_label),
            value = signalsValue,
            monospaceValue = false,
        )
        FilledTonalButton(
            onClick = onOpenRuntime,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("system_snapshot_hardware_button"),
        ) {
            Text(stringResource(R.string.home_open_hardware))
        }
    }
}
