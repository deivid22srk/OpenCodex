package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.opencodex.R
import app.opencodex.github.GitHubFlowError
import app.opencodex.github.GitHubFlowState
import app.opencodex.ui.components.OcCard
import app.opencodex.ui.components.OcTextField
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.components.SecondaryButton
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OCWindow

/**
 * Login real com GitHub (PAT ou device flow). Depois de conectado, o agente
 * clona, dá push, cria repositórios e abre PRs — o token é injetado só no
 * ambiente do processo (ver `docs/github/AUTH.md`).
 */
@Composable
fun GitHubScreen(
    account: String?,
    busy: Boolean,
    flow: GitHubFlowState,
    onLoginToken: (String) -> Unit,
    onLoginDevice: () -> Unit,
    onCancelDevice: () -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit,
) {
    val c = OCColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    var token by rememberSaveable { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OcTopBar(
            title = stringResource(R.string.oc_github_title),
            subtitle = null,
            onBack = onBack,
        )
        androidx.compose.foundation.layout.Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = OCWindow.contentMax)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(OCSpace.xl),
                verticalArrangement = Arrangement.spacedBy(OCSpace.md),
            ) {
                Text(
                    stringResource(R.string.oc_github_subtitle),
                    style = OCType.bodyMedium,
                    color = c.textMuted,
                )

                if (account != null) {
                    OcCard {
                        Column {
                            Text(
                                stringResource(R.string.oc_github_connected_as, account),
                                style = OCType.titleSmall,
                                color = c.text,
                            )
                            Spacer(Modifier.height(OCSpace.sm))
                            SecondaryButton(
                                stringResource(R.string.oc_github_logout),
                                enabled = !busy,
                            ) { onLogout() }
                        }
                    }
                } else {
                    // --- PAT (caminho principal: sem segredo embutido) ---
                    OcCard {
                        Column {
                            Text(
                                stringResource(R.string.oc_github_login_with_token),
                                style = OCType.titleSmall,
                                color = c.text,
                            )
                            Spacer(Modifier.height(OCSpace.xs))
                            Text(
                                stringResource(R.string.oc_github_token_hint),
                                style = OCType.caption,
                                color = c.textFaint,
                            )
                            Spacer(Modifier.height(OCSpace.sm))
                            OcTextField(
                                value = token,
                                onValueChange = { token = it },
                                label = stringResource(R.string.oc_github_token_label),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(OCSpace.sm))
                            PrimaryButton(
                                text = stringResource(R.string.oc_github_token_save),
                                enabled = token.isNotBlank() && !busy,
                            ) { onLoginToken(token.trim()) }
                        }
                    }

                    // --- Device flow ---
                    OcCard {
                        Column {
                            Text(
                                stringResource(R.string.oc_github_device_login),
                                style = OCType.titleSmall,
                                color = c.text,
                            )
                            Spacer(Modifier.height(OCSpace.sm))
                            when (val s = flow) {
                                is GitHubFlowState.Waiting -> {
                                    Text(
                                        stringResource(R.string.oc_github_device_code_label, s.verificationUri),
                                        style = OCType.bodySmall,
                                        color = c.textMuted,
                                    )
                                    Spacer(Modifier.height(OCSpace.sm))
                                    Text(
                                        s.userCode,
                                        style = OCType.monoLarge,
                                        color = c.accent,
                                    )
                                    Spacer(Modifier.height(OCSpace.sm))
                                    Row(horizontalArrangement = Arrangement.spacedBy(OCSpace.sm)) {
                                        SecondaryButton(stringResource(R.string.oc_github_device_copy_code)) {
                                            clipboard.setText(AnnotatedString(s.userCode))
                                        }
                                        SecondaryButton(stringResource(R.string.oc_github_device_open_browser)) {
                                            runCatching { uriHandler.openUri(s.verificationUri) }
                                        }
                                    }
                                    Spacer(Modifier.height(OCSpace.xs))
                                    Text(
                                        stringResource(R.string.oc_github_device_waiting),
                                        style = OCType.caption,
                                        color = c.textFaint,
                                    )
                                    Spacer(Modifier.height(OCSpace.sm))
                                    SecondaryButton(stringResource(R.string.oc_github_device_cancel)) { onCancelDevice() }
                                }

                                is GitHubFlowState.Failed -> {
                                    Text(
                                        errorText(s.error),
                                        style = OCType.bodySmall,
                                        color = c.red,
                                    )
                                    Spacer(Modifier.height(OCSpace.sm))
                                    SecondaryButton(
                                        stringResource(R.string.oc_github_device_login),
                                        enabled = !busy,
                                    ) { onLoginDevice() }
                                }

                                else -> {
                                    SecondaryButton(
                                        stringResource(R.string.oc_github_device_login),
                                        enabled = !busy,
                                    ) { onLoginDevice() }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun errorText(error: GitHubFlowError): String = stringResource(
    when (error) {
        GitHubFlowError.MISSING_CLIENT_ID -> R.string.oc_github_error_missing_client_id
        GitHubFlowError.DEVICE_FLOW_DISABLED -> R.string.oc_github_error_device_flow_disabled
        GitHubFlowError.ACCESS_DENIED -> R.string.oc_github_error_access_denied
        GitHubFlowError.EXPIRED_TOKEN -> R.string.oc_github_error_expired_token
        GitHubFlowError.INVALID_CLIENT -> R.string.oc_github_error_invalid_client
        GitHubFlowError.INVALID_DEVICE_CODE -> R.string.oc_github_error_invalid_device_code
        GitHubFlowError.UNSUPPORTED_GRANT -> R.string.oc_github_error_unsupported_grant
        GitHubFlowError.RATE_LIMITED -> R.string.oc_github_error_rate_limited
        GitHubFlowError.UNAUTHORIZED -> R.string.oc_github_error_unauthorized
        GitHubFlowError.FORBIDDEN -> R.string.oc_github_error_forbidden
        GitHubFlowError.NOT_FOUND -> R.string.oc_github_error_not_found
        GitHubFlowError.VALIDATION -> R.string.oc_github_error_validation
        GitHubFlowError.NETWORK -> R.string.oc_github_error_network
        GitHubFlowError.SERVER -> R.string.oc_github_error_server
        GitHubFlowError.INVALID_TOKEN -> R.string.oc_github_error_invalid_token
        GitHubFlowError.UNKNOWN -> R.string.oc_github_error_unknown
    },
)