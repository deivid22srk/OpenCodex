package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.opencodex.R
import app.opencodex.data.DiffInfo
import app.opencodex.features.FeatureProtocol
import app.opencodex.features.FeatureViewModel
import app.opencodex.features.FileMatch
import app.opencodex.features.ModelOption
import app.opencodex.features.ThreadOption
import app.opencodex.features.UsageView
import app.opencodex.ui.components.ConfirmDialog
import app.opencodex.ui.components.DiffCard
import app.opencodex.ui.components.OcChip
import app.opencodex.ui.components.OcTextField
import app.opencodex.ui.components.PanelTab
import app.opencodex.ui.components.SkeletonList
import app.opencodex.ui.theme.LocalOCColors
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCLightColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import kotlinx.coroutines.delay

/**
 * Conteúdo das 5 abas do painel de recursos, montado dentro do shell
 * [app.opencodex.ui.components.FeaturePanelSheet] (o dono do estado da aba é o
 * host, salvo com `rememberSaveable`). Cada aba é um [LazyColumn] com itens
 * reais (keys) e estados loading (skeleton) / vazio (texto) / erro (aviso).
 */
@Composable
fun FeaturePanelTabContent(
    tab: PanelTab,
    feature: FeatureViewModel,
    threadId: String?,
    onOpenThread: (String) -> Unit,
    onOpenFilesScreen: () -> Unit = {},
) {
    // O sheet é SEMPRE claro (surfaceSheet idêntico nos dois temas): dentro do
    // painel os componentes leem a paleta clara, garantindo AA sobre o sheet.
    CompositionLocalProvider(LocalOCColors provides OCLightColors) {
        when (tab) {
            PanelTab.MODELS -> ModelsTab(feature)
            PanelTab.SECURITY -> SecurityTab(feature)
            PanelTab.THREADS -> ThreadsTab(feature, onOpenThread)
            PanelTab.FILES -> FilesTab(feature, onOpenFilesScreen)
            PanelTab.STATUS -> StatusTab(feature, threadId)
        }
    }
}

// ---------------------------------------------------------------- Modelos

@Composable
private fun ModelsTab(feature: FeatureViewModel) {
    val c = OCColors.current
    val models by feature.models.collectAsStateWithLifecycle()
    val selected by feature.model.collectAsStateWithLifecycle()
    val effort by feature.effort.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()
    val busy by feature.busy.collectAsStateWithLifecycle()

    LazyColumn(Modifier.fillMaxWidth()) {
        item(key = "models-header") {
            PanelHeader(
                stringResource(R.string.oc_panel_models_header),
                stringResource(R.string.oc_action_refresh),
                feature::refreshAsync,
            )
        }
        disabled[FeatureProtocol.MODEL_LIST]?.let { reason ->
            item(key = "models-disabled") { Warning(reason) }
        }
        when {
            busy && models.isEmpty() -> item(key = "models-loading") { LoadingBlock() }
            models.isEmpty() -> item(key = "models-empty") { MiniEmpty(stringResource(R.string.oc_panel_empty_models)) }
            else -> items(models, key = { it.id }) { model ->
                ModelCard(
                    model = model,
                    active = model.id == selected,
                    effort = effort,
                    onSelect = { feature.selectModel(model.id) },
                    onEffort = { feature.selectEffort(it) },
                )
            }
        }
        item(key = "models-footer") {
            Text(
                stringResource(R.string.oc_panel_models_footer),
                modifier = Modifier.padding(horizontal = OCSpace.xl, vertical = OCSpace.md),
                style = OCType.labelSmall,
                color = c.textFaint,
            )
        }
    }
}

@Composable
private fun ModelCard(
    model: ModelOption,
    active: Boolean,
    effort: String?,
    onSelect: () -> Unit,
    onEffort: (String) -> Unit,
) {
    val c = OCColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.xs)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(if (active) c.surfaceHigh else c.surface)
            .clickable(onClick = onSelect)
            .padding(OCSpace.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    model.displayName,
                    style = OCType.titleSmall,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    model.id,
                    style = OCType.labelSmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (model.isDefault) {
                OcChip(label = stringResource(R.string.oc_panel_default), enabled = false)
                Spacer(Modifier.width(OCSpace.xs))
            }
            // Indicador de seleção: chip + ícone de check (cor + símbolo).
            if (active) {
                OcChip(label = stringResource(R.string.oc_panel_active), selected = true, leadingIcon = Icons.Default.Check)
            }
        }
        if (active && model.efforts.isNotEmpty()) {
            Spacer(Modifier.height(OCSpace.sm))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(OCSpace.xs),
            ) {
                model.efforts.forEach { option ->
                    OcChip(
                        label = option,
                        selected = option == effort,
                        onClick = { onEffort(option) },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Segurança

@Composable
private fun SecurityTab(feature: FeatureViewModel) {
    val c = OCColors.current
    val approval by feature.approval.collectAsStateWithLifecycle()
    val sandbox by feature.sandbox.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()

    LazyColumn(Modifier.fillMaxWidth()) {
        item(key = "sec-approval-header") {
            PanelHeader(stringResource(R.string.oc_panel_approval_header))
        }
        items(FeatureProtocol.APPROVAL_POLICIES, key = { "approval-$it" }) { option ->
            OptionRow(
                label = option,
                detail = if (option == "on-request") {
                    stringResource(R.string.oc_panel_approval_on_request_detail)
                } else {
                    stringResource(R.string.oc_panel_approval_never_detail)
                },
                active = approval == option,
                onClick = { feature.setApproval(option) },
            )
        }
        item(key = "sec-sandbox-header") {
            PanelHeader(stringResource(R.string.oc_panel_sandbox_header))
        }
        items(FeatureProtocol.SANDBOX_MODES, key = { "sandbox-$it" }) { option ->
            OptionRow(
                label = option,
                detail = when (option) {
                    "danger-full-access" -> stringResource(R.string.oc_panel_sandbox_full_access_detail)
                    else -> stringResource(R.string.oc_panel_sandbox_other_detail)
                },
                active = sandbox == option,
                onClick = { feature.setSandbox(option) },
            )
        }
        FeatureProtocol.riskWarning(approval, sandbox)?.let { warning ->
            item(key = "sec-risk") { Warning(warning) }
        }
        disabled[FeatureProtocol.CONFIG_BATCH_WRITE]?.let { reason ->
            item(key = "sec-disabled") { Warning(reason) }
        }
        item(key = "sec-footer") {
            Text(
                stringResource(R.string.oc_panel_security_footer),
                modifier = Modifier.padding(horizontal = OCSpace.xl, vertical = OCSpace.md),
                style = OCType.labelSmall,
                color = c.textFaint,
            )
        }
    }
}

@Composable
private fun OptionRow(label: String, detail: String, active: Boolean, onClick: () -> Unit) {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.xs)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(if (active) c.surfaceHigh else c.surface)
            .clickable(onClick = onClick)
            .heightIn(min = OCSize.row)
            .padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Indicador estilo rádio: círculo com check quando ativo.
        androidx.compose.foundation.layout.Box(
            Modifier
                .size(OCSize.chipHeight)
                .clip(CircleShape)
                .background(if (active) c.purple else c.surfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (active) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = stringResource(R.string.oc_panel_active),
                    tint = c.surface,
                    modifier = Modifier.size(OCSize.iconInline),
                )
            }
        }
        Spacer(Modifier.width(OCSpace.md))
        Column(Modifier.weight(1f)) {
            Text(label, style = OCType.titleSmall, color = c.text)
            Text(detail, style = OCType.labelSmall, color = c.textMuted)
        }
    }
}

// ---------------------------------------------------------------- Conversas

@Composable
private fun ThreadsTab(feature: FeatureViewModel, onOpenThread: (String) -> Unit) {
    val threads by feature.threads.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()
    val busy by feature.busy.collectAsStateWithLifecycle()

    // Ações com estado local salvo: menu de renomear/apagar etc.
    var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var deleteTarget by rememberSaveable { mutableStateOf<String?>(null) }

    LazyColumn(Modifier.fillMaxWidth()) {
        item(key = "threads-header") {
            PanelHeader(
                stringResource(R.string.oc_panel_threads_header),
                stringResource(R.string.oc_action_refresh),
                feature::refreshThreadsAsync,
            )
        }
        disabled["thread/list"]?.let { reason ->
            item(key = "threads-disabled") { Warning(reason) }
        }
        when {
            busy && threads.isEmpty() -> item(key = "threads-loading") { LoadingBlock() }
            threads.isEmpty() -> item(key = "threads-empty") { MiniEmpty(stringResource(R.string.oc_panel_empty_threads)) }
            else -> items(threads, key = { it.id }) { thread ->
                ThreadRowCard(
                    thread = thread,
                    renaming = renamingId == thread.id,
                    name = name,
                    onNameChange = { name = it },
                    onOpen = { onOpenThread(thread.id) },
                    onStartRename = {
                        renamingId = thread.id
                        name = thread.name.orEmpty()
                    },
                    onSaveName = {
                        feature.renameThread(thread.id, name)
                        renamingId = null
                    },
                    onArchive = { feature.archiveThread(thread.id) },
                    onFork = { feature.runCommand(app.opencodex.features.FeatureCommandId.FORK, thread.id) },
                    onRequestDelete = { deleteTarget = thread.id },
                )
            }
        }
        disabled[FeatureProtocol.THREAD_NAME_SET]?.let { reason ->
            item(key = "threads-disabled-name") { Warning(reason) }
        }
        disabled[FeatureProtocol.THREAD_DELETE]?.let { reason ->
            item(key = "threads-disabled-delete") { Warning(reason) }
        }
    }

    val target = deleteTarget
    if (target != null) {
        val label = threads.firstOrNull { it.id == target }?.let { it.name ?: it.preview }
            ?: target.take(12)
        ConfirmDialog(
            title = stringResource(R.string.oc_panel_thread_delete_title),
            message = stringResource(R.string.oc_panel_thread_delete_message, label),
            confirmLabel = stringResource(R.string.oc_panel_thread_delete),
            dismissLabel = stringResource(R.string.oc_action_cancel),
            destructive = true,
            onConfirm = {
                feature.deleteThread(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun ThreadRowCard(
    thread: ThreadOption,
    renaming: Boolean,
    name: String,
    onNameChange: (String) -> Unit,
    onOpen: () -> Unit,
    onStartRename: () -> Unit,
    onSaveName: () -> Unit,
    onArchive: () -> Unit,
    onFork: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val c = OCColors.current
    var menuOpen by remember { mutableStateOf(false) }
    val renameFocus = remember { FocusRequester() }
    // Foco automático no campo de renomear (teclado pronto + imeAction Done).
    LaunchedEffect(renaming) {
        if (renaming) renameFocus.requestFocus()
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl, vertical = OCSpace.xs)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(OCRadius.md))
                .background(c.surfaceHigh)
                .clickable(onClick = onOpen)
                .heightIn(min = OCSize.row)
                .padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    thread.name ?: thread.preview ?: thread.id.take(12),
                    style = OCType.titleSmall,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    thread.id,
                    style = OCType.labelSmall,
                    color = c.textFaint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            androidx.compose.foundation.layout.Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(OCSize.iconButton),
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.oc_panel_thread_menu),
                        tint = c.textMuted,
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.oc_panel_thread_open)) },
                        onClick = { menuOpen = false; onOpen() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.oc_panel_thread_rename)) },
                        onClick = { menuOpen = false; onStartRename() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.oc_panel_thread_archive)) },
                        onClick = { menuOpen = false; onArchive() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.oc_panel_thread_fork)) },
                        onClick = { menuOpen = false; onFork() },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(R.string.oc_panel_thread_delete),
                                color = c.red,
                            )
                        },
                        onClick = { menuOpen = false; onRequestDelete() },
                    )
                }
            }
        }
        if (renaming) {
            Spacer(Modifier.height(OCSpace.xs))
            OcTextField(
                value = name,
                onValueChange = onNameChange,
                label = stringResource(R.string.oc_panel_thread_rename),
                singleLine = true,
                imeAction = ImeAction.Done,
                onImeAction = onSaveName,
                modifier = Modifier.focusRequester(renameFocus),
                trailing = {
                    IconButton(
                        onClick = onSaveName,
                        modifier = Modifier.size(OCSize.iconButton),
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = stringResource(R.string.oc_panel_thread_save_name),
                            tint = c.purple,
                        )
                    }
                },
            )
        }
    }
}

// ---------------------------------------------------------------- Arquivos

@Composable
private fun FilesTab(feature: FeatureViewModel, onOpenFilesScreen: () -> Unit) {
    val c = OCColors.current
    var query by rememberSaveable { mutableStateOf("") }
    val matches by feature.matches.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()
    val busy by feature.busy.collectAsStateWithLifecycle()

    // Debounce de 250 ms (BUG #13) — mesmo padrão da menção `@` no chat.
    LaunchedEffect(query) {
        if (query.isBlank()) {
            feature.clearSearch()
        } else {
            delay(250)
            feature.searchFiles(query)
        }
    }

    LazyColumn(Modifier.fillMaxWidth()) {
        item(key = "files-header") {
            PanelHeader(stringResource(R.string.oc_panel_files_header))
        }
        item(key = "files-hint") {
            Text(
                stringResource(R.string.oc_panel_files_hint),
                modifier = Modifier.padding(horizontal = OCSpace.xl),
                style = OCType.labelSmall,
                color = c.textFaint,
            )
        }
        item(key = "files-search") {
            OcTextField(
                value = query,
                onValueChange = { query = it },
                label = stringResource(R.string.oc_panel_files_search_label),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = OCSpace.xl, vertical = OCSpace.sm),
            )
        }
        disabled[FeatureProtocol.FUZZY_FILE_SEARCH]?.let { reason ->
            item(key = "files-disabled") { Warning(reason) }
        }
        if (query.isNotBlank()) {
            when {
                busy && matches.isEmpty() -> item(key = "files-loading") { LoadingBlock() }
                matches.isEmpty() -> item(key = "files-empty") { MiniEmpty(stringResource(R.string.oc_panel_empty_files)) }
                else -> items(matches, key = { it.path }) { match ->
                    FileMatchRow(match, onClick = { feature.pickFile(match.path) })
                }
            }
        }
        item(key = "files-open-reader") {
            OpenReaderEntry(onOpen = onOpenFilesScreen)
        }
    }
}

@Composable
private fun FileMatchRow(match: FileMatch, onClick: () -> Unit) {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.xs)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surface)
            .clickable(onClick = onClick)
            .heightIn(min = OCSize.touch)
            .padding(horizontal = OCSpace.md, vertical = OCSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.Description,
            contentDescription = null,
            tint = c.blue,
            modifier = Modifier.size(OCSize.iconInline),
        )
        Spacer(Modifier.width(OCSpace.sm))
        Column(Modifier.weight(1f)) {
            Text(
                match.fileName,
                style = OCType.titleSmall,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
private fun OpenReaderEntry(onOpen: () -> Unit) {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.sm)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceHigh)
            .clickable(onClick = onOpen)
            .heightIn(min = OCSize.row)
            .padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.FolderOpen,
            contentDescription = null,
            tint = c.blue,
            modifier = Modifier.size(OCSize.icon),
        )
        Spacer(Modifier.width(OCSpace.md))
        Text(
            stringResource(R.string.oc_panel_files_open_reader),
            style = OCType.titleSmall,
            color = c.text,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = c.textFaint,
            modifier = Modifier.size(OCSize.icon),
        )
    }
}

// ---------------------------------------------------------------- Status

@Composable
private fun StatusTab(feature: FeatureViewModel, threadId: String?) {
    val c = OCColors.current
    val status by feature.status.collectAsStateWithLifecycle()
    val usage by feature.usage.collectAsStateWithLifecycle()
    val diffs by feature.diffs.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()
    val busy by feature.busy.collectAsStateWithLifecycle()

    LazyColumn(Modifier.fillMaxWidth()) {
        item(key = "status-header") {
            PanelHeader(
                stringResource(R.string.oc_panel_status_header),
                stringResource(R.string.oc_action_refresh),
                feature::refreshAsync,
            )
        }
        if (busy && status.isBlank()) {
            item(key = "status-loading") { LoadingBlock() }
        } else {
            item(key = "status-text") {
                Text(
                    status.ifBlank { stringResource(R.string.oc_panel_status_empty) },
                    modifier = Modifier.padding(horizontal = OCSpace.xl),
                    style = OCType.bodySmall,
                    color = c.text,
                )
            }
        }
        disabled[FeatureProtocol.RATE_LIMITS_READ]?.let { reason ->
            item(key = "status-disabled") { Warning(reason) }
        }
        usage?.let { usageView ->
            item(key = "status-usage") { UsageCard(usageView) }
        }
        item(key = "status-diffs-header") {
            PanelHeader(
                stringResource(R.string.oc_panel_diffs_header),
                stringResource(R.string.oc_panel_reload),
            ) {
                threadId?.let { feature.runCommand(app.opencodex.features.FeatureCommandId.DIFF, it) }
            }
        }
        disabled[FeatureProtocol.THREAD_TURNS_LIST]?.let { reason ->
            item(key = "status-disabled-diffs") { Warning(reason) }
        }
        if (diffs.isEmpty()) {
            item(key = "status-diffs-empty") { MiniEmpty(stringResource(R.string.oc_changes_empty_title)) }
        } else {
            items(diffs, key = { it.path + it.patch.hashCode() }) { entry ->
                val added = entry.patch.lineSequence().count { it.startsWith("+") && !it.startsWith("+++") }
                val removed = entry.patch.lineSequence().count { it.startsWith("-") && !it.startsWith("---") }
                DiffCard(DiffInfo(entry.path, entry.patch, added, removed))
            }
        }
    }
}

@Composable
private fun UsageCard(usage: UsageView) {
    val c = OCColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl, vertical = OCSpace.md)) {
        Text(
            stringResource(R.string.oc_panel_usage_header),
            style = OCType.titleSmall,
            color = c.textMuted,
        )
        Spacer(Modifier.height(OCSpace.sm))
        LinearProgressIndicator(
            progress = { (usage.usedPercent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(OCSize.progress)
                .clip(RoundedCornerShape(OCRadius.sm)),
            color = if (usage.usedPercent >= 80) c.red else c.green,
            trackColor = c.surfaceHigh,
        )
        Spacer(Modifier.height(OCSpace.xs))
        Text(
            stringResource(R.string.oc_panel_usage_percent, usage.usedPercent),
            style = OCType.labelMedium,
            color = c.text,
        )
        usage.windowMinutes?.let { minutes ->
            Text(
                stringResource(R.string.oc_panel_usage_window, minutes),
                style = OCType.labelSmall,
                color = c.textMuted,
            )
        }
    }
}

// ---------------------------------------------------------------- Helpers


/** Wrapper de loading: anuncia o estado ("Carregando…") para o TalkBack. */
@Composable
private fun LoadingBlock(modifier: Modifier = Modifier) {
    val state = stringResource(R.string.oc_panel_loading)
    androidx.compose.foundation.layout.Box(
        modifier
            .fillMaxWidth()
            .semantics { stateDescription = state },
    ) {
        SkeletonList(items = 3)
    }
}

/** Cabeçalho de seção do painel: cores do sheet (sempre claro) via tokens. */
@Composable
private fun PanelHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    val c = OCColors.current
    val currentAction = action
    Row(
        Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl, vertical = OCSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = OCType.titleSmall, color = c.textMuted)
        Spacer(Modifier.weight(1f))
        if (currentAction != null) {
            Text(
                currentAction,
                style = OCType.labelMedium,
                color = c.purple,
                modifier = Modifier
                    .heightIn(min = OCSize.touch)
                    .clip(RoundedCornerShape(OCRadius.sm))
                    .clickable(onClick = onAction)
                    .padding(horizontal = OCSpace.sm),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Estado vazio textual (mini) dentro do sheet. */
@Composable
private fun MiniEmpty(text: String) {
    val c = OCColors.current
    Text(
        text,
        style = OCType.bodySmall,
        color = c.textMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xxl, vertical = OCSpace.section),
    )
}

/** Aviso indisponível/risco (sem glyph ⚠ — a cor + ícone ficam por conta do tom). */
@Composable
private fun Warning(text: String) {
    val c = OCColors.current
    Text(
        stringResource(R.string.oc_panel_warning, text),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.xs)
            .clip(RoundedCornerShape(OCRadius.sm))
            .background(c.amber.copy(alpha = 0.14f))
            .padding(OCSpace.md),
        style = OCType.labelSmall,
        color = c.amber,
    )
}
