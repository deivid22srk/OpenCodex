package app.opencodex.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.opencodex.ui.components.AgentTopBar
import app.opencodex.ui.components.CodeBlock
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

@Composable
fun SettingsScreen(
    account: String,
    providerName: String,
    codexInfo: String,
    busy: Boolean,
    logs: List<String>,
    onOpenProviders: () -> Unit,
    onImportCodex: (android.net.Uri) -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit,
) {
    val c = OCColors.current
    var showLogs by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onImportCodex(uri)
    }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        AgentTopBar("Configurações", "OpenCodex 0.1.0", c.purple, onBack)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item { GroupTitle("Conta") }
            item { SettingRow("Conta", account.ifBlank { "Não autenticada" }) {} }
            item { SettingRow("Chave de API", "Armazenada no Keystore") {} }
            item { SettingRow("Sair da conta", "Desconectar e apagar a chave local", onLogout) }
            item { GroupTitle("Agente") }
            item { SettingRow("Modelo", providerName.ifBlank { "padrão da conta" }) {} }
            item { SettingRow("Aprovações", "Perguntar sempre") {} }
            item { SettingRow("Instruções", "AGENTS.md do projeto") {} }
            item { SettingRow("Provedor externo", providerName.ifBlank { "OpenAI (padrão)" }, onOpenProviders) }
            item { GroupTitle("Ambiente") }
            item { SettingRow("Ambiente Debian", "rootfs em filesDir") {} }
            item { SettingRow("Codex", codexInfo) {} }
            item {
                PrimaryButton(
                    text = if (busy) "Instalando…" else "Importar codex musl.tar.gz do dispositivo",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl, vertical = OCSpace.sm),
                    color = c.surfaceHigh,
                    contentColor = c.text,
                    enabled = !busy,
                    onClick = { picker.launch("application/gzip") },
                )
            }
            item { GroupTitle("Avançado") }
            item {
                SettingRow(
                    "Logs de diagnóstico",
                    if (showLogs) "Ocultar" else "Somente leitura",
                ) { showLogs = !showLogs }
            }
            if (showLogs) {
                item {
                    val lines = if (logs.isEmpty()) {
                        listOf("Nenhum log ainda. O runtime inicia sob demanda.")
                    } else logs.takeLast(40)
                    CodeBlock(lines.joinToString("\n").take(8_000), "logs")
                    Spacer(Modifier.height(OCSpace.lg))
                }
            }
            item { Spacer(Modifier.height(OCSpace.xxl)) }
        }
    }
}

@Composable
private fun GroupTitle(title: String) {
    Text(
        title,
        modifier = Modifier.padding(horizontal = OCSpace.xl, vertical = OCSpace.md),
        style = OCType.labelSmall,
        color = OCColors.current.purple,
    )
}

@Composable
private fun SettingRow(title: String, value: String, onClick: () -> Unit) {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs)
            .background(c.surface, RoundedCornerShape(OCRadius.md))
            .clickable(onClick = onClick)
            .heightIn(min = OCSize.touch)
            .padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = OCType.titleSmall, color = c.text)
            Text(
                value,
                style = OCType.labelSmall,
                color = c.textMuted,
                maxLines = 2,
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = "Abrir $title",
            tint = c.textFaint,
        )
    }
    Spacer(Modifier.height(OCSpace.xs))
}
