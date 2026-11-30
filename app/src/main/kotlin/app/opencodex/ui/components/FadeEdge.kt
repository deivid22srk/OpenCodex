package app.opencodex.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Fade de continuação para viewports com scroll horizontal — R3 problemas 6–7
 * (diffs e chips cortados "a seco" na borda do viewport sem sinal de que há
 * conteúdo além; em um diff o corte seco lê-se como truncamento de dados).
 *
 * Desenha um gradiente da cor de FUNDO REAL do viewport sobre as últimas
 * [fadeWidth] dp da borda direita (e, com [showStart], da esquerda) usando
 * `drawWithContent` — Canvas simples, sem biblioteca. O gradiente só aparece
 * quando existe conteúdo fora do viewport (`ScrollState.value` vs `maxValue`,
 * leitura reativa: ao rolar até a borda, o fade desaparece), então conteúdo
 * que cabe inteiro nunca recebe degradê.
 *
 * Uso: aplicar ANTES de `horizontalScroll` para o fade ficar POR CIMA do
 * conteúdo clipado, sempre com o estado do MESMO viewport:
 *
 * ```
 * val scroll = rememberScrollState()
 * Row(
 *     Modifier
 *         .horizontalFadeEdge(scroll, c.bg)   // cor = fundo local (nunca literal)
 *         .horizontalScroll(scroll)
 *         .padding(horizontal = OCSpace.lg),
 * )
 * ```
 *
 * A cor é sempre um token do tema (`c.bg` no chat, `c.surface` dentro de um
 * card) — nunca literal de cor fora de ui/theme.
 */
fun Modifier.horizontalFadeEdge(
    scrollState: ScrollState,
    color: Color,
    fadeWidth: Dp = 24.dp,
    showStart: Boolean = false,
): Modifier = drawWithContent {
    drawContent()
    val fadePx = fadeWidth.toPx()
    if (fadePx <= 0f) return@drawWithContent
    val canScrollForward = scrollState.value < scrollState.maxValue
    val canScrollBackward = scrollState.value > 0
    if (canScrollForward) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(color.copy(alpha = 0f), color),
                startX = size.width - fadePx,
                endX = size.width,
            ),
            topLeft = Offset(size.width - fadePx, 0f),
            size = Size(fadePx, size.height),
        )
    }
    if (showStart && canScrollBackward) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(color, color.copy(alpha = 0f)),
                startX = 0f,
                endX = fadePx,
            ),
            topLeft = Offset.Zero,
            size = Size(fadePx, size.height),
        )
    }
}
