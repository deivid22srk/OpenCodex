package app.opencodex.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.opencodex.ui.theme.OC

/** Two-line headline: white first line, saturated accent second line. */
@Composable
fun BrandHeader(
    first: String,
    accent: String,
    accentColor: Color,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            first,
            style = app.opencodex.ui.theme.Typography.displayLarge,
            color = OC.Text,
            textAlign = TextAlign.Center,
        )
        Text(
            accent,
            style = app.opencodex.ui.theme.Typography.displayLarge,
            color = accentColor,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            subtitle,
            style = app.opencodex.ui.theme.Typography.bodyLarge,
            color = OC.TextMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun AppBackground(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(OC.Bg)) {
        content()
    }
}

@Composable
fun AgentTopBar(
    title: String,
    subtitle: String,
    color: Color,
    onBack: () -> Unit,
    onMenu: () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = OC.TextMuted)
        }
        Spacer(Modifier.width(4.dp))
        Row(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(OC.SurfaceHigh)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            BlobAvatar(color = color, size = 24.dp)
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = app.opencodex.ui.theme.Typography.titleSmall, color = OC.Text)
                Text(subtitle, style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextMuted)
            }
        }
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = onMenu) {
            Icon(Icons.Default.MoreVert, "Mais", tint = OC.TextMuted)
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = OC.Purple,
    contentColor: Color = OC.Bg,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = contentColor),
    ) {
        Text(text, style = app.opencodex.ui.theme.Typography.labelLarge)
    }
}

@Composable
fun SmallPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        style = app.opencodex.ui.theme.Typography.labelSmall,
        color = color,
    )
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = app.opencodex.ui.theme.Typography.titleSmall, color = OC.TextMuted)
        Spacer(Modifier.weight(1f))
        if (action != null) {
            Text(action, style = app.opencodex.ui.theme.Typography.labelMedium, color = OC.Purple, modifier = Modifier.clickable { onAction() })
        }
    }
}

@Composable
fun ThinkingDots(color: Color = OC.Purple) {
    val transition = rememberInfiniteTransition(label = "thinking")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(0, 1, 2).forEach { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600, delayMillis = index * 160, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "dot-$index",
            )
            Box(Modifier.size(6.dp).clip(CircleShape).background(color.copy(alpha = alpha)))
        }
    }
}
