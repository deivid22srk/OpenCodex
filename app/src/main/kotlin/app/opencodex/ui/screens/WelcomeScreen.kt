package app.opencodex.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.ui.components.BrandHeader
import app.opencodex.ui.components.DesertBackdrop
import app.opencodex.ui.components.Mascot
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.components.ThemeIcon
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OCWindow
import app.opencodex.ui.theme.OpenCodexTheme

/**
 * Hero de boas-vindas: manchete de duas linhas + subtítulo, CTA primário
 * full-width (≥ 52 dp) e rodapé com microcopy da permissão de notificação.
 * Layout wide (≥ 840 dp) mantém duas colunas com o preview do phone.
 *
 * FontScale seguro: o [PhonePreview] tem `heightIn(min/max)` (nunca altura
 * fixa) e o conteúdo dele rola internamente quando o texto cresce; as colunas
 * também rolam para o CTA nunca ficar fora da tela.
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
        val wide = maxWidth >= OCWindow.expandedMin
        val short = maxHeight < 520.dp
        // Teto do mock do phone: fração da janela — o card nunca estoura o
        // layout e, se o fontScale o expandir além do teto, ele rola por dentro.
        val phoneMax: Dp = if (wide) maxHeight * 0.72f else maxHeight * 0.52f
        if (wide) {
            Row(Modifier.fillMaxSize().padding(horizontal = OCSpace.xxxl, vertical = OCSpace.xl)) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Spacer(Modifier.height(OCSpace.section))
                    ThemeIcon(size = 56.dp)
                    Spacer(Modifier.height(OCSpace.xl))
                    BrandHeader(
                        first = stringResource(R.string.oc_welcome_headline_1),
                        accent = stringResource(R.string.oc_welcome_headline_2),
                        accentColor = c.purple,
                        subtitle = stringResource(R.string.oc_welcome_subtitle),
                    )
                    Spacer(Modifier.height(OCSpace.xxxl))
                    PrimaryButton(
                        text = stringResource(R.string.oc_welcome_get_started),
                        // `widthIn` (não `width`): cresce com fontScale sem clipar.
                        modifier = Modifier.widthIn(min = 260.dp),
                        color = c.purple,
                        onClick = onGetStarted,
                    )
                    Spacer(Modifier.height(OCSpace.md))
                    Text(
                        stringResource(R.string.oc_welcome_notif_hint),
                        style = OCType.labelSmall,
                        color = c.textFaint,
                    )
                    Spacer(Modifier.height(OCSpace.section))
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    DesertBackdrop(Modifier.align(Alignment.BottomCenter))
                    Mascot(
                        color = c.pink,
                        // Reduce-motion é tratado dentro do [Mascot] (sem flutuar).
                        modifier = Modifier.align(Alignment.TopCenter).offset(y = -OCSpace.sm),
                        size = 92.dp,
                    )
                    PhonePreview(
                        modifier = Modifier.align(Alignment.Center).offset(y = OCSpace.xxxl),
                        maxPhoneHeight = phoneMax,
                    )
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
                Spacer(Modifier.height(if (short) OCSpace.xl else OCSpace.hero))
                ThemeIcon(size = if (short) 44.dp else 56.dp)
                Spacer(Modifier.height(OCSpace.lg))
                BrandHeader(
                    first = stringResource(R.string.oc_welcome_headline_1),
                    accent = stringResource(R.string.oc_welcome_headline_2),
                    accentColor = c.purple,
                    subtitle = stringResource(R.string.oc_welcome_subtitle),
                )
                Spacer(Modifier.height(if (short) OCSpace.md else OCSpace.xl))

                Box(Modifier.fillMaxWidth()) {
                    DesertBackdrop(Modifier.align(Alignment.BottomCenter))
                    Mascot(
                        color = c.pink,
                        modifier = Modifier.align(Alignment.TopCenter).offset(y = -OCSpace.sm),
                        size = if (short) 70.dp else 92.dp,
                    )
                    PhonePreview(
                        modifier = Modifier.align(Alignment.Center).offset(y = OCSpace.xxxl),
                        maxPhoneHeight = phoneMax,
                    )
                }

                Spacer(Modifier.height(if (short) OCSpace.md else OCSpace.xl))
                PrimaryButton(
                    text = stringResource(R.string.oc_welcome_get_started),
                    modifier = Modifier.fillMaxWidth(),
                    color = c.purple,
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

/** Mock de conversa dentro do phone do hero (decorativo). */
@Composable
private fun PhonePreview(
    modifier: Modifier = Modifier,
    maxPhoneHeight: Dp = 420.dp,
) {
    val c = OCColors.current
    // Texto sobre o bubble do usuário: fundo `indigo` (claro/escuro) usa o
    // par do tema — sem `Color.White` solto.
    val onIndigo = if (c.isDark) c.bg else c.surface
    // `max` nunca menor que o `min` (janelas muito baixas).
    val cappedMax = maxOf(maxPhoneHeight, 340.dp)
    Column(
        modifier
            .width(232.dp)
            .heightIn(min = 330.dp, max = cappedMax)
            .clip(RoundedCornerShape(OCRadius.xl))
            .background(c.bgSoft)
            // Conteúdo cresce com fontScale sem clipar: rola dentro do frame.
            .verticalScroll(rememberScrollState())
            .padding(OCSpace.lg),
    ) {
        Text(stringResource(R.string.oc_welcome_preview_time), style = OCType.labelSmall, color = c.textMuted)
        Spacer(Modifier.height(OCSpace.md))
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .background(c.surfaceHigh, RoundedCornerShape(OCRadius.lg))
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm),
        ) {
            Text(stringResource(R.string.oc_welcome_preview_room), style = OCType.labelSmall, color = c.text)
        }
        Spacer(Modifier.height(OCSpace.xxl))
        Text(
            stringResource(R.string.oc_welcome_preview_user),
            modifier = Modifier
                .align(Alignment.End)
                .background(c.indigo, RoundedCornerShape(OCRadius.lg))
                .padding(OCSpace.md),
            style = OCType.labelSmall.copy(color = onIndigo),
        )
        Spacer(Modifier.height(OCSpace.md))
        Text(
            stringResource(R.string.oc_welcome_preview_agent),
            modifier = Modifier
                .background(c.surfaceHigh, RoundedCornerShape(OCRadius.lg))
                .padding(OCSpace.md),
            style = OCType.labelSmall.copy(color = c.text),
        )
        Spacer(Modifier.height(OCSpace.md))
        Text(
            stringResource(R.string.oc_welcome_preview_reply),
            modifier = Modifier
                .background(c.green.copy(alpha = 0.2f), RoundedCornerShape(OCRadius.lg))
                .padding(OCSpace.md),
            style = OCType.labelSmall.copy(color = c.text),
        )
        Spacer(Modifier.height(OCSpace.xl))
        Box(
            Modifier
                .fillMaxWidth()
                .height(OCSize.chipHeight)
                .background(c.surface, RoundedCornerShape(OCRadius.pill)),
        )
    }
}

// ---------------------------------------------------------------- Previews

private const val WELCOME_PREVIEW_LIGHT_BG = 0xFFF7F6FA
private const val WELCOME_PREVIEW_DARK_BG = 0xFF0A0910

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
