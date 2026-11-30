package app.opencodex.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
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
    val chipMinHeight: Dp = 48.dp
    /** Altura VISUAL do chip; a área de toque é expandida por [chipMinHeight]. */
    val chipHeight: Dp = 32.dp
    val sendButton: Dp = 48.dp
    /** Ícones autônomos (ThemeIcon, estados) e inline com texto (pills, botões). */
    val icon: Dp = 24.dp
    val iconInline: Dp = 18.dp
    val bubbleMaxFraction: Float = 0.88f
    val divider: Dp = 1.dp
    val progress: Dp = 6.dp
}

/**
 * Durações (ms) e curvas de movimento — especificação M3:
 * 150 ms (feedback), 250 ms (transições), 350 ms (sheets).
 * `emphasized` para movimento espacial; `standard` para fade/alpha.
 */
object OCMotion {
    val short: Int = 150
    val medium: Int = 250
    val long: Int = 350
    val emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val standard: Easing = FastOutSlowInEasing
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

    // P3-3 (rodada 2): largura máxima do conteúdo de leitura em telas de
    // lista/chat (linhas > 720 dp ficam ilegíveis em tablet/paisagem). Aplicar
    // com `widthIn(max = OCWindow.contentMax)` dentro de um Box
    // `contentAlignment = Alignment.TopCenter`.
    val contentMax: Dp = 720.dp
}
