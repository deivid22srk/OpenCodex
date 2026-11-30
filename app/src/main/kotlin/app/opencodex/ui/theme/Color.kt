package app.opencodex.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Paleta do OpenCodex — evolução do sistema do Codex Desktop
 * (`docs/design/CODEX_DESKTOP_REFERENCE.md`) para uma linguagem própria:
 *
 * - **canvas** profundo e neutro (azul-frio), não preto puro: menos fadiga e
 *   mais percepção de profundidade;
 * - **um** acento vivo (azul) + um secundário violeta usado só em gradientes
 *   decorativos (marca/hero), nunca em texto pequeno;
 * - bordas de 1 dp por alpha (hairlines), sem sombras pesadas no escuro;
 * - no claro, canvas cinza-suave com cards brancos (hierarquia por superfície).
 *
 * [OC] mantém os nomes históricos usados como default do tema escuro.
 * Toda a UI lê [OCColors.current].
 */
object OC {
    // Superfícies (tema escuro).
    val Bg = Color(0xFF0B0D11)
    val BgSoft = Color(0xFF0F1218)
    val Surface = Color(0xFF141821)
    val SurfaceElevated = Color(0xFF181D27)
    val SurfaceHigh = Color(0xFF1E2431)
    val SurfaceSunken = Color(0xFF0C0F14)
    val SurfaceSheet = Color(0xFF141821)
    val Stroke = Color(0x14FFFFFF)
    val StrokeStrong = Color(0x30FFFFFF)
    val BorderSubtle = Color(0x0FFFFFFF)
    val BorderStrong = Color(0x38FFFFFF)

    val Text = Color(0xFFF3F6FA)
    val TextMuted = Color(0xFFAAB3C0)
    // AA sobre `surface` (#141821): ~5.6:1, mantendo o degrau de hierarquia.
    val TextFaint = Color(0xFF808A99)

    // Acento interativo (azul) + secundário (violeta, decorativo).
    val Accent = Color(0xFF6BA8FF)
    val AccentAlt = Color(0xFF9E86FF)
    val OnAccent = Color(0xFF080A0E)

    // Rampa semântica.
    val Pink = Color(0xFFF07AB1)
    val Purple = Color(0xFF6BA8FF)
    val Indigo = Color(0xFF7FA9FF)
    val Blue = Color(0xFF7FA9FF)
    val Amber = Color(0xFFF5C451)
    val Orange = Color(0xFFF39150)
    val Green = Color(0xFF5ED281)
    val Teal = Color(0xFF5FE0D2)
    val Red = Color(0xFFFF6B6B)

    // Diff (+/−).
    val DiffAddBg = Color(0xFF10261B)
    val DiffAddFg = Color(0xFF6FE08F)
    val DiffDelBg = Color(0xFF2C1616)
    val DiffDelFg = Color(0xFFFF9A98)

    // Editor de código.
    val CodeBg = Color(0xFF0C0F14)
    val CodeHeader = Color(0xFF121620)
    val CodeGutter = Color(0xFF5A6371)

    // Bolha do usuário.
    val UserBubble = Color(0xFF1E2431)
    val OnUserBubble = Color(0xFFF3F6FA)

    // Mantidos por compatibilidade (ilustrações do deserto no Welcome).
    val Sand0 = Color(0xFF7C4A3A)
    val Sand1 = Color(0xFFA9684E)
    val Sand2 = Color(0xFFD08B63)
    val Sand3 = Color(0xFFE8AC81)
    val Sand4 = Color(0xFFF3C9A4)
}

/**
 * Conjunto completo de cores de um tema. Nenhuma tela deve usar `Color(...)`
 * diretamente: tudo vem daqui para garantir contraste e consistência.
 *
 * Campos novos entram com default (= valor de superfície) para não quebrar
 * construções existentes fora deste arquivo.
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
    // Acento interativo + cor de conteúdo sobre ele (calibrada por tema).
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    // Cores de AUTOR do chat (pareadas por tema, AA ≥ 4.5:1).
    val authorUser: Color,
    val onAuthorUser: Color,
    val authorAgent: Color,
    val onAuthorAgent: Color,
    // Rampa semântica.
    val pink: Color,
    val purple: Color,
    val indigo: Color,
    val blue: Color,
    val amber: Color,
    val orange: Color,
    val green: Color,
    val teal: Color,
    val red: Color,
    // Diff (+/−) com fundo e texto próprios.
    val diffAddBg: Color,
    val diffAddFg: Color,
    val diffDelBg: Color,
    val diffDelFg: Color,
    // Realce de código.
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
    // ------------------------------------------------------------- extensões
    /** Card sobre o canvas (levemente mais claro que `surface`). */
    val surfaceElevated: Color = surface,
    /** Poço afundado (editor/terminal). */
    val surfaceSunken: Color = bgSoft,
    /** Hairline de 1 dp para cards e divisores. */
    val borderSubtle: Color = stroke,
    val borderStrong: Color = strokeStrong,
    /** Acento secundário (violeta) — apenas decoração/gradiente. */
    val accentAlt: Color = accent,
    /** Acento translúcido pronto (fundo de realce/pílulas). */
    val accentTint: Color = accentSoft,
    val successTint: Color = accentSoft,
    val warningTint: Color = accentSoft,
    val dangerTint: Color = accentSoft,
    // Editor de código.
    val codeBg: Color = bgSoft,
    val codeHeader: Color = surface,
    val codeGutter: Color = textFaint,
    val codeFunction: Color = blue,
    val codeType: Color = amber,
    val codeProperty: Color = text,
    val codeOperator: Color = textMuted,
    /** Borda da bolha do usuário. */
    val userBubbleBorder: Color = stroke,
    /** Sombra (light com sombra suave; dark quase sem sombra). */
    val shadowColor: Color = Color.Black,
) {
    companion object {
        /** Cores do tema atual. Uso: `OCColors.current`. */
        val current: OCColors
            @Composable @ReadOnlyComposable get() = LocalOCColors.current
    }
}

/** Tema escuro (padrão do produto). */
val OCDarkColors = OCColors(
    bg = OC.Bg,
    bgSoft = OC.BgSoft,
    surface = OC.Surface,
    surfaceHigh = OC.SurfaceHigh,
    surfaceSheet = OC.SurfaceSheet,
    onSurfaceSheet = OC.Text,
    surfaceSheetControl = OC.SurfaceHigh,
    stroke = OC.Stroke,
    strokeStrong = OC.StrokeStrong,
    text = OC.Text,
    textMuted = OC.TextMuted,
    textFaint = OC.TextFaint,
    accent = OC.Accent,
    onAccent = OC.OnAccent,
    accentSoft = Color(0x1F6BA8FF),
    authorUser = OC.UserBubble,
    onAuthorUser = OC.OnUserBubble,
    authorAgent = OC.Bg,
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
    diffAddBg = OC.DiffAddBg,
    diffAddFg = OC.DiffAddFg,
    diffDelBg = OC.DiffDelBg,
    diffDelFg = OC.DiffDelFg,
    codeKeyword = Color(0xFF8FB8FF),
    codeString = Color(0xFF8FE3A6),
    codeNumber = Color(0xFFE0A6FF),
    codeComment = Color(0xFF7C8698),
    sand0 = OC.Sand0,
    sand1 = OC.Sand1,
    sand2 = OC.Sand2,
    sand3 = OC.Sand3,
    sand4 = OC.Sand4,
    isDark = true,
    surfaceElevated = OC.SurfaceElevated,
    surfaceSunken = OC.SurfaceSunken,
    borderSubtle = OC.BorderSubtle,
    borderStrong = OC.BorderStrong,
    accentAlt = OC.AccentAlt,
    accentTint = Color(0x266BA8FF),
    successTint = Color(0x265ED281),
    warningTint = Color(0x26F5C451),
    dangerTint = Color(0x26FF6B6B),
    codeBg = OC.CodeBg,
    codeHeader = OC.CodeHeader,
    codeGutter = OC.CodeGutter,
    codeFunction = Color(0xFF7FD8FF),
    codeType = Color(0xFFF5C451),
    codeProperty = Color(0xFFC9D4E5),
    codeOperator = Color(0xFFAAB3C0),
    userBubbleBorder = Color(0x3D6BA8FF),
    shadowColor = Color.Black,
)

/**
 * Tema claro: canvas cinza-suave + cards brancos (hierarquia por superfície) e
 * acento escurecido para AA sobre papel.
 */
val OCLightColors = OCColors(
    bg = Color(0xFFF4F6F9),
    bgSoft = Color(0xFFEDF0F5),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFEFF2F7),
    surfaceSheet = Color(0xFFFFFFFF),
    onSurfaceSheet = Color(0xFF0D1117),
    surfaceSheetControl = Color(0xFFF1F4F8),
    stroke = Color(0x140F172A),
    strokeStrong = Color(0x300F172A),
    text = Color(0xFF0D1117),
    textMuted = Color(0xFF4E5766),
    textFaint = Color(0xFF6B7482),
    // blue-600 escurecido: branco sobre ele dá ≥ 4.5:1.
    accent = Color(0xFF2160C4),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0x142160C4),
    authorUser = Color(0xFFEAF1FD),
    onAuthorUser = Color(0xFF0D1117),
    authorAgent = Color(0xFFFFFFFF),
    onAuthorAgent = Color(0xFF0D1117),
    pink = Color(0xFFB0447E),
    purple = Color(0xFF2160C4),
    indigo = Color(0xFF1F4E94),
    blue = Color(0xFF1A5FBF),
    amber = Color(0xFF8A5A00),
    orange = Color(0xFFA4471C),
    green = Color(0xFF1F7A45),
    teal = Color(0xFF0F766E),
    red = Color(0xFFC0362C),
    diffAddBg = Color(0xFFE7F7EC),
    diffAddFg = Color(0xFF13703A),
    diffDelBg = Color(0xFFFDECEA),
    diffDelFg = Color(0xFFB3261E),
    codeKeyword = Color(0xFF1F4E94),
    codeString = Color(0xFF1F7A45),
    codeNumber = Color(0xFF8A5A00),
    codeComment = Color(0xFF6B7482),
    sand0 = OC.Sand0,
    sand1 = OC.Sand1,
    sand2 = OC.Sand2,
    sand3 = OC.Sand3,
    sand4 = OC.Sand4,
    isDark = false,
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceSunken = Color(0xFFF7F9FC),
    borderSubtle = Color(0xFFE7EAF0),
    borderStrong = Color(0xFFCDD3DD),
    accentAlt = Color(0xFF7A5AF8),
    accentTint = Color(0x142160C4),
    successTint = Color(0x141F7A45),
    warningTint = Color(0x14B7791F),
    dangerTint = Color(0x14C0362C),
    codeBg = Color(0xFFF8FAFD),
    codeHeader = Color(0xFFF1F4F9),
    codeGutter = Color(0xFF9AA4B2),
    codeFunction = Color(0xFF0F6E8C),
    codeType = Color(0xFF7A4B00),
    codeProperty = Color(0xFF334155),
    codeOperator = Color(0xFF4E5766),
    userBubbleBorder = Color(0x332160C4),
    shadowColor = Color(0xFF0F172A),
)

val LocalOCColors = compositionLocalOf { OCDarkColors }