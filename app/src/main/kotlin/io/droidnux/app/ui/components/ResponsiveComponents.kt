package io.droidnux.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Two related controls side by side only when both columns have enough room. Narrow screens and
 * large font scales get the same controls in a single column instead of forcing horizontal overflow.
 */
@Composable
fun ResponsiveTwoColumn(
    modifier: Modifier = Modifier,
    minColumnWidth: Dp = 220.dp,
    spacing: Dp = 10.dp,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (maxWidth >= minColumnWidth * 2 + spacing) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
            ) {
                Box(modifier = Modifier.weight(1f), propagateMinConstraints = true) { first() }
                Box(modifier = Modifier.weight(1f), propagateMinConstraints = true) { second() }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                Box(modifier = Modifier.fillMaxWidth(), propagateMinConstraints = true) { first() }
                Box(modifier = Modifier.fillMaxWidth(), propagateMinConstraints = true) { second() }
            }
        }
    }
}

/** A wrapping action row for chips, icon buttons and other independently sized controls. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResponsiveActionRow(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        content()
    }
}
