package io.droidnux.app.ui.components

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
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
import io.droidnux.app.ui.theme.DroidNuxDesignTokens
import kotlin.math.cos
import kotlin.math.sin

private const val DegreesToRadians = 0.017453292519943295f

/**
 * Original geometric assistant presence. It visualizes existing UI state only; it is not a voice
 * microphone, a fake processing indicator or a source of telemetry.
 */
@Composable
fun AssistantCore(
    state: MainUiState,
    modifier: Modifier = Modifier,
    onOpenAssistant: (() -> Unit)? = null,
    onCancelGeneration: (() -> Unit)? = null,
    compact: Boolean = false,
) {
    val presentation = remember(state) {
        resolveAssistantPresentation(state.toAssistantRuntimeInput())
    }
    val stateLabel = stringResource(assistantStateLabel(presentation.state))
    val detail = assistantDetailText(state, presentation)
    val accent = assistantAccent(presentation.state)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("assistant_core")
                .semantics(mergeDescendants = true) {
                    contentDescription = stateLabel + ". " + detail
                },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssistantCoreVisual(
                presentation = presentation,
                accent = accent,
                size = if (compact) 64.dp else 104.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (!compact) {
                    Text(
                        text = stringResource(R.string.assistant_eyebrow),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                    )
                }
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
            }
        }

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
    val reducedMotion = rememberReducedMotionEnabled()
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.08f))
            .border(BorderStroke(1.dp, accent.copy(alpha = 0.38f)), CircleShape)
            .testTag(
                if (reducedMotion) {
                    "assistant_core_visual_reduced_motion"
                } else {
                    "assistant_core_visual_motion"
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (presentation.animate && !reducedMotion) {
            ActiveAssistantOrbit(accent)
        } else {
            AssistantOrbitCanvas(accent = accent, angle = 0f)
        }
    }
}

@Composable
private fun ActiveAssistantOrbit(accent: Color) {
    val transition = rememberInfiniteTransition(label = "droidnux-assistant-orbit")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = DroidNuxDesignTokens.Motion.OrbitMs,
                easing = LinearEasing,
            ),
        ),
        label = "droidnux-assistant-angle",
    )
    AssistantOrbitCanvas(accent = accent, angle = angle)
}

@Composable
private fun AssistantOrbitCanvas(accent: Color, angle: Float) {
    Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
        drawAssistantCore(accent = accent, angle = angle)
    }
}

private fun DrawScope.drawAssistantCore(accent: Color, angle: Float) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = minOf(size.width, size.height) * 0.43f
    val stroke = 1.5.dp.toPx()
    val arcColor = accent.copy(alpha = 0.82f)
    val faintArc = accent.copy(alpha = 0.28f)

    drawArc(
        color = arcColor,
        startAngle = angle,
        sweepAngle = 104f,
        useCenter = false,
        style = Stroke(width = stroke),
    )
    drawArc(
        color = faintArc,
        startAngle = angle + 132f,
        sweepAngle = 68f,
        useCenter = false,
        style = Stroke(width = stroke),
    )
    drawArc(
        color = faintArc,
        startAngle = angle + 224f,
        sweepAngle = 92f,
        useCenter = false,
        style = Stroke(width = stroke),
    )

    // Four precise ticks make the core feel engineered rather than like a generic loading spinner.
    repeat(4) { index ->
        val radians = (angle + index * 90f) * DegreesToRadians
        val inner = Offset(
            center.x + cos(radians) * radius * 0.72f,
            center.y + sin(radians) * radius * 0.72f,
        )
        val outer = Offset(
            center.x + cos(radians) * radius * 0.88f,
            center.y + sin(radians) * radius * 0.88f,
        )
        drawLine(color = arcColor, start = inner, end = outer, strokeWidth = stroke)
    }

    drawCircle(color = accent.copy(alpha = 0.16f), radius = radius * 0.42f, center = center)
    drawCircle(color = accent, radius = radius * 0.16f, center = center)
    drawLine(
        color = accent.copy(alpha = 0.72f),
        start = Offset(center.x - radius * 0.52f, center.y),
        end = Offset(center.x + radius * 0.52f, center.y),
        strokeWidth = stroke,
    )
    drawLine(
        color = accent.copy(alpha = 0.72f),
        start = Offset(center.x, center.y - radius * 0.52f),
        end = Offset(center.x, center.y + radius * 0.52f),
        strokeWidth = stroke,
    )

    val dotRadians = angle * DegreesToRadians
    drawCircle(
        color = DroidNuxDesignTokens.Ice,
        radius = 2.5.dp.toPx(),
        center = Offset(
            center.x + cos(dotRadians) * radius,
            center.y + sin(dotRadians) * radius,
        ),
    )
}

@Composable
private fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current.applicationContext
    var reducedMotion by remember(context) {
        mutableStateOf(readReducedMotionEnabled(context))
    }

    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                reducedMotion = readReducedMotionEnabled(context)
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        // Pick up a setting changed between the initial read and observer registration.
        reducedMotion = readReducedMotionEnabled(context)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return reducedMotion
}

private fun readReducedMotionEnabled(context: Context): Boolean =
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) <= 0f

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
