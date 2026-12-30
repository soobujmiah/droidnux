package io.droidnux.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.droidnux.app.R
import io.droidnux.app.ui.MainUiState
import io.droidnux.app.ui.theme.DroidNuxDesignTokens
import io.droidnux.app.ui.theme.rememberXenoMotionTiming
import io.droidnux.core.execution.ProcessState
import io.droidnux.core.lifecycle.TaskStatus

/** A single honest operation ribbon derived from existing runtime and task state. */
@Composable
fun XenoOperationRibbon(
    state: MainUiState,
    modifier: Modifier = Modifier,
) {
    val activeSessions = state.terminalSessions.count { it.state == ProcessState.RUNNING }
    val operation = when {
        state.isGeneratingText -> stringResource(R.string.xeno_operation_generating)
        state.isLoadingLlama || state.remoteModelsLoading ->
            stringResource(R.string.xeno_operation_loading)
        state.isRunningRuntimeTask || state.isRunningSelfTest ->
            stringResource(R.string.xeno_operation_runtime)
        state.taskSnapshot.status == TaskStatus.RUNNING ||
            state.taskSnapshot.status == TaskStatus.ENQUEUED ->
            stringResource(R.string.xeno_operation_maintenance, state.taskSnapshot.status.name)
        activeSessions > 0 -> stringResource(R.string.xeno_operation_terminal, activeSessions)
        else -> stringResource(R.string.xeno_operation_none)
    }
    val motionTiming = rememberXenoMotionTiming()
    val reducedMotion = motionTiming.standardMs == 0
    val isActiveOperation = operation != stringResource(R.string.xeno_operation_none)
    val ribbonAlpha by animateFloatAsState(
        targetValue = if (isActiveOperation) 1f else 0.55f,
        animationSpec = tween(if (reducedMotion) 0 else motionTiming.standardMs),
        label = "ribbonAlpha",
    )
    val pulseTransition = rememberInfiniteTransition(label = "ribbonPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(1200), repeatMode = RepeatMode.Reverse),
        label = "ribbonPulseAlpha",
    )
    val dotAlpha = if (isActiveOperation && !reducedMotion) pulseAlpha else if (isActiveOperation) 1f else 0.35f
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = ribbonAlpha }
            .testTag("xeno_operation_ribbon"),
        shape = RoundedCornerShape(DroidNuxDesignTokens.Xeno.SurfaceShapeSmall),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = androidx.compose.foundation.BorderStroke(
            DroidNuxDesignTokens.Xeno.TraceWidth,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = dotAlpha),
                            CircleShape,
                        ),
                )
                XenoAccentLabel(text = stringResource(R.string.xeno_current_operation))
            }
            if (reducedMotion) {
                Text(
                    text = operation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                AnimatedContent(
                    targetState = operation,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(motionTiming.standardMs)) +
                            slideInVertically(animationSpec = tween(motionTiming.standardMs)) { it / 2 }) togetherWith
                            (fadeOut(animationSpec = tween(motionTiming.standardMs)) +
                                slideOutVertically(animationSpec = tween(motionTiming.standardMs)) { it / 2 })
                    },
                    label = "operationText",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Real fractions only. A missing snapshot is shown as not sampled, never as zero utilization. */
@Composable
fun XenoTelemetryConstellation(
    state: MainUiState,
    modifier: Modifier = Modifier,
) {
    val workspace = state.workspaceSnapshot
    val workspaceFraction = workspace?.let { snapshot ->
        if (state.effectiveQuotaBytes > 0L) {
            (snapshot.totalUsedBytes.toFloat() / state.effectiveQuotaBytes.toFloat()).coerceIn(0f, 1f)
        } else null
    }
    val modelsBytes = state.registeredModels.sumOf { it.sizeBytes }
    val modelFraction = if (state.effectiveModelQuotaBytes > 0L) {
        (modelsBytes.toFloat() / state.effectiveModelQuotaBytes.toFloat()).coerceIn(0f, 1f)
    } else null
    val device = state.deviceProfile
    val memoryFraction = device?.let { profile ->
        if (profile.totalRamMb > 0L) {
            (profile.availableRamMb.toFloat() / profile.totalRamMb.toFloat()).coerceIn(0f, 1f)
        } else null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(DroidNuxDesignTokens.Spacing.S),
    ) {
        XenoAccentLabel(text = stringResource(R.string.xeno_telemetry_constellation))
        ResponsiveActionRow(spacing = 12.dp) {
            XenoRadialMeter(
                label = stringResource(R.string.home_storage_workspace),
                value = workspace?.let {
                    "${formatBytes(it.totalUsedBytes)} / ${formatBytes(state.effectiveQuotaBytes)}"
                } ?: stringResource(R.string.xeno_not_sampled),
                fraction = workspaceFraction,
                accent = MaterialTheme.colorScheme.primary,
            )
            XenoRadialMeter(
                label = stringResource(R.string.home_storage_models),
                value = if (state.effectiveModelQuotaBytes > 0L) {
                    "${formatBytes(modelsBytes)} / ${formatBytes(state.effectiveModelQuotaBytes)}"
                } else {
                    stringResource(R.string.xeno_not_sampled)
                },
                fraction = modelFraction,
                accent = MaterialTheme.colorScheme.secondary,
            )
            XenoRadialMeter(
                label = stringResource(R.string.home_pulse_device),
                value = device?.let {
                    stringResource(R.string.xeno_memory_available, it.availableRamMb, it.totalRamMb)
                } ?: stringResource(R.string.xeno_not_sampled),
                fraction = memoryFraction,
                accent = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}

@Composable
private fun XenoRadialMeter(
    label: String,
    value: String,
    fraction: Float?,
    accent: Color,
) {
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val motionTiming = rememberXenoMotionTiming()
    val animatedFraction by animateFloatAsState(
        targetValue = fraction ?: 0f,
        animationSpec = tween(if (motionTiming.standardMs == 0) 0 else 700),
        label = "radialFraction",
    )
    Column(
        modifier = Modifier.widthIn(min = 88.dp, max = 160.dp),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Canvas(modifier = Modifier.size(88.dp).testTag("xeno_radial_meter")) {
            val stroke = 6.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (fraction != null) {
                drawArc(
                    color = accent,
                    startAngle = 135f,
                    sweepAngle = 270f * animatedFraction,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            drawCircle(
                color = accent.copy(alpha = 0.65f),
                radius = 3.dp.toPx(),
                center = Offset(size.width / 2f, size.height / 2f),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            ),
            color = if (fraction == null) MaterialTheme.colorScheme.onSurfaceVariant else accent,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

