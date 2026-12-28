package io.droidnux.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.theme.DroidNuxDesignTokens

/**
 * Consistent task-oriented header for existing subsystem screens.
 *
 * The action is deliberately below the title rather than competing with it in a fixed row. This
 * keeps long EN/BN labels and large system font scales from forcing horizontal overflow. The
 * header only presents supplied state; it does not trigger a capability or permission by itself.
 */
@Composable
fun SubsystemHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(DroidNuxDesignTokens.Spacing.Xs),
    ) {
        XenoAccentLabel(text = stringResource(R.string.xeno_subsystem_eyebrow))
        HorizontalDivider(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            thickness = DroidNuxDesignTokens.Xeno.TraceWidth,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DroidNuxDesignTokens.Spacing.S),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = actionLabel)
            }
        }
    }
}
