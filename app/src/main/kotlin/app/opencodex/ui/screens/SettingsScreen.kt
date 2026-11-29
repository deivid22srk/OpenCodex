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
import androidx.compose.ui.res.stringResource
import app.opencodex.R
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
        AgentTopBar(
            stringResource(R.string.oc_settings_title),
            stringResource(R.string.oc_settings_subtitle),
            c.purple,
            onBack,
        )
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item { GroupTitle(stringResource(R.string.oc_settings_group_account)) }
            item {
                SettingRow(
                    stringResource(R.string.oc_settings_account),
                    account.ifBlank { stringResource(R.string.oc_settings_not_authenticated) },
                ) {}
            }
            item { SettingRow(stringResource(R.string.oc_settings_api_key), stringResource(R.string.oc_settings_api_key_value)) {} }
            item {
                SettingRow(
                    stringResource(R.string.oc_settings_logout),
                    stringResource(R.string.oc_settings_logout_value),
                    onLogout,
                )
            }
            item { GroupTitle(stringResource(R.string.oc_settings_group_agent)) }
            item {
                SettingRow(
                    stringResource(R.string.oc_settings_model),
                    providerName.ifBlank { stringResource(R.string.oc_settings_model_default) },
                ) {}
            }
            item { SettingRow(stringResource(R.string.oc_settings_approvals), stringResource(R.string.oc_settings_approvals_value)) {} }
            item { SettingRow(stringResource(R.string.oc_settings_instructions), stringResource(R.string.oc_settings_instructions_value)) {} }
            item {
                SettingRow(
                    stringResource(R.string.oc_settings_provider),
                    providerName.ifBlank { stringResource(R.string.oc_settings_provider_default) },
                    onOpenProviders,
                )
            }
            item { GroupTitle(stringResource(R.string.oc_settings_group_environment)) }
            item { SettingRow(stringResource(R.string.oc_settings_environment), stringResource(R.string.oc_settings_environment_value)) {} }
            item { SettingRow(stringResource(R.string.oc_settings_codex), codexInfo) {} }
            item {
                PrimaryButton(
                    text = if (busy) {
                        stringResource(R.string.oc_settings_installing)
                    } else {
                        stringResource(R.string.oc_settings_import_codex)
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl, vertical = OCSpace.sm),
                    color = c.surfaceHigh,
                    contentColor = c.text,
                    enabled = !busy,
                    onClick = { picker.launch("application/gzip") },
                )
            }
            item { GroupTitle(stringResource(R.string.oc_settings_group_advanced)) }
            item {
                SettingRow(
                    stringResource(R.string.oc_settings_logs),
                    if (showLogs) {
                        stringResource(R.string.oc_settings_logs_hide)
                    } else {
                        stringResource(R.string.oc_settings_logs_readonly)
                    },
                ) { showLogs = !showLogs }
            }
            if (showLogs) {
                item {
                    val lines = if (logs.isEmpty()) {
                        listOf(stringResource(R.string.oc_settings_logs_empty))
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
            contentDescription = stringResource(R.string.oc_settings_open_row, title),
            tint = c.textFaint,
        )
    }
    Spacer(Modifier.height(OCSpace.xs))
}
