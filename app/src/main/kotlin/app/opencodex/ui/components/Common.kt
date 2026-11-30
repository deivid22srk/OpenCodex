package app.opencodex.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCElevation
import app.opencodex.ui.theme.OCMotion
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.rememberReducedMotion

/**
 * Manchete de boas-vindas: duas linhas — a primeira neutra, a segunda com
 * gradiente de acento — e subtítulo. Usada em Welcome/Login.
 */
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
        Text(
            first,
            style = OCType.displayMedium,
            color = c.text,
            textAlign = TextAlign.Center,
        )
        Text(
            accent,
            style = OCType.displayMedium.copy(
                brush = Brush.linearGradient(
                    listOf(accentColor, c.accentAlt),
                ),
            ),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(OCSpace.md))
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
 * Barra superior padrão: `statusBarsPadding`, voltar 48 dp, slot `leading`,
 * título + subtítulo e ações à direita. Fundo = canvas (sem barra "flutuante"),
 * com um hairline inferior opcional. Altura é `heightIn` (fontScale seguro).
 */
@Composable
fun OcTopBar(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    showDivider: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = OCColors.current
    val currentLeading = leading
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = OCSize.row)
                .statusBarsPadding()
                .padding(horizontal = OCSpace.sm, vertical = OCSpace.sm),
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
            } else {
                Spacer(Modifier.width(OCSpace.sm))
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
        if (showDivider) {
            Box(Modifier.fillMaxWidth().height(OCSize.divider).background(c.borderSubtle))
        }
    }
}

/**
 * Botão principal. Altura mínima 50 dp; o container tem um leve gradiente
 * vertical e uma borda interna clara (profundidade sem sombra pesada). Ao
 * pressionar, encolhe 2% (feedback tátil visual), desligado com reduce-motion.
 */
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
    val container = if (color == Color.Unspecified) c.accent else color
    val onContainer = if (contentColor == Color.Unspecified) c.onAccent else contentColor
    val haptic = rememberOcHaptic()
    val reduced = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.98f else 1f,
        animationSpec = tween(OCMotion.short, easing = OCMotion.standard),
        label = "btn-scale",
    )
    Button(
        onClick = { haptic(); onClick() },
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier
            .heightIn(min = OCSize.button)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        shape = RoundedCornerShape(OCRadius.md),
        contentPadding = PaddingValues(horizontal = OCSpace.xl, vertical = OCSpace.sm),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = onContainer,
            disabledContainerColor = c.surfaceHigh,
            disabledContentColor = c.textFaint,
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = OCElevation.flat,
            pressedElevation = OCElevation.flat,
            disabledElevation = OCElevation.flat,
        ),
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(OCSpace.sm))
        }
        Text(text, style = OCType.labelLarge, textAlign = TextAlign.Center)
    }
}

/**
 * Botão secundário: superfície alta, hairline e texto pleno. Ganha um tom mais
 * claro no press.
 */
@Composable
fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val c = OCColors.current
    val haptic = rememberOcHaptic()
    val shape = RoundedCornerShape(OCRadius.md)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Button(
        onClick = { haptic(); onClick() },
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier.heightIn(min = OCSize.button),
        shape = shape,
        contentPadding = PaddingValues(horizontal = OCSpace.xl, vertical = OCSpace.sm),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (pressed) c.surfaceHigh else c.surfaceElevated,
            contentColor = if (enabled) c.text else c.textFaint,
            disabledContainerColor = c.surfaceHigh,
            disabledContentColor = c.textFaint,
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = OCElevation.flat,
            pressedElevation = OCElevation.flat,
            disabledElevation = OCElevation.flat,
        ),
        border = androidx.compose.foundation.BorderStroke(OCSize.divider, c.borderSubtle),
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(OCSpace.sm))
        }
        Text(text, style = OCType.labelLarge, textAlign = TextAlign.Center)
    }
}

/**
 * Etiqueta colorida translúcida. Não-clicável: altura visual estável (32 dp)
 * e `contentDescription` opcional para TalkBack. Clicável: alvo ≥ 48 dp.
 */
@Composable
fun SmallPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
) {
    val c = OCColors.current
    val base = modifier
        .heightIn(min = if (onClick != null) OCSize.touch else OCSize.chipHeight)
        .clip(RoundedCornerShape(OCRadius.pill))
        .background(color.copy(alpha = if (c.isDark) 0.16f else 0.12f))
        .border(OCSize.divider, color.copy(alpha = 0.28f), RoundedCornerShape(OCRadius.pill))
        .then(
            if (contentDescription != null) {
                Modifier.semantics { this.contentDescription = contentDescription }
            } else {
                Modifier
            },
        )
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
                color = c.accent,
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

/**
 * Indicador de streaming com altura estável: não empurra a lista.
 * Com `reducedMotion` o pulso fica estático.
 */
@Composable
fun ThinkingDots(color: Color = Color.Unspecified) {
    val dots = if (color == Color.Unspecified) OCColors.current.accent else color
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

/**
 * Estado vazio ilustrado: marca em squircle rodeada de anéis suaves e uma
 * "conversa fantasma" em traços. Puro vetor, sem raster, tema-aware.
 */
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
    val accentColor = if (accent == Color.Unspecified) c.accent else accent
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xxl, vertical = OCSpace.section),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(112.dp)) {
                val s = size.minDimension
                drawCircle(accentColor.copy(alpha = 0.08f), s * 0.5f)
                drawCircle(
                    color = accentColor.copy(alpha = 0.16f),
                    radius = s * 0.36f,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = s * 0.01f),
                )
            }
            BrandMark(size = 56.dp, tint = accentColor)
        }
        Spacer(Modifier.height(OCSpace.lg))
        Text(title, style = OCType.titleLarge, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(OCSpace.sm))
        Text(
            message,
            style = OCType.bodyMedium,
            color = c.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn720(),
        )
        if (actionLabel != null) {
            Spacer(Modifier.height(OCSpace.xl))
            PrimaryButton(actionLabel, onClick = onAction)
        }
    }
}

/** Limita a largura do texto de apoio em telas largas. */
private fun Modifier.widthIn720(): Modifier =
    this.then(Modifier.widthIn(max = 420.dp))