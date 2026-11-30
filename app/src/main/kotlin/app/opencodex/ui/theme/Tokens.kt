package app.opencodex.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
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
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val overlay: Dp = 28.dp
    val pill: Dp = 50.dp

    val xsShape = RoundedCornerShape(xs)
    val small = RoundedCornerShape(sm)
    val medium = RoundedCornerShape(md)
    val large = RoundedCornerShape(lg)
    val xlarge = RoundedCornerShape(xl)
    val overlayShape = RoundedCornerShape(overlay)
    val pillShape = RoundedCornerShape(pill)
    val sheet = RoundedCornerShape(topStart = overlay, topEnd = overlay)

    /** Bolha do usuário: canto "cauda" menor no lado de envio. */
    fun userBubble() = RoundedCornerShape(
        topStart = xl,
        topEnd = xl,
        bottomStart = xl,
        bottomEnd = xs,
    )
}

/** Alvos de toque e alturas de controles (todos ≥ 48 dp). */
object OCSize {
    val touch: Dp = 48.dp
    val iconButton: Dp = 48.dp
    val button: Dp = 50.dp
    val input: Dp = 52.dp
    val row: Dp = 56.dp
    val chipMinHeight: Dp = 48.dp
    /** Altura VISUAL do chip; a área de toque é expandida por [chipMinHeight]. */
    val chipHeight: Dp = 32.dp
    val sendButton: Dp = 48.dp
    /** Ícones autônomos (ThemeIcon, estados) e inline com texto (pills, botões). */
    val icon: Dp = 24.dp
    val iconInline: Dp = 18.dp
    val avatar: Dp = 34.dp
    val bubbleMaxFraction: Float = 0.88f
    val divider: Dp = 1.dp
    val progress: Dp = 6.dp
    /** Largura máxima de uma bolha/balão de leitura (evita linhas longas). */
    val proseMax: Dp = 640.dp
}

/**
 * Durações (ms) e curvas de movimento.
 * `emphasized` para movimento espacial; `standard` para fade/alpha.
 */
object OCMotion {
    val short: Int = 150
    val medium: Int = 240
    val long: Int = 360
    val emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val standard: Easing = FastOutSlowInEasing
    /** Saída suave (elementos que somem). */
    val exit: Easing = LinearOutSlowInEasing
}

/**
 * Profundidade. No escuro a hierarquia é por superfície + hairline; no claro
 * usamos uma sombra muito suave (spec abaixo) para os cards "flutuarem".
 */
object OCElevation {
    val flat: Dp = 0.dp
    val card: Dp = 1.dp
    val sheet: Dp = 2.dp
    /** Blur/offset da sombra suave de card (tema claro). */
    val shadowBlur: Dp = 18.dp
    val shadowOffsetY: Dp = 4.dp
    val shadowAlphaDark: Float = 0.28f
    val shadowAlphaLight: Float = 0.06f
}

/** Larguras usadas para decidir layouts responsivos sem dependência extra. */
object OCWindow {
    val compactMax: Dp = 599.dp
    val mediumMax: Dp = 839.dp
    // ≥ 840 dp: lista + chat lado a lado / duas colunas.
    val expandedMin: Dp = 840.dp
    // Largura máxima do conteúdo de leitura (linhas > 720 dp ficam ilegíveis).
    val contentMax: Dp = 760.dp
    /** Largura máxima de formulários (settings/provider). */
    val formMax: Dp = 620.dp
}