package app.opencodex.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Paleta de referência extraída das imagens de marketing (ver docs/DESIGN.md).
 *
 * [OC] continua expondo os valores escuros originais por compatibilidade —
 * `MainActivity` e integrações externas dependem deles. Todo o código de UI
 * deve usar [OCColors.current], que respeita claro/escuro e Material You.
 */
object OC {
    val Bg = Color(0xFF0A0910)
    val BgSoft = Color(0xFF100F16)
    val Surface = Color(0xFF18171E)
    val SurfaceHigh = Color(0xFF24232C)
    val SurfaceSheet = Color(0xFFF6F6F8)
    val Stroke = Color(0xFF302F39)

    val Text = Color(0xFFF4F4F5)
    val TextMuted = Color(0xFFA1A1AA)
    val TextFaint = Color(0xFF6B6A75)

    val Pink = Color(0xFFF472B6)
    val Purple = Color(0xFFA78BFA)
    val Indigo = Color(0xFF818CF8)
    val Blue = Color(0xFF60A5FA)
    val Amber = Color(0xFFFBBF24)
    val Orange = Color(0xFFFB923C)
    val Green = Color(0xFF34D399)
    val Teal = Color(0xFF2DD4BF)
    val Red = Color(0xFFFB7185)

    // Chão low-poly das imagens de referência.
    val Sand0 = Color(0xFF7C4A3A)
    val Sand1 = Color(0xFFA9684E)
    val Sand2 = Color(0xFFD08B63)
    val Sand3 = Color(0xFFE8AC81)
    val Sand4 = Color(0xFFF3C9A4)
}

/**
 * Conjunto completo de cores de um tema. Nenhuma tela deve usar `Color(...)`
 * diretamente: tudo vem daqui para garantir contraste e consistência.
 */
data class OCColors(
    val bg: Color,
    val bgSoft: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceSheet: Color,
    val onSurfaceSheet: Color,
    val surfaceSheetControl: Color,
    val stroke: Color,
    val strokeStrong: Color,
    val text: Color,
    val textMuted: Color,
    val textFaint: Color,
    val pink: Color,
    val purple: Color,
    val indigo: Color,
    val blue: Color,
    val amber: Color,
    val orange: Color,
    val green: Color,
    val teal: Color,
    val red: Color,
    val codeKeyword: Color,
    val codeString: Color,
    val codeNumber: Color,
    val codeComment: Color,
    val sand0: Color,
    val sand1: Color,
    val sand2: Color,
    val sand3: Color,
    val sand4: Color,
    val isDark: Boolean,
) {
    companion object {
        /** Cores do tema atual. Uso: `OCColors.current`. */
        val current: OCColors
            @Composable @ReadOnlyComposable get() = LocalOCColors.current
    }
}

val OCDarkColors = OCColors(
    bg = OC.Bg,
    bgSoft = OC.BgSoft,
    surface = OC.Surface,
    surfaceHigh = OC.SurfaceHigh,
    surfaceSheet = OC.SurfaceSheet,
    onSurfaceSheet = Color(0xFF111114),
    surfaceSheetControl = Color(0xFFE9E9EE),
    stroke = OC.Stroke,
    strokeStrong = Color(0xFF45434F),
    text = OC.Text,
    textMuted = OC.TextMuted,
    textFaint = OC.TextFaint,
    pink = OC.Pink,
    purple = OC.Purple,
    indigo = OC.Indigo,
    blue = OC.Blue,
    amber = OC.Amber,
    orange = OC.Orange,
    green = OC.Green,
    teal = OC.Teal,
    red = OC.Red,
    codeKeyword = Color(0xFFC4B5FD),
    codeString = Color(0xFF86EFAC),
    codeNumber = Color(0xFFFCD34D),
    codeComment = Color(0xFF7C7A87),
    sand0 = OC.Sand0,
    sand1 = OC.Sand1,
    sand2 = OC.Sand2,
    sand3 = OC.Sand3,
    sand4 = OC.Sand4,
    isDark = true,
)

/**
 * Tema claro: mesma identidade, superfícies claras e acentos escurecidos para
 * manter AA (≥ 4.5:1) em texto sobre fundo claro.
 */
val OCLightColors = OCColors(
    bg = Color(0xFFF7F6FA),
    bgSoft = Color(0xFFEFEEF4),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFEDECF3),
    surfaceSheet = Color(0xFFFFFFFF),
    onSurfaceSheet = Color(0xFF18171E),
    surfaceSheetControl = Color(0xFFE9E9EE),
    stroke = Color(0xFFD9D7E2),
    strokeStrong = Color(0xFFB8B5C4),
    text = Color(0xFF18171E),
    textMuted = Color(0xFF555263),
    textFaint = Color(0xFF6F6C7B),
    pink = Color(0xFFBE3F83),
    purple = Color(0xFF6D4BD8),
    indigo = Color(0xFF4F46C4),
    blue = Color(0xFF1D63B8),
    amber = Color(0xFF8A5A00),
    orange = Color(0xFFA64710),
    green = Color(0xFF117A55),
    teal = Color(0xFF0E756C),
    red = Color(0xFFC02C48),
    codeKeyword = Color(0xFF6D4BD8),
    codeString = Color(0xFF116B43),
    codeNumber = Color(0xFF8A5A00),
    codeComment = Color(0xFF6F6C7B),
    sand0 = OC.Sand0,
    sand1 = OC.Sand1,
    sand2 = OC.Sand2,
    sand3 = OC.Sand3,
    sand4 = OC.Sand4,
    isDark = false,
)

val LocalOCColors = compositionLocalOf { OCDarkColors }
