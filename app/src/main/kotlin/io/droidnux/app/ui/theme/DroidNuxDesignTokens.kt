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

    // Xeno workstation environment. Semantic status colors still come from MaterialTheme.
    val Obsidian = Color(0xFF05070B)
    val XenoGraphite = Color(0xFF0B1118)
    val XenoGraphiteRaised = Color(0xFF131B26)
    val SpectralTeal = Color(0xFF63F5D2)
    val IonCyan = Color(0xFF72D9FF)
    val Ultraviolet = Color(0xFFA78BFA)
    val IonGreen = Color(0xFFB6F36A)
    val XenoLightBackground = Color(0xFFF3F6F4)
    val XenoLightSurface = Color(0xFFFFFFFF)
    val XenoLightRaised = Color(0xFFE7EEEB)
    val XenoLightTeal = Color(0xFF06614F)
    val XenoLightCyan = Color(0xFF0E6F88)
    val XenoLightViolet = Color(0xFF5D3AA8)
    val XenoLightGreen = Color(0xFF3F6300)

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

    /** Organic-mechanical geometry and bounded drawing policy for the Xeno design track. */
    object Xeno {
        val SurfaceShapeSmall: Dp = 8.dp
        val SurfaceShapeLarge: Dp = 28.dp
        val TraceWidth: Dp = 1.dp
        val EntityStroke: Dp = 1.5.dp
        val EntityGlowAlpha: Float = 0.16f
        val SurfaceAlpha: Float = 0.94f
        val IdleParticleCount: Int = 8
        val ActiveParticleCount: Int = 12
    }
}
