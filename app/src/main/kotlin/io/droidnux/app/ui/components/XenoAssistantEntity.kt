package io.droidnux.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.droidnux.app.ui.assistant.AssistantPresentation
import io.droidnux.app.ui.assistant.AssistantVisualState
import io.droidnux.app.ui.theme.DroidNuxDesignTokens
import io.droidnux.app.ui.theme.shouldAnimateXeno
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val XenoDegreesToRadians = PI.toFloat() / 180f

/**
 * Layered organic-mechanical assistant entity drawn with native Canvas 2D.
 * It presents [AssistantPresentation] only; it does not create voice, tool, model or telemetry state.
 */
@Composable
fun XenoAssistantEntity(
    presentation: AssistantPresentation,
    accent: Color,
    size: Dp,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val animated = shouldAnimateXeno(presentation.animate, reducedMotion)
    val parallax = remember { mutableStateOf(Offset.Zero) }
    val entitySize = size.value.coerceAtLeast(1f)

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(animated) {
                if (animated) {
                    detectDragGestures(
                        onDragEnd = { parallax.value = Offset.Zero },
                        onDragCancel = { parallax.value = Offset.Zero },
                        onDrag = { change, _ ->
                            parallax.value = Offset(
                                (change.position.x - entitySize / 2f) / entitySize * 12f,
                                (change.position.y - entitySize / 2f) / entitySize * 12f,
                            )
                            // Keep pointer changes available to parent scrolling and IME/terminal gestures.
                        },
                    )
                }
            },
    ) {
        if (animated) {
            ActiveXenoAssistantEntity(
                presentation = presentation,
                accent = accent,
                parallax = parallax.value,
            )
        } else {
            XenoEntityCanvas(
                presentation = presentation,
                accent = accent,
                angle = 0f,
                parallax = Offset.Zero,
                animated = false,
            )
        }
    }
}

@Composable
private fun ActiveXenoAssistantEntity(
    presentation: AssistantPresentation,
    accent: Color,
    parallax: Offset,
) {
    val transition = rememberInfiniteTransition(label = "xeno-assistant-orbital-system")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = DroidNuxDesignTokens.Motion.OrbitMs,
                easing = LinearEasing,
            ),
        ),
        label = "xeno-assistant-angle",
    )
    XenoEntityCanvas(
        presentation = presentation,
        accent = accent,
        angle = angle,
        parallax = parallax,
        animated = true,
    )
}

@Composable
private fun XenoEntityCanvas(
    presentation: AssistantPresentation,
    accent: Color,
    angle: Float,
    parallax: Offset,
    animated: Boolean,
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawXenoEntity(
            presentation = presentation,
            accent = accent,
            angle = angle,
            parallax = parallax,
            animated = animated,
        )
    }
}

private fun DrawScope.drawXenoEntity(
    presentation: AssistantPresentation,
    accent: Color,
    angle: Float,
    parallax: Offset,
    animated: Boolean,
) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = minOf(size.width, size.height) * 0.29f
    val stroke = DroidNuxDesignTokens.Xeno.EntityStroke.toPx()
    val cyan = DroidNuxDesignTokens.IonCyan.copy(alpha = 0.58f)
    val violet = DroidNuxDesignTokens.Ultraviolet.copy(alpha = 0.48f)
    val green = DroidNuxDesignTokens.IonGreen.copy(alpha = 0.52f)
    val pulse = if (animated) {
        0.5f + 0.5f * sin(angle * XenoDegreesToRadians * 3f)
    } else {
        0.35f
    }

    // Three independent orbital systems, not a single rotating spinner.
    repeat(3) { orbit ->
        val orbitPath = orbitalPath(
            center = center - parallax.scaled((orbit + 1).toFloat() * 0.18f),
            radiusX = radius * (1.18f + orbit * 0.16f),
            radiusY = radius * (0.43f + orbit * 0.08f),
            rotation = angle * (if (orbit % 2 == 0) 1f else -0.72f) + orbit.toFloat() * 47f,
            phase = orbit.toFloat() * 0.8f,
        )
        drawPath(
            path = orbitPath,
            color = when (orbit) {
                0 -> cyan
                1 -> violet
                else -> green
            },
            style = Stroke(width = stroke),
        )
    }

    val outerBody = organicPath(
        center = center,
        radiusX = radius * (1.02f + pulse * 0.035f),
        radiusY = radius * (0.91f + pulse * 0.025f),
        phase = angle * 0.012f,
    )
    drawPath(
        path = outerBody,
        color = accent.copy(alpha = DroidNuxDesignTokens.Xeno.EntityGlowAlpha),
    )
    drawPath(
        path = outerBody,
        color = accent.copy(alpha = 0.82f),
        style = Stroke(width = stroke * 1.25f),
    )

    val middleBody = organicPath(
        center = center - parallax.scaled(0.35f),
        radiusX = radius * 0.73f,
        radiusY = radius * 0.67f,
        phase = -angle * 0.018f + 1.4f,
    )
    drawPath(path = middleBody, color = cyan.copy(alpha = 0.10f))
    drawPath(path = middleBody, color = cyan, style = Stroke(width = stroke))

    val innerBody = organicPath(
        center = center + parallax.scaled(0.22f),
        radiusX = radius * 0.43f,
        radiusY = radius * 0.39f,
        phase = angle * 0.025f + 2.2f,
    )
    drawPath(path = innerBody, color = violet.copy(alpha = 0.16f))
    drawPath(
        path = innerBody,
        color = accent,
        style = Stroke(width = stroke),
    )

    drawCircle(
        color = accent.copy(alpha = 0.18f + pulse * 0.12f),
        radius = radius * 0.22f,
        center = center,
    )
    drawCircle(color = accent, radius = radius * 0.075f, center = center)
    drawCircle(color = DroidNuxDesignTokens.Ice, radius = radius * 0.025f, center = center)

    drawLine(
        color = accent.copy(alpha = 0.42f),
        start = center + Offset(-radius * 1.22f, 0f),
        end = center + Offset(radius * 1.22f, 0f),
        strokeWidth = stroke,
    )
    drawLine(
        color = cyan,
        start = center + Offset(0f, -radius * 1.12f),
        end = center + Offset(0f, radius * 1.12f),
        strokeWidth = stroke,
    )

    val particleCount = if (animated) {
        DroidNuxDesignTokens.Xeno.ActiveParticleCount
    } else {
        DroidNuxDesignTokens.Xeno.IdleParticleCount
    }
    repeat(particleCount) { index ->
        val theta = angle * XenoDegreesToRadians * (if (index % 2 == 0) 1f else -0.65f) +
            index.toFloat() * (2f * PI.toFloat() / particleCount.toFloat())
        val orbitRadius = radius * (1.12f + (index % 3) * 0.13f)
        val particleCenter = center + Offset(
            cos(theta) * orbitRadius,
            sin(theta) * orbitRadius * 0.58f,
        )
        drawCircle(
            color = when (index % 3) {
                0 -> accent
                1 -> cyan
                else -> violet
            },
            radius = (1.2f + (index % 2) * 0.8f) * 1.dp.toPx(),
            center = particleCenter,
        )
    }

    if (presentation.state == AssistantVisualState.AWAITING_CONFIRMATION) {
        drawCircle(
            color = DroidNuxDesignTokens.Amber.copy(alpha = 0.72f),
            radius = radius * 1.28f,
            center = center,
            style = Stroke(width = stroke),
        )
    }
}

private fun Offset.scaled(factor: Float): Offset = Offset(x * factor, y * factor)

private fun organicPath(
    center: Offset,
    radiusX: Float,
    radiusY: Float,
    phase: Float,
    points: Int = 48,
): Path {
    val path = Path()
    repeat(points) { index ->
        val theta = index.toFloat() * 2f * PI.toFloat() / points.toFloat()
        val wobble = 1f + 0.075f * sin(theta * 3f + phase) + 0.035f * cos(theta * 5f - phase)
        val x = center.x + cos(theta) * radiusX * wobble
        val y = center.y + sin(theta) * radiusY * (1f + 0.045f * cos(theta * 2f + phase))
        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun orbitalPath(
    center: Offset,
    radiusX: Float,
    radiusY: Float,
    rotation: Float,
    phase: Float,
    points: Int = 56,
): Path {
    val path = Path()
    val radians = rotation * XenoDegreesToRadians
    repeat(points) { index ->
        val theta = index.toFloat() * 2f * PI.toFloat() / points.toFloat()
        val x = cos(theta) * radiusX
        val y = sin(theta) * radiusY * (1f + 0.025f * sin(theta * 3f + phase))
        val rotatedX = x * cos(radians) - y * sin(radians)
        val rotatedY = x * sin(radians) + y * cos(radians)
        if (index == 0) path.moveTo(center.x + rotatedX, center.y + rotatedY)
        else path.lineTo(center.x + rotatedX, center.y + rotatedY)
    }
    path.close()
    return path
}
