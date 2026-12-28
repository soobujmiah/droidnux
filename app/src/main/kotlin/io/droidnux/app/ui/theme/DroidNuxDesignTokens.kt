package io.droidnux.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Central DroidNux design tokens.
 *
 * Keep visual decisions here rather than scattering one-off colors, radii, spacing and motion
 * durations through screens. These tokens describe presentation only; they do not represent a
 * runtime capability or telemetry value.
 */
object DroidNuxDesignTokens {
    // Graphite / ink neutrals.
    val Graphite950 = Color(0xFF070B0D)
    val Graphite900 = Color(0xFF0B1114)
    val Graphite850 = Color(0xFF10191D)
    val Graphite800 = Color(0xFF162328)
    val Graphite700 = Color(0xFF213239)
    val Ivory = Color(0xFFE8F1EF)
    val MutedInk = Color(0xFF9BB0B2)
    val FaintInk = Color(0xFF627A7D)

    // Original teal/cyan identity. Amber is reserved for attention, never decoration overload.
    val Teal = Color(0xFF55E6C1)
    val TealDark = Color(0xFF08745F)
    val TealContainerDark = Color(0xFF123C35)
    val TealContainerLight = Color(0xFFD5F3E9)
    val Cyan = Color(0xFF79D7F2)
    val CyanDark = Color(0xFF147A96)
    val CyanContainerDark = Color(0xFF153640)
    val CyanContainerLight = Color(0xFFDCEFF5)
    val Ice = Color(0xFFB9E9F5)
    val IceDark = Color(0xFF0B5D73)
    val Amber = Color(0xFFF2C14E)
    val AmberDark = Color(0xFF8A5A00)
    val AmberContainerDark = Color(0xFF40351D)
    val AmberContainerLight = Color(0xFFF7EBCB)
    val Danger = Color(0xFFFF8A80)
    val DangerDark = Color(0xFFB3261E)
    val DangerContainerDark = Color(0xFF4A2525)
    val DangerContainerLight = Color(0xFFF9DEDC)

    // Light surfaces.
    val LightBackground = Color(0xFFF4F8F7)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceRaised = Color(0xFFEAF1EF)
    val LightOutline = Color(0xFF9BB3B0)
    val LightInk = Color(0xFF102A2A)
    val LightMutedInk = Color(0xFF4C6667)

    val BorderWidth: Dp = 1.dp

    object Spacing {
        val Xs: Dp = 4.dp
        val S: Dp = 8.dp
        val M: Dp = 12.dp
        val L: Dp = 16.dp
        val XL: Dp = 24.dp
        val Xxl: Dp = 32.dp
    }

    object Radius {
        val Small: Dp = 8.dp
        val Medium: Dp = 14.dp
        val Large: Dp = 20.dp
        val ExtraLarge: Dp = 28.dp
        val Pill: Dp = 999.dp
    }

    object Motion {
        const val FastMs: Int = 120
        const val StandardMs: Int = 180
        const val EmphasizedMs: Int = 280
        const val EmphasizedLongMs: Int = 420
        const val OrbitMs: Int = 1800
    }
}
