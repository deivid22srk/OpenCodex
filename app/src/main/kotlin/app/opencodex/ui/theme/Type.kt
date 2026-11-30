package app.opencodex.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

/**
 * Escala tipográfica do OpenCodex.
 *
 * Base: system-ui (Roboto no Android) com uma escala de **display apertada**
 * (tracking negativo nos tamanhos grandes — o detalhe que separa uma UI
 * genérica de uma polida) e corpo de leitura 16/26 para o chat. Código usa a
 * mono do sistema.
 *
 * As cores NÃO são fixadas aqui: o texto herda `LocalContentColor` e cada
 * componente informa a cor do tema.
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
    // Display: manchetes de boas-vindas (tracking negativo, peso forte).
    val displayLarge = style(38, FontWeight.Bold, 42, letterSpacing = (-0.8))
    val displayMedium = style(30, FontWeight.Bold, 36, letterSpacing = (-0.5))
    val headlineLarge = style(26, FontWeight.SemiBold, 32, letterSpacing = (-0.3))
    val headlineMedium = style(21, FontWeight.SemiBold, 28, letterSpacing = (-0.2))
    // Título de thread / header de painel.
    val titleLarge = style(19, FontWeight.SemiBold, 26, letterSpacing = (-0.1))
    val titleMedium = style(16, FontWeight.SemiBold, 22)
    val titleSmall = style(15, FontWeight.SemiBold, 21)
    // Prosa da conversa: 16/26 é o ritmo de leitura.
    val bodyLarge = style(16, FontWeight.Normal, 26)
    val bodyMedium = style(14, FontWeight.Normal, 21)
    val bodySmall = style(13, FontWeight.Normal, 19)
    val labelLarge = style(14, FontWeight.Medium, 20)
    val labelMedium = style(12, FontWeight.Medium, 17, letterSpacing = 0.1)
    // Rótulos de seção ("FIXADAS"/"RECENTES"): 11–12 sp, espaçados.
    val labelSmall = style(12, FontWeight.Medium, 16, letterSpacing = 0.3)
    /** Rótulo de seção em caixa alta e tracking amplo (overlines). */
    val overline = style(11, FontWeight.SemiBold, 14, letterSpacing = 1.0)
    // Texto de apoio (timestamps, contadores).
    val caption = style(11, FontWeight.Normal, 14, letterSpacing = 0.2)
    val mono = monoStyle(13, lineHeight = 21)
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