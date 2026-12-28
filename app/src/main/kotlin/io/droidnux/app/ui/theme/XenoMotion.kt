package io.droidnux.app.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Shared, optional motion-policy override. The theme supplies the system value to all screens. */
val LocalXenoReducedMotion = compositionLocalOf<Boolean?> { null }

data class XenoMotionTiming(
    val fastMs: Int,
    val standardMs: Int,
    val emphasizedMs: Int,
    val emphasizedLongMs: Int,
)

/**
 * Observes Android's animator duration scale. Zero always selects a static, informative rendering.
 * No animation or sensor state is inferred from this policy.
 */
@Composable
fun rememberXenoSystemReducedMotionEnabled(): Boolean {
    val context = LocalContext.current.applicationContext
    var reducedMotion by remember(context) {
        mutableStateOf(readXenoReducedMotionEnabled(context))
    }

    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                reducedMotion = readXenoReducedMotionEnabled(context)
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        reducedMotion = readXenoReducedMotionEnabled(context)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return reducedMotion
}

@Composable
fun rememberXenoReducedMotionEnabled(): Boolean {
    val inherited = LocalXenoReducedMotion.current
    val system = rememberXenoSystemReducedMotionEnabled()
    return inherited ?: system
}

@Composable
fun rememberXenoMotionTiming(): XenoMotionTiming {
    val reduced = rememberXenoReducedMotionEnabled()
    return if (reduced) {
        XenoMotionTiming(0, 0, 0, 0)
    } else {
        XenoMotionTiming(
            fastMs = DroidNuxDesignTokens.Motion.FastMs,
            standardMs = DroidNuxDesignTokens.Motion.StandardMs,
            emphasizedMs = DroidNuxDesignTokens.Motion.EmphasizedMs,
            emphasizedLongMs = DroidNuxDesignTokens.Motion.EmphasizedLongMs,
        )
    }
}

fun shouldAnimateXeno(animate: Boolean, reducedMotion: Boolean): Boolean = animate && !reducedMotion

private fun readXenoReducedMotionEnabled(context: Context): Boolean =
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) <= 0f
