package app.opencodex.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.ui.theme.OpenCodexTheme
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace

private const val LIGHT_BG = 0xFFF7F6FA
private const val DARK_BG = 0xFF0A0910

// ---------- OcTextField ----------

@Preview(name = "OcTextField · Light", showBackground = true, backgroundColor = LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun OcTextFieldLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        Column(Modifier.padding(OCSpace.lg)) {
            OcTextField(
                value = "meu-gateway",
                onValueChange = {},
                label = stringResource(R.string.oc_provider_field_id),
            )
        }
    }
}

@Preview(name = "OcTextField · Dark (erro)", showBackground = true, backgroundColor = DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OcTextFieldDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        Column(Modifier.padding(OCSpace.lg)) {
            OcTextField(
                value = "http://",
                onValueChange = {},
                label = stringResource(R.string.oc_provider_field_url),
                isError = true,
                supportingText = stringResource(R.string.oc_provider_url_error),
            )
        }
    }
}

// ---------- OcChip ----------

@Preview(name = "OcChip · Light", showBackground = true, backgroundColor = LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun OcChipLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        Column(Modifier.padding(OCSpace.lg)) {
            OcChip(label = stringResource(R.string.oc_panel_tab_model), selected = true)
            OcChip(label = stringResource(R.string.oc_panel_tab_files))
            OcChip(label = stringResource(R.string.oc_panel_tab_status), enabled = false)
        }
    }
}

@Preview(name = "OcChip · Dark", showBackground = true, backgroundColor = DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OcChipDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        Column(Modifier.padding(OCSpace.lg)) {
            OcChip(label = stringResource(R.string.oc_panel_tab_model), selected = true)
            OcChip(label = stringResource(R.string.oc_panel_tab_files))
        }
    }
}

// ---------- ConfirmDialog ----------

@Preview(name = "ConfirmDialog · Light", showBackground = true, backgroundColor = LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun ConfirmDialogLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        ConfirmDialog(
            title = stringResource(R.string.oc_settings_logout),
            message = stringResource(R.string.oc_settings_logout_value),
            confirmLabel = stringResource(R.string.oc_settings_logout),
            dismissLabel = stringResource(R.string.oc_action_cancel),
            destructive = true,
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@Preview(name = "ConfirmDialog · Dark", showBackground = true, backgroundColor = DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ConfirmDialogDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        ConfirmDialog(
            title = stringResource(R.string.oc_settings_logout),
            message = stringResource(R.string.oc_settings_logout_value),
            confirmLabel = stringResource(R.string.oc_settings_logout),
            dismissLabel = stringResource(R.string.oc_action_cancel),
            destructive = true,
            onConfirm = {},
            onDismiss = {},
        )
    }
}

// ---------- ErrorState ----------

@Preview(name = "ErrorState · Light", showBackground = true, backgroundColor = LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun ErrorStateLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        ErrorState(
            title = stringResource(R.string.oc_state_error_title),
            detail = stringResource(R.string.oc_setup_error_unknown),
            onRetry = {},
        )
    }
}

@Preview(name = "ErrorState · Dark", showBackground = true, backgroundColor = DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ErrorStateDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        ErrorState(
            title = stringResource(R.string.oc_state_error_title),
            detail = stringResource(R.string.oc_setup_error_unknown),
            onRetry = {},
        )
    }
}

// ---------- StatusPill ----------

@Preview(name = "StatusPill · Light", showBackground = true, backgroundColor = LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun StatusPillLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        Column(Modifier.padding(OCSpace.lg)) {
            Row {
                StatusPill(stringResource(R.string.oc_panel_active), OcStatusTone.Info)
                Spacer(Modifier.width(OCSpace.sm))
                StatusPill(stringResource(R.string.oc_chat_approval_ask), OcStatusTone.Warn)
            }
            Spacer(Modifier.width(OCSpace.sm))
            StatusPill(stringResource(R.string.oc_chat_sandbox_untrusted), OcStatusTone.Error)
        }
    }
}

@Preview(name = "StatusPill · Dark", showBackground = true, backgroundColor = DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StatusPillDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        Column(Modifier.padding(OCSpace.lg)) {
            Row {
                StatusPill(stringResource(R.string.oc_panel_active), OcStatusTone.Info)
                Spacer(Modifier.width(OCSpace.sm))
                StatusPill(stringResource(R.string.oc_chat_approval_ask), OcStatusTone.Warn)
            }
            StatusPill(stringResource(R.string.oc_chat_sandbox_untrusted), OcStatusTone.Error)
        }
    }
}

// ---------- ComposerBar ----------

@Preview(name = "ComposerBar · Light", showBackground = true, backgroundColor = LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun ComposerBarLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        var value by remember { mutableStateOf("") }
        ComposerBar(
            value = value,
            onValueChange = { value = it },
            placeholder = stringResource(R.string.oc_chat_hint),
            onSend = { value = "" },
        )
    }
}

@Preview(name = "ComposerBar · Dark (busy)", showBackground = true, backgroundColor = DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ComposerBarDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        var value by remember { mutableStateOf("Rodar os testes do módulo core") }
        ComposerBar(
            value = value,
            onValueChange = { value = it },
            placeholder = stringResource(R.string.oc_chat_hint),
            isBusy = true,
            onStop = {},
        )
    }
}

// ---------- Trailing slot de referência (toggle/limpar ≥ 48 dp) ----------

@Preview(name = "OcTextField com ação de limpar · Light", showBackground = true, backgroundColor = LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun OcTextFieldTrailingPreview() {
    OpenCodexTheme(darkTheme = false) {
        var value by remember { mutableStateOf("texto") }
        OcTextField(
            value = value,
            onValueChange = { value = it },
            label = stringResource(R.string.oc_provider_field_name),
            trailing = {
                IconButton(
                    onClick = { value = "" },
                    modifier = Modifier.size(OCSize.iconButton),
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.oc_cd_clear_text),
                    )
                }
            },
            modifier = Modifier.padding(OCSpace.lg),
        )
    }
}
