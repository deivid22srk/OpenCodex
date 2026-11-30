package app.opencodex.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.data.TurnActivity
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay

/**
 * Indicador de turno vivo, no padrão do Codex Desktop:
 *
 * ```
 * ● Trabalhando (12s)                      [Interromper]
 *   └ Executando comando · git status
 * ```
 *
 * - O rótulo faz um **shimmer** enquanto trabalha (desligado com reduce-motion).
 * - O tempo sobe a cada segundo (`Working (12s)`).
 * - `detail` mostra o comando/caminho em mono, como a linha `└` do Codex.
 * - `onStop` vira um botão "Interromper" (ação real).
 */
@Composable
fun LiveActivityIndicator(
    activity: TurnActivity,
    modifier: Modifier = Modifier,
    onStop: (() -> Unit)? = null,
) {
    val c = OCColors.current
    val reducedMotion = rememberReducedMotion()

    var elapsedSec by remember { mutableLongStateOf(0L) }
    LaunchedEffect(activity.startedAtMs) {
        while (true) {
            elapsedSec = ((System.currentTimeMillis() - activity.startedAtMs) / 1000L)
                .coerceAtLeast(0L)
            delay(1_000)
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.accentTint)
            .border(OCSize.divider, c.accent.copy(alpha = 0.18f), RoundedCornerShape(OCRadius.md))
            .padding(horizontal = OCSpace.md, vertical = OCSpace.sm)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShimmerDot(color = c.accent, animated = !reducedMotion)
            Spacer(Modifier.width(OCSpace.sm))
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OCSpace.xs),
            ) {
                ShimmerText(
                    text = stringResource(R.string.oc_activity_header, "${elapsedSec}s"),
                    base = c.textMuted,
                    highlight = c.text,
                    animated = !reducedMotion,
                )
            }
            if (onStop != null) {
                StopPill(onStop)
            }
        }
        if (!activity.detail.isNullOrBlank()) {
            Row(Modifier.fillMaxWidth().padding(top = OCSpace.xxs, start = OCSpace.lg)) {
                Text("└ ", style = OCType.monoSmall, color = c.textFaint)
                Text(
                    activity.detail.orEmpty(),
                    style = OCType.monoSmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StopPill(onStop: () -> Unit) {
    val c = OCColors.current
    Row(
        Modifier
            .heightIn(min = OCSize.touch)
            .clip(RoundedCornerShape(OCRadius.pill))
            .background(c.surfaceElevated)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.pill))
            .clickable(role = Role.Button, onClick = onStop)
            .padding(horizontal = OCSpace.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OCSpace.xs),
    ) {
        Icon(Icons.Default.Stop, contentDescription = null, tint = c.red, modifier = Modifier.size(OCSize.iconInline))
        Text(stringResource(R.string.oc_activity_stop), style = OCType.labelMedium, color = c.text)
    }
}

/** Bolinha pulsante (parada com reduce-motion). */
@Composable
private fun ShimmerDot(color: Color, animated: Boolean) {
    val alpha = if (animated) {
        val t = rememberInfiniteTransition(label = "dot")
        t.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
            label = "dot-alpha",
        ).value
    } else {
        1f
    }
    Box(Modifier.size(10.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = alpha * 0.22f)),
        )
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = alpha)),
        )
    }
}

/**
 * Texto com varredura de brilho: um gradiente horizontal desliza sobre o texto.
 * Equivalente Compose do `shimmer` do Codex (sem biblioteca externa).
 */
@Composable
private fun ShimmerText(
    text: String,
    base: Color,
    highlight: Color,
    animated: Boolean,
) {
    if (!animated) {
        Text(text, style = OCType.labelMedium, color = base)
        return
    }
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1_600, easing = LinearEasing)),
        label = "shimmer-x",
    )
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = androidx.compose.ui.geometry.Offset(x * 120f, 0f),
        end = androidx.compose.ui.geometry.Offset(x * 120f + 80f, 0f),
    )
    Text(
        text,
        style = OCType.labelMedium.copy(brush = brush),
    )
}