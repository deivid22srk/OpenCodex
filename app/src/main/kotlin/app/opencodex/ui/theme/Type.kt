package app.opencodex.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

/**
 * Escala tipográfica do **Codex Desktop** (`docs/design/CODEX_DESKTOP_REFERENCE.md` §2).
 *
 * Fonte do produto: SF Pro Text / system-ui (no Android: Roboto, a sans de
 * sistema) e ui-monospace para código. Medidas-centrais:
 * - corpo de conversa: 16 sp / 26 sp, peso 400 (legibilidade de leitura);
 * - corpo pequeno: 14 sp / 20 sp;
 * - rótulo/caption: 12 sp / 16 sp, peso 500;
 * - mono (código/diff): 13 sp / 20 sp.
 *
 * As cores NÃO são fixadas aqui: o texto herda `LocalContentColor` e cada
 * componente informa a cor do tema (claro/escuro).
 */
private fun style(
    size: Int,
    weight: FontWeight,
    lineHeight: Int,
    letterSpacing: Double = 0.0,
) = TextStyle(
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    letterSpacing = letterSpacing.sp,
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    ),
)

private fun monoStyle(
    size: Int,
    weight: FontWeight = FontWeight.Normal,
    lineHeight: Int,
) = style(size, weight, lineHeight).copy(fontFamily = FontFamily.Monospace)

object OCType {
    val displayLarge = style(34, FontWeight.Bold, 40)
    val displayMedium = style(28, FontWeight.Bold, 34)
    val headlineLarge = style(24, FontWeight.SemiBold, 32)
    val headlineMedium = style(20, FontWeight.SemiBold, 28)
    // Título de thread / header de painel: 18 sp semibold (Codex usa ~17–18).
    val titleLarge = style(18, FontWeight.SemiBold, 24)
    val titleMedium = style(16, FontWeight.SemiBold, 22)
    val titleSmall = style(14, FontWeight.Medium, 20)
    // Prosa da conversa: 16/26 é o ritmo de leitura do Codex.
    val bodyLarge = style(16, FontWeight.Normal, 26)
    val bodyMedium = style(14, FontWeight.Normal, 20)
    val bodySmall = style(13, FontWeight.Normal, 18)
    val labelLarge = style(14, FontWeight.Medium, 20)
    val labelMedium = style(12, FontWeight.Medium, 16, letterSpacing = 0.1)
    // Rótulos de seção ("Pinned"/"Recents"): 11–12 sp, levemente espaçado.
    val labelSmall = style(12, FontWeight.Medium, 16, letterSpacing = 0.2)
    // Texto de apoio mais apagado (timestamps, contadores): 11 sp.
    val caption = style(11, FontWeight.Normal, 14, letterSpacing = 0.2)
    val mono = monoStyle(13, lineHeight = 20)
    val monoSmall = monoStyle(12, lineHeight = 18)
    val monoLarge = monoStyle(14, FontWeight.Medium, lineHeight = 22)
}

val Typography = Typography(
    displayLarge = OCType.displayLarge,
    displayMedium = OCType.displayMedium,
    displaySmall = OCType.headlineLarge,
    headlineLarge = OCType.headlineLarge,
    headlineMedium = OCType.headlineMedium,
    headlineSmall = OCType.titleLarge,
    titleLarge = OCType.titleLarge,
    titleMedium = OCType.titleMedium,
    titleSmall = OCType.titleSmall,
    bodyLarge = OCType.bodyLarge,
    bodyMedium = OCType.bodyMedium,
    bodySmall = OCType.bodySmall,
    labelLarge = OCType.labelLarge,
    labelMedium = OCType.labelMedium,
    labelSmall = OCType.labelSmall,
)