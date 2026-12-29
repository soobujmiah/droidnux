package io.droidnux.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.droidnux.app.ui.theme.DroidNuxDesignTokens

/**
 * Compatibility surface for the Xeno workstation. It wraps existing content rather than owning
 * screen state, navigation, or a second rendering dependency.
 */
@Composable
fun XenoSurface(
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(
        topStart = DroidNuxDesignTokens.Xeno.SurfaceShapeLarge,
        topEnd = DroidNuxDesignTokens.Xeno.SurfaceShapeSmall,
        bottomStart = DroidNuxDesignTokens.Xeno.SurfaceShapeSmall,
        bottomEnd = DroidNuxDesignTokens.Xeno.SurfaceShapeLarge,
    )
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(
            DroidNuxDesignTokens.Xeno.TraceWidth,
            accent.copy(alpha = 0.30f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(DroidNuxDesignTokens.Spacing.L),
            verticalArrangement = Arrangement.spacedBy(DroidNuxDesignTokens.Spacing.S),
        ) {
            content()
        }
    }
}

@Composable
fun XenoAccentLabel(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    Text(
        text = text,
        modifier = modifier,
        color = accent,
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.08.sp),
    )
}
