package io.droidnux.core.terminal

/**
 * Pinch-zoom maths for the terminal viewport (owner request, E15).
 *
 * Pure Kotlin so the same clamp runs in the UI, in the self-test and in unit tests: a pinch that
 * arrives as a 0 or negative factor (which happens when a gesture is cancelled mid-pinch) must never
 * produce an invisible or gigantic log.
 */
object TerminalZoom {
    const val MIN: Float = 0.6f
    const val MAX: Float = 2.6f
    const val DEFAULT: Float = 1f

    fun clamp(value: Float): Float =
        if (value.isNaN()) DEFAULT else value.coerceIn(MIN, MAX)

    /** Applies one pinch increment to the current zoom level. */
    fun apply(current: Float, scaleChange: Float): Float =
        if (scaleChange.isNaN() || scaleChange <= 0f) clamp(current) else clamp(clamp(current) * scaleChange)

    /** Font size in sp for a zoom level; 12 sp is the 100% log size. */
    fun fontSizeSp(zoom: Float, baseSp: Float = 12f): Float = baseSp * clamp(zoom)

    fun lineHeightSp(zoom: Float, baseSp: Float = 16f): Float = baseSp * clamp(zoom)
}
