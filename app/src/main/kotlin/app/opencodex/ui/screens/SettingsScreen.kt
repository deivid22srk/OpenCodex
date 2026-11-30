package app.opencodex.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.content.res.Configuration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import app.opencodex.ui.theme.OpenCodexTheme
import app.opencodex.R
import app.opencodex.ui.components.BrandMark
import app.opencodex.ui.components.CodeBlock
import app.opencodex.ui.components.ConfirmDialog
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.components.SecondaryButton
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OCWindow

private const val LOG_WINDOW = 40

/**
 * Preferências em grupos: Conta (card com avatar + Sair com [ConfirmDialog] —
 * BUG #7), Agente (valores reais; linhas mortas do BUG #4 viraram exibição de
 * valores SEM affordance), Ambiente (versão via `PackageManager` — BUG #5) e
 * Logs expansíveis com aviso de truncamento.
 */
@Composable
fun SettingsScreen(
    account: String,
    providerName: String,
    codexInfo: String,
    busy: Boolean,
    logs: List<String>,
    onOpenProviders: () -> Unit,
    onImportCodex: (android.net.Uri) -> Unit,
    onRepairEnvironment: () -> Unit = {},
    onLogout: () -> Unit,
    onBack: () -> Unit,
    onOpenPanel: () -> Unit = {},
) {
    val c = OCColors.current
    val context = LocalContext.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }
    var showLogs by rememberSaveable { mutableStateOf(false) }
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onImportCodex(uri)
    }

    BackHandler { onBack() }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OcTopBar(
            title = stringResource(R.string.oc_settings_title),
            subtitle = stringResource(R.string.oc_settings_subtitle, versionName),
            onBack = onBack,
        )
        // P3-3: conteúdo centralizado com largura máxima (720 dp).
        Box(
            Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
        LazyColumn(Modifier.widthIn(max = OCWindow.contentMax).fillMaxSize()) {
                item(key = "settings-group-account") { GroupTitle(stringResource(R.string.oc_settings_group_account)) }
                item(key = "settings-account-card") {
                    AccountCard(
                        account = account,
                        logoutEnabled = !busy,
                        onLogout = { confirmLogout = true },
                    )
                }
                item(key = "settings-api-key") {
                    ValueRow(
                        title = stringResource(R.string.oc_settings_api_key),
                        value = stringResource(R.string.oc_settings_api_key_value),
                    )
                }
                item(key = "settings-group-agent") { GroupTitle(stringResource(R.string.oc_settings_group_agent)) }
                item(key = "settings-model") {
                    ValueRow(
                        title = stringResource(R.string.oc_settings_model),
                        value = providerName.ifBlank { stringResource(R.string.oc_settings_model_default) },
                    )
                }
                item(key = "settings-provider") {
                    ActionRow(
                        title = stringResource(R.string.oc_settings_provider),
                        value = providerName.ifBlank { stringResource(R.string.oc_settings_provider_default) },
                        leadingIcon = Icons.Default.Dns,
                        onClick = onOpenProviders,
                    )
                }
                item(key = "settings-panel") {
                    ActionRow(
                        title = stringResource(R.string.oc_panel_title),
                        value = stringResource(R.string.oc_panel_subtitle),
                        leadingIcon = Icons.Default.Extension,
                        onClick = onOpenPanel,
                    )
                }
                item(key = "settings-group-environment") { GroupTitle(stringResource(R.string.oc_settings_group_environment)) }
                item(key = "settings-environment") {
                    ValueRow(
                        title = stringResource(R.string.oc_settings_environment),
                        value = stringResource(R.string.oc_settings_environment_value),
                    )
                }
                item(key = "settings-codex") {
                    ValueRow(
                        title = stringResource(R.string.oc_settings_codex),
                        value = codexInfo,
                    )
                }
                item(key = "settings-version") {
                    ValueRow(
                        title = stringResource(R.string.oc_settings_version),
                        value = versionName.ifBlank { stringResource(R.string.oc_duration_none) },
                    )
                }
                item(key = "settings-import") {
                    SecondaryButton(
                        text = if (busy) {
                            stringResource(R.string.oc_settings_installing)
                        } else {
                            stringResource(R.string.oc_settings_import_codex)
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl, vertical = OCSpace.xxs),
                        enabled = !busy,
                        onClick = { picker.launch("application/gzip") },
                    )
                }
                item(key = "settings-repair") {
                    SecondaryButton(
                        text = if (busy) {
                            stringResource(R.string.oc_settings_installing)
                        } else {
                            stringResource(R.string.oc_settings_repair_env)
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl, vertical = OCSpace.xxs),
                        enabled = !busy,
                        onClick = onRepairEnvironment,
                    )
                }
                item(key = "settings-group-advanced") { GroupTitle(stringResource(R.string.oc_settings_group_advanced)) }
                item(key = "settings-logs") {
                    ActionRow(
                        title = stringResource(R.string.oc_settings_logs),
                        value = if (showLogs) {
                            stringResource(R.string.oc_settings_logs_hide)
                        } else {
                            stringResource(R.string.oc_settings_logs_readonly)
                        },
                        leadingIcon = Icons.Default.BugReport,
                        onClick = { showLogs = !showLogs },
                    )
                }
                if (showLogs) {
                    item(key = "settings-logs-block") { LogsBlock(logs) }
                }
                item(key = "settings-bottom") { Spacer(Modifier.height(OCSpace.xxl)) }
            }
            }
    }

    if (confirmLogout) {
        ConfirmDialog(
            title = stringResource(R.string.oc_settings_logout_confirm_title),
            message = stringResource(R.string.oc_settings_logout_confirm_message),
            confirmLabel = stringResource(R.string.oc_settings_logout_confirm),
            dismissLabel = stringResource(R.string.oc_action_cancel),
            destructive = true,
            onConfirm = {
                confirmLogout = false
                onLogout()
            },
            onDismiss = { confirmLogout = false },
        )
    }
}

/** Card da conta: avatar blob + e-mail/conta + ação "Sair" destrutiva. */
@Composable
private fun AccountCard(account: String, logoutEnabled: Boolean, onLogout: () -> Unit) {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs)
            .clip(RoundedCornerShape(OCRadius.lg))
            .background(c.surfaceElevated)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.lg))
            .heightIn(min = OCSize.row)
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(c.accentTint),
            contentAlignment = Alignment.Center,
        ) {
            BrandMark(size = 30.dp)
        }
        Spacer(Modifier.width(OCSpace.md))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.oc_settings_account), style = OCType.overline, color = c.textFaint)
            Text(
                account.ifBlank { stringResource(R.string.oc_settings_not_authenticated) },
                style = OCType.titleSmall,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(
            onClick = onLogout,
            enabled = logoutEnabled,
            modifier = Modifier.heightIn(min = OCSize.touch),
        ) {
            Text(
                stringResource(R.string.oc_settings_logout),
                style = OCType.labelLarge,
                color = if (logoutEnabled) c.red else c.textFaint,
            )
        }
    }
}

/** Exibição de valor: SEM affordance de clique (BUG #4). */
@Composable
private fun ValueRow(title: String, value: String) {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xxs)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceElevated)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.md))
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
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Spacer(Modifier.height(OCSpace.xs))
}

/** Linha com navegação REAL (chevron justificado por destino). */
@Composable
private fun ActionRow(
    title: String,
    value: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xxs)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceElevated)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.md))
            .clickable(onClick = onClick)
            .heightIn(min = OCSize.row)
            .padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(OCRadius.sm)).background(c.accentTint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                leadingIcon,
                contentDescription = null,
                tint = c.accent,
                modifier = Modifier.size(OCSize.iconInline),
            )
        }
        Spacer(Modifier.width(OCSpace.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = OCType.titleSmall, color = c.text)
            Text(
                value,
                style = OCType.labelSmall,
                color = c.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = c.textFaint,
            modifier = Modifier.size(OCSize.icon),
        )
    }
    Spacer(Modifier.height(OCSpace.xs))
}

/** Logs expansíveis: truncados com aviso explícito (somente leitura). */
@Composable
private fun LogsBlock(logs: List<String>) {
    val c = OCColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = OCSpace.lg)) {
        if (logs.size > LOG_WINDOW) {
            Text(
                stringResource(R.string.oc_settings_logs_truncated, LOG_WINDOW, logs.size),
                style = OCType.labelSmall,
                color = c.amber,
            )
            Spacer(Modifier.height(OCSpace.xs))
        }
        val lines = if (logs.isEmpty()) {
            listOf(stringResource(R.string.oc_settings_logs_empty))
        } else {
            logs.takeLast(LOG_WINDOW)
        }
        CodeBlock(lines.joinToString("\n").take(8_000), "logs")
        Spacer(Modifier.height(OCSpace.lg))
    }
}

@Composable
private fun GroupTitle(title: String) {
    Text(
        title,
        modifier = Modifier.padding(start = OCSpace.xl, end = OCSpace.xl, top = OCSpace.xl, bottom = OCSpace.sm),
        style = OCType.overline,
        color = OCColors.current.textFaint,
    )
}

// ---------------------------------------------------------------- Previews

private const val SETTINGS_PREVIEW_LIGHT_BG = 0xFFF7F6FA
private const val SETTINGS_PREVIEW_DARK_BG = 0xFF0A0910

@Preview(name = "Settings · Light", showBackground = true, backgroundColor = SETTINGS_PREVIEW_LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun SettingsScreenLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        SettingsScreen(
            account = "user@example.com · chatgpt",
            providerName = "Meu gateway · gpt-5-codex",
            codexInfo = "v0.42.0 · oficial",
            busy = false,
            logs = listOf("runtime: iniciado", "codex: conectado (127.0.0.1:1455)", "thread/list: 12 conversas"),
            onOpenProviders = {},
            onImportCodex = {},
            onLogout = {},
            onBack = {},
            onOpenPanel = {},
        )
    }
}

@Preview(name = "Settings · Dark", showBackground = true, backgroundColor = SETTINGS_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SettingsScreenDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        SettingsScreen(
            account = "",
            providerName = "",
            codexInfo = "importado do dispositivo",
            busy = true,
            logs = emptyList(),
            onOpenProviders = {},
            onImportCodex = {},
            onLogout = {},
            onBack = {},
            onOpenPanel = {},
        )
    }
}
