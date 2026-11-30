package app.opencodex.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.rememberReducedMotion

/** Manchete de duas linhas: branca na primeira, acento na segunda. */
@Composable
fun BrandHeader(
    first: String,
    accent: String,
    accentColor: Color,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val c = OCColors.current
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(first, style = OCType.displayLarge, color = c.text, textAlign = TextAlign.Center)
        Text(accent, style = OCType.displayLarge, color = accentColor, textAlign = TextAlign.Center)
        Spacer(Modifier.height(OCSpace.sm + OCSpace.xs))
        Text(
            subtitle,
            style = OCType.bodyLarge,
            color = c.textMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun AppBackground(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(OCColors.current.bg)) {
        content()
    }
}

/**
 * Barra superior padrão do app (design system §3): linha com `heightIn` (sem
 * altura fixa — fontScale seguro), `statusBarsPadding`, voltar 48 dp, slot
 * `leading` (ex.: [ThemeIcon]), título + subtítulo e ações à direita.
 */
@Composable
fun OcTopBar(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = OCColors.current
    val currentLeading = leading
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = OCSize.row)
            .statusBarsPadding()
            .padding(horizontal = OCSpace.xs, vertical = OCSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(OCSize.iconButton)) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.oc_cd_back),
                    tint = c.textMuted,
                )
            }
        }
        if (currentLeading != null) {
            currentLeading()
            Spacer(Modifier.width(OCSpace.md))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = OCType.titleLarge,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val currentSubtitle = subtitle
            if (currentSubtitle != null) {
                Text(
                    currentSubtitle,
                    style = OCType.labelSmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        actions()
    }
}

/** Botão principal. Todos os botões têm no mínimo 52 dp de altura. */
@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val c = OCColors.current
    val container = if (color == Color.Unspecified) c.purple else color
    // P3-2 (rodada 2): branco hardcoded substituído pelo token `surface`
    // (idêntico no tema claro) — nenhum literal de cor fora de ui/theme.
    val onContainer = if (contentColor == Color.Unspecified) {
        if (c.isDark) c.bg else c.surface
    } else contentColor
    val haptic = rememberOcHaptic()
    Button(
        onClick = { haptic(); onClick() },
        enabled = enabled,
        modifier = modifier.heightIn(min = OCSize.button),
        shape = RoundedCornerShape(OCRadius.lg),
        contentPadding = PaddingValues(horizontal = OCSpace.lg, vertical = OCSpace.sm),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = onContainer,
            disabledContainerColor = c.surfaceHigh,
            disabledContentColor = c.textFaint,
        ),
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(OCSpace.sm))
        }
        Text(text, style = OCType.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Botão secundário para ações sem destaque. */
@Composable
fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val c = OCColors.current
    PrimaryButton(
        text = text,
        modifier = modifier,
        color = c.surfaceHigh,
        contentColor = c.text,
        enabled = enabled,
        onClick = onClick,
    )
}

/**
 * Etiqueta colorida translúcida. Não-clicável: altura visual estável (32 dp)
 * e `contentDescription` opcional para TalkBack. Clicável: alvo ≥ 48 dp.
 *
 * Estrutura baseada em `Row` (mesmo padrão de [StatusPill]): aplicar a cadeia
 * de fundo/padding diretamente ao `Text` fazia o texto medir largura ~0 sob
 * renderização nativa do Robolectric/Roborazzi (pílula vazia detectada por
 * screenshot na rodada 3) — o `Row` intermediário é o caminho seguro.
 */
@Composable
fun SmallPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
) {
    val base = modifier
        .heightIn(min = if (onClick != null) OCSize.touch else OCSize.chipHeight)
        .clip(RoundedCornerShape(OCRadius.pill))
        .background(color.copy(alpha = if (OCColors.current.isDark) 0.18f else 0.14f))
        .then(
            if (contentDescription != null) {
                Modifier.semantics { this.contentDescription = contentDescription }
            } else {
                Modifier
            },
        )
        // R5 (regra dura de alvos, SemanticsA11yTest): clickable ANTES do
        // padding — o alvo de toque é o pill INTEIRO (antes o OnClick ficava
        // DENTRO do padding e a área anunciada/tocável era só o texto: ~45×40
        // dp no toggle do diff no Changes). O ripple passa a cobrir o pill
        // inteiro, igual ao padrão do [OcChip].
        .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
        .padding(horizontal = OCSpace.md, vertical = OCSpace.xs)
    Row(base, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = OCType.labelSmall,
            color = color,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    val c = OCColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl, vertical = OCSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = OCType.titleSmall, color = c.textMuted)
        Spacer(Modifier.weight(1f))
        if (action != null) {
            Text(
                action,
                style = OCType.labelMedium,
                color = c.purple,
                modifier = Modifier
                    .heightIn(min = OCSize.touch)
                    .clip(RoundedCornerShape(OCRadius.sm))
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = OCSpace.sm),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Indicador de streaming com altura estável: não empurra a lista.
 *
 * Com `reducedMotion` o pulso infinito fica estático (alpha fixo), conforme
 * a especificação de movimento (§2.5).
 */
@Composable
fun ThinkingDots(color: Color = Color.Unspecified) {
    val dots = if (color == Color.Unspecified) OCColors.current.purple else color
    val reducedMotion = rememberReducedMotion()
    val transition = if (reducedMotion) {
        null
    } else {
        rememberInfiniteTransition(label = "thinking")
    }
    Row(
        Modifier.heightIn(min = OCSize.touch),
        horizontalArrangement = Arrangement.spacedBy(OCSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(0, 1, 2).forEach { index ->
            val dotAlpha: Float = if (transition != null) {
                transition.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(600, delayMillis = index * 160, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "dot-$index",
                ).value
            } else {
                0.85f
            }
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dots.copy(alpha = dotAlpha)),
            )
        }
    }
}

/** Estado vazio ilustrado com um blob vetorial (sem imagem raster no APK). */
@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    accent: Color = Color.Unspecified,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    val c = OCColors.current
    val accentColor = if (accent == Color.Unspecified) c.purple else accent
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xxl, vertical = OCSpace.section),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(88.dp)) {
            val s = size.minDimension
            drawCircle(accentColor.copy(alpha = 0.10f), s * 0.46f, Offset(s * 0.5f, s * 0.5f))
            drawRoundRect(
                color = accentColor.copy(alpha = 0.85f),
                topLeft = Offset(s * 0.22f, s * 0.22f),
                size = Size(s * 0.56f, s * 0.50f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.18f, s * 0.18f),
            )
            drawCircle(c.bg, s * 0.035f, Offset(s * 0.42f, s * 0.44f))
            drawCircle(c.bg, s * 0.035f, Offset(s * 0.58f, s * 0.44f))
        }
        Spacer(Modifier.height(OCSpace.lg))
        Text(title, style = OCType.titleLarge, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(OCSpace.sm))
        Text(message, style = OCType.bodySmall, color = c.textMuted, textAlign = TextAlign.Center)
        if (actionLabel != null) {
            Spacer(Modifier.height(OCSpace.xl))
            PrimaryButton(actionLabel, onClick = onAction)
        }
    }
}
