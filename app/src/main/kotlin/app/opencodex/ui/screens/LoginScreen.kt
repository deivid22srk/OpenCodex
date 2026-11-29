package app.opencodex.ui.screens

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
import androidx.compose.ui.unit.dp
import app.opencodex.ui.components.BrandHeader
import app.opencodex.ui.components.Mascot
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.theme.OC

@Composable
fun LoginScreen(onChatgpt: () -> Unit, onApiKey: (String) -> Unit) {
    var showKey by remember { mutableStateOf(false) }
    var key by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .background(OC.Bg)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(60.dp))
        Mascot(OC.Amber, size = 88.dp, float = false)
        Spacer(Modifier.height(16.dp))
        BrandHeader(
            first = "Connect in",
            accent = "seconds",
            accentColor = OC.Purple,
            subtitle = "Escolha como o Codex deve acessar sua conta.",
        )
        Spacer(Modifier.height(36.dp))

        PrimaryButton(
            text = "Continue with ChatGPT",
            modifier = Modifier.fillMaxWidth(),
            color = OC.Purple,
            onClick = onChatgpt,
        )
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = "Use an API key",
            modifier = Modifier.fillMaxWidth(),
            color = OC.SurfaceHigh,
            contentColor = OC.Text,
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
                text = "Save key and continue",
                modifier = Modifier.fillMaxWidth(),
                color = OC.Green,
                enabled = key.isNotBlank(),
                onClick = { onApiKey(key) },
            )
        }

        Spacer(Modifier.weight(1f))
        Text(
            "A chave fica no Android Keystore, nunca em texto puro.",
            style = app.opencodex.ui.theme.Typography.labelSmall,
            color = OC.TextFaint,
        )
        Spacer(Modifier.height(24.dp))
    }
}
