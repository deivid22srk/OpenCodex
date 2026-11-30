package app.opencodex.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import app.opencodex.ui.theme.OpenCodexTheme
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import app.opencodex.R
import app.opencodex.data.ProviderConfig
import app.opencodex.ui.components.ConfirmDialog
import app.opencodex.ui.components.OcStatusTone
import app.opencodex.ui.components.OcTextField
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.components.StatusPill
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Formulário do provedor externo ([OcTextField] único do app, validação
 * INDEPENDENTE por campo — BUG #6), aviso de `http://` não criptografado,
 * switch temático para `requires_openai_auth`, remoção com [ConfirmDialog] e
 * `BackHandler` com confirmação de descarte quando o formulário está sujo.
 * Campos sincronizam com `current` via `remember(current)`.
 */
@Composable
fun ProviderScreen(
    current: ProviderConfig?,
    busy: Boolean,
    onSave: (ProviderConfig) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    val c = OCColors.current

    // Estado inicial sincroniza com o provedor atual: qualquer mudança de
    // `current` (ex.: pós-save) recria o formulário limpo.
    var id by remember(current) { mutableStateOf(current?.id ?: "") }
    var name by remember(current) { mutableStateOf(current?.name ?: "") }
    var url by remember(current) { mutableStateOf(current?.baseUrl ?: "") }
    var model by remember(current) { mutableStateOf(current?.model ?: "") }
    var key by remember(current) { mutableStateOf(current?.apiKey ?: "") }
    var openAiAuth by remember(current) { mutableStateOf(current?.requiresOpenAiAuth ?: false) }
    var showKey by rememberSaveable { mutableStateOf(false) }
    var saveAttempted by remember(current) { mutableStateOf(false) }
    var removeConfirmOpen by rememberSaveable { mutableStateOf(false) }
    var discardConfirmOpen by rememberSaveable { mutableStateOf(false) }

    val urlValid = url.trim().startsWith("https://") || url.trim().startsWith("http://")
    val valid = id.isNotBlank() && urlValid
    val dirty = id != (current?.id ?: "") ||
        name != (current?.name ?: "") ||
        url != (current?.baseUrl ?: "") ||
        model != (current?.model ?: "") ||
        key != (current?.apiKey ?: "") ||
        openAiAuth != (current?.requiresOpenAiAuth ?: false)
    val httpWarning = urlValid && url.trim().startsWith("http://")

    val attemptSave = {
        saveAttempted = true
        if (valid && !busy) {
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
        }
        Unit
    }
    val exitOrDiscard = {
        if (dirty) discardConfirmOpen = true else onBack()
        Unit
    }

    BackHandler { exitOrDiscard() }

    val idFocus = remember { FocusRequester() }
    val nameFocus = remember { FocusRequester() }
    val urlFocus = remember { FocusRequester() }
    val modelFocus = remember { FocusRequester() }
    val keyFocus = remember { FocusRequester() }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OcTopBar(
            title = stringResource(R.string.oc_provider_title),
            subtitle = stringResource(R.string.oc_provider_subtitle),
            onBack = exitOrDiscard,
        )
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = OCSpace.xl),
        ) {
            Spacer(Modifier.height(OCSpace.md))
            Text(
                stringResource(R.string.oc_provider_intro),
                style = OCType.bodySmall,
                color = c.textMuted,
            )
            Spacer(Modifier.height(OCSpace.xl))
            val idError = saveAttempted && id.isBlank()
            OcTextField(
                value = id,
                onValueChange = { id = it },
                label = stringResource(R.string.oc_provider_field_id),
                isError = idError,
                supportingText = if (idError) stringResource(R.string.oc_provider_required) else null,
                imeAction = ImeAction.Next,
                onImeAction = { nameFocus.requestFocus() },
                modifier = Modifier.focusRequester(idFocus),
            )
            Spacer(Modifier.height(OCSpace.md))
            OcTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.oc_provider_field_name),
                imeAction = ImeAction.Next,
                onImeAction = { urlFocus.requestFocus() },
                modifier = Modifier.focusRequester(nameFocus),
            )
            Spacer(Modifier.height(OCSpace.md))
            val urlError = (saveAttempted && url.isBlank()) || (url.isNotBlank() && !urlValid)
            OcTextField(
                value = url,
                onValueChange = { url = it },
                label = stringResource(R.string.oc_provider_field_url),
                isError = urlError,
                supportingText = when {
                    urlError -> stringResource(R.string.oc_provider_url_error)
                    httpWarning -> stringResource(R.string.oc_provider_http_warning)
                    else -> null
                },
                imeAction = ImeAction.Next,
                onImeAction = { modelFocus.requestFocus() },
                modifier = Modifier.focusRequester(urlFocus),
            )
            Spacer(Modifier.height(OCSpace.md))
            OcTextField(
                value = model,
                onValueChange = { model = it },
                label = stringResource(R.string.oc_provider_field_model),
                imeAction = ImeAction.Next,
                onImeAction = { keyFocus.requestFocus() },
                modifier = Modifier.focusRequester(modelFocus),
            )
            Spacer(Modifier.height(OCSpace.md))
            OcTextField(
                value = key,
                onValueChange = { key = it },
                label = stringResource(R.string.oc_provider_field_key),
                singleLine = true,
                visualTransformation = if (showKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                imeAction = ImeAction.Done,
                onImeAction = attemptSave,
                trailing = {
                    IconButton(
                        onClick = { showKey = !showKey },
                        modifier = Modifier.size(OCSize.iconButton),
                    ) {
                        Icon(
                            if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = stringResource(
                                if (showKey) R.string.oc_provider_hide_key else R.string.oc_provider_show_key,
                            ),
                            tint = c.textMuted,
                        )
                    }
                },
                modifier = Modifier.focusRequester(keyFocus),
            )
            Spacer(Modifier.height(OCSpace.sm))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(OCRadius.md))
                    .background(c.surfaceElevated)
                    .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.md))
                    .heightIn(min = OCSize.touch)
                    .toggleable(
                        value = openAiAuth,
                        role = Role.Switch,
                        onValueChange = { openAiAuth = it },
                    )
                    .padding(horizontal = OCSpace.md, vertical = OCSpace.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Switch(checked = openAiAuth, onCheckedChange = null)
                Spacer(Modifier.width(OCSpace.md))
                Text(
                    stringResource(R.string.oc_provider_openai_auth),
                    style = OCType.bodySmall,
                    color = c.text,
                    modifier = Modifier.weight(1f),
                )
            }
            if (httpWarning) {
                Spacer(Modifier.height(OCSpace.sm))
                StatusPill(
                    text = stringResource(R.string.oc_provider_http_warning),
                    tone = OcStatusTone.Warn,
                )
            }
            Spacer(Modifier.height(OCSpace.xl))
        }
        PrimaryButton(
            text = if (busy) {
                stringResource(R.string.oc_provider_applying)
            } else {
                stringResource(R.string.oc_provider_save)
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl),
            color = c.green,
            contentColor = c.onAccent,
            enabled = !busy && valid,
            onClick = attemptSave,
        )
        Spacer(Modifier.height(OCSpace.sm))
        PrimaryButton(
            text = stringResource(R.string.oc_provider_remove),
            modifier = Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl),
            color = c.surfaceHigh,
            contentColor = c.text,
            enabled = !busy && current != null,
            onClick = { removeConfirmOpen = true },
        )
        Spacer(Modifier.height(OCSpace.lg))
    }

    if (removeConfirmOpen) {
        ConfirmDialog(
            title = stringResource(R.string.oc_provider_remove_confirm_title),
            message = stringResource(R.string.oc_provider_remove_confirm_message),
            confirmLabel = stringResource(R.string.oc_provider_remove_confirm),
            dismissLabel = stringResource(R.string.oc_action_cancel),
            destructive = true,
            onConfirm = {
                removeConfirmOpen = false
                onClear()
            },
            onDismiss = { removeConfirmOpen = false },
        )
    }
    if (discardConfirmOpen) {
        ConfirmDialog(
            title = stringResource(R.string.oc_provider_discard_title),
            message = stringResource(R.string.oc_provider_discard_message),
            confirmLabel = stringResource(R.string.oc_provider_discard_confirm),
            dismissLabel = stringResource(R.string.oc_action_cancel),
            destructive = true,
            onConfirm = {
                discardConfirmOpen = false
                onBack()
            },
            onDismiss = { discardConfirmOpen = false },
        )
    }
}

// ---------------------------------------------------------------- Previews

private const val PROVIDER_PREVIEW_LIGHT_BG = 0xFFF7F6FA
private const val PROVIDER_PREVIEW_DARK_BG = 0xFF0A0910

@Preview(name = "Provider · Light (form preenchido)", showBackground = true, backgroundColor = PROVIDER_PREVIEW_LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun ProviderScreenLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        ProviderScreen(
            current = ProviderConfig(
                id = "meu-gateway",
                name = "Meu gateway",
                baseUrl = "https://gateway.local/v1",
                model = "gpt-5-codex",
                apiKey = "sk-local-000",
                requiresOpenAiAuth = false,
            ),
            busy = false,
            onSave = {},
            onClear = {},
            onBack = {},
        )
    }
}

@Preview(name = "Provider · Dark (erro de validação)", showBackground = true, backgroundColor = PROVIDER_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ProviderScreenDarkErrorPreview() {
    OpenCodexTheme(darkTheme = true) {
        // Base URL sem esquema → urlError (suporte + borda de erro) + intro.
        ProviderScreen(
            current = ProviderConfig(
                id = "meu-gateway",
                name = "Meu gateway",
                baseUrl = "gateway.local/v1",
                model = "gpt-5-codex",
                apiKey = "",
                requiresOpenAiAuth = true,
            ),
            busy = false,
            onSave = {},
            onClear = {},
            onBack = {},
        )
    }
}
