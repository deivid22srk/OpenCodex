package app.opencodex.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

/**
 * Estilos tipográficos centralizados. As cores não são fixadas aqui: o texto
 * herda [androidx.compose.ui.LocalContentColor] e cada componente informa a cor
 * do tema atual, o que permite claro/escuro sem texto ilegível.
 */
private fun style(
    size: Int,
    weight: FontWeight,
    lineHeight: Int,
) = TextStyle(
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    ),
)

object OCType {
    val displayLarge = style(40, FontWeight.ExtraBold, 44)
    val displayMedium = style(34, FontWeight.ExtraBold, 38)
    val headlineLarge = style(28, FontWeight.ExtraBold, 32)
    val headlineMedium = style(22, FontWeight.Bold, 28)
    val titleLarge = style(18, FontWeight.Bold, 24)
    val titleMedium = style(15, FontWeight.SemiBold, 20)
    val titleSmall = style(13, FontWeight.SemiBold, 18)
    val bodyLarge = style(15, FontWeight.Normal, 22)
    val bodyMedium = style(14, FontWeight.Normal, 20)
    val bodySmall = style(12, FontWeight.Normal, 16)
    val labelLarge = style(14, FontWeight.SemiBold, 20)
    val labelMedium = style(12, FontWeight.Medium, 16)
    val labelSmall = style(11, FontWeight.Medium, 14)
    val mono = style(12, FontWeight.Normal, 18)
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
