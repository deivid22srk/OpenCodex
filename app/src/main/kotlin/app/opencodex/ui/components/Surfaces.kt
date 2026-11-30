package app.opencodex.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCElevation
import app.opencodex.ui.theme.OCMotion
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace

/**
 * Sombra suave de card: no escuro é quase invisível (profundidade vem da
 * superfície + hairline); no claro dá o leve "flutuar" que separa os cards do
 * canvas cinza. Sem animação — é só o estado final.
 */
fun Modifier.ocSoftShadow(
    c: OCColors,
    shape: RoundedCornerShape = OCRadius.large,
): Modifier {
    if (c.isDark) return this
    return this.shadow(
        elevation = OCElevation.shadowBlur / 2,
        shape = shape,
        ambientColor = c.shadowColor.copy(alpha = OCElevation.shadowAlphaLight),
        spotColor = c.shadowColor.copy(alpha = OCElevation.shadowAlphaLight * 1.4f),
        clip = false,
    )
}

/**
 * Card base do app: superfície elevada, hairline e raio consistente. Opcional:
 * clicável (com feedback de press/hover/focus) e padding interno.
 */
@Composable
fun OcCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: RoundedCornerShape = OCRadius.large,
    container: Color = OCColors.current.surfaceElevated,
    border: Color = OCColors.current.borderSubtle,
    contentPadding: Dp = OCSpace.lg,
    highlight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = OCColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    val active = (pressed || hovered || focused) && onClick != null
    val indication = androidx.compose.foundation.LocalIndication.current

    val bg by animateColorAsState(
        targetValue = when {
            highlight -> c.accentTint
            active -> c.surfaceHigh
            else -> container
        },
        animationSpec = tween(OCMotion.short),
        label = "card-bg",
    )
    val outlineColor = when {
        highlight -> c.accent.copy(alpha = 0.5f)
        active -> c.borderStrong
        else -> border
    }

    Column(
        modifier = modifier
            .ocSoftShadow(c, shape = shape)
            .clip(shape)
            .background(bg, shape)
            .border(OCSize.divider, outlineColor, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = indication,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(contentPadding),
        content = content,
    )
}

/**
 * Marca do OpenCodex: squircle com gradiente (acento → acento secundário) e o
 * glifo de prompt (`>` + `_`) em traço arredondado. Lê nítido em 16–96 dp e
 * dá identidade própria ao chrome (barras/headers) sem copiar marcas alheias.
 */
@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    tint: Color? = null,
    glyphColor: Color = Color.White,
    contentDescription: String? = null,
) {
    val c = OCColors.current
    val start = tint ?: c.accent
    val end = if (tint != null) lerp(tint, c.accentAlt, 0.4f) else c.accentAlt
    val a11y = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier.clearAndSetSemantics { }
    }
    Canvas(modifier.then(a11y).size(size)) {
        val s = this.size.minDimension
        val inset = s * 0.02f
        val radius = s * 0.28f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(start, end),
                start = Offset(inset, inset),
                end = Offset(s - inset, s - inset),
            ),
            topLeft = Offset(inset, inset),
            size = Size(s - inset * 2, s - inset * 2),
            cornerRadius = CornerRadius(radius, radius),
        )
        // Brilho superior (vidro sutil).
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.20f), Color.Transparent),
                startY = inset,
                endY = s * 0.55f,
            ),
            topLeft = Offset(inset, inset),
            size = Size(s - inset * 2, (s - inset * 2) * 0.55f),
            cornerRadius = CornerRadius(radius, radius),
        )
        // Glifo: chevron ">" + underscore "_".
        val stroke = s * 0.075f
        val gx = s * 0.30f
        val gy = s * 0.36f
        val gw = s * 0.17f
        val path = Path().apply {
            moveTo(gx, gy)
            lineTo(gx + gw, gy + gw * 0.9f)
            lineTo(gx, gy + gw * 1.8f)
        }
        drawPath(path, glyphColor, style = Stroke(width = stroke, cap = StrokeCap.Round))
        drawLine(
            color = glyphColor,
            start = Offset(s * 0.56f, s * 0.66f),
            end = Offset(s * 0.72f, s * 0.66f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Fundo "ambiente": dois halos radiais muito suaves atrás do conteúdo do hero
 * (Welcome/Login). Puro Canvas, sem imagem e sem custo de camada.
 */
@Composable
fun AmbientBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
) {
    val c = OCColors.current
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val base = if (c.isDark) 0.18f else 0.10f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    c.accent.copy(alpha = base * intensity),
                    Color.Transparent,
                ),
                center = Offset(w * 0.18f, h * 0.08f),
                radius = w * 0.62f,
            ),
            radius = w * 0.62f,
            center = Offset(w * 0.18f, h * 0.08f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    c.accentAlt.copy(alpha = base * 0.65f * intensity),
                    Color.Transparent,
                ),
                center = Offset(w * 0.92f, h * 0.26f),
                radius = w * 0.55f,
            ),
            radius = w * 0.55f,
            center = Offset(w * 0.92f, h * 0.26f),
        )
    }
}

/** Divisor hairline curto para separar blocos de conteúdo. */
@Composable
fun OcDivider(modifier: Modifier = Modifier, color: Color = OCColors.current.borderSubtle) {
    Box(modifier.fillMaxWidth().height(OCSize.divider).background(color))
}

/** Caixa com gradiente de borda (destaques/promo). */
@Composable
fun GradientBorderBox(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = OCRadius.large,
    colors: List<Color> = listOf(OCColors.current.accent, OCColors.current.accentAlt),
    contentPadding: Dp = OCSpace.lg,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = OCColors.current
    Box(
        modifier
            .clip(shape)
            .background(Brush.linearGradient(colors), shape)
            .padding(OCSize.divider),
    ) {
        Column(
            Modifier
                .clip(shape)
                .background(c.surfaceElevated, shape)
                .padding(contentPadding),
            content = content,
        )
    }
}