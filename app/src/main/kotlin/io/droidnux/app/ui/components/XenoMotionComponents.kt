package io.droidnux.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import io.droidnux.app.R
import io.droidnux.app.ui.theme.DroidNuxDesignTokens
import io.droidnux.app.ui.theme.rememberXenoMotionTiming

/** Expandable provenance/content region with a static fallback when motion is disabled. */
@Composable
fun XenoExpandableSection(
    title: String,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val timing = rememberXenoMotionTiming()
    val reducedMotion = timing.standardMs == 0
    val expandedLabel = stringResource(R.string.xeno_expanded)
    val collapsedLabel = stringResource(R.string.xeno_collapsed)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .testTag("xeno_expandable_header")
                .semantics {
                    stateDescription = if (expanded) expandedLabel else collapsedLabel
                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (reducedMotion) {
                EnterTransition.None
            } else {
                expandVertically(animationSpec = tween(timing.standardMs))
            },
            exit = if (reducedMotion) {
                ExitTransition.None
            } else {
                shrinkVertically(animationSpec = tween(timing.standardMs))
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("xeno_expandable_content"),
                verticalArrangement = Arrangement.spacedBy(DroidNuxDesignTokens.Spacing.S),
            ) {
                content()
            }
        }
    }
}

