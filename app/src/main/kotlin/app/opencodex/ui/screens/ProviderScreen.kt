package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import app.opencodex.data.ProviderConfig
import app.opencodex.ui.components.AgentTopBar
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

@Composable
fun ProviderScreen(
    current: ProviderConfig?,
    busy: Boolean,
    onSave: (ProviderConfig) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    val c = OCColors.current
    var id by remember { mutableStateOf(current?.id ?: "") }
    var name by remember { mutableStateOf(current?.name ?: "") }
    var url by remember { mutableStateOf(current?.baseUrl ?: "") }
    var model by remember { mutableStateOf(current?.model ?: "") }
    var key by remember { mutableStateOf(current?.apiKey ?: "") }
    var openAiAuth by remember { mutableStateOf(current?.requiresOpenAiAuth ?: false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.purple,
        unfocusedBorderColor = c.stroke,
        focusedTextColor = c.text,
        unfocusedTextColor = c.text,
        focusedLabelColor = c.textMuted,
        unfocusedLabelColor = c.textFaint,
    )

    Column(Modifier.fillMaxSize().background(c.bg)) {
        AgentTopBar("Provedor externo", "model_providers", c.amber, onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = OCSpace.xl),
        ) {
            Spacer(Modifier.height(OCSpace.md))
            Text(
                "Configure um provedor compatível com a Responses API da OpenAI (por exemplo um gateway local). " +
                    "A configuração fica em config.toml do rootfs; a chave fica apenas no Keystore e é passada por variável de ambiente.",
                style = OCType.bodySmall,
                color = c.textMuted,
            )
            Spacer(Modifier.height(OCSpace.xl))
            ProviderField("id (ex.: meu-gateway)", id, fieldColors) { id = it }
            Spacer(Modifier.height(OCSpace.md))
            ProviderField("Nome de exibição", name, fieldColors) { name = it }
            Spacer(Modifier.height(OCSpace.md))
            ProviderField("Base URL (https://…)", url, fieldColors) { url = it }
            Spacer(Modifier.height(OCSpace.md))
            ProviderField("Modelo (ex.: gpt-5-codex)", model, fieldColors) { model = it }
            Spacer(Modifier.height(OCSpace.md))
            ProviderField("Chave do provedor (opcional)", key, fieldColors, true) { key = it }
            Spacer(Modifier.height(OCSpace.md))
            Row(
                Modifier.heightIn(min = OCSize.touch),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = openAiAuth,
                    onCheckedChange = { openAiAuth = it },
                    colors = CheckboxDefaults.colors(checkedColor = c.purple),
                )
                Spacer(Modifier.width(OCSpace.sm))
                Text(
                    "Usar autenticação OpenAI (requires_openai_auth)",
                    style = OCType.bodySmall,
                    color = c.textMuted,
                )
            }
            Spacer(Modifier.height(OCSpace.xl))
        }
        val valid = id.isNotBlank() && url.startsWith("http")
        if (!valid && id.isNotBlank()) {
            Text(
                "Informe uma Base URL válida começando com http:// ou https://",
                style = OCType.labelSmall,
                color = c.amber,
                modifier = Modifier.padding(horizontal = OCSpace.xl),
            )
        }
        PrimaryButton(
            text = if (busy) "Aplicando…" else "Salvar e reiniciar Codex",
            modifier = Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl),
            color = c.green,
            contentColor = if (c.isDark) c.bg else androidx.compose.ui.graphics.Color.White,
            enabled = !busy && valid,
            onClick = {
                onSave(
                    ProviderConfig(
                        id = id.trim(),
                        name = name.ifBlank { id }.trim(),
                        baseUrl = url.trim(),
                        model = model.trim().ifBlank { "gpt-5-codex" },
                        apiKey = key,
                        requiresOpenAiAuth = openAiAuth,
                    ),
                )
            },
        )
        Spacer(Modifier.height(OCSpace.sm))
        PrimaryButton(
            text = "Remover provedor personalizado",
            modifier = Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl),
            color = c.surfaceHigh,
            contentColor = c.text,
            enabled = !busy && current != null,
            onClick = onClear,
        )
        Spacer(Modifier.height(OCSpace.lg))
    }
}

@Composable
private fun ProviderField(
    label: String,
    value: String,
    colors: androidx.compose.material3.OutlinedTextFieldColors,
    password: Boolean = false,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        label = { Text(label) },
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        modifier = Modifier.fillMaxWidth().heightIn(min = OCSize.touch),
        shape = RoundedCornerShape(OCRadius.md),
        colors = colors,
    )
}
