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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.codex.DeviceLogin
import app.opencodex.ui.components.BrandHeader
import app.opencodex.ui.components.CopyButton
import app.opencodex.ui.components.Mascot
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.components.SecondaryButton
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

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
    var showKey by remember { mutableStateOf(false) }
    var key by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = OCSpace.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(OCSpace.xxl))
        Mascot(c.amber, size = 76.dp, float = false)
        Spacer(Modifier.height(OCSpace.md))
        BrandHeader(
            first = stringResource(R.string.oc_login_headline_1),
            accent = stringResource(R.string.oc_login_headline_2),
            accentColor = c.purple,
            subtitle = stringResource(R.string.oc_login_subtitle),
        )
        Spacer(Modifier.height(OCSpace.xxxl))

        if (deviceLogin != null) {
            DeviceLoginCard(context, deviceLogin, onCancel)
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
                onClick = onChatgpt,
            )
            Spacer(Modifier.height(OCSpace.md))
            SecondaryButton(
                text = stringResource(R.string.oc_login_use_api_key),
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                onClick = { showKey = !showKey },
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

            if (showKey) {
                Spacer(Modifier.height(OCSpace.xl))
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text(stringResource(R.string.oc_login_key_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = OCSize.touch),
                    shape = RoundedCornerShape(OCRadius.md),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.purple,
                        unfocusedBorderColor = c.stroke,
                        focusedTextColor = c.text,
                        unfocusedTextColor = c.text,
                        focusedLabelColor = c.textMuted,
                        unfocusedLabelColor = c.textFaint,
                    ),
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
                    contentColor = if (c.isDark) c.bg else androidx.compose.ui.graphics.Color.White,
                    enabled = key.isNotBlank() && !busy,
                    onClick = { onApiKey(key) },
                )
            }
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
    val transition = rememberInfiniteTransition(label = "waiting-login")
    val pulse by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(900, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "waiting-pulse",
    )

    Column(
        Modifier
            .fillMaxWidth()
            .background(c.surface, RoundedCornerShape(OCRadius.lg))
            .padding(OCSpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.layout.Box(
                Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(c.amber)
                    .graphicsLayer { alpha = pulse },
            )
            Spacer(Modifier.width(OCSpace.sm))
            Text(
                stringResource(R.string.oc_login_waiting),
                style = OCType.titleSmall,
                color = c.text,
            )
        }
        Spacer(Modifier.height(OCSpace.lg))

        if (deviceLogin.code != null) {
            Text(stringResource(R.string.oc_login_device_code), style = OCType.labelSmall, color = c.textMuted)
            Spacer(Modifier.height(OCSpace.sm))
            Text(
                deviceLogin.code ?: "",
                style = OCType.displayMedium.copy(color = c.purple),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(OCSpace.sm))
            CopyButton(deviceLogin.code ?: "", label = stringResource(R.string.oc_login_copy_code))
        }

        Spacer(Modifier.height(OCSpace.lg))
        Text(
            deviceLogin.url,
            style = OCType.labelSmall.copy(color = c.blue),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(OCSpace.md))
        PrimaryButton(
            text = stringResource(R.string.oc_login_open_browser),
            modifier = Modifier.fillMaxWidth(),
            color = c.purple,
            leadingIcon = {
                Icon(
                    Icons.Default.OpenInBrowser,
                    contentDescription = null,
                    modifier = androidx.compose.ui.Modifier.size(18.dp),
                )
            },
        ) {
            runCatching {
                androidx.browser.customtabs.CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .build()
                    .launchUrl(context, Uri.parse(deviceLogin.url))
            }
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
