package app.opencodex.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.ui.components.AmbientBackdrop
import app.opencodex.ui.components.BrandMark
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OCWindow
import app.opencodex.ui.theme.OpenCodexTheme

/**
 * Hero de boas-vindas: marca em destaque, manchete de duas linhas (segunda com
 * gradiente), três provas de valor e CTA full-width. Wide (≥ 840 dp) vira duas
 * colunas: mensagem + prévia de conversa viva.
 *
 * FontScale seguro: tudo rola; alturas usam `heightIn` (nunca fixas).
 */
@Composable
fun WelcomeScreen(onGetStarted: () -> Unit) {
    val c = OCColors.current
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        AmbientBackdrop(Modifier.fillMaxSize())
        val wide = maxWidth >= OCWindow.expandedMin
        val short = maxHeight < 560.dp
        val phoneMax: Dp = if (wide) maxHeight * 0.74f else maxHeight * 0.50f

        if (wide) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = OCSpace.xxl, vertical = OCSpace.xl),
                horizontalArrangement = Arrangement.spacedBy(OCSpace.xxxl),
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    BrandMark(size = 64.dp)
                    Spacer(Modifier.height(OCSpace.xxl))
                    HeroCopy(align = TextAlign.Start)
                    Spacer(Modifier.height(OCSpace.xxl))
                    ValueProps(align = Alignment.Start)
                    Spacer(Modifier.height(OCSpace.xxl))
                    PrimaryButton(
                        text = stringResource(R.string.oc_welcome_get_started),
                        modifier = Modifier.widthIn(min = 280.dp),
                        color = c.accent,
                        onClick = onGetStarted,
                    )
                    Spacer(Modifier.height(OCSpace.md))
                    Text(
                        stringResource(R.string.oc_welcome_notif_hint),
                        style = OCType.labelSmall,
                        color = c.textFaint,
                    )
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    PhonePreview(maxPhoneHeight = phoneMax)
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = OCSpace.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(if (short) OCSpace.xxl else OCSpace.hero))
                BrandMark(size = if (short) 48.dp else 60.dp)
                Spacer(Modifier.height(OCSpace.lg))
                HeroCopy(align = TextAlign.Center)
                Spacer(Modifier.height(if (short) OCSpace.lg else OCSpace.xl))
                ValueProps(align = Alignment.CenterHorizontally)
                Spacer(Modifier.height(if (short) OCSpace.lg else OCSpace.xxl))
                PhonePreview(maxPhoneHeight = phoneMax)
                Spacer(Modifier.height(if (short) OCSpace.lg else OCSpace.xxl))
                PrimaryButton(
                    text = stringResource(R.string.oc_welcome_get_started),
                    modifier = Modifier.fillMaxWidth(),
                    color = c.accent,
                    onClick = onGetStarted,
                )
                Spacer(Modifier.height(OCSpace.md))
                Text(
                    stringResource(R.string.oc_welcome_notif_hint),
                    style = OCType.labelSmall,
                    color = c.textFaint,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(OCSpace.md))
            }
        }
    }
}

@Composable
private fun HeroCopy(align: TextAlign) {
    val c = OCColors.current
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (align == TextAlign.Center) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Text(
            stringResource(R.string.oc_welcome_headline_1),
            style = OCType.displayMedium,
            color = c.text,
            textAlign = align,
        )
        Text(
            stringResource(R.string.oc_welcome_headline_2),
            style = OCType.displayMedium.copy(
                brush = Brush.linearGradient(listOf(c.accent, c.accentAlt)),
            ),
            textAlign = align,
        )
        Spacer(Modifier.height(OCSpace.md))
        Text(
            stringResource(R.string.oc_welcome_subtitle),
            style = OCType.bodyLarge,
            color = c.textMuted,
            textAlign = align,
        )
    }
}

/** Três provas de valor em linha (wrap), com check em círculo de acento. */
@Composable
private fun ValueProps(align: Alignment.Horizontal) {
    val c = OCColors.current
    val items = listOf(
        stringResource(R.string.oc_welcome_value_local),
        stringResource(R.string.oc_welcome_value_real),
        stringResource(R.string.oc_welcome_value_secure),
    )
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = align,
        verticalArrangement = Arrangement.spacedBy(OCSpace.sm),
    ) {
        items.forEach { label ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(20.dp).clip(CircleShape).background(c.accentTint),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Spacer(Modifier.width(OCSpace.sm))
                Text(label, style = OCType.bodyMedium, color = c.textMuted)
            }
        }
    }
}

/** Mock de conversa dentro do phone do hero (decorativo). */
@Composable
private fun PhonePreview(maxPhoneHeight: Dp = 420.dp) {
    val c = OCColors.current
    val onAccent = c.onAccent
    val cappedMax = maxOf(maxPhoneHeight, 330.dp)
    Column(
        Modifier
            .width(264.dp)
            .heightIn(min = 330.dp, max = cappedMax)
            .clip(RoundedCornerShape(OCRadius.xl))
            .background(c.surface)
            .border(1.dp, c.borderSubtle, RoundedCornerShape(OCRadius.xl))
            .verticalScroll(rememberScrollState())
            .padding(OCSpace.lg),
    ) {
        // Barra do "app" dentro do mock.
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(size = 20.dp)
            Spacer(Modifier.width(OCSpace.sm))
            Text(stringResource(R.string.oc_welcome_preview_room), style = OCType.labelMedium, color = c.text)
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.oc_welcome_preview_time), style = OCType.caption, color = c.textFaint)
        }
        Spacer(Modifier.height(OCSpace.lg))
        // Usuário (direita).
        Text(
            stringResource(R.string.oc_welcome_preview_user),
            modifier = Modifier
                .align(Alignment.End)
                .fillMaxWidth(0.86f)
                .clip(OCRadius.userBubble())
                .background(c.authorUser)
                .border(1.dp, c.userBubbleBorder, OCRadius.userBubble())
                .padding(OCSpace.md),
            style = OCType.labelSmall.copy(color = c.onAuthorUser),
        )
        Spacer(Modifier.height(OCSpace.md))
        // Agente (esquerda, prosa).
        Row(verticalAlignment = Alignment.Top) {
            BrandMark(size = 16.dp)
            Spacer(Modifier.width(OCSpace.sm))
            Text(
                stringResource(R.string.oc_welcome_preview_agent),
                style = OCType.labelSmall.copy(color = c.text),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(OCSpace.md))
        // Célula de comando compacta.
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(OCRadius.sm))
                .background(c.surfaceHigh)
                .padding(OCSpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Terminal, contentDescription = null, tint = c.green, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(OCSpace.xs))
            Text("npm test", style = OCType.monoSmall, color = c.text)
            Spacer(Modifier.weight(1f))
            Text("✓", style = OCType.monoSmall, color = c.green)
        }
        Spacer(Modifier.height(OCSpace.md))
        Text(
            stringResource(R.string.oc_welcome_preview_reply),
            modifier = Modifier
                .clip(RoundedCornerShape(OCRadius.sm))
                .background(c.accentTint)
                .padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
            style = OCType.labelSmall.copy(color = c.accent),
        )
        Spacer(Modifier.height(OCSpace.lg))
        // Composer fake.
        Box(
            Modifier
                .fillMaxWidth()
                .height(OCSize.chipHeight)
                .clip(RoundedCornerShape(OCRadius.pill))
                .background(c.surfaceHigh)
                .border(1.dp, c.borderSubtle, RoundedCornerShape(OCRadius.pill)),
        )
    }
}

// ---------------------------------------------------------------- Previews

private const val WELCOME_PREVIEW_LIGHT_BG = 0xFFF4F6F9
private const val WELCOME_PREVIEW_DARK_BG = 0xFF0B0D11

@Preview(
    name = "Welcome · Light (compacto)",
    widthDp = 412,
    heightDp = 892,
    showBackground = true,
    backgroundColor = WELCOME_PREVIEW_LIGHT_BG,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Composable
private fun WelcomeScreenLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        WelcomeScreen(onGetStarted = {})
    }
}

@Preview(
    name = "Welcome · Dark (compacto)",
    widthDp = 412,
    heightDp = 892,
    showBackground = true,
    backgroundColor = WELCOME_PREVIEW_DARK_BG,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun WelcomeScreenDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        WelcomeScreen(onGetStarted = {})
    }
}