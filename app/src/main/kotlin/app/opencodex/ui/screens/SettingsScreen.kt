package app.opencodex.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.ui.components.BlobAvatar
import app.opencodex.ui.components.CodeBlock
import app.opencodex.ui.components.OcBackButton
import app.opencodex.ui.components.OcRowDivider
import app.opencodex.ui.components.OcSectionCard
import app.opencodex.ui.components.OcSegment
import app.opencodex.ui.components.OcSegmented
import app.opencodex.ui.components.OcSettingRow
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Ajustes organizados por tarefa (conta, aparência, agente, ambiente,
 * avançado, sobre). Aparência é persistida e aplicada na hora; ações
 * destrutivas pedem confirmação; nada usa texto solto ou cor fixa.
 */
@Composable
fun SettingsScreen(
    account: String,
    providerName: String,
    codexInfo: String,
    busy: Boolean,
    logs: List<String>,
    themeMode: String,
    dynamicColor: Boolean,
    onThemeMode: (String) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onOpenProviders: () -> Unit,
    onOpenPanel: () -> Unit,
    onImportCodex: (android.net.Uri) -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit,
) {
    val c = OCColors.current
    var showLogs by rememberSaveable { mutableStateOf(false) }
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onImportCodex(uri)
    }

    Column(Modifier.fillMaxSize().background(c.bg)) {
        OcTopBar(
            title = stringResource(R.string.oc_settings_title),
            subtitle = stringResource(R.string.oc_settings_subtitle),
            navigationIcon = { OcBackButton(onClick = onBack) },
        )

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = OCSpace.lg,
                end = OCSpace.lg,
                top = OCSpace.xs,
                bottom = OCSpace.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(OCSpace.xl),
        ) {
            item(key = "account") {
                AccountCard(
                    account = account,
                    providerName = providerName,
                    onLogout = { confirmLogout = true },
                    logoutEnabled = !busy,
                )
            }

            item(key = "appearance") {
                Group(title = stringResource(R.string.oc_settings_group_appearance)) {
                    OcSectionCard(
                        title = stringResource(R.string.oc_settings_theme),
                        subtitle = stringResource(R.string.oc_settings_theme_detail),
                    ) {
                        OcSegmented(
                            options = listOf(
                                OcSegment(stringResource(R.string.oc_settings_theme_system), Icons.Default.BrightnessAuto),
                                OcSegment(stringResource(R.string.oc_settings_theme_light), Icons.Default.LightMode),
                                OcSegment(stringResource(R.string.oc_settings_theme_dark), Icons.Default.DarkMode),
                            ),
                            selectedIndex = when (themeMode) {
                                "light" -> 1
                                "dark" -> 2
                                else -> 0
                            },
                            onSelect = { index ->
                                onThemeMode(
                                    when (index) {
                                        1 -> "light"
                                        2 -> "dark"
                                        else -> "system"
                                    },
                                )
                            },
                        )
                        Spacer(Modifier.height(OCSpace.sm))
                        OcSettingRow(
                            title = stringResource(R.string.oc_settings_dynamic_color),
                            value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                stringResource(R.string.oc_settings_dynamic_color_detail)
                            } else {
                                stringResource(R.string.oc_settings_dynamic_color_unsupported)
                            },
                            icon = Icons.Default.Palette,
                            enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                            trailing = {
                                Switch(
                                    checked = dynamicColor &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                                    onCheckedChange = onDynamicColor,
                                    enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                                        checkedTrackColor = c.purple,
                                        uncheckedThumbColor = c.textMuted,
                                        uncheckedTrackColor = c.surfaceHigh,
                                        uncheckedBorderColor = c.stroke,
                                    ),
                                )
                            },
                        )
                    }
                }
            }

            item(key = "agent") {
                Group(title = stringResource(R.string.oc_settings_group_agent)) {
                    OcSectionCard {
                        OcSettingRow(
                            title = stringResource(R.string.oc_settings_model),
                            value = providerName.ifBlank { stringResource(R.string.oc_settings_model_default) },
                            icon = Icons.Default.Extension,
                            onClick = onOpenPanel,
                        )
                        OcRowDivider()
                        OcSettingRow(
                            title = stringResource(R.string.oc_settings_provider),
                            value = providerName.ifBlank { stringResource(R.string.oc_settings_provider_default) },
                            icon = Icons.Default.Cloud,
                            onClick = onOpenProviders,
                        )
                        OcRowDivider()
                        OcSettingRow(
                            title = stringResource(R.string.oc_settings_approvals),
                            value = stringResource(R.string.oc_settings_approvals_value),
                            icon = Icons.Default.Shield,
                            onClick = onOpenPanel,
                        )
                        OcRowDivider()
                        OcSettingRow(
                            title = stringResource(R.string.oc_settings_instructions),
                            value = stringResource(R.string.oc_settings_instructions_value),
                            icon = Icons.Default.Description,
                        )
                    }
                }
            }

            item(key = "environment") {
                Group(title = stringResource(R.string.oc_settings_group_environment)) {
                    OcSectionCard {
                        OcSettingRow(
                            title = stringResource(R.string.oc_settings_environment),
                            value = stringResource(R.string.oc_settings_environment_value),
                            icon = Icons.Default.Memory,
                        )
                        OcRowDivider()
                        OcSettingRow(
                            title = stringResource(R.string.oc_settings_codex),
                            value = codexInfo,
                            icon = Icons.Default.Code,
                        )
                    }
                    Spacer(Modifier.height(OCSpace.md))
                    PrimaryButton(
                        text = if (busy) {
                            stringResource(R.string.oc_settings_installing)
                        } else {
                            stringResource(R.string.oc_settings_import_codex)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        color = c.surfaceHigh,
                        contentColor = c.text,
                        enabled = !busy,
                        leadingIcon = {
                            Icon(
                                Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(OCSize.iconInline),
                            )
                        },
                        onClick = { picker.launch("application/gzip") },
                    )
                }
            }

            item(key = "advanced") {
                Group(title = stringResource(R.string.oc_settings_group_advanced)) {
                    OcSectionCard {
                        OcSettingRow(
                            title = stringResource(R.string.oc_settings_logs),
                            value = if (showLogs) {
                                stringResource(R.string.oc_settings_logs_hide)
                            } else {
                                stringResource(R.string.oc_settings_logs_readonly)
                            },
                            icon = Icons.Default.Refresh,
                            onClick = { showLogs = !showLogs },
                        )
                        AnimatedVisibility(visible = showLogs) {
                            Column {
                                Spacer(Modifier.height(OCSpace.sm))
                                val lines = if (logs.isEmpty()) {
                                    listOf(stringResource(R.string.oc_settings_logs_empty))
                                } else {
                                    logs.takeLast(40)
                                }
                                CodeBlock(
                                    code = lines.joinToString("\n").take(8_000),
                                    language = "log",
                                )
                            }
                        }
                    }
                }
            }

            item(key = "about") {
                Group(title = stringResource(R.string.oc_settings_group_about)) {
                    OcSectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BlobAvatar(c.purple, size = 40.dp)
                            Spacer(Modifier.width(OCSpace.md))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.app_name),
                                    style = OCType.titleMedium,
                                    color = c.text,
                                )
                                Text(
                                    stringResource(R.string.oc_settings_version),
                                    style = OCType.labelSmall,
                                    color = c.textMuted,
                                )
                            }
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = c.green,
                                modifier = Modifier.size(OCSize.iconInline),
                            )
                        }
                        Spacer(Modifier.height(OCSpace.md))
                        Text(
                            stringResource(R.string.oc_settings_about_note),
                            style = OCType.bodySmall,
                            color = c.textMuted,
                        )
                    }
                }
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            containerColor = c.surfaceHigh,
            titleContentColor = c.text,
            textContentColor = c.textMuted,
            title = { Text(stringResource(R.string.oc_settings_logout_confirm_title), style = OCType.titleLarge) },
            text = { Text(stringResource(R.string.oc_settings_logout_confirm_body), style = OCType.bodyMedium) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLogout = false
                        onLogout()
                    },
                ) {
                    Text(stringResource(R.string.oc_settings_logout), color = c.red)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) {
                    Text(stringResource(R.string.oc_action_cancel), color = c.textMuted)
                }
            },
        )
    }
}

@Composable
private fun AccountCard(
    account: String,
    providerName: String,
    logoutEnabled: Boolean,
    onLogout: () -> Unit,
) {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.xl))
            .background(c.surface)
            .padding(OCSpace.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(OCRadius.md))
                .background(c.purple.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.Person,
                contentDescription = null,
                tint = c.purple,
                modifier = Modifier.size(OCSize.icon),
            )
        }
        Spacer(Modifier.width(OCSpace.md))
        Column(Modifier.weight(1f)) {
            Text(
                account.ifBlank { stringResource(R.string.oc_settings_not_authenticated) },
                style = OCType.titleMedium,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                providerName.ifBlank { stringResource(R.string.oc_settings_api_key_value) },
                style = OCType.labelSmall,
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            Modifier
                .heightIn(min = OCSize.touch)
                .clip(RoundedCornerShape(OCRadius.sm))
                .clickable(enabled = logoutEnabled, role = Role.Button, onClick = onLogout)
                .padding(horizontal = OCSpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.Logout,
                contentDescription = null,
                tint = if (logoutEnabled) c.red else c.textFaint,
                modifier = Modifier.size(OCSize.iconInline),
            )
            Spacer(Modifier.width(OCSpace.xs))
            Text(
                stringResource(R.string.oc_settings_logout_short),
                style = OCType.labelMedium,
                color = if (logoutEnabled) c.red else c.textFaint,
            )
        }
    }
}

/** Rótulo de seção + conteúdo; agrupa cartões com o mesmo tema. */
@Composable
private fun Group(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            title.uppercase(),
            style = OCType.labelSmall,
            color = OCColors.current.textFaint,
            modifier = Modifier
                .padding(start = OCSpace.sm, bottom = OCSpace.sm)
                .semantics { heading() },
        )
        content()
    }
}
