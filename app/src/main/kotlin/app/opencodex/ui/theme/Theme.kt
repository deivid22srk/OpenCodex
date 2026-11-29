package app.opencodex.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val Scheme = darkColorScheme(
    primary = OC.Purple,
    onPrimary = OC.Bg,
    primaryContainer = OC.SurfaceHigh,
    secondary = OC.Pink,
    onSecondary = OC.Bg,
    tertiary = OC.Amber,
    background = OC.Bg,
    onBackground = OC.Text,
    surface = OC.Surface,
    onSurface = OC.Text,
    surfaceVariant = OC.SurfaceHigh,
    onSurfaceVariant = OC.TextMuted,
    error = OC.Red,
    onError = OC.Bg,
    outline = OC.Stroke,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun OpenCodexTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Scheme,
        typography = Typography,
        shapes = AppShapes,
        content = content,
    )
}
