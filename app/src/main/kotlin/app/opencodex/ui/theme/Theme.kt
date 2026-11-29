package app.opencodex.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val ColorOnAccent = Color(0xFFFFFFFF)

private fun schemeFor(c: OCColors): ColorScheme = if (c.isDark) {
    darkColorScheme(
        primary = c.purple,
        onPrimary = c.bg,
        primaryContainer = c.surfaceHigh,
        onPrimaryContainer = c.text,
        secondary = c.pink,
        onSecondary = c.bg,
        tertiary = c.amber,
        onTertiary = c.bg,
        background = c.bg,
        onBackground = c.text,
        surface = c.surface,
        onSurface = c.text,
        surfaceVariant = c.surfaceHigh,
        onSurfaceVariant = c.textMuted,
        error = c.red,
        onError = c.bg,
        outline = c.stroke,
        outlineVariant = c.strokeStrong,
    )
} else {
    lightColorScheme(
        primary = c.purple,
        onPrimary = ColorOnAccent,
        primaryContainer = c.surfaceHigh,
        onPrimaryContainer = c.text,
        secondary = c.pink,
        onSecondary = ColorOnAccent,
        tertiary = c.amber,
        onTertiary = ColorOnAccent,
        background = c.bg,
        onBackground = c.text,
        surface = c.surface,
        onSurface = c.text,
        surfaceVariant = c.surfaceHigh,
        onSurfaceVariant = c.textMuted,
        error = c.red,
        onError = ColorOnAccent,
        outline = c.stroke,
        outlineVariant = c.strokeStrong,
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(OCRadius.sm),
    small = RoundedCornerShape(OCRadius.md),
    medium = RoundedCornerShape(OCRadius.lg),
    large = RoundedCornerShape(OCRadius.xl),
    extraLarge = RoundedCornerShape(OCRadius.overlay),
)

/**
 * Tema do app. Escuro é o padrão visual das imagens de referência, mas o tema
 * claro segue a preferência do sistema. `dynamicColor` (Material You) é
 * opcional: quando ativo, as superfícies neutras vêm da paleta do sistema e
 * os acentos de marca são preservados para não perder a identidade.
 */
@Composable
fun OpenCodexTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val c = if (darkTheme) OCDarkColors else OCLightColors
    val scheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        val dynamic = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dynamic.copy(
            primary = c.purple,
            onPrimary = if (c.isDark) c.bg else ColorOnAccent,
            secondary = c.pink,
            onSecondary = if (c.isDark) c.bg else ColorOnAccent,
            tertiary = c.amber,
            background = c.bg,
            onBackground = c.text,
            surface = c.surface,
            onSurface = c.text,
        )
    } else {
        schemeFor(c)
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalOCColors provides c) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
