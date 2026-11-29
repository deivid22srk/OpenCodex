package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import app.opencodex.R
import app.opencodex.data.ProviderConfig
import app.opencodex.ui.components.OcBackButton
import app.opencodex.ui.components.OcSectionCard
import app.opencodex.ui.components.OcTextField
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/**
 * Provedor externo compatível com a Responses API. Formulário em cartões,
 * validação inline (URL http/https), estado de "aplicando" e ação destrutiva
 * separada. A chave nunca é exibida em texto puro e nunca vai para o log.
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
    var id by remember { mutableStateOf(current?.id ?: "") }
    var name by remember { mutableStateOf(current?.name ?: "") }
    var url by remember { mutableStateOf(current?.baseUrl ?: "") }
    var model by remember { mutableStateOf(current?.model ?: "") }
    var key by remember { mutableStateOf(current?.apiKey ?: "") }
    var openAiAuth by remember { mutableStateOf(current?.requiresOpenAiAuth ?: false) }
    var showKey by remember { mutableStateOf(false) }

    val urlValid = url.isBlank() || url.startsWith("http://") || url.startsWith("https://")
    val valid = id.isNotBlank() && url.startsWith("http")

    Column(Modifier.fillMaxSize().background(c.bg)) {
        OcTopBar(
            title = stringResource(R.string.oc_provider_title),
            subtitle = stringResource(R.string.oc_provider_subtitle),
            navigationIcon = { OcBackButton(onClick = onBack) },
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = OCSpace.lg),
        ) {
            Spacer(Modifier.height(OCSpace.xs))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(OCRadius.md))
                    .background(c.purple.copy(alpha = 0.10f))
                    .padding(OCSpace.md),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    tint = c.purple,
                    modifier = Modifier.size(OCSize.iconInline),
                )
                Spacer(Modifier.width(OCSpace.sm))
                Text(
                    stringResource(R.string.oc_provider_intro),
                    style = OCType.bodySmall,
                    color = c.textMuted,
                )
            }
            Spacer(Modifier.height(OCSpace.lg))

            OcSectionCard(title = stringResource(R.string.oc_provider_section_identity)) {
                OcTextField(
                    value = id,
                    onValueChange = { id = it },
                    label = stringResource(R.string.oc_provider_field_id),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(OCSpace.md))
                OcTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.oc_provider_field_name),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(OCSpace.lg))

            OcSectionCard(title = stringResource(R.string.oc_provider_section_connection)) {
                OcTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = stringResource(R.string.oc_provider_field_url),
                    singleLine = true,
                    isError = !urlValid,
                    supportingText = if (!urlValid) {
                        stringResource(R.string.oc_provider_url_error)
                    } else {
                        null
                    },
                    keyboardType = KeyboardType.Uri,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(OCSpace.md))
                OcTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = stringResource(R.string.oc_provider_field_model),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(OCSpace.md))
                OcTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = stringResource(R.string.oc_provider_field_key),
                    singleLine = true,
                    visualTransformation = if (showKey) {
                        androidx.compose.ui.text.input.VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailing = {
                        Text(
                            stringResource(
                                if (showKey) R.string.oc_provider_hide_key else R.string.oc_provider_show_key,
                            ),
                            style = OCType.labelSmall,
                            color = c.purple,
                            modifier = Modifier
                                .heightIn(min = OCSize.touch)
                                .clip(RoundedCornerShape(OCRadius.sm))
                                .clickable { showKey = !showKey }
                                .padding(horizontal = OCSpace.sm),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(OCSpace.sm))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = OCSize.touch),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Switch(
                        checked = openAiAuth,
                        onCheckedChange = { openAiAuth = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                            checkedTrackColor = c.purple,
                            uncheckedThumbColor = c.textMuted,
                            uncheckedTrackColor = c.surfaceHigh,
                            uncheckedBorderColor = c.stroke,
                        ),
                    )
                    Spacer(Modifier.width(OCSpace.md))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.oc_provider_openai_auth),
                            style = OCType.titleSmall,
                            color = c.text,
                        )
                        Text(
                            stringResource(R.string.oc_provider_openai_auth_detail),
                            style = OCType.labelSmall,
                            color = c.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(OCSpace.xl))
        }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OCSpace.lg)
                .padding(bottom = OCSpace.lg),
            verticalArrangement = Arrangement.spacedBy(OCSpace.sm),
        ) {
            PrimaryButton(
                text = if (busy) {
                    stringResource(R.string.oc_provider_applying)
                } else {
                    stringResource(R.string.oc_provider_save)
                },
                modifier = Modifier.fillMaxWidth(),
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
            PrimaryButton(
                text = stringResource(R.string.oc_provider_remove),
                modifier = Modifier.fillMaxWidth(),
                color = c.surfaceHigh,
                contentColor = c.red,
                enabled = !busy && current != null,
                onClick = onClear,
            )
        }
    }
}
