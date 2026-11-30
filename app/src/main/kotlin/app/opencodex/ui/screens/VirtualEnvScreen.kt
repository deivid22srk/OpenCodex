package app.opencodex.ui.screens

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.opencodex.R
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.components.OcChip
import app.opencodex.ui.components.OcTextField
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.components.SecondaryButton
import app.opencodex.ui.components.StatusPill
import app.opencodex.ui.components.OcStatusTone
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OCWindow
import app.opencodex.ui.theme.OpenCodexTheme
import app.opencodex.virtualenv.model.StagedApp
import app.opencodex.virtualenv.ui.VirtualEnvViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tela do **Ambiente Virtual** (sandbox de apps) no design system do Codex
 * Desktop. Mostra readiness (acessibilidade/captura), o caminho do APK para
 * instalar (staging privado), a lista de apps virtuais com ações
 * iniciar/parar/diagnosticar/remover, e um console com a última saída JSON de
 * uma tool `vm_*`.
 *
 * A lógica vive em [VirtualEnvViewModel] (pacote `virtualenv`); esta tela só
 * apresenta estado e dispara ações — nenhum acesso direto a sistema.
 */
@Composable
fun VirtualEnvScreen(
    vm: VirtualEnvViewModel,
    onBack: () -> Unit,
) {
    val c = OCColors.current
    val apps by vm.apps.collectAsStateWithLifecycle()
    val accessibilityReady by vm.accessibilityReady.collectAsStateWithLifecycle()
    val captureReady by vm.captureReady.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val lastOutput by vm.lastToolOutput.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current

    BackHandler { onBack() }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OcTopBar(
            title = stringResource(R.string.oc_venv_title),
            subtitle = stringResource(R.string.oc_venv_mode_instrumented),
            onBack = onBack,
        )
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = OCWindow.contentMax).fillMaxSize(),
                contentPadding = PaddingValues(
                    start = OCSpace.xl,
                    end = OCSpace.xl,
                    top = OCSpace.sm,
                    bottom = OCSpace.section,
                ),
                verticalArrangement = Arrangement.spacedBy(OCSpace.sm),
            ) {
                item(key = "venv-readiness") {
                    ReadinessCard(
                        accessibilityReady = accessibilityReady,
                        captureReady = captureReady,
                        onOpenAccessibility = { context.startActivity(vm.accessibilitySettingsIntent()) },
                        onRequestCapture = { context.startActivity(vm.createCaptureConsentIntent()) },
                    )
                }
                item(key = "venv-install") {
                    InstallCard(busy = busy, onInstall = { vm.install(it) })
                }
                error?.let { detail ->
                    item(key = "venv-error") { InlineError(detail, onDismiss = vm::clearError) }
                }
                item(key = "venv-apps-header") {
                    SectionLabel(stringResource(R.string.oc_venv_apps_title))
                }
                if (apps.isEmpty()) {
                    item(key = "venv-empty") {
                        EmptyState(
                            title = stringResource(R.string.oc_venv_empty_title),
                            message = stringResource(R.string.oc_venv_empty_message),
                        )
                    }
                } else {
                    items(apps, key = { it.packageName }) { app ->
                        VirtualAppRow(
                            app = app,
                            onLaunch = { vm.launch(app.packageName) },
                            onStop = { vm.stop(app.packageName) },
                            onDiagnose = { vm.diagnose(app.packageName) },
                            onUninstall = { vm.uninstall(app.packageName) },
                        )
                    }
                }
                lastOutput?.let { json ->
                    item(key = "venv-console") {
                        ConsoleCard(json = json)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ pieces

@Composable
private fun ReadinessCard(
    accessibilityReady: Boolean,
    captureReady: Boolean,
    onOpenAccessibility: () -> Unit,
    onRequestCapture: () -> Unit,
) {
    val c = OCColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.lg))
            .background(c.surfaceElevated)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.lg))
            .padding(OCSpace.lg),
    ) {
        Text(
            stringResource(R.string.oc_venv_readiness_title),
            style = OCType.titleSmall,
            color = c.text,
        )
        Spacer(Modifier.height(OCSpace.sm))
        ReadinessRow(
            ok = accessibilityReady,
            label = stringResource(R.string.oc_venv_accessibility),
            actionLabel = stringResource(R.string.oc_venv_enable),
            onAction = onOpenAccessibility,
        )
        Spacer(Modifier.height(OCSpace.xs))
        ReadinessRow(
            ok = captureReady,
            label = stringResource(R.string.oc_venv_capture),
            actionLabel = stringResource(R.string.oc_venv_grant),
            onAction = onRequestCapture,
        )
    }
}

@Composable
private fun ReadinessRow(ok: Boolean, label: String, actionLabel: String, onAction: () -> Unit) {
    val c = OCColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        StatusPill(
            text = if (ok) {
                stringResource(R.string.oc_venv_ready)
            } else {
                stringResource(R.string.oc_venv_missing)
            },
            tone = if (ok) OcStatusTone.Info else OcStatusTone.Warn,
        )
        Spacer(Modifier.width(OCSpace.sm))
        Text(label, style = OCType.bodyMedium, color = c.text, modifier = Modifier.weight(1f))
        if (!ok) {
            SecondaryButton(text = actionLabel, onClick = onAction)
        }
    }
}

@Composable
private fun InstallCard(busy: Boolean, onInstall: (String) -> Unit) {
    val c = OCColors.current
    var path by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    val focus = androidx.compose.runtime.remember { FocusRequester() }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.lg))
            .background(c.surfaceElevated)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.lg))
            .padding(OCSpace.lg),
    ) {
        Text(
            stringResource(R.string.oc_venv_install_title),
            style = OCType.titleSmall,
            color = c.text,
        )
        Spacer(Modifier.height(OCSpace.sm))
        OcTextField(
            value = path,
            onValueChange = { path = it },
            label = stringResource(R.string.oc_venv_install_label),
            placeholder = stringResource(R.string.oc_venv_install_hint),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
        Spacer(Modifier.height(OCSpace.md))
        PrimaryButton(
            text = stringResource(R.string.oc_venv_install_action),
            enabled = path.isNotBlank() && !busy,
            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(OCSize.iconInline)) },
            onClick = { onInstall(path.trim()) },
        )
    }
}

@Composable
private fun VirtualAppRow(
    app: StagedApp,
    onLaunch: () -> Unit,
    onStop: () -> Unit,
    onDiagnose: () -> Unit,
    onUninstall: () -> Unit,
) {
    val c = OCColors.current
    val title = app.label?.takeIf { it.isNotBlank() } ?: app.packageName
    val subtitle = buildString {
        append(app.packageName)
        app.versionName?.let { append(" · v").append(it) }
        if (app.hasSplits) append(" · splits")
        if (app.obbCount > 0) append(" · ${app.obbCount} OBB")
    }
    val time = if (app.stagedAtMs > 0) {
        runCatching {
            SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(app.stagedAtMs))
        }.getOrDefault("")
    } else ""
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.lg))
            .background(c.surfaceElevated)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.lg))
            .padding(OCSpace.lg),
    ) {
        Text(title, style = OCType.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = OCType.labelSmall, color = c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(OCSpace.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(OCSpace.xs), verticalAlignment = Alignment.CenterVertically) {
            if (app.installedOnDevice) {
                StatusPill(text = stringResource(R.string.oc_venv_installed), tone = OcStatusTone.Info)
            } else {
                StatusPill(text = stringResource(R.string.oc_venv_staged_only), tone = OcStatusTone.Warn)
            }
            if (time.isNotEmpty()) {
                Text(time, style = OCType.caption, color = c.textFaint)
            }
        }
        Spacer(Modifier.height(OCSpace.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(OCSpace.xs), verticalAlignment = Alignment.CenterVertically) {
            RowAction(icon = Icons.Default.PlayArrow, label = stringResource(R.string.oc_venv_launch), onClick = onLaunch)
            RowAction(icon = Icons.Default.Stop, label = stringResource(R.string.oc_venv_stop), onClick = onStop)
            RowAction(icon = Icons.Default.BugReport, label = stringResource(R.string.oc_venv_diagnose), onClick = onDiagnose)
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onUninstall,
                modifier = Modifier.size(OCSize.touch),
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.oc_venv_uninstall),
                    tint = c.red,
                )
            }
        }
    }
}

@Composable
private fun RowAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = OCColors.current
    Row(
        Modifier
            .heightIn(min = OCSize.touch)
            .clip(RoundedCornerShape(OCRadius.pill))
            .background(c.surfaceHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = OCSpace.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OCSpace.xs),
    ) {
        Icon(icon, contentDescription = null, tint = c.text, modifier = Modifier.size(OCSize.iconInline))
        Text(label, style = OCType.labelMedium, color = c.text)
    }
}

@Composable
private fun ConsoleCard(json: String) {
    val c = OCColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.lg))
            .background(c.bgSoft)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.lg))
            .padding(OCSpace.lg),
    ) {
        Text(
            stringResource(R.string.oc_venv_console_title),
            style = OCType.labelSmall,
            color = c.textMuted,
        )
        Spacer(Modifier.height(OCSpace.sm))
        Text(
            json,
            style = OCType.monoSmall,
            color = c.text,
            maxLines = 40,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InlineError(detail: String, onDismiss: () -> Unit) {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.dangerTint)
            .border(OCSize.divider, c.red.copy(alpha = 0.22f), RoundedCornerShape(OCRadius.md))
            .padding(OCSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(detail, style = OCType.bodySmall, color = c.text, modifier = Modifier.weight(1f))
        SecondaryButton(text = stringResource(R.string.oc_venv_dismiss), onClick = onDismiss)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = OCType.overline,
        color = OCColors.current.textFaint,
        modifier = Modifier.padding(top = OCSpace.lg, bottom = OCSpace.xs),
    )
}

// ------------------------------------------------------------------ previews

@Preview(name = "Sandbox · Dark", showBackground = true, backgroundColor = 0xFF000000, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun VirtualEnvDarkPreview() {
    // A tela real depende do ViewModel Android; o preview cobre os cards-base.
    OpenCodexTheme(darkTheme = true) {
        Column(Modifier.fillMaxSize().background(OCColors.current.bg).padding(OCSpace.xl)) {
            ReadinessCard(
                accessibilityReady = true,
                captureReady = false,
                onOpenAccessibility = {},
                onRequestCapture = {},
            )
            Spacer(Modifier.height(OCSpace.md))
            OcChip(label = "vm_install_apk", selected = true)
        }
    }
}

@Preview(name = "Sandbox · Light", showBackground = true, backgroundColor = 0xFFFFFFFF, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun VirtualEnvLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        Column(Modifier.fillMaxSize().background(OCColors.current.bg).padding(OCSpace.xl)) {
            ReadinessCard(
                accessibilityReady = false,
                captureReady = false,
                onOpenAccessibility = {},
                onRequestCapture = {},
            )
        }
    }
}