package app.opencodex.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.rememberReducedMotion

/** Feedback tátil leve, aplicado em ações confirmadas (aprovar, copiar, enviar). */
@Composable
fun rememberOcHaptic(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    return {
        runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }
}

/**
 * Animação de entrada de item de lista. Animamos apenas o `graphicsLayer`,
 * sem recompor o conteúdo — importante durante streaming de deltas.
 */
@Composable
fun Modifier.messageEnter(key: Any): Modifier {
    // Reduce motion: entrada instantânea (sem slide/fade) — especificação §2.5.
    if (rememberReducedMotion()) return this
    val alpha = remember(key) { Animatable(0f) }
    val offset = remember(key) { Animatable(10f) }
    LaunchedEffect(key) {
        alpha.animateTo(1f, animationSpec = tween(200, easing = FastOutSlowInEasing))
        offset.animateTo(0f, animationSpec = tween(260, easing = FastOutSlowInEasing))
    }
    return this.graphicsLayer(alpha = alpha.value, translationY = offset.value)
}

/**
 * Barra de skeleton com brilho animado por `graphicsLayer` (zero recomposição).
 * Com `reducedMotion` (padrão: [rememberReducedMotion]) fica estática.
 */
@Composable
fun SkeletonBar(
    width: Dp,
    height: Dp = 12.dp,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(OCRadius.sm),
    reducedMotion: Boolean = rememberReducedMotion(),
) {
    val c = OCColors.current
    val glow = if (reducedMotion) {
        0.85f
    } else {
        val transition = rememberInfiniteTransition(label = "skeleton")
        val animated by transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "skeleton-alpha",
        )
        animated
    }
    Box(
        modifier
            .width(width)
            .height(height)
            .clip(shape)
            .background(c.surfaceHigh)
            .graphicsLayer { alpha = glow },
    )
}

/** Placeholder de carregamento no lugar de spinners em listas. */
@Composable
fun SkeletonList(
    items: Int = 5,
    reducedMotion: Boolean = rememberReducedMotion(),
) {
    val c = OCColors.current
    androidx.compose.foundation.layout.Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg),
    ) {
        repeat(items) { index ->
            SkeletonBar(
                width = if (index % 2 == 0) 220.dp else 160.dp,
                reducedMotion = reducedMotion,
            )
            Spacer(Modifier.height(OCSpace.sm))
            SkeletonBar(width = 280.dp, height = 10.dp)
            Spacer(Modifier.height(OCSpace.lg))
            SkeletonBar(width = 100.dp, height = 8.dp)
            Spacer(Modifier.height(OCSpace.xxxl))
        }
        Spacer(Modifier.height(OCSpace.sm))
    }
}
