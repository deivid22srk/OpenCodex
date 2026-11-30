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
    // P1-2 (rodada 1, problema 2): AA em texto pequeno exige 4.5:1 — o valor
    // antigo #6B6A75 dava 3.72:1 sobre bg / 2.92:1 sobre surfaceHigh em textos
    // de 11–12sp (labelSmall/labelMedium). #9A98A6 medido (WCAG, gamma sRGB):
    // 7.00:1 sobre bg · 6.73:1 sobre bgSoft · 6.28:1 sobre surface · 5.49:1
    // sobre surfaceHigh — AA em TODAS as superfícies escuras, mantendo a
    // hierarquia (ainda mais apagado que textMuted #A1A1AA = 6.06:1 no pior caso).
    val TextFaint = Color(0xFF9A98A6)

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
    // P3-2 (rodada 2): cores de AUTOR do chat como tokens (eram hex
    // 0xFFA78BFA hardcoded no AppViewModel e na cor de bubble do Cards.kt).
    // Cada par (autor, onAutor) é calibrado por tema para AA ≥ 4.5:1.
    val authorUser: Color,
    val onAuthorUser: Color,
    val authorAgent: Color,
    val onAuthorAgent: Color,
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
    // P3-2: bubble do usuário = purple da marca; o texto é ESCURO — o branco
    // sobre #A78BFA dava 2.72:1 (AA fail herdado do hex hardcoded); escuro
    // #14131A dá 6.78:1. Bubble do agente = surfaceHigh + texto do tema
    // (14.13:1).
    authorUser = OC.Purple,
    onAuthorUser = Color(0xFF14131A),
    authorAgent = OC.SurfaceHigh,
    onAuthorAgent = OC.Text,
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
    // P1-2 (rodada 1, problema 2): #7C7A87 ficava abaixo de 4.5:1 sobre
    // surface (4.23:1) e surfaceHigh (3.69:1). #8E8C9A medido: 6.01:1 sobre
    // bg · 5.78:1 sobre bgSoft (fundo real dos code blocks) · 5.40:1 sobre
    // surface · 4.71:1 sobre surfaceHigh — AA em todas as superfícies escuras,
    // ainda o token mais apagado do realce (comentário). Tema claro intocado.
    codeComment = Color(0xFF8E8C9A),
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
    // P2-2 (rodada 2): o antigo #6F6C7B dava 4.43:1 sobre bgSoft e 4.23:1 sobre
    // surfaceSheetControl — abaixo de AA 4.5:1 em texto de 11–12sp. #67637A
    // medido (WCAG, gamma sRGB): 5.36:1 sobre bg · 5.00:1 sobre bgSoft ·
    // 5.77:1 sobre surface · 4.91:1 sobre surfaceHigh · 4.76:1 sobre
    // surfaceSheetControl — AA em TODAS as superfícies claras, ainda claramente
    // abaixo de textMuted #555263 (6.26–7.57:1) para preservar a hierarquia.
    textFaint = Color(0xFF67637A),
    // P3-2: bubble do usuário = purple claro calibrado; #6D4BD8 medido sobre
    // bg #F7F6FA = 5.35:1 e sobre surface #FFFFFF = 5.76:1 (≥ 4.5:1 ✓), e o
    // texto BRANCO sobre o bubble dá 5.76:1 (AA ✓). Bubble do agente =
    // surfaceHigh + texto do tema (15.16:1).
    authorUser = Color(0xFF6D4BD8),
    onAuthorUser = Color(0xFFFFFFFF),
    authorAgent = Color(0xFFEDECF3),
    onAuthorAgent = Color(0xFF18171E),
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
    // P1-1 (rodada 2, problema 1): o antigo #6F6C7B dava 4.43:1 sobre bgSoft
    // (#EFEEF4 — fundo REAL dos code blocks, `Markdown.kt` CodeBlock) e 4.36:1
    // sobre surfaceHigh — AA fail marginal em mono 12sp. #656070 medido (WCAG
    // 2.x, gamma sRGB): 5.64:1 sobre bg · 5.26:1 sobre bgSoft · 6.07:1 sobre
    // surface · 5.17:1 sobre surfaceHigh · 5.02:1 sobre surfaceSheetControl —
    // AA ≥ 4.5:1 em TODAS as superfícies claras. Mesmo matiz cinza-arroxeado
    // do token escuro (#8E8C9A); continua o item mais apagado do realce:
    // keyword/string/number são acentos saturados, o comentário segue o mais
    // recessivo perceptualmente.
    codeComment = Color(0xFF656070),
    sand0 = OC.Sand0,
    sand1 = OC.Sand1,
    sand2 = OC.Sand2,
    sand3 = OC.Sand3,
    sand4 = OC.Sand4,
    isDark = false,
)

val LocalOCColors = compositionLocalOf { OCDarkColors }
