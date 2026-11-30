package app.opencodex.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Paleta de referência do **Codex Desktop** (ver `docs/design/CODEX_DESKTOP_REFERENCE.md`).
 *
 * Valores extraídos do sistema de tokens real do produto (`--token-*`, `--gray-*`,
 * `--blue-*` da folha de estilo do chatgpt.com/codex), das cores de diff dos temas
 * oficiais `.tmTheme` do repo openai/codex (#213A2B / #4A221D) e confirmados por
 * amostragem de pixels das screenshots oficiais do app (fundo #212121, elevado
 * #414141, seleção #2D2E37).
 *
 * [OC] mantém aliases estáveis por compatibilidade; todo o código de UI deve usar
 * [OCColors.current], que respeita claro/escuro.
 */
object OC {
    // Superfícies (tema escuro do app desktop).
    val Bg = Color(0xFF000000)       // main-surface-primary
    val BgSoft = Color(0xFF0D0D0D)   // gray-950
    val Surface = Color(0xFF212121)  // gray-800 / composer surface
    val SurfaceHigh = Color(0xFF303030) // bg-secondary
    val SurfaceSheet = Color(0xFF1B1B1B) // elevated-primary
    val Stroke = Color(0x1AFFFFFF)   // --border-default (#ffffff1a)
    val StrokeStrong = Color(0x40FFFFFF) // --border-xheavy

    val Text = Color(0xFFFFFFFF)
    val TextMuted = Color(0xFFCDCDCD) // gray-300
    // A11y: o token "tertiary" do produto é #8f8f8f, que sobre #212121 fica ~4.4:1
    // (abaixo de AA para texto pequeno). Usamos #9B9B9B (~5.5:1) mantendo o mesmo
    // degrau de hierarquia — desvio documentado por acessibilidade.
    val TextFaint = Color(0xFF9B9B9B)

    // Acento interativo = azul Codex (blue-200 #63a8f8). Texto sobre ele é escuro.
    val Accent = Color(0xFF63A8F8)
    val OnAccent = Color(0xFF0D0D0D)

    // Rampa semântica (hex oficiais).
    val Pink = Color(0xFFF077AF)   // pink-400
    val Purple = Accent            // interativo = azul Codex
    val Indigo = Color(0xFF3A83F7) // blue-400
    val Blue = Color(0xFF3A83F7)
    val Amber = Color(0xFFF6C543)  // yellow-400 (warning)
    val Orange = Color(0xFFEE7C37) // orange-400
    val Green = Color(0xFF48A04C)  // green-500 (success)
    val Teal = Color(0xFF5FD7FF)   // support.type (temas oficiais)
    val Red = Color(0xFFFA423E)    // red-400 (error)

    // Diff (canônico: markup.inserted/deleted dos .tmTheme oficiais).
    val DiffAddBg = Color(0xFF213A2B)
    val DiffAddFg = Color(0xFF6BC67F) // verde legível sobre o fundo (AA)
    val DiffDelBg = Color(0xFF4A221D)
    val DiffDelFg = Color(0xFFFFA4A2) // vermelho legível sobre o fundo (AA)

    // Bolha do usuário no app desktop: cinza neutro com texto claro.
    val UserBubble = Color(0xFF2E2E2E)
    val OnUserBubble = Color(0xFFEDEDED)

    // Mantidos por compatibilidade (sem uso direto na UI do Codex).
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
    // Diff (+/−) com fundo e texto próprios, como no Codex Desktop.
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
) {
    companion object {
        /** Cores do tema atual. Uso: `OCColors.current`. */
        val current: OCColors
            @Composable @ReadOnlyComposable get() = LocalOCColors.current
    }
}

/** Tema escuro (padrão do Codex Desktop). */
val OCDarkColors = OCColors(
    bg = OC.Bg,
    bgSoft = OC.BgSoft,
    surface = OC.Surface,
    surfaceHigh = OC.SurfaceHigh,
    surfaceSheet = OC.SurfaceSheet,
    onSurfaceSheet = Color(0xFFEDEDED),
    surfaceSheetControl = OC.SurfaceHigh,
    stroke = OC.Stroke,
    strokeStrong = OC.StrokeStrong,
    text = OC.Text,
    textMuted = OC.TextMuted,
    textFaint = OC.TextFaint,
    accent = OC.Accent,
    onAccent = OC.OnAccent,
    accentSoft = Color(0x2699CEFF), // --interactive-bg-accent-hover (15%)
    // Bolha do usuário: cinza neutro (#2E2E2E). Prosa do agente sem bolha: fundo
    // igual ao da tela, texto pleno — como no app desktop.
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
    // Realce de código dos temas oficiais (Ada/Curie): keyword azul, string verde,
    // número roxo, comentário cinza — comentário em #808080 dá ~4.6:1 sobre #0d0d0d.
    codeKeyword = Color(0xFF5FAFFF),
    codeString = Color(0xFF87FF87),
    codeNumber = Color(0xFFAF87FF),
    codeComment = Color(0xFF8E8C9A),
    sand0 = OC.Sand0,
    sand1 = OC.Sand1,
    sand2 = OC.Sand2,
    sand3 = OC.Sand3,
    sand4 = OC.Sand4,
    isDark = true,
)

/** Tema claro: mesmas superfícies neutras e acento escurecido para AA. */
val OCLightColors = OCColors(
    bg = Color(0xFFFFFFFF),
    bgSoft = Color(0xFFF9F9F9),     // gray-50
    surface = Color(0xFFF9F9F9),
    surfaceHigh = Color(0xFFECECEC), // gray-100
    surfaceSheet = Color(0xFFFFFFFF),
    onSurfaceSheet = Color(0xFF0D0D0D),
    surfaceSheetControl = Color(0xFFF3F3F3),
    stroke = Color(0x1A000000),     // --border-default
    strokeStrong = Color(0x40000000),
    text = Color(0xFF0D0D0D),
    textMuted = Color(0xFF5D5D5D),  // gray-500 claro
    // A11y: #8f8f8f sobre papel fica ~3.5:1; #6B6B6B dá ~5.4:1 preservando a
    // hierarquia (mais apagado que textMuted).
    textFaint = Color(0xFF6B6B6B),
    // Acento: blue-500 (#2C67C5) garante branco ≥ 4.5:1 no botão (o blue-400
    // puro #3a83f7 não passaria).
    accent = Color(0xFF2C67C5),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0x2699CEFF),
    authorUser = Color(0xFFEDEDED),
    onAuthorUser = Color(0xFF0D0D0D),
    authorAgent = Color(0xFFFFFFFF),
    onAuthorAgent = Color(0xFF0D0D0D),
    pink = Color(0xFFAB4F7A),
    purple = Color(0xFF2C67C5),
    indigo = Color(0xFF1F4E94),
    blue = Color(0xFF1F4E94),
    amber = Color(0xFF95611F),  // yellow-700 (AA sobre claro)
    orange = Color(0xFFAC4F23),
    green = Color(0xFF3A843F),  // green-600 (AA)
    teal = Color(0xFF0E756C),
    red = Color(0xFFBA2623),    // red-600 (AA)
    diffAddBg = Color(0xFFDAFBE1),
    diffAddFg = Color(0xFF1F6B34),
    diffDelBg = Color(0xFFFFEBE9),
    diffDelFg = Color(0xFFB3261E),
    codeKeyword = Color(0xFF1F4E94),
    codeString = Color(0xFF2C6732),
    codeNumber = Color(0xFF95611F),
    codeComment = Color(0xFF656070),
    sand0 = OC.Sand0,
    sand1 = OC.Sand1,
    sand2 = OC.Sand2,
    sand3 = OC.Sand3,
    sand4 = OC.Sand4,
    isDark = false,
)

val LocalOCColors = compositionLocalOf { OCDarkColors }