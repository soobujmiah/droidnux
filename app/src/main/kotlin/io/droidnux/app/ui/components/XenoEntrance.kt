package io.droidnux.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import io.droidnux.app.ui.theme.DroidNuxDesignTokens
import io.droidnux.app.ui.theme.rememberXenoMotionTiming
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.max
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Upper bound on the stagger so late sections never wait behind a long queue. */
const val XENO_STAGGER_MAX_STEPS: Int = 6

/**
 * Staggered intra-screen entrance: a soft rise-and-fade-in when the section
 * first composes, delayed by [stepIndex] steps so Home sections cascade instead
 * of popping in together. Reduced motion (or an animation scale of zero)
 * renders the content statically with no offset, no delay and no animation
 * loop — the content is always measurable immediately, it is never hidden
 * behind a wait.
 */
fun Modifier.xenoStaggeredEntrance(
    stepIndex: Int,
): Modifier = composed {
    val timing = rememberXenoMotionTiming()
    val reducedMotion = timing.standardMs == 0
    if (reducedMotion) {
        this
    } else {
        val cappedStep = stepIndex.coerceIn(0, XENO_STAGGER_MAX_STEPS)
        val alpha = remember { Animatable(0f) }
        val rise = remember { Animatable(12f) }
        LaunchedEffect(cappedStep) {
            delay(cappedStep * DroidNuxDesignTokens.Motion.FastMs.toLong())
            try {
                coroutineScope {
                    launch { alpha.animateTo(1f, tween(timing.standardMs)) }
                    launch { rise.animateTo(0f, tween(timing.standardMs)) }
                }
            } catch (_: CancellationException) {
                // Composition left; the static branch below keeps content readable.
            }
        }
        graphicsLayer {
            this.alpha = alpha.value
            translationY = rise.value * density
        }
    }
}

/**
 * Loading shimmer for a genuinely pending state ([active] = the backing value
 * has not been captured yet). The content stays fully readable underneath; the
 * sweep is a translucent highlight drawn over it. Reduced motion, or
 * [active] = false, draws nothing at all.
 */
fun Modifier.xenoShimmer(
    active: Boolean,
): Modifier = composed {
    if (!active) {
        this
    } else {
        val timing = rememberXenoMotionTiming()
        val reducedMotion = timing.standardMs == 0
        if (reducedMotion) {
            this
        } else {
            val sweep = rememberInfiniteTransition(label = "xenoShimmer")
            val progress by sweep.animateFloat(
                initialValue = -1f,
                targetValue = 2f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1200, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "xenoShimmerProgress",
            )
            drawWithContent {
                drawContent()
                val bandWidth = max(size.width * 0.35f, 1f)
                val start = size.width * progress
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                        start = Offset(start, 0f),
                        end = Offset(start + bandWidth, size.height),
                    ),
                )
            }
        }
    }
}
