package app.opencodex.ui.screens

import android.content.Context
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import app.opencodex.R
import app.opencodex.ui.theme.OpenCodexTheme
import app.opencodex.codex.DeviceLogin
import app.opencodex.ui.components.BrandHeader
import app.opencodex.ui.components.CopyButton
import app.opencodex.ui.components.Mascot
import app.opencodex.ui.components.OfflineBanner
import app.opencodex.ui.components.OcStatusTone
import app.opencodex.ui.components.OcTextField
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.components.SecondaryButton
import app.opencodex.ui.components.StatusPill
import app.opencodex.ui.components.rememberIsOnline
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.rememberReducedMotion

/**
 * Dois caminhos claros: ChatGPT (device-code, primário) e chave de API
 * (secundária). Erros aparecem INLINE (não só toast) — BUG #20 cobre a falha
 * silenciosa de Custom Tab; o cancelamento/falha do device-code também tem
 * mensagem inline.
 */
@Composable
fun LoginScreen(
    context: Context,
    deviceLogin: DeviceLogin?,
    busy: Boolean,
    onChatgpt: () -> Unit,
    onApiKey: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val c = OCColors.current
    val isOnline = rememberIsOnline()
    // Dois estados independentes (ambos sobrevivem a rotação):
    // [keyFieldOpen] abre a seção da chave de API; [keyVisible] alterna a
    // máscara do texto. Não podem ser a mesma variável (BUG de UX: o toggle
    // do olho fechava a seção inteira e a chave aparecia sem máscara).
    var key by rememberSaveable { mutableStateOf("") }
    var keyFieldOpen by rememberSaveable { mutableStateOf(false) }
    var keyVisible by rememberSaveable { mutableStateOf(false) }

    // Erro inline do fluxo ChatGPT: rastreamos a transição local (o VM publica
    // toast; a tela também mostra mensagem inline quando o fluxo termina sem
    // abrir o card do device-code ou sem concluir).
    var chatgptStarted by rememberSaveable { mutableStateOf(false) }
    var deviceCardShown by rememberSaveable { mutableStateOf(false) }
    var cancelledByUser by rememberSaveable { mutableStateOf(false) }
    var inlineError by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(deviceLogin) {
        if (deviceLogin != null) {
            deviceCardShown = true
            inlineError = false
        } else if (deviceCardShown) {
            // O card sumiu: ou o login concluiu (a tela sai da composição) ou
            // falhou/cancelou. Cancelamento explícito não é erro.
            if (!cancelledByUser) inlineError = true
            deviceCardShown = false
        }
    }
    LaunchedEffect(busy) {
        if (busy) {
            inlineError = false
        } else if (chatgptStarted && deviceLogin == null) {
            inlineError = true
            chatgptStarted = false
        }
    }

    val keyError = key.isNotBlank() && !key.startsWith("sk-")

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = OCSpace.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(OCSpace.xxl))
        OfflineBanner(visible = !isOnline)
        if (!isOnline) Spacer(Modifier.height(OCSpace.md))
        Mascot(c.amber, size = 76.dp, float = false)
        Spacer(Modifier.height(OCSpace.md))
        BrandHeader(
            first = stringResource(R.string.oc_login_headline_1),
            accent = stringResource(R.string.oc_login_headline_2),
            accentColor = c.purple,
            subtitle = stringResource(R.string.oc_login_subtitle),
        )
        Spacer(Modifier.height(OCSpace.xxxl))

        val currentDeviceLogin = deviceLogin
        if (currentDeviceLogin != null) {
            DeviceLoginCard(
                context = context,
                deviceLogin = currentDeviceLogin,
                onCancel = {
                    cancelledByUser = true
                    onCancel()
                },
            )
        } else {
            PrimaryButton(
                text = if (busy) {
                    stringResource(R.string.oc_login_connecting)
                } else {
                    stringResource(R.string.oc_login_continue_chatgpt)
                },
                modifier = Modifier.fillMaxWidth(),
                color = c.purple,
                enabled = !busy,
                onClick = {
                    chatgptStarted = true
                    cancelledByUser = false
                    onChatgpt()
                },
            )
            Spacer(Modifier.height(OCSpace.md))
            SecondaryButton(
                text = stringResource(R.string.oc_login_use_api_key),
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                onClick = { keyFieldOpen = !keyFieldOpen },
            )

            if (busy) {
                Spacer(Modifier.height(OCSpace.lg))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(OCSpace.xs)
                        .clip(RoundedCornerShape(OCRadius.sm)),
                    color = c.purple,
                    trackColor = c.surfaceHigh,
                )
            }

            if (keyFieldOpen) {
                Spacer(Modifier.height(OCSpace.xl))
                OcTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = stringResource(R.string.oc_login_key_label),
                    singleLine = true,
                    isError = keyError,
                    supportingText = if (keyError) stringResource(R.string.oc_login_key_invalid) else null,
                    visualTransformation = if (keyVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    imeAction = ImeAction.Done,
                    onImeAction = { if (!keyError && key.isNotBlank()) onApiKey(key) },
                    trailing = {
                        IconButton(
                            onClick = { keyVisible = !keyVisible },
                            modifier = Modifier.size(OCSize.iconButton),
                        ) {
                            Icon(
                                if (keyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = stringResource(
                                    if (keyVisible) R.string.oc_login_hide_key else R.string.oc_login_show_key,
                                ),
                                tint = c.textMuted,
                            )
                        }
                    },
                )
                Spacer(Modifier.height(OCSpace.md))
                PrimaryButton(
                    text = if (busy) {
                        stringResource(R.string.oc_login_saving)
                    } else {
                        stringResource(R.string.oc_login_save_key)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    color = c.green,
                    contentColor = if (c.isDark) c.bg else c.surface,
                    enabled = key.isNotBlank() && !keyError && !busy,
                    onClick = { onApiKey(key) },
                )
            }
        }

        if (inlineError) {
            Spacer(Modifier.height(OCSpace.lg))
            StatusPill(
                text = stringResource(R.string.oc_login_failed_inline),
                tone = OcStatusTone.Error,
            )
        }

        Spacer(Modifier.height(OCSpace.xxl))
        Text(
            stringResource(R.string.oc_login_footer),
            style = OCType.labelSmall,
            color = c.textFaint,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(OCSpace.xl))
    }
}

@Composable
private fun DeviceLoginCard(
    context: Context,
    deviceLogin: DeviceLogin,
    onCancel: () -> Unit,
) {
    val c = OCColors.current
    val reducedMotion = rememberReducedMotion()
    val waiting = stringResource(R.string.oc_login_waiting)
    var browserFailed by rememberSaveable { mutableStateOf(false) }

    val transition = if (reducedMotion) null else rememberInfiniteTransition(label = "waiting-login")
    val pulse = if (transition != null) {
        transition.animateFloat(
            initialValue = 0.4f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(900, easing = FastOutSlowInEasing),
                RepeatMode.Reverse,
            ),
            label = "waiting-pulse",
        ).value
    } else {
        0.9f
    }

    val openBrowser = {
        val opened = runCatching {
            androidx.browser.customtabs.CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
                .launchUrl(context, Uri.parse(deviceLogin.url))
        }.isSuccess
        browserFailed = !opened
        Unit
    }

    Column(
        Modifier
            .fillMaxWidth()
            .background(c.surface, RoundedCornerShape(OCRadius.lg))
            .padding(OCSpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Dot pulsante anunciado pelo TalkBack (estado "aguardando");
            // reduce-motion deixa o alpha estático.
            Box(
                Modifier
                    .size(OCSize.iconInline / 2)
                    .clip(CircleShape)
                    .background(c.amber)
                    .graphicsLayer { alpha = pulse }
                    .semantics { contentDescription = waiting },
            )
            Spacer(Modifier.width(OCSpace.sm))
            Text(waiting, style = OCType.titleSmall, color = c.text)
        }
        Spacer(Modifier.height(OCSpace.lg))

        val code = deviceLogin.code
        if (code != null) {
            Text(stringResource(R.string.oc_login_device_code), style = OCType.labelSmall, color = c.textMuted)
            Spacer(Modifier.height(OCSpace.sm))
            Text(
                code,
                style = OCType.displayMedium.copy(color = c.purple),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(OCSpace.sm))
            CopyButton(code, label = stringResource(R.string.oc_login_copy_code))
        }

        Spacer(Modifier.height(OCSpace.lg))
        // URL clicável: mesma intent do botão "Abrir navegador".
        Text(
            deviceLogin.url,
            style = OCType.labelSmall.copy(
                color = c.blue,
                textDecoration = TextDecoration.Underline,
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = OCSize.touch)
                .clip(RoundedCornerShape(OCRadius.sm))
                .clickable(onClick = openBrowser)
                .padding(horizontal = OCSpace.sm, vertical = OCSpace.md),
        )
        Spacer(Modifier.height(OCSpace.xs))
        PrimaryButton(
            text = stringResource(R.string.oc_login_open_browser),
            modifier = Modifier.fillMaxWidth(),
            color = c.purple,
            leadingIcon = {
                Icon(
                    Icons.Default.OpenInBrowser,
                    contentDescription = null,
                    modifier = Modifier.size(OCSize.iconInline),
                )
            },
            onClick = openBrowser,
        )
        if (browserFailed) {
            Spacer(Modifier.height(OCSpace.md))
            StatusPill(
                text = stringResource(R.string.oc_login_no_browser),
                tone = OcStatusTone.Warn,
            )
        }
        Spacer(Modifier.height(OCSpace.md))
        SecondaryButton(
            stringResource(R.string.oc_action_cancel),
            Modifier.fillMaxWidth(),
            onClick = onCancel,
        )
        Spacer(Modifier.height(OCSpace.sm))
        Text(
            stringResource(R.string.oc_login_auto_advance),
            style = OCType.labelSmall,
            color = c.textFaint,
            textAlign = TextAlign.Center,
        )
    }
}

// ---------------------------------------------------------------- Previews

private const val LOGIN_PREVIEW_LIGHT_BG = 0xFFF7F6FA
private const val LOGIN_PREVIEW_DARK_BG = 0xFF0A0910

private val loginPreviewDeviceLogin = DeviceLogin(
    loginId = "login_42",
    url = "https://auth.openai.com/device",
    code = "WXK4-TR9Q",
)

@Preview(name = "Login · Light (inicial)", showBackground = true, backgroundColor = LOGIN_PREVIEW_LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun LoginScreenLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        LoginScreen(
            context = androidx.compose.ui.platform.LocalContext.current,
            deviceLogin = null,
            busy = false,
            onChatgpt = {},
            onApiKey = {},
            onCancel = {},
        )
    }
}

@Preview(name = "Login · Dark (inicial)", showBackground = true, backgroundColor = LOGIN_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LoginScreenDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        LoginScreen(
            context = androidx.compose.ui.platform.LocalContext.current,
            deviceLogin = null,
            busy = false,
            onChatgpt = {},
            onApiKey = {},
            onCancel = {},
        )
    }
}

@Preview(name = "Login · Light (device-code)", showBackground = true, backgroundColor = LOGIN_PREVIEW_LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun LoginScreenDeviceLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        // P2-3: card de device-code (código + copiar + navegador).
        LoginScreen(
            context = androidx.compose.ui.platform.LocalContext.current,
            deviceLogin = loginPreviewDeviceLogin,
            busy = false,
            onChatgpt = {},
            onApiKey = {},
            onCancel = {},
        )
    }
}

@Preview(name = "Login · Dark (device-code)", showBackground = true, backgroundColor = LOGIN_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LoginScreenDeviceDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        LoginScreen(
            context = androidx.compose.ui.platform.LocalContext.current,
            deviceLogin = loginPreviewDeviceLogin,
            busy = false,
            onChatgpt = {},
            onApiKey = {},
            onCancel = {},
        )
    }
}
