package io.droidnux.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.theme.DroidNuxDesignTokens

/** Task-oriented Command Center hero backed only by existing runtime/settings state. */
@Composable
fun CommandCenterHeader(
    state: MainUiState,
    onOpenAssistant: () -> Unit,
    onOpenRuntime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val connectivityLabel = when {
        state.settings.offlineMode -> stringResource(R.string.home_offline_mode_badge)
        state.settings.networkOptIn -> stringResource(R.string.home_network_opt_in_badge)
        else -> stringResource(R.string.home_local_first_badge)
    }
    val connectivityContainer = when {
        state.settings.offlineMode -> MaterialTheme.colorScheme.secondaryContainer
        state.settings.networkOptIn -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val connectivityContent = when {
        state.settings.offlineMode -> MaterialTheme.colorScheme.onSecondaryContainer
        state.settings.networkOptIn -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    DroidNuxCard(modifier = modifier.testTag("home_hero_card")) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(DroidNuxDesignTokens.Spacing.S),
        ) {
            Text(
                text = stringResource(R.string.home_command_eyebrow),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusBadge(
                    label = connectivityLabel,
                    containerColor = connectivityContainer,
                    contentColor = connectivityContent,
                    modifier = Modifier.weight(1f),
                )
                state.buildInfo?.let { build ->
                    StatusBadge(
                        label = "v${build.versionName}",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.home_command_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.home_command_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        AssistantCore(
            state = state,
            onOpenAssistant = onOpenAssistant,
        )

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            thickness = DroidNuxDesignTokens.BorderWidth,
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(DroidNuxDesignTokens.Spacing.S),
        ) {
            Text(
                text = stringResource(R.string.home_snapshot_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(
                onClick = onOpenRuntime,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_system_status_button"),
            ) {
                Text(stringResource(R.string.assistant_system_status))
            }
        }
    }
}
