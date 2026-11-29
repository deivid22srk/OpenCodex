package app.opencodex.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

private fun style(size: Int, weight: FontWeight, color: androidx.compose.ui.graphics.Color = OC.Text) =
    TextStyle(
        fontSize = size.sp,
        fontWeight = weight,
        color = color,
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None,
        ),
    )

val Typography = Typography(
    displayLarge = style(40, FontWeight.ExtraBold),
    displayMedium = style(34, FontWeight.ExtraBold),
    headlineLarge = style(28, FontWeight.ExtraBold),
    headlineMedium = style(22, FontWeight.Bold),
    titleLarge = style(18, FontWeight.Bold),
    titleMedium = style(15, FontWeight.SemiBold),
    titleSmall = style(13, FontWeight.SemiBold),
    bodyLarge = style(15, FontWeight.Normal),
    bodyMedium = style(14, FontWeight.Normal),
    bodySmall = style(12, FontWeight.Normal, OC.TextMuted),
    labelLarge = style(14, FontWeight.SemiBold),
    labelMedium = style(12, FontWeight.Medium),
    labelSmall = style(11, FontWeight.Medium, OC.TextMuted),
)
