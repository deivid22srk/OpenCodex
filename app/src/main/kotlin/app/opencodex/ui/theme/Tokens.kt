package app.opencodex.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Espaçamento: múltiplos de 4 dp, com 8 dp como ritmo principal. */
object OCSpace {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp
    val section: Dp = 40.dp
    val hero: Dp = 72.dp
}

/** Raios padronizados. */
object OCRadius {
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val overlay: Dp = 32.dp
    val pill: Dp = 50.dp

    val small = RoundedCornerShape(sm)
    val medium = RoundedCornerShape(md)
    val large = RoundedCornerShape(lg)
    val sheet = RoundedCornerShape(topStart = xl, topEnd = xl)
}

/** Alvos de toque e alturas de controles (todos ≥ 48 dp). */
object OCSize {
    val touch: Dp = 48.dp
    val iconButton: Dp = 48.dp
    val button: Dp = 52.dp
    val input: Dp = 52.dp
    val row: Dp = 56.dp
    val bubbleMaxFraction: Float = 0.88f
    val divider: Dp = 1.dp
    val progress: Dp = 6.dp
}

/** "Elevação" sem sombras pesadas: profundidade por cor de superfície. */
object OCElevation {
    val flat: Dp = 0.dp
    val card: Dp = 1.dp
    val sheet: Dp = 2.dp
}

/** Larguras usadas para decidir layouts responsivos sem dependência extra. */
object OCWindow {
    val compactMax: Dp = 599.dp
    val mediumMax: Dp = 839.dp
    // ≥ 840 dp: painel de conversas + chat lado a lado.
    val expandedMin: Dp = 840.dp
}
