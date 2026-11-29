package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.opencodex.R
import app.opencodex.data.DiffInfo
import app.opencodex.features.FeatureProtocol
import app.opencodex.features.FeatureViewModel
import app.opencodex.ui.components.AgentTopBar
import app.opencodex.ui.components.DiffCard
import app.opencodex.ui.components.PanelTab
import app.opencodex.ui.components.SectionHeader
import app.opencodex.ui.components.SmallPill
import app.opencodex.ui.theme.OC

/** Settings/status surface for the parity features, implemented with existing components. */
@Composable
fun FeaturePanelScreen(
    feature: FeatureViewModel,
    threadId: String?,
    onBack: () -> Unit,
    onOpenThread: (String) -> Unit,
) {
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.oc_panel_tab_model),
        stringResource(R.string.oc_panel_tab_security),
        stringResource(R.string.oc_panel_tab_threads),
        stringResource(R.string.oc_panel_tab_files),
        stringResource(R.string.oc_panel_tab_status),
    )

    Box(Modifier.fillMaxSize().background(OC.Bg)) {
        Column(Modifier.fillMaxSize()) {
            AgentTopBar(
                title = stringResource(R.string.oc_panel_title),
                subtitle = stringResource(R.string.oc_panel_subtitle),
                color = OC.Purple,
                onBack = onBack,
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tabs.forEachIndexed { index, label ->
                    Text(
                        label,
                        modifier = Modifier
                            .background(
                                if (index == tab) OC.Purple else OC.SurfaceHigh,
                                RoundedCornerShape(12.dp),
                            )
                            .clickable { tab = index }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        style = app.opencodex.ui.theme.Typography.labelSmall,
                        color = if (index == tab) OC.Bg else OC.TextMuted,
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
                        4 -> StatusTab(feature, threadId)
                    }
                }
            }

            val message by feature.message.collectAsStateWithLifecycle()
            if (message.isNotBlank()) {
                Text(
                    message,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .background(OC.SurfaceHigh, RoundedCornerShape(12.dp))
                        .clickable { feature.clearMessage() }
                        .padding(12.dp),
                    style = app.opencodex.ui.theme.Typography.labelSmall,
                    color = OC.Text,
                )
            }
        }
    }
}

@Composable
private fun ModelsTab(feature: FeatureViewModel) {
    val models by feature.models.collectAsStateWithLifecycle()
    val selected by feature.model.collectAsStateWithLifecycle()
    val effort by feature.effort.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()

    SectionHeader(stringResource(R.string.oc_panel_models_header), stringResource(R.string.oc_action_refresh), feature::refreshAsync)
    disabled[FeatureProtocol.MODEL_LIST]?.let { Warning(it) }
    models.forEach { model ->
        val active = model.id == selected
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .background(if (active) OC.SurfaceHigh else OC.Surface, RoundedCornerShape(14.dp))
                .clickable { feature.selectModel(model.id) }
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(model.displayName, style = app.opencodex.ui.theme.Typography.labelLarge, color = OC.Text)
                Spacer(Modifier.weight(1f))
                if (active) SmallPill(stringResource(R.string.oc_panel_active), OC.Green)
                if (model.isDefault) SmallPill(stringResource(R.string.oc_panel_default), OC.Purple)
            }
            Text(model.id, style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextMuted)
            if (active && model.efforts.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    model.efforts.forEach { option ->
                        Text(
                            option,
                            modifier = Modifier
                                .background(if (option == effort) OC.Purple else OC.SurfaceHigh, RoundedCornerShape(10.dp))
                                .clickable { feature.selectEffort(option) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            style = app.opencodex.ui.theme.Typography.labelSmall,
                            color = if (option == effort) OC.Bg else OC.TextMuted,
                        )
                    }
                }
            }
        }
    }
    Text(
        stringResource(R.string.oc_panel_models_footer),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = app.opencodex.ui.theme.Typography.labelSmall,
        color = OC.TextFaint,
    )
}

@Composable
private fun SecurityTab(feature: FeatureViewModel) {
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
    Spacer(Modifier.height(8.dp))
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
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        style = app.opencodex.ui.theme.Typography.labelSmall,
        color = OC.TextFaint,
    )
}

@Composable
private fun OptionRow(label: String, detail: String, active: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 3.dp)
            .background(if (active) OC.SurfaceHigh else OC.Surface, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = app.opencodex.ui.theme.Typography.labelLarge, color = OC.Text)
            Spacer(Modifier.weight(1f))
            if (active) SmallPill(stringResource(R.string.oc_panel_active), OC.Green)
        }
        Text(detail, style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextMuted)
    }
}

@Composable
private fun ThreadsTab(feature: FeatureViewModel, onOpenThread: (String) -> Unit) {
    val threads by feature.threads.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var confirmingDelete by remember { mutableStateOf<String?>(null) }
    val disabled by feature.disabled.collectAsStateWithLifecycle()

    SectionHeader(stringResource(R.string.oc_panel_threads_header), stringResource(R.string.oc_action_refresh), feature::refreshThreadsAsync)
    disabled["thread/list"]?.let { Warning(it) }
    threads.forEach { thread ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .background(OC.SurfaceHigh, RoundedCornerShape(14.dp))
                .padding(12.dp),
        ) {
            Text(
                thread.name ?: thread.preview ?: thread.id.take(12),
                style = app.opencodex.ui.theme.Typography.labelLarge,
                color = OC.Text,
            )
            Text(thread.id, style = app.opencodex.ui.theme.Typography.labelSmall, color = OC.TextFaint)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RowAction(stringResource(R.string.oc_panel_thread_open)) { onOpenThread(thread.id) }
                RowAction(stringResource(R.string.oc_panel_thread_rename)) { renaming = thread.id; name = thread.name.orEmpty() }
                RowAction(stringResource(R.string.oc_panel_thread_archive)) { feature.archiveThread(thread.id) }
                RowAction(stringResource(R.string.oc_panel_thread_fork)) { feature.runCommand(app.opencodex.features.FeatureCommandId.FORK, thread.id) }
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
                    } else confirmingDelete = thread.id
                }
            }
            if (renaming == thread.id) {
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(OC.Surface, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    textStyle = app.opencodex.ui.theme.Typography.bodyMedium.copy(color = OC.Text),
                )
                RowAction(stringResource(R.string.oc_panel_thread_save_name)) { feature.renameThread(thread.id, name); renaming = null }
            }
        }
    }
    disabled[FeatureProtocol.THREAD_NAME_SET]?.let { Warning(it) }
    disabled[FeatureProtocol.THREAD_DELETE]?.let { Warning(it) }
}

@Composable
private fun FilesTab(feature: FeatureViewModel) {
    var query by remember { mutableStateOf("") }
    val matches by feature.matches.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()

    SectionHeader(stringResource(R.string.oc_panel_files_header), stringResource(R.string.oc_action_search)) { feature.searchFiles(query) }
    Text(
        stringResource(R.string.oc_panel_files_hint),
        modifier = Modifier.padding(horizontal = 16.dp),
        style = app.opencodex.ui.theme.Typography.labelSmall,
        color = OC.TextFaint,
    )
    BasicTextField(
        value = query,
        onValueChange = { query = it; if (it.isNotBlank()) feature.searchFiles(it) else feature.clearSearch() },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .background(OC.SurfaceHigh, RoundedCornerShape(12.dp))
            .padding(12.dp),
        textStyle = app.opencodex.ui.theme.Typography.bodyMedium.copy(color = OC.Text),
    )
    disabled[FeatureProtocol.FUZZY_FILE_SEARCH]?.let { Warning(it) }
    matches.forEach { match ->
        Text(
            "${match.fileName} · ${match.path}",
            modifier = Modifier
                .fillMaxWidth()
                .clickable { feature.pickFile(match.path) }
                .padding(horizontal = 16.dp, vertical = 7.dp),
            style = app.opencodex.ui.theme.Typography.labelSmall,
            color = OC.Text,
        )
    }
}

@Composable
private fun StatusTab(feature: FeatureViewModel, threadId: String?) {
    val status by feature.status.collectAsStateWithLifecycle()
    val diffs by feature.diffs.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()

    SectionHeader(stringResource(R.string.oc_panel_status_header), stringResource(R.string.oc_action_refresh), feature::refreshAsync)
    Text(
        status.ifBlank { stringResource(R.string.oc_panel_status_empty) },
        modifier = Modifier.padding(horizontal = 16.dp),
        style = app.opencodex.ui.theme.Typography.bodySmall,
        color = OC.Text,
    )
    disabled[FeatureProtocol.RATE_LIMITS_READ]?.let { Warning(it) }
    Spacer(Modifier.height(12.dp))
    SectionHeader(stringResource(R.string.oc_panel_diffs_header), stringResource(R.string.oc_panel_reload), {
        threadId?.let { feature.runCommand(app.opencodex.features.FeatureCommandId.DIFF, it) }
    })
    disabled[FeatureProtocol.THREAD_TURNS_LIST]?.let { Warning(it) }
    diffs.map { entry ->
        val added = entry.patch.lineSequence().count { it.startsWith("+") && !it.startsWith("+++") }
        val removed = entry.patch.lineSequence().count { it.startsWith("-") && !it.startsWith("---") }
        DiffCard(DiffInfo(entry.path, entry.patch, added, removed))
    }
}

@Composable
private fun RowAction(label: String, onClick: () -> Unit) {
    Text(
        label,
        modifier = Modifier
            .background(OC.Surface, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        style = app.opencodex.ui.theme.Typography.labelSmall,
        color = OC.Purple,
    )
}

@Composable
private fun Warning(text: String) {
    Text(
        stringResource(R.string.oc_panel_warning, text),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .background(OC.SurfaceHigh, RoundedCornerShape(10.dp))
            .padding(10.dp),
        style = app.opencodex.ui.theme.Typography.labelSmall,
        color = OC.Amber,
    )
}

/**
 * Dispatcher público das abas: permite que o shell [FeaturePanelSheet]
 * (MainActivity) reutilize o conteúdo atual das abas até o redesign do 1-c.
 * Não altera [FeaturePanelScreen].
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
