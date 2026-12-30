package io.droidnux.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.droidnux.app.ui.theme.DroidNuxDesignTokens
import io.droidnux.app.ui.theme.rememberXenoMotionTiming
import io.droidnux.core.hardware.ThermalPolicyLevel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Technical cartography that stays still while idle, breathes gently while the
 * local model is generating, and warms in tint as device thermals rise.
 * [generating] and [thermalLevel] come from real runtime state — nothing here
 * represents fabricated telemetry.
 */
@Composable
fun XenoCommandBackdrop(
    modifier: Modifier = Modifier,
    generating: Boolean = false,
    thermalLevel: ThermalPolicyLevel = ThermalPolicyLevel.UNKNOWN,
) {
    val timing = rememberXenoMotionTiming()
    val reducedMotion = timing.standardMs == 0
    val pulseTransition = rememberInfiniteTransition(label = "backdropPulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(1600), repeatMode = RepeatMode.Reverse),
        label = "backdropPulseAlpha",
    )
    val activityAlpha = if (generating && !reducedMotion) pulse else 1f
    val glowColor by animateColorAsState(
        targetValue = when (thermalLevel) {
            ThermalPolicyLevel.SEVERE,
            ThermalPolicyLevel.CRITICAL,
            ThermalPolicyLevel.EMERGENCY,
            ThermalPolicyLevel.SHUTDOWN,
            -> Color(0xFFFF7043)
            ThermalPolicyLevel.MODERATE,
            ThermalPolicyLevel.LIGHT,
            -> Color(0xFFFFB74D)
            else -> DroidNuxDesignTokens.IonCyan
        },
        animationSpec = tween(if (reducedMotion) 0 else 600),
        label = "backdropGlow",
    )
    Canvas(modifier = modifier) {
        drawXenoCommandBackdrop(activityAlpha = activityAlpha, glowColor = glowColor)
    }
}

private fun DrawScope.drawXenoCommandBackdrop(
    activityAlpha: Float = 1f,
    glowColor: Color = DroidNuxDesignTokens.IonCyan,
) {
    val traceWidth = DroidNuxDesignTokens.Xeno.TraceWidth.toPx()
    val cyan = glowColor.copy(alpha = 0.10f * activityAlpha)
    val violet = DroidNuxDesignTokens.Ultraviolet.copy(alpha = 0.09f)
    val green = DroidNuxDesignTokens.IonGreen.copy(alpha = 0.08f)

    // Soft thermal/activity halo behind the contour rings (real state, subtle alpha).
    val glowCenter = Offset(size.width * 0.80f, size.height * 0.45f)
    val glowRadius = minOf(size.width, size.height) * 0.55f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glowColor.copy(alpha = 0.06f * activityAlpha), Color.Transparent),
            center = glowCenter,
            radius = glowRadius,
        ),
        radius = glowRadius,
        center = glowCenter,
    )

    repeat(7) { index ->
        val y = size.height * (0.12f + index * 0.13f)
        drawLine(
            color = cyan,
            start = Offset(0f, y),
            end = Offset(size.width, y + size.width * 0.025f),
            strokeWidth = traceWidth,
        )
    }
    repeat(8) { index ->
        val x = size.width * (0.06f + index * 0.13f)
        drawLine(
            color = violet,
            start = Offset(x, 0f),
            end = Offset(x + size.height * 0.035f, size.height),
            strokeWidth = traceWidth,
        )
    }

    // Nested asymmetric contours are decoration, not a capability claim.
    repeat(3) { ring ->
        val center = Offset(size.width * 0.80f, size.height * 0.45f)
        val radius = minOf(size.width, size.height) * (0.10f + ring * 0.05f)
        val contour = Path()
        repeat(48) { point ->
            val theta = point.toFloat() * 2f * PI.toFloat() / 48f
            val wobble = 1f + 0.05f * sin(theta * 5f + ring)
            val x = center.x + cos(theta) * radius * 1.3f * wobble
            val y = center.y + sin(theta) * radius * wobble
            if (point == 0) contour.moveTo(x, y) else contour.lineTo(x, y)
        }
        contour.close()
        drawPath(
            path = contour,
            color = if (ring % 2 == 0) cyan else violet,
            style = Stroke(width = traceWidth),
        )
    }

    val route = Path().apply {
        moveTo(size.width * 0.04f, size.height * 0.76f)
        lineTo(size.width * 0.19f, size.height * 0.76f)
        lineTo(size.width * 0.25f, size.height * 0.64f)
        lineTo(size.width * 0.38f, size.height * 0.64f)
        lineTo(size.width * 0.44f, size.height * 0.72f)
        lineTo(size.width * 0.58f, size.height * 0.72f)
        lineTo(size.width * 0.64f, size.height * 0.34f)
        lineTo(size.width * 0.77f, size.height * 0.34f)
    }
    drawPath(path = route, color = green, style = Stroke(width = traceWidth))
    listOf(0.19f, 0.25f, 0.38f, 0.44f, 0.58f, 0.64f, 0.77f).forEach { x ->
        drawCircle(
            color = DroidNuxDesignTokens.IonGreen.copy(alpha = 0.30f),
            radius = 2.dp.toPx(),
            center = Offset(size.width * x, size.height * 0.70f),
        )
    }
}
