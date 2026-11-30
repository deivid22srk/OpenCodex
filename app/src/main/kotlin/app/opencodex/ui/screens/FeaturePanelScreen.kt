package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.opencodex.R
import app.opencodex.data.DiffInfo
import app.opencodex.features.DiffEntry
import app.opencodex.features.FeatureCommandId
import app.opencodex.features.FeatureProtocol
import app.opencodex.features.FeatureViewModel
import app.opencodex.features.FileMatch
import app.opencodex.features.ModelOption
import app.opencodex.features.RiskWarningId
import app.opencodex.features.ThreadOption
import app.opencodex.features.UsageView
import app.opencodex.ui.components.ConfirmDialog
import app.opencodex.ui.components.DiffCard
import app.opencodex.ui.components.ErrorStateCompact
import app.opencodex.ui.components.OcChip
import app.opencodex.ui.components.OcTextField
import app.opencodex.ui.components.PanelTab
import app.opencodex.ui.components.SkeletonList
import app.opencodex.ui.components.horizontalFadeEdge
import app.opencodex.ui.theme.LocalOCColors
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCLightColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OCWindow
import app.opencodex.ui.theme.OpenCodexTheme
import kotlinx.coroutines.delay

/**
 * Conteúdo das 5 abas do painel de recursos, montado dentro do shell
 * [app.opencodex.ui.components.FeaturePanelSheet] (o dono do estado da aba é o
 * host, salvo com `rememberSaveable`). Cada aba é um [LazyColumn] com itens
 * reais (keys) e estados loading (skeleton) / vazio (texto) / erro compacto
 * com retry ([ErrorStateCompact], P1-3 — setado por `modelsError`,
 * `threadsError`, `filesError`, `statusError` no FeatureViewModel; erro SÓ
 * quando a carga falhou com dados vazios — vazio real segue intacto).
 */
@Composable
fun FeaturePanelTabContent(
    tab: PanelTab,
    feature: FeatureViewModel,
    threadId: String?,
    onOpenThread: (String) -> Unit,
    onOpenFilesScreen: () -> Unit = {},
) {
    // O sheet usa a superfície do TEMA (surface): dentro do
    // painel os componentes leem a paleta clara, garantindo AA sobre o sheet.
    CompositionLocalProvider(LocalOCColors provides OCLightColors) {
        // P3-3: conteúdo das abas centralizado com largura máxima (720 dp).
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = OCWindow.contentMax).fillMaxWidth()) {
                when (tab) {
                    PanelTab.MODELS -> ModelsTab(feature)
                    PanelTab.SECURITY -> SecurityTab(feature)
                    PanelTab.THREADS -> ThreadsTab(feature, onOpenThread)
                    PanelTab.FILES -> FilesTab(feature, onOpenFilesScreen)
                    PanelTab.STATUS -> StatusTab(feature, threadId)
                }
            }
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
    val modelsError by feature.modelsError.collectAsStateWithLifecycle()

    LazyColumn(Modifier.fillMaxWidth()) {
        item(key = "models-header") {
            PanelHeader(
                stringResource(R.string.oc_panel_models_header),
                stringResource(R.string.oc_action_refresh),
                feature::refreshAsync,
            )
        }
        disabled[FeatureProtocol.MODEL_LIST]?.let { reason ->
            item(key = "models-disabled") { DisabledWarning(reason) }
        }
        when {
            busy && models.isEmpty() -> item(key = "models-loading") { LoadingBlock() }
            models.isEmpty() && modelsError != null -> item(key = "models-error") {
                // P1-3: carga de modelos falhou — ErrorState compacto + retry.
                ErrorStateCompact(
                    title = stringResource(R.string.oc_state_error_models_title),
                    detail = stringResource(R.string.oc_state_error_detail_generic),
                    onRetry = feature::refreshAsync,
                )
            }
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
internal fun ModelCard(
    model: ModelOption,
    active: Boolean,
    effort: String?,
    onSelect: () -> Unit,
    onEffort: (String) -> Unit,
) {
    val c = OCColors.current
    // R3 problema 2: o sheet usa a superfície do tema (`surface`)
    // (branco sobre branco) — o card INATIVO sumia e era clicável sem
    // affordance. Escala de superfícies do §2.1 restabelecida: inativo =
    // `surfaceHigh` + borda `stroke`; selecionado = tint do acento
    // PRÉ-MISTURADO (lerp sobre `surface` — sem alpha empilhado, regra do
    // §2.1) + borda `purple`. A diferença é visível nos dois temas (o painel
    // usa a paleta clara sempre).
    val cardShape = RoundedCornerShape(OCRadius.md)
    val cardBackground = if (active) lerp(c.surface, c.accent, 0.10f) else c.surfaceElevated
    val cardBorder = if (active) c.accent.copy(alpha = 0.6f) else c.borderSubtle
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.xs)
            .clip(cardShape)
            .background(cardBackground)
            .border(OCSize.divider, cardBorder, cardShape)
            .selectable(
                selected = active,
                role = Role.RadioButton,
                onClick = onSelect,
            )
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
            val effortsScroll = rememberScrollState()
            Row(
                Modifier
                    .fillMaxWidth()
                    // R3 problema 7: fade de continuação também no painel — a
                    // cor é o fundo REAL do card selecionado (tint roxo).
                    .horizontalFadeEdge(effortsScroll, cardBackground)
                    .horizontalScroll(effortsScroll),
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
        FeatureProtocol.riskWarning(approval, sandbox)?.let { id ->
            item(key = "sec-risk") { Warning(riskWarningText(id, sandbox)) }
        }
        disabled[FeatureProtocol.CONFIG_BATCH_WRITE]?.let { reason ->
            item(key = "sec-disabled") { DisabledWarning(reason) }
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
    // R3 problema 2: mesma escala de superfícies do [ModelCard] — o inativo
    // era `surface` sobre o sheet branco (invisível no tema claro).
    val rowShape = RoundedCornerShape(OCRadius.md)
    val rowBackground = if (active) lerp(c.surface, c.accent, 0.10f) else c.surfaceElevated
    val rowBorder = if (active) c.accent.copy(alpha = 0.6f) else c.borderSubtle
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.xs)
            .clip(rowShape)
            .background(rowBackground)
            .border(OCSize.divider, rowBorder, rowShape)
            .selectable(selected = active, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = OCSize.row)
            .padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Indicador estilo rádio: círculo com check quando ativo.
        androidx.compose.foundation.layout.Box(
            Modifier
                .size(OCSize.chipHeight)
                .clip(CircleShape)
                .background(if (active) c.accent else c.surfaceHigh)
                .then(
                    if (!active) {
                        Modifier.border(OCSize.divider, c.borderStrong, CircleShape)
                    } else {
                        Modifier
                    },
                ),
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

/** P2-1: RiskWarningId → recurso localizado (o sandbox segue como detalhe técnico). */
@Composable
private fun riskWarningText(id: RiskWarningId, sandbox: String?): String = when (id) {
    RiskWarningId.APPROVALS_OFF_FULL_ACCESS -> stringResource(R.string.oc_risk_approvals_off_full_access)
    RiskWarningId.APPROVALS_OFF -> stringResource(R.string.oc_risk_approvals_off)
    RiskWarningId.SANDBOX_INEFFECTIVE ->
        stringResource(R.string.oc_risk_sandbox_ineffective, sandbox.orEmpty())
}

// ---------------------------------------------------------------- Conversas

@Composable
private fun ThreadsTab(feature: FeatureViewModel, onOpenThread: (String) -> Unit) {
    val threads by feature.threads.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()
    val busy by feature.busy.collectAsStateWithLifecycle()
    val threadsError by feature.threadsError.collectAsStateWithLifecycle()
    ThreadsContent(
        threads = threads,
        disabled = disabled,
        busy = busy,
        threadsError = threadsError,
        onOpenThread = onOpenThread,
        onRefresh = feature::refreshThreadsAsync,
        onRename = { id, name -> feature.renameThread(id, name) },
        onArchive = { feature.archiveThread(it) },
        onFork = { feature.runCommand(FeatureCommandId.FORK, it) },
        onDelete = { feature.deleteThread(it) },
    )
}

/** Conteúdo puro da aba Conversas (parametrizado para previews sem VM). */
@Composable
private fun ThreadsContent(
    threads: List<ThreadOption>,
    disabled: Map<String, String>,
    busy: Boolean,
    threadsError: String?,
    onOpenThread: (String) -> Unit,
    onRefresh: () -> Unit,
    onRename: (String, String) -> Unit,
    onArchive: (String) -> Unit,
    onFork: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    // Ações com estado local salvo: menu de renomear/apagar etc.
    var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var deleteTarget by rememberSaveable { mutableStateOf<String?>(null) }

    LazyColumn(Modifier.fillMaxWidth()) {
        item(key = "threads-header") {
            PanelHeader(
                stringResource(R.string.oc_panel_threads_header),
                stringResource(R.string.oc_action_refresh),
                onRefresh,
            )
        }
        disabled["thread/list"]?.let { reason ->
            item(key = "threads-disabled") { DisabledWarning(reason) }
        }
        when {
            busy && threads.isEmpty() -> item(key = "threads-loading") { LoadingBlock() }
            threads.isEmpty() && threadsError != null -> item(key = "threads-error") {
                // P1-3: carga de conversas falhou — ErrorState compacto + retry.
                ErrorStateCompact(
                    title = stringResource(R.string.oc_state_error_threads_title),
                    detail = stringResource(R.string.oc_state_error_detail_generic),
                    onRetry = onRefresh,
                )
            }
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
                        onRename(thread.id, name)
                        renamingId = null
                    },
                    onArchive = { onArchive(thread.id) },
                    onFork = { onFork(thread.id) },
                    onRequestDelete = { deleteTarget = thread.id },
                )
            }
        }
        disabled[FeatureProtocol.THREAD_NAME_SET]?.let { reason ->
            item(key = "threads-disabled-name") { DisabledWarning(reason) }
        }
        disabled[FeatureProtocol.THREAD_DELETE]?.let { reason ->
            item(key = "threads-disabled-delete") { DisabledWarning(reason) }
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
                onDelete(target)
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
                .background(c.surfaceElevated)
                .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.md))
                .clickable(role = Role.Button, onClick = onOpen)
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
                            tint = c.accent,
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
    val filesError by feature.filesError.collectAsStateWithLifecycle()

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
            item(key = "files-disabled") { DisabledWarning(reason) }
        }
        if (query.isNotBlank()) {
            when {
                busy && matches.isEmpty() -> item(key = "files-loading") { LoadingBlock() }
                matches.isEmpty() && filesError != null -> item(key = "files-error") {
                    // P1-3: busca falhou (não é "nenhum arquivo encontrado") —
                    // ErrorState compacto + retry refazendo a busca atual.
                    ErrorStateCompact(
                        title = stringResource(R.string.oc_state_error_files_title),
                        detail = stringResource(R.string.oc_state_error_detail_generic),
                        onRetry = { feature.searchFiles(query) },
                    )
                }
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
    // R3 problema 2: `surface` sobre o sheet branco era invisível — o row
    // clicável usa `surfaceHigh` + borda `stroke` (escala §2.1).
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.xs)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceElevated)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.md))
            .clickable(role = Role.Button, onClick = onClick)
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
            .background(c.accentTint)
            .border(OCSize.divider, c.accent.copy(alpha = 0.25f), RoundedCornerShape(OCRadius.md))
            .clickable(role = Role.Button, onClick = onOpen)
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
    val status by feature.status.collectAsStateWithLifecycle()
    val usage by feature.usage.collectAsStateWithLifecycle()
    val diffs by feature.diffs.collectAsStateWithLifecycle()
    val disabled by feature.disabled.collectAsStateWithLifecycle()
    val busy by feature.busy.collectAsStateWithLifecycle()
    val statusError by feature.statusError.collectAsStateWithLifecycle()
    StatusContent(
        status = status,
        usage = usage,
        diffs = diffs,
        disabled = disabled,
        busy = busy,
        statusError = statusError,
        onRefresh = feature::refreshAsync,
        onReloadDiffs = { threadId?.let { feature.runCommand(FeatureCommandId.DIFF, it) } },
    )
}

/** Conteúdo puro da aba Status (parametrizado para previews sem VM). */
@Composable
internal fun StatusContent(
    status: String,
    usage: UsageView?,
    diffs: List<DiffEntry>,
    disabled: Map<String, String>,
    busy: Boolean,
    statusError: String?,
    onRefresh: () -> Unit,
    onReloadDiffs: () -> Unit,
) {
    val c = OCColors.current
    LazyColumn(Modifier.fillMaxWidth()) {
        item(key = "status-header") {
            PanelHeader(
                stringResource(R.string.oc_panel_status_header),
                stringResource(R.string.oc_action_refresh),
                onRefresh,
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
            item(key = "status-disabled") { DisabledWarning(reason) }
        }
        if (statusError != null && usage == null) {
            item(key = "status-error") {
                // P1-3: carga dos limites/uso falhou e nada chegou — ErrorState
                // compacto + retry; o texto de status local continua visível.
                ErrorStateCompact(
                    title = stringResource(R.string.oc_state_error_status_title),
                    detail = stringResource(R.string.oc_state_error_detail_generic),
                    onRetry = onRefresh,
                )
            }
        }
        usage?.let { usageView ->
            item(key = "status-usage") { UsageCard(usageView) }
        }
        item(key = "status-diffs-header") {
            PanelHeader(
                stringResource(R.string.oc_panel_diffs_header),
                stringResource(R.string.oc_panel_reload),
                onReloadDiffs,
            )
        }
        disabled[FeatureProtocol.THREAD_TURNS_LIST]?.let { reason ->
            item(key = "status-disabled-diffs") { DisabledWarning(reason) }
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
    val progress = (usage.usedPercent / 100f).coerceIn(0f, 1f)
    val tone = when {
        usage.usedPercent >= 80 -> c.red
        usage.usedPercent >= 60 -> c.amber
        else -> c.green
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.sm)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceElevated)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.md))
            .padding(OCSpace.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.oc_panel_usage_header),
                style = OCType.titleSmall,
                color = c.textMuted,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${usage.usedPercent}%",
                style = OCType.titleLarge,
                color = tone,
            )
        }
        Spacer(Modifier.height(OCSpace.sm))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(OCSize.progress)
                .clip(RoundedCornerShape(OCRadius.pill)),
            color = tone,
            trackColor = c.surfaceHigh,
        )
        Spacer(Modifier.height(OCSpace.xs))
        Row {
            Text(
                stringResource(R.string.oc_panel_usage_percent, usage.usedPercent),
                style = OCType.labelSmall,
                color = c.textMuted,
                modifier = Modifier.weight(1f),
            )
            usage.windowMinutes?.let { minutes ->
                Text(
                    stringResource(R.string.oc_panel_usage_window, minutes),
                    style = OCType.labelSmall,
                    color = c.textFaint,
                )
            }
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
        Text(title, style = OCType.overline, color = c.textFaint)
        Spacer(Modifier.weight(1f))
        if (currentAction != null) {
            Text(
                currentAction,
                style = OCType.labelMedium,
                color = c.accent,
                modifier = Modifier
                    .heightIn(min = OCSize.touch)
                    .clip(RoundedCornerShape(OCRadius.sm))
                    .clickable(role = Role.Button, onClick = onAction)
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
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.warningTint)
            .border(OCSize.divider, c.amber.copy(alpha = 0.22f), RoundedCornerShape(OCRadius.md))
            .padding(OCSpace.md),
        style = OCType.labelSmall,
        color = c.amber,
    )
}

/**
 * P2-6 (rodada 3): motivo CRU do app-server (mapa `disabled`, possivelmente
 * em outro idioma) entra em TEMPLATE localizado
 * ("Indisponível neste servidor: %s") — a estrutura da frase é do locale;
 * o conteúdo do servidor segue como detalhe.
 */
@Composable
private fun DisabledWarning(reason: String) {
    Warning(stringResource(R.string.oc_command_server_unavailable, reason))
}

// ---------------------------------------------------------------- Previews

private const val PANEL_PREVIEW_LIGHT_BG = 0xFFF7F6FA
private const val PANEL_PREVIEW_DARK_BG = 0xFF0A0910

/** Envelope visual dos previews: superfície do sheet (sempre claro) + paleta clara. */
@Composable
private fun PanelPreviewShell(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(OCColors.current.surface)
            .padding(vertical = OCSpace.md),
    ) {
        content()
    }
}

@Preview(name = "Painel · Aba Conversas (Light)", showBackground = true, backgroundColor = PANEL_PREVIEW_LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun PanelThreadsLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        // P2-3: aba Conversas com itens fake — o sheet é SEMPRE claro.
        CompositionLocalProvider(LocalOCColors provides OCLightColors) {
            PanelPreviewShell {
                ThreadsContent(
                    threads = fakePanelThreads,
                    disabled = emptyMap(),
                    busy = false,
                    threadsError = null,
                    onOpenThread = {},
                    onRefresh = {},
                    onRename = { _, _ -> },
                    onArchive = {},
                    onFork = {},
                    onDelete = {},
                )
            }
        }
    }
}

@Preview(name = "Painel · Aba Conversas (Dark)", showBackground = true, backgroundColor = PANEL_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PanelThreadsDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        CompositionLocalProvider(LocalOCColors provides OCLightColors) {
            PanelPreviewShell {
                ThreadsContent(
                    threads = fakePanelThreads,
                    disabled = emptyMap(),
                    busy = false,
                    threadsError = null,
                    onOpenThread = {},
                    onRefresh = {},
                    onRename = { _, _ -> },
                    onArchive = {},
                    onFork = {},
                    onDelete = {},
                )
            }
        }
    }
}

@Preview(name = "Painel · Aba Status (Light)", showBackground = true, backgroundColor = PANEL_PREVIEW_LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun PanelStatusLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        CompositionLocalProvider(LocalOCColors provides OCLightColors) {
            // Texto de status composto com os MESMOS recursos do VM (locale correto).
            val statusText = listOf(
                stringResource(R.string.oc_status_model_line, "gpt-5-codex", "high"),
                stringResource(R.string.oc_status_approval_line, "on-request", "danger-full-access"),
                stringResource(R.string.oc_status_usage_window, 42, 300),
            ).joinToString("\n")
            PanelPreviewShell {
                StatusContent(
                    status = statusText,
                    usage = fakePanelUsage,
                    diffs = fakePanelDiffs,
                    disabled = emptyMap(),
                    busy = false,
                    statusError = null,
                    onRefresh = {},
                    onReloadDiffs = {},
                )
            }
        }
    }
}

@Preview(name = "Painel · Aba Status (Dark)", showBackground = true, backgroundColor = PANEL_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PanelStatusDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        CompositionLocalProvider(LocalOCColors provides OCLightColors) {
            val statusText = listOf(
                stringResource(R.string.oc_status_model_line, "gpt-5-codex", "high"),
                stringResource(R.string.oc_status_approval_line, "on-request", "danger-full-access"),
                stringResource(R.string.oc_status_usage_window, 42, 300),
            ).joinToString("\n")
            PanelPreviewShell {
                StatusContent(
                    status = statusText,
                    usage = fakePanelUsage,
                    diffs = fakePanelDiffs,
                    disabled = emptyMap(),
                    busy = false,
                    statusError = null,
                    onRefresh = {},
                    onReloadDiffs = {},
                )
            }
        }
    }
}
