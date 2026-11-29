package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import app.opencodex.data.ProviderConfig
import app.opencodex.ui.components.AgentTopBar
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.theme.OC

@Composable
fun ProviderScreen(
    current: ProviderConfig?,
    busy: Boolean,
    onSave: (ProviderConfig) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    var id by remember { mutableStateOf(current?.id ?: "") }
    var name by remember { mutableStateOf(current?.name ?: "") }
    var url by remember { mutableStateOf(current?.baseUrl ?: "") }
    var model by remember { mutableStateOf(current?.model ?: "") }
    var key by remember { mutableStateOf(current?.apiKey ?: "") }
    var openAiAuth by remember { mutableStateOf(current?.requiresOpenAiAuth ?: false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = OC.Purple,
        unfocusedBorderColor = OC.Stroke,
        focusedTextColor = OC.Text,
        unfocusedTextColor = OC.Text,
    )

    Column(Modifier.fillMaxSize().background(OC.Bg)) {
        AgentTopBar("Provedor externo", "model_providers", OC.Amber, onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Configure um provedor compatível com a Responses API da OpenAI (por exemplo um gateway local). " +
                    "O Codex grava a configuração em config.toml do rootfs; a chave fica apenas no Keystore e é passada por variável de ambiente.",
                style = app.opencodex.ui.theme.Typography.bodySmall,
                color = OC.TextMuted,
            )
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = id, onValueChange = { id = it }, singleLine = true,
                label = { Text("id (ex.: meu-gateway)") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = fieldColors,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                label = { Text("Nome de exibição") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = fieldColors,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = url, onValueChange = { url = it }, singleLine = true,
                label = { Text("Base URL (https://…)") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = fieldColors,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = model, onValueChange = { model = it }, singleLine = true,
                label = { Text("Modelo (ex.: gpt-6.2-sol)") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = fieldColors,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = key, onValueChange = { key = it }, singleLine = true,
                label = { Text("Chave do provedor (opcional)") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = fieldColors,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = openAiAuth,
                    onCheckedChange = { openAiAuth = it },
                    colors = CheckboxDefaults.colors(checkedColor = OC.Purple),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "Usar autenticação OpenAI (requires_openai_auth)",
                    style = app.opencodex.ui.theme.Typography.bodySmall,
                    color = OC.TextMuted,
                )
            }
            Spacer(Modifier.height(20.dp))
        }
        PrimaryButton(
            text = if (busy) "Aplicando…" else "Salvar e reiniciar Codex",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            color = OC.Green,
            enabled = !busy && id.isNotBlank() && url.startsWith("http"),
            onClick = {
                onSave(
                    ProviderConfig(
                        id = id.trim(), name = name.ifBlank { id }.trim(),
                        baseUrl = url.trim(), model = model.trim().ifBlank { "gpt-5-codex" },
                        apiKey = key, requiresOpenAiAuth = openAiAuth,
                    ),
                )
            },
        )
        Spacer(Modifier.height(8.dp))
        PrimaryButton(
            text = "Remover provedor personalizado",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            color = OC.SurfaceHigh,
            contentColor = OC.Text,
            enabled = !busy && current != null,
            onClick = onClear,
        )
        Spacer(Modifier.height(18.dp))
    }
}
