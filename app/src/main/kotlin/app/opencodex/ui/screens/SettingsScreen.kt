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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import app.opencodex.ui.components.AgentTopBar
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.theme.OC

@Composable
fun SettingsScreen(
    account: String,
    providerName: String,
    codexInfo: String,
    busy: Boolean,
    logs: List<String>,
    onOpenProviders: () -> Unit,
    onImportCodex: (android.net.Uri) -> Unit,
    onBack: () -> Unit,
) {
    var showLogs by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onImportCodex(uri)
    }
    Column(Modifier.fillMaxSize().background(OC.Bg)) {
        AgentTopBar("Settings", "OpenCodex 0.1.0", OC.Purple, onBack)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item { GroupTitle("Account") }
            item { SettingRow("Conta", account.ifBlank { "Não autenticada" }) {} }
            item { SettingRow("Chave de API", "Armazenada no Keystore") {} }
            item { GroupTitle("Agent") }
            item { SettingRow("Modelo", providerName.ifBlank { "padrão da conta" }) {} }
            item { SettingRow("Aprovações", "Perguntar sempre") {} }
            item { SettingRow("Instruções", "AGENTS.md do projeto") {} }
            item { SettingRow("Provedor externo", providerName.ifBlank { "OpenAI (padrão)" }, onOpenProviders) }
            item { GroupTitle("Environment") }
            item { SettingRow("Ambiente Debian", "rootfs em filesDir") {} }
            item { SettingRow("Codex", codexInfo) {} }
            item {
                PrimaryButton(
                    text = if (busy) "Instalando…" else "Importar codex musl.tar.gz do dispositivo",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    color = OC.SurfaceHigh,
                    contentColor = OC.Text,
                    enabled = !busy,
                    onClick = { picker.launch("application/gzip") },
                )
            }
            item { GroupTitle("Advanced") }
            item { SettingRow("Logs de diagnóstico", if (showLogs) "Ocultar" else "Somente leitura") { showLogs = !showLogs } }
            if (showLogs) {
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .background(OC.Surface, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                    ) {
                        val lines = if (logs.isEmpty()) listOf("Nenhum log ainda. O runtime inicia sob demanda.") else logs.takeLast(40)
                        lines.forEach { line ->
                            Text(line.take(240), fontFamily = FontFamily.Monospace, style = app.opencodex.ui.theme.Typography.labelSmall.copy(color = OC.TextMuted))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun GroupTitle(title: String) {
    Text(
        title,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
        style = app.opencodex.ui.theme.Typography.labelSmall,
        color = OC.Purple,
    )
}

@Composable
private fun SettingRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = app.opencodex.ui.theme.Typography.titleSmall, color = OC.Text)
            Text(value, style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextMuted)
        }
    }
}
