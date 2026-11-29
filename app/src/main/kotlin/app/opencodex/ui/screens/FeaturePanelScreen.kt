package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.opencodex.R
import app.opencodex.data.DiffInfo
import app.opencodex.features.FeatureProtocol
import app.opencodex.features.FeatureViewModel
import app.opencodex.ui.components.DiffCard
import app.opencodex.ui.components.OcBackButton
import app.opencodex.ui.components.OcChip
import app.opencodex.ui.components.OcTextField
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.components.PanelTab
import app.opencodex.ui.components.SectionHeader
import app.opencodex.ui.components.SmallPill
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType

/** Texto/ícone legível sobre o acento (roxo): branco no claro, `bg` no escuro. */
@Composable
private fun onAccentColor(c: OCColors) = if (c.isDark) c.bg else androidx.compose.ui.graphics.Color.White

/**
 * Superfície de ajustes/status das funcionalidades de paridade. Continua
 * disponível como tela cheia, mas o caminho principal é o
 * [app.opencodex.ui.components.FeaturePanelSheet]; ambos compartilham as
 * mesmas abas via [FeaturePanelTabContent]. Todas as cores vêm do tema.
 */
@Composable
fun FeaturePanelScreen(
    feature: FeatureViewModel,
    threadId: String?,
    onBack: () -> Unit,
    onOpenThread: (String) -> Unit,
) {
    val c = OCColors.current
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.oc_panel_tab_model),
        stringResource(R.string.oc_panel_tab_security),
        stringResource(R.string.oc_panel_tab_threads),
        stringResource(R.string.oc_panel_tab_files),
        stringResource(R.string.oc_panel_tab_status),
    )

    Column(Modifier.fillMaxSize().background(c.bg)) {
        OcTopBar(
            title = stringResource(R.string.oc_panel_title),
            subtitle = stringResource(R.string.oc_panel_subtitle),
            navigationIcon = { OcBackButton(onClick = onBack) },
        )
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs),
            horizontalArrangement = Arrangement.spacedBy(OCSpace.sm),
        ) {
            tabs.forEachIndexed { index, label ->
                OcChip(
                    label = label,
                    selected = index == tab,
                    onClick = { tab = index },
                )
            }
        }

        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item {
                when (tab) {
                    0 -> ModelsTab(feature)
                    1 -> SecurityTab(feature)
                    2 -> ThreadsTab(feature, onOpenThread)
                    3 -> FilesTab(feature)
                    else -> StatusTab(feature, threadId)
                }
            }
        }

        val message by feature.message.collectAsStateWithLifecycle()
        if (message.isNotBlank()) {
            Text(
                message,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm)
                    .clip(RoundedCornerShape(OCRadius.md))
                    .background(c.surfaceHigh)
                    .clickable(role = Role.Button) { feature.clearMessage() }
                    .padding(OCSpace.md),
                style = OCType.labelSmall,
                color = c.text,
            )
        }
    }
}

@Composable
private fun ModelsTab(feature: FeatureViewModel) {
    val c = OCColors.current
    val models by feature.models.collectAsStateWithLifecycle()
    val selected by feature.model.collectAsStateWithLifecycle()
    val effort by feature.effort.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()

    SectionHeader(
        stringResource(R.string.oc_panel_models_header),
        stringResource(R.string.oc_action_refresh),
        feature::refreshAsync,
    )
    disabled[FeatureProtocol.MODEL_LIST]?.let { Warning(it) }
    models.forEach { model ->
        val active = model.id == selected
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs)
                .clip(RoundedCornerShape(OCRadius.lg))
                .background(if (active) c.surfaceHigh else c.surface)
                .clickable(role = Role.Button) { feature.selectModel(model.id) }
                .padding(OCSpace.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(model.displayName, style = OCType.titleSmall, color = c.text)
                Spacer(Modifier.weight(1f))
                if (active) SmallPill(stringResource(R.string.oc_panel_active), c.green)
                if (model.isDefault) SmallPill(stringResource(R.string.oc_panel_default), c.purple)
            }
            Text(
                model.id,
                style = OCType.labelSmall,
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (active && model.efforts.isNotEmpty()) {
                Spacer(Modifier.height(OCSpace.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(OCSpace.sm)) {
                    model.efforts.forEach { option ->
                        val on = option == effort
                        Text(
                            option,
                            modifier = Modifier
                                .heightIn(min = OCSize.touch)
                                .clip(RoundedCornerShape(OCRadius.sm))
                                .background(if (on) c.purple else c.surfaceHigh)
                                .clickable(role = Role.RadioButton) { feature.selectEffort(option) }
                                .padding(horizontal = OCSpace.md, vertical = OCSpace.md),
                            style = OCType.labelSmall,
                            color = if (on) onAccentColor(c) else c.textMuted,
                        )
                    }
                }
            }
        }
    }
    Text(
        stringResource(R.string.oc_panel_models_footer),
        modifier = Modifier.padding(horizontal = OCSpace.lg, vertical = OCSpace.sm),
        style = OCType.labelSmall,
        color = c.textFaint,
    )
}

@Composable
private fun SecurityTab(feature: FeatureViewModel) {
    val c = OCColors.current
    val approval by feature.approval.collectAsStateWithLifecycle()
    val sandbox by feature.sandbox.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()

    SectionHeader(stringResource(R.string.oc_panel_approval_header))
    FeatureProtocol.APPROVAL_POLICIES.forEach { option ->
        OptionRow(
            label = option,
            detail = if (option == "on-request") {
                stringResource(R.string.oc_panel_approval_on_request_detail)
            } else {
                stringResource(R.string.oc_panel_approval_never_detail)
            },
            active = approval == option,
        ) { feature.setApproval(option) }
    }
    Spacer(Modifier.height(OCSpace.sm))
    SectionHeader(stringResource(R.string.oc_panel_sandbox_header))
    FeatureProtocol.SANDBOX_MODES.forEach { option ->
        OptionRow(
            label = option,
            detail = when (option) {
                "danger-full-access" -> stringResource(R.string.oc_panel_sandbox_full_access_detail)
                else -> stringResource(R.string.oc_panel_sandbox_other_detail)
            },
            active = sandbox == option,
        ) { feature.setSandbox(option) }
    }
    FeatureProtocol.riskWarning(approval, sandbox)?.let { Warning(it) }
    disabled[FeatureProtocol.CONFIG_BATCH_WRITE]?.let { Warning(it) }
    Text(
        stringResource(R.string.oc_panel_security_footer),
        modifier = Modifier.padding(horizontal = OCSpace.lg, vertical = OCSpace.md),
        style = OCType.labelSmall,
        color = c.textFaint,
    )
}

@Composable
private fun OptionRow(label: String, detail: String, active: Boolean, onClick: () -> Unit) {
    val c = OCColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xxs)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(if (active) c.surfaceHigh else c.surface)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(OCSpace.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = OCType.titleSmall, color = c.text)
            Spacer(Modifier.weight(1f))
            if (active) SmallPill(stringResource(R.string.oc_panel_active), c.green)
        }
        Text(detail, style = OCType.labelSmall, color = c.textMuted)
    }
}

@Composable
private fun ThreadsTab(feature: FeatureViewModel, onOpenThread: (String) -> Unit) {
    val c = OCColors.current
    val threads by feature.threads.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var confirmingDelete by remember { mutableStateOf<String?>(null) }
    val disabled by feature.disabled.collectAsStateWithLifecycle()

    SectionHeader(
        stringResource(R.string.oc_panel_threads_header),
        stringResource(R.string.oc_action_refresh),
        feature::refreshThreadsAsync,
    )
    disabled["thread/list"]?.let { Warning(it) }
    threads.forEach { thread ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs)
                .clip(RoundedCornerShape(OCRadius.lg))
                .background(c.surface)
                .padding(OCSpace.md),
        ) {
            Text(
                thread.name ?: thread.preview ?: thread.id.take(12),
                style = OCType.titleSmall,
                color = c.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                thread.id,
                style = OCType.labelSmall,
                color = c.textFaint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(OCSpace.sm),
            ) {
                RowAction(stringResource(R.string.oc_panel_thread_open)) { onOpenThread(thread.id) }
                RowAction(stringResource(R.string.oc_panel_thread_rename)) {
                    renaming = thread.id
                    name = thread.name.orEmpty()
                }
                RowAction(stringResource(R.string.oc_panel_thread_archive)) { feature.archiveThread(thread.id) }
                RowAction(stringResource(R.string.oc_panel_thread_fork)) {
                    feature.runCommand(app.opencodex.features.FeatureCommandId.FORK, thread.id)
                }
                RowAction(
                    if (confirmingDelete == thread.id) {
                        stringResource(R.string.oc_panel_thread_delete_confirm)
                    } else {
                        stringResource(R.string.oc_panel_thread_delete)
                    },
                ) {
                    if (confirmingDelete == thread.id) {
                        feature.deleteThread(thread.id)
                        confirmingDelete = null
                    } else {
                        confirmingDelete = thread.id
                    }
                }
            }
            if (renaming == thread.id) {
                Spacer(Modifier.height(OCSpace.sm))
                OcTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.oc_panel_thread_rename),
                    modifier = Modifier.fillMaxWidth(),
                )
                RowAction(stringResource(R.string.oc_panel_thread_save_name)) {
                    feature.renameThread(thread.id, name)
                    renaming = null
                }
            }
        }
    }
    disabled[FeatureProtocol.THREAD_NAME_SET]?.let { Warning(it) }
    disabled[FeatureProtocol.THREAD_DELETE]?.let { Warning(it) }
}

@Composable
private fun FilesTab(feature: FeatureViewModel) {
    val c = OCColors.current
    var query by remember { mutableStateOf("") }
    val matches by feature.matches.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()

    SectionHeader(
        stringResource(R.string.oc_panel_files_header),
        stringResource(R.string.oc_action_search),
    ) { feature.searchFiles(query) }
    Text(
        stringResource(R.string.oc_panel_files_hint),
        modifier = Modifier.padding(horizontal = OCSpace.lg),
        style = OCType.labelSmall,
        color = c.textFaint,
    )
    OcTextField(
        value = query,
        onValueChange = {
            query = it
            if (it.isNotBlank()) feature.searchFiles(it) else feature.clearSearch()
        },
        placeholder = stringResource(R.string.oc_files_search),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm),
    )
    disabled[FeatureProtocol.FUZZY_FILE_SEARCH]?.let { Warning(it) }
    matches.forEach { match ->
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = OCSize.row)
                .clickable(role = Role.Button) { feature.pickFile(match.path) }
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm),
        ) {
            Text(match.fileName, style = OCType.bodySmall, color = c.text, maxLines = 1)
            Text(
                match.path,
                style = OCType.labelSmall,
                color = c.textFaint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatusTab(feature: FeatureViewModel, threadId: String?) {
    val c = OCColors.current
    val status by feature.status.collectAsStateWithLifecycle()
    val diffs by feature.diffs.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()

    SectionHeader(
        stringResource(R.string.oc_panel_status_header),
        stringResource(R.string.oc_action_refresh),
        feature::refreshAsync,
    )
    Text(
        status.ifBlank { stringResource(R.string.oc_panel_status_empty) },
        modifier = Modifier.padding(horizontal = OCSpace.lg),
        style = OCType.bodySmall,
        color = c.text,
    )
    disabled[FeatureProtocol.RATE_LIMITS_READ]?.let { Warning(it) }
    Spacer(Modifier.height(OCSpace.md))
    SectionHeader(stringResource(R.string.oc_panel_diffs_header), stringResource(R.string.oc_panel_reload), {
        threadId?.let { feature.runCommand(app.opencodex.features.FeatureCommandId.DIFF, it) }
    })
    disabled[FeatureProtocol.THREAD_TURNS_LIST]?.let { Warning(it) }
    diffs.forEach { entry ->
        val added = entry.patch.lineSequence().count { it.startsWith("+") && !it.startsWith("+++") }
        val removed = entry.patch.lineSequence().count { it.startsWith("-") && !it.startsWith("---") }
        DiffCard(DiffInfo(entry.path, entry.patch, added, removed))
    }
}

@Composable
private fun RowAction(label: String, onClick: () -> Unit) {    val c = OCColors.current
    Text(
        label,
        modifier = Modifier
            .heightIn(min = OCSize.touch)
            .clip(RoundedCornerShape(OCRadius.sm))
            .background(c.surfaceHigh)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = OCSpace.md, vertical = OCSpace.md),
        style = OCType.labelSmall,
        color = c.purple,
    )
}

@Composable
private fun Warning(text: String) {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs)
            .clip(RoundedCornerShape(OCRadius.sm))
            .background(c.surfaceHigh)
            .padding(OCSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.oc_panel_warning, text),
            style = OCType.labelSmall,
            color = c.amber,
        )
    }
}

/**
 * Dispatcher público das abas: permite que o shell [FeaturePanelSheet]
 * (MainActivity) reutilize o conteúdo atual das abas.
 */
@Composable
fun FeaturePanelTabContent(
    tab: PanelTab,
    feature: FeatureViewModel,
    threadId: String?,
    onOpenThread: (String) -> Unit,
) {
    when (tab) {
        PanelTab.MODELS -> ModelsTab(feature)
        PanelTab.SECURITY -> SecurityTab(feature)
        PanelTab.THREADS -> ThreadsTab(feature, onOpenThread)
        PanelTab.FILES -> FilesTab(feature)
        PanelTab.STATUS -> StatusTab(feature, threadId)
    }
}
