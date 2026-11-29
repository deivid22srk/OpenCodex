package app.opencodex.ui.screens

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.opencodex.codex.DeviceLogin
import app.opencodex.ui.components.BrandHeader
import app.opencodex.ui.components.Mascot
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.theme.OC

@Composable
fun LoginScreen(
    context: Context,
    deviceLogin: DeviceLogin?,
    busy: Boolean,
    onChatgpt: () -> Unit,
    onApiKey: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var showKey by remember { mutableStateOf(false) }
    var key by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .background(OC.Bg)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(48.dp))
        Mascot(OC.Amber, size = 76.dp, float = false)
        Spacer(Modifier.height(12.dp))
        BrandHeader(
            first = "Connect in",
            accent = "seconds",
            accentColor = OC.Purple,
            subtitle = "Entre com o ChatGPT ou uma chave de API da OpenAI.",
        )
        Spacer(Modifier.height(28.dp))

        if (deviceLogin != null) {
            Text(
                if (deviceLogin.code != null) "Código de dispositivo" else "Login no navegador",
                style = app.opencodex.ui.theme.Typography.titleLarge,
                color = OC.Text,
            )
            if (deviceLogin.code != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    deviceLogin.code ?: "",
                    style = app.opencodex.ui.theme.Typography.displayMedium.copy(color = OC.Purple),
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (deviceLogin.code != null) {
                    "Abra ${deviceLogin.url}, informe o código e confirme. Esta tela avança automaticamente."
                } else {
                    "Abra a página de login no navegador e conclua a autenticação. O retorno usa localhost, que funciona dentro do proot."
                },
                style = app.opencodex.ui.theme.Typography.bodySmall,
                color = OC.TextMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            PrimaryButton(
                text = "Abrir navegador",
                modifier = Modifier.fillMaxWidth(),
                color = OC.Purple,
            ) {
                runCatching {
                    androidx.browser.customtabs.CustomTabsIntent.Builder()
                        .setShowTitle(true)
                        .build()
                        .launchUrl(context, Uri.parse(deviceLogin.url))
                }
            }
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                text = "Cancelar",
                modifier = Modifier.fillMaxWidth(),
                color = OC.SurfaceHigh,
                contentColor = OC.Text,
                onClick = onCancel,
            )
        } else {
            PrimaryButton(
                text = if (busy) "Conectando…" else "Continue with ChatGPT",
                modifier = Modifier.fillMaxWidth(),
                color = OC.Purple,
                enabled = !busy,
                onClick = onChatgpt,
            )
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = "Use an API key",
                modifier = Modifier.fillMaxWidth(),
                color = OC.SurfaceHigh,
                contentColor = OC.Text,
                enabled = !busy,
                onClick = { showKey = true },
            )

            if (showKey) {
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("sk-…") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OC.Purple,
                        unfocusedBorderColor = OC.Stroke,
                        focusedTextColor = OC.Text,
                        unfocusedTextColor = OC.Text,
                    ),
                )
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    text = if (busy) "Entrando…" else "Save key and continue",
                    modifier = Modifier.fillMaxWidth(),
                    color = OC.Green,
                    enabled = key.isNotBlank() && !busy,
                    onClick = { onApiKey(key) },
                )
            }
        }

        Spacer(Modifier.weight(1f))
        Text(
            "Autenticação feita pelo app-server do Codex. Nada é enviado para este app.",
            style = app.opencodex.ui.theme.Typography.labelSmall,
            color = OC.TextFaint,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
    }
}
