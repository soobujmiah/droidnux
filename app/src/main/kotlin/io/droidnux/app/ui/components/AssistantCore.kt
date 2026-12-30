package io.droidnux.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.assistant.AssistantPresentation
import io.droidnux.app.ui.assistant.AssistantVisualState
import io.droidnux.app.ui.assistant.resolveAssistantPresentation
import io.droidnux.app.ui.assistant.toAssistantRuntimeInput
import io.droidnux.app.ui.theme.rememberXenoReducedMotionEnabled

/**
 * Assistant presence backed only by [MainUiState]. Voice and tool states are never fabricated.
 */
@Composable
fun AssistantCore(
    state: MainUiState,
    modifier: Modifier = Modifier,
    onOpenAssistant: (() -> Unit)? = null,
    onCancelGeneration: (() -> Unit)? = null,
    compact: Boolean = false,
    entitySize: Dp? = null,
) {
    val presentation = resolveAssistantPresentation(state.toAssistantRuntimeInput())
    val stateLabel = stringResource(assistantStateLabel(presentation.state))
    val detail = assistantDetailText(state, presentation)
    val accent = assistantAccent(presentation.state)
    val reducedMotion = rememberXenoReducedMotionEnabled()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
    ) {
        ResponsiveTwoColumn(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("assistant_core")
                .semantics(mergeDescendants = true) {
                    contentDescription = stateLabel + ". " + detail
                },
            minColumnWidth = if (compact) 120.dp else 160.dp,
            spacing = 12.dp,
            first = {
                AssistantCoreVisual(
                    presentation = presentation,
                    accent = accent,
                    size = entitySize ?: if (compact) 64.dp else 104.dp,
                )
            },
            second = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (!compact) {
                        Text(
                            text = stringResource(R.string.assistant_eyebrow),
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                        )
                    }
                    if (reducedMotion) {
                        Text(
                            text = stateLabel,
                            style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (compact) 2 else 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        AnimatedContent(
                            targetState = presentation.state,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(260)) +
                                    slideInVertically(animationSpec = tween(260)) { it / 3 }) togetherWith
                                    (fadeOut(animationSpec = tween(260)) +
                                        slideOutVertically(animationSpec = tween(260)) { it / 3 })
                            },
                            label = "assistantStateLabel",
                        ) { visualState ->
                            Text(
                                text = stringResource(assistantStateLabel(visualState)),
                                style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        AnimatedContent(
                            targetState = detail,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(260)) +
                                    slideInVertically(animationSpec = tween(260)) { it / 4 }) togetherWith
                                    (fadeOut(animationSpec = tween(260)) +
                                        slideOutVertically(animationSpec = tween(260)) { it / 4 })
                            },
                            label = "assistantDetail",
                        ) { detailText ->
                            Text(
                                text = detailText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (compact) 2 else 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            },
        )

        if (onOpenAssistant != null || onCancelGeneration != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onCancelGeneration != null) {
                    val cancelLabel = stringResource(R.string.assistant_cancel)
                    IconButton(
                        onClick = onCancelGeneration,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("assistant_cancel_button")
                            .semantics { contentDescription = cancelLabel },
                    ) {
                        Icon(
                            imageVector = DroidNuxIcons.Stop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (onOpenAssistant != null) {
                    TextButton(
                        onClick = onOpenAssistant,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("assistant_open_button"),
                    ) {
                        Text(stringResource(R.string.assistant_open))
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantCoreVisual(
    presentation: AssistantPresentation,
    accent: Color,
    size: Dp,
) {
    val reducedMotion = rememberXenoReducedMotionEnabled()
    val generating = presentation.state == AssistantVisualState.GENERATING
    val pulseTransition = rememberInfiniteTransition(label = "entityPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(animation = tween(900), repeatMode = RepeatMode.Reverse),
        label = "entityPulseScale",
    )
    val entityScale = if (generating && !reducedMotion) pulseScale else 1f
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { scaleX = entityScale; scaleY = entityScale }
            .testTag(
                if (reducedMotion) {
                    "assistant_core_visual_reduced_motion"
                } else {
                    "assistant_core_visual_motion"
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        XenoAssistantEntity(
            presentation = presentation,
            accent = accent,
            size = size,
            reducedMotion = reducedMotion,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun assistantAccent(state: AssistantVisualState): Color = when (state) {
    AssistantVisualState.ERROR -> MaterialTheme.colorScheme.error
    AssistantVisualState.AWAITING_CONFIRMATION -> MaterialTheme.colorScheme.tertiary
    AssistantVisualState.PAUSED,
    AssistantVisualState.OFFLINE -> MaterialTheme.colorScheme.secondary
    else -> MaterialTheme.colorScheme.primary
}

private fun assistantStateLabel(state: AssistantVisualState): Int = when (state) {
    AssistantVisualState.IDLE -> R.string.assistant_state_idle
    AssistantVisualState.LISTENING -> R.string.assistant_state_listening
    AssistantVisualState.TRANSCRIBING -> R.string.assistant_state_transcribing
    AssistantVisualState.PROCESSING -> R.string.assistant_state_processing
    AssistantVisualState.GENERATING -> R.string.assistant_state_generating
    AssistantVisualState.SPEAKING -> R.string.assistant_state_speaking
    AssistantVisualState.TOOL_EXECUTING -> R.string.assistant_state_tool_executing
    AssistantVisualState.AWAITING_CONFIRMATION -> R.string.assistant_state_awaiting_confirmation
    AssistantVisualState.PAUSED -> R.string.assistant_state_paused
    AssistantVisualState.OFFLINE -> R.string.assistant_state_offline
    AssistantVisualState.ERROR -> R.string.assistant_state_error
}

@Composable
private fun assistantDetailText(
    state: MainUiState,
    presentation: AssistantPresentation,
): String {
    val remoteActive = state.settings.networkOptIn &&
        !state.settings.offlineMode && state.settings.remoteChatEnabled
    return when (presentation.state) {
        AssistantVisualState.IDLE -> when {
            presentation.localReady -> stringResource(R.string.assistant_detail_local_ready)
            presentation.remoteReady -> stringResource(R.string.assistant_detail_remote_ready)
            else -> stringResource(R.string.assistant_detail_no_model)
        }
        AssistantVisualState.PROCESSING -> if (state.isLoadingLlama) {
            stringResource(R.string.assistant_detail_model_loading)
        } else {
            stringResource(R.string.assistant_detail_remote_loading)
        }
        AssistantVisualState.GENERATING -> if (remoteActive) {
            stringResource(R.string.assistant_detail_generating_remote)
        } else {
            stringResource(R.string.assistant_detail_generating_local)
        }
        AssistantVisualState.AWAITING_CONFIRMATION ->
            stringResource(R.string.assistant_detail_confirmation)
        AssistantVisualState.PAUSED -> stringResource(R.string.assistant_detail_agents_paused)
        AssistantVisualState.OFFLINE -> if (presentation.localReady) {
            stringResource(R.string.assistant_detail_offline_local)
        } else {
            stringResource(R.string.assistant_detail_offline_no_runtime)
        }
        AssistantVisualState.ERROR -> state.llamaStatsSummary.ifBlank {
            stringResource(R.string.assistant_detail_error)
        }
        AssistantVisualState.LISTENING,
        AssistantVisualState.TRANSCRIBING,
        AssistantVisualState.SPEAKING ->
            stringResource(R.string.assistant_detail_voice_unavailable)
        AssistantVisualState.TOOL_EXECUTING ->
            stringResource(R.string.assistant_detail_tool_unavailable)
    }
}
