package io.droidnux.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.droidnux.core.model.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = DroidNuxDesignTokens.XenoLightTeal,
    onPrimary = Color.White,
    primaryContainer = DroidNuxDesignTokens.TealContainerLight,
    onPrimaryContainer = Color(0xFF073B32),
    secondary = DroidNuxDesignTokens.XenoLightCyan,
    onSecondary = Color.White,
    secondaryContainer = DroidNuxDesignTokens.CyanContainerLight,
    onSecondaryContainer = Color(0xFF073B49),
    tertiary = DroidNuxDesignTokens.AmberDark,
    onTertiary = Color.White,
    tertiaryContainer = DroidNuxDesignTokens.AmberContainerLight,
    onTertiaryContainer = Color(0xFF3D2A00),
    background = DroidNuxDesignTokens.XenoLightBackground,
    onBackground = DroidNuxDesignTokens.LightInk,
    surface = DroidNuxDesignTokens.XenoLightSurface,
    onSurface = DroidNuxDesignTokens.LightInk,
    surfaceContainerLowest = DroidNuxDesignTokens.XenoLightSurface,
    surfaceContainerLow = DroidNuxDesignTokens.XenoLightRaised,
    surfaceContainer = DroidNuxDesignTokens.LightSurfaceRaised,
    surfaceContainerHigh = Color(0xFFDCE8E5),
    surfaceContainerHighest = Color(0xFFCBDCD8),
    surfaceVariant = DroidNuxDesignTokens.LightSurfaceRaised,
    onSurfaceVariant = DroidNuxDesignTokens.LightMutedInk,
    outline = DroidNuxDesignTokens.LightOutline,
    outlineVariant = Color(0xFFC4D5D1),
    error = DroidNuxDesignTokens.DangerDark,
    onError = Color.White,
    errorContainer = DroidNuxDesignTokens.DangerContainerLight,
    onErrorContainer = Color(0xFF4A1515),
)

private val DarkColorScheme = darkColorScheme(
    primary = DroidNuxDesignTokens.SpectralTeal,
    onPrimary = DroidNuxDesignTokens.Obsidian,
    primaryContainer = DroidNuxDesignTokens.TealContainerDark,
    onPrimaryContainer = DroidNuxDesignTokens.SpectralTeal,
    secondary = DroidNuxDesignTokens.IonCyan,
    onSecondary = DroidNuxDesignTokens.Graphite950,
    secondaryContainer = DroidNuxDesignTokens.CyanContainerDark,
    onSecondaryContainer = DroidNuxDesignTokens.Cyan,
    tertiary = DroidNuxDesignTokens.Amber,
    onTertiary = DroidNuxDesignTokens.Graphite950,
    tertiaryContainer = DroidNuxDesignTokens.AmberContainerDark,
    onTertiaryContainer = DroidNuxDesignTokens.Amber,
    background = DroidNuxDesignTokens.Obsidian,
    onBackground = DroidNuxDesignTokens.Ivory,
    surface = DroidNuxDesignTokens.XenoGraphite,
    onSurface = DroidNuxDesignTokens.Ivory,
    surfaceContainerLowest = DroidNuxDesignTokens.Obsidian,
    surfaceContainerLow = DroidNuxDesignTokens.XenoGraphiteRaised,
    surfaceContainer = DroidNuxDesignTokens.XenoGraphite,
    surfaceContainerHigh = DroidNuxDesignTokens.Graphite700,
    surfaceContainerHighest = Color(0xFF2B4047),
    surfaceVariant = DroidNuxDesignTokens.Graphite800,
    onSurfaceVariant = DroidNuxDesignTokens.MutedInk,
    outline = Color(0xFF49666A),
    outlineVariant = DroidNuxDesignTokens.Graphite700,
    error = DroidNuxDesignTokens.Danger,
    onError = DroidNuxDesignTokens.Graphite950,
    errorContainer = DroidNuxDesignTokens.DangerContainerDark,
    onErrorContainer = DroidNuxDesignTokens.Danger,
)

private val DroidNuxShapes = Shapes(
    small = RoundedCornerShape(DroidNuxDesignTokens.Radius.Small),
    medium = RoundedCornerShape(DroidNuxDesignTokens.Radius.Medium),
    large = RoundedCornerShape(DroidNuxDesignTokens.Radius.Large),
    extraLarge = RoundedCornerShape(DroidNuxDesignTokens.Radius.ExtraLarge),
)

/** Readable, platform-font typography with a separate technical/numeric voice. */
private val DroidNuxTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.35).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.35.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

@Composable
fun DroidNuxTheme(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // Dynamic color remains an explicit user preference. The default DroidNux identity is the
    // centralized graphite/teal scheme; shapes, typography and motion tokens apply in both modes.
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (useDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDarkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val reducedMotion = rememberXenoSystemReducedMotionEnabled()
    MaterialTheme(
        colorScheme = colorScheme,
        typography = DroidNuxTypography,
        shapes = DroidNuxShapes,
    ) {
        CompositionLocalProvider(
            LocalXenoReducedMotion provides reducedMotion,
            content = content,
        )
    }
}
