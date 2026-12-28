package io.droidnux.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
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
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val requiredWidth = minColumnWidth * fontScale * 2 + spacing
        if (maxWidth >= requiredWidth) {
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

/**
 * A leading content area with a trailing status or action. Wide screens keep the action beside
 * the content; narrow screens and enlarged fonts place it below instead of squeezing either side.
 */
@Composable
fun ResponsiveTrailingRow(
    modifier: Modifier = Modifier,
    minLeadingWidth: Dp = 180.dp,
    minTrailingWidth: Dp = 96.dp,
    spacing: Dp = 8.dp,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val requiredWidth = (minLeadingWidth + minTrailingWidth) * fontScale + spacing
        if (maxWidth >= requiredWidth) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), propagateMinConstraints = true) { leading() }
                Box(
                    modifier = Modifier.wrapContentWidth(),
                    contentAlignment = Alignment.CenterEnd,
                ) { trailing() }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    propagateMinConstraints = true,
                ) { leading() }
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterEnd,
                ) { trailing() }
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
