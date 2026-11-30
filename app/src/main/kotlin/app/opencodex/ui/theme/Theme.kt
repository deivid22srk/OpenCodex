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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext

private val ColorOnAccent = Color(0xFFFFFFFF)
private val Scrim = Color.Black

/**
 * Container tintado: mistura o acento sobre a superfície base. Usado para
 * derivar `secondaryContainer`/`tertiaryContainer`/`errorContainer` dos
 * [OCColors] existentes (sem novas cores soltas) mantendo contraste AA com o
 * texto padrão do tema.
 */
private fun containerTint(accent: Color, base: Color, alpha: Float): Color =
    accent.copy(alpha = alpha).compositeOver(base)

/**
 * Mapeamento COMPLETO dos papéis do [ColorScheme] M3 a partir de [OCColors].
 * Todos os roles derivam dos tokens calibrados (AA) do tema atual:
 * - containers de acento: acento tintado sobre superfície, texto do tema em cima;
 * - superfícies escalonadas (M3 v1.2+): ordenadas do mais escuro ao mais claro
 *   (escuro) ou do mais claro ao mais escuro (claro);
 * - `inverse*` usam a superfície do tema oposto (claro no escuro e vice-versa);
 * - `inversePrimary` usa o acento do tema oposto;
 * - `primary`/`secondary`/`surfaceTint` = acento azul do Codex (`accent`).
 */
private fun schemeFor(c: OCColors): ColorScheme {
    val onAccent = c.onAccent
    val onAccentContainer = c.text
    val containerBase = if (c.isDark) c.surface else c.surfaceHigh
    val containerAlpha = if (c.isDark) 0.18f else 0.14f

    val secondaryContainer = containerTint(c.accent, containerBase, containerAlpha)
    val tertiaryContainer = containerTint(c.accentAlt, containerBase, containerAlpha)
    val errorContainer = containerTint(c.red, containerBase, containerAlpha)

    val surfaceLowest = if (c.isDark) c.bg else c.surface
    val surfaceContainerLow = if (c.isDark) c.bgSoft else c.bg
    val surfaceContainerMid = if (c.isDark) c.surface else c.bgSoft
    val surfaceDim = if (c.isDark) c.bg else c.bgSoft

    // Inverse = superfície do tema oposto (contraste correto nos dois sentidos).
    val inverseSurface = if (c.isDark) OCLightColors.surface else OCDarkColors.surface
    val inverseOnSurface = if (c.isDark) OCLightColors.text else OCDarkColors.text
    val inversePrimary = if (c.isDark) OCLightColors.accent else OCDarkColors.accent

    return if (c.isDark) {
        darkColorScheme(
            primary = c.accent,
            onPrimary = onAccent,
            primaryContainer = c.surfaceHigh,
            onPrimaryContainer = onAccentContainer,
            inversePrimary = inversePrimary,
            secondary = c.accent,
            onSecondary = onAccent,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onAccentContainer,
            tertiary = c.accentAlt,
            onTertiary = if (c.isDark) c.onAccent else ColorOnAccent,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onAccentContainer,
            background = c.bg,
            onBackground = c.text,
            surface = c.surface,
            onSurface = c.text,
            surfaceVariant = c.surfaceHigh,
            onSurfaceVariant = c.textMuted,
            surfaceTint = c.accent,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            error = c.red,
            onError = onAccent,
            errorContainer = errorContainer,
            onErrorContainer = onAccentContainer,
            outline = c.stroke,
            outlineVariant = c.strokeStrong,
            scrim = Scrim,
            surfaceBright = c.surfaceHigh,
            surfaceDim = surfaceDim,
            surfaceContainer = surfaceContainerMid,
            surfaceContainerHigh = c.surfaceHigh,
            surfaceContainerHighest = c.surfaceHigh,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainerLowest = surfaceLowest,
        )
    } else {
        lightColorScheme(
            primary = c.accent,
            onPrimary = onAccent,
            primaryContainer = c.surfaceHigh,
            onPrimaryContainer = onAccentContainer,
            inversePrimary = inversePrimary,
            secondary = c.accent,
            onSecondary = onAccent,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onAccentContainer,
            tertiary = c.accentAlt,
            onTertiary = if (c.isDark) c.onAccent else ColorOnAccent,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onAccentContainer,
            background = c.bg,
            onBackground = c.text,
            surface = c.surface,
            onSurface = c.text,
            surfaceVariant = c.surfaceHigh,
            onSurfaceVariant = c.textMuted,
            surfaceTint = c.accent,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            error = c.red,
            onError = onAccent,
            errorContainer = errorContainer,
            onErrorContainer = onAccentContainer,
            outline = c.stroke,
            outlineVariant = c.strokeStrong,
            scrim = Scrim,
            surfaceBright = c.surface,
            surfaceDim = surfaceDim,
            surfaceContainer = surfaceContainerMid,
            surfaceContainerHigh = c.surfaceHigh,
            surfaceContainerHighest = c.surfaceHigh,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainerLowest = surfaceLowest,
        )
    }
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
            primary = c.accent,
            onPrimary = c.onAccent,
            secondary = c.accent,
            onSecondary = c.onAccent,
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
