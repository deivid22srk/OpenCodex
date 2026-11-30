package app.opencodex.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.opencodex.ui.theme.OC
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.rememberReducedMotion

/** The small clay agents used as avatars in every reference screenshot. */
@Composable
fun BlobAvatar(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    sleepy: Boolean = false,
) {
    val c = OCColors.current
    Canvas(modifier.size(size)) {
        val s = size.toPx()
        val inset = s * 0.07f
        drawRoundRect(
            color = color,
            topLeft = Offset(inset, inset),
            size = Size(s - inset * 2, s - inset * 2),
            cornerRadius = CornerRadius(s * 0.34f, s * 0.34f),
        )
        val eyeRadius = s * 0.055f
        val eyeY = s * 0.46f
        if (sleepy) {
            drawLine(
                color = c.bg,
                start = Offset(s * 0.34f, eyeY),
                end = Offset(s * 0.43f, eyeY),
                strokeWidth = s * 0.045f,
            )
            drawLine(
                color = c.bg,
                start = Offset(s * 0.57f, eyeY),
                end = Offset(s * 0.66f, eyeY),
                strokeWidth = s * 0.045f,
            )
        } else {
            drawCircle(c.bg, eyeRadius, Offset(s * 0.38f, eyeY))
            drawCircle(c.bg, eyeRadius, Offset(s * 0.62f, eyeY))
        }
    }
}

/** Larger mascot with little hands that sits on top of the phone in the images. */
@Composable
fun Mascot(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 104.dp,
    float: Boolean = true,
) {
    val c = OCColors.current
    // Reduce motion: sem animação infinita — o mascote fica estático.
    if (rememberReducedMotion() || !float) {
        Canvas(modifier.size(size)) { drawMascot(color, c) }
    } else {
        val transition = rememberInfiniteTransition(label = "mascot-float")
        val offset by transition.animateFloat(
            initialValue = 0f,
            targetValue = -7f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "float-y",
        )
        Canvas(
            modifier
                .size(size)
                .graphicsLayer { translationY = offset },
        ) { drawMascot(color, c) }
    }
}

private fun DrawScope.drawMascot(color: Color, theme: app.opencodex.ui.theme.OCColors) {
    val s = size.minDimension
    // hands
    drawCircle(color.copy(alpha = 0.9f), s * 0.085f, Offset(s * 0.05f, s * 0.62f))
    drawCircle(color.copy(alpha = 0.9f), s * 0.085f, Offset(s * 0.95f, s * 0.62f))
    // body
    drawRoundRect(
        color = color,
        topLeft = Offset(s * 0.10f, s * 0.14f),
        size = Size(s * 0.80f, s * 0.74f),
        cornerRadius = CornerRadius(s * 0.30f, s * 0.30f),
    )
    // cheeks
    drawCircle(theme.pink, s * 0.07f, Offset(s * 0.27f, s * 0.56f))
    drawCircle(theme.pink, s * 0.07f, Offset(s * 0.73f, s * 0.56f))
    // eyes
    drawCircle(theme.bg, s * 0.055f, Offset(s * 0.38f, s * 0.43f))
    drawCircle(theme.bg, s * 0.055f, Offset(s * 0.62f, s * 0.43f))
    // smile
    drawArc(
        color = theme.bg,
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(s * 0.39f, s * 0.48f),
        size = Size(s * 0.22f, s * 0.14f),
    )
}

/** Low-poly desert floor reproduced from the marketing screenshots. */
@Composable
fun DesertBackdrop(modifier: Modifier = Modifier) {
    val triangles = listOf(
        Triple(Triple(0.00f, 0.42f, OC.Sand0), Triple(0.18f, 0.30f, OC.Sand1), Triple(0.32f, 0.52f, OC.Sand2)),
        Triple(Triple(0.18f, 0.30f, OC.Sand1), Triple(0.46f, 0.44f, OC.Sand3), Triple(0.32f, 0.52f, OC.Sand2)),
        Triple(Triple(0.46f, 0.44f, OC.Sand3), Triple(0.72f, 0.26f, OC.Sand1), Triple(0.60f, 0.55f, OC.Sand2)),
        Triple(Triple(0.72f, 0.26f, OC.Sand1), Triple(1.00f, 0.40f, OC.Sand0), Triple(0.60f, 0.55f, OC.Sand2)),
        Triple(Triple(0.00f, 0.42f, OC.Sand0), Triple(0.32f, 0.52f, OC.Sand2), Triple(0.10f, 0.72f, OC.Sand1)),
        Triple(Triple(0.32f, 0.52f, OC.Sand2), Triple(0.60f, 0.55f, OC.Sand2), Triple(0.44f, 0.80f, OC.Sand3)),
        Triple(Triple(0.60f, 0.55f, OC.Sand2), Triple(1.00f, 0.40f, OC.Sand0), Triple(0.90f, 0.78f, OC.Sand1)),
        Triple(Triple(0.10f, 0.72f, OC.Sand1), Triple(0.44f, 0.80f, OC.Sand3), Triple(0.00f, 1.00f, OC.Sand0)),
        Triple(Triple(0.44f, 0.80f, OC.Sand3), Triple(0.90f, 0.78f, OC.Sand1), Triple(0.58f, 1.00f, OC.Sand2)),
        Triple(Triple(0.90f, 0.78f, OC.Sand1), Triple(1.00f, 1.00f, OC.Sand0), Triple(0.58f, 1.00f, OC.Sand2)),
    )
    Canvas(modifier.fillMaxWidth().height(220.dp)) {
        triangles.forEach { (a, b, c) ->
            drawTriangle(a, b, c)
        }
    }
}

private fun DrawScope.drawTriangle(
    a: Triple<Float, Float, Color>,
    b: Triple<Float, Float, Color>,
    c: Triple<Float, Float, Color>,
) {
    val path = Path().apply {
        moveTo(a.first * size.width, a.second * size.height)
        lineTo(b.first * size.width, b.second * size.height)
        lineTo(c.first * size.width, c.second * size.height)
        close()
    }
    drawPath(path, a.third)
}

/** Convenience for a row of overlapping agent blobs (channel avatar stack). */
@Composable
fun BlobRow(colors: List<Color>, modifier: Modifier = Modifier) {
    val c = OCColors.current
    Box(modifier) {
        colors.take(4).forEachIndexed { index, color ->
            Canvas(
                Modifier
                    .size(22.dp)
                    .offset(x = (index * 11).dp),
            ) {
                drawCircle(color, size.minDimension / 2, Offset(size.minDimension / 2, size.minDimension / 2))
                drawCircle(c.bg, size.minDimension * 0.10f, Offset(size.minDimension * 0.38f, size.minDimension * 0.46f))
                drawCircle(c.bg, size.minDimension * 0.10f, Offset(size.minDimension * 0.62f, size.minDimension * 0.46f))
            }
        }
    }
}
