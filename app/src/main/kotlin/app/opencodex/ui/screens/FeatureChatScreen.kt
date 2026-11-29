package app.opencodex.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.opencodex.R
import app.opencodex.data.ChatMessage
import app.opencodex.features.FeatureCommandId
import app.opencodex.features.FeatureViewModel
import app.opencodex.features.featureCommands
import app.opencodex.ui.components.BlobAvatar
import app.opencodex.ui.components.ComposerBar
import app.opencodex.ui.components.ErrorBanner
import app.opencodex.ui.components.MessageBubble
import app.opencodex.ui.components.OcBackButton
import app.opencodex.ui.components.OcChip
import app.opencodex.ui.components.OcStatusDot
import app.opencodex.ui.components.SkeletonBar
import app.opencodex.ui.components.ThinkingDots
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import kotlinx.coroutines.launch

/**
 * Chat do Codex. Toda a tela usa tokens do tema (claro/escuro), tem barra
 * superior com status real, menu de contexto, sugestões de primeiro uso,
 * ferramentas do app-server em sheet, menções `@`, comandos `/` e composer
 * que alterna entre enviar e interromper.
 */
@Composable
fun FeatureChatScreen(
    threadId: String,
    title: String,
    messages: List<ChatMessage>,
    thinking: Boolean,
    feature: FeatureViewModel,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onOpenPanel: () -> Unit,
    onOpenChanges: () -> Unit = {},
    onOpenFiles: () -> Unit = {},
    loading: Boolean = false,
    error: String? = null,
    onRetry: () -> Unit = {},
) {
    val c = OCColors.current
    var input by remember(threadId) { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var toolsOpen by remember { mutableStateOf(false) }

    val disabled by feature.disabled.collectAsStateWithLifecycle()
    val model by feature.model.collectAsStateWithLifecycle()
    val effort by feature.effort.collectAsStateWithLifecycle()
    val approval by feature.approval.collectAsStateWithLifecycle()
    val sandbox by feature.sandbox.collectAsStateWithLifecycle()
    val matches by feature.matches.collectAsStateWithLifecycle()
    val pendingMention by feature.pendingMention.collectAsStateWithLifecycle()

    val commands = remember(threadId, thinking, disabled) {
        featureCommands(threadId, thinking, disabled)
    }
    val mentionQuery = remember(input) {
        val at = input.lastIndexOf('@')
        if (at >= 0) {
            val q = input.substring(at + 1)
            q.takeIf { it.isNotEmpty() && !it.contains(' ') && !it.contains('\n') }
        } else {
            null
        }
    }
    val slashQuery = remember(input) {
        input.takeIf { it.startsWith("/") && !it.contains(' ') }?.removePrefix("/")
    }
    val slashMatches = remember(slashQuery, commands) {
        if (slashQuery == null) emptyList()
        else commands.filter { it.id.label.removePrefix("/").startsWith(slashQuery, ignoreCase = true) }
    }

    LaunchedEffect(mentionQuery) {
        if (mentionQuery.isNullOrBlank()) feature.clearSearch() else feature.searchFiles(mentionQuery)
    }
    LaunchedEffect(pendingMention) {
        pendingMention?.let { path ->
            val at = input.lastIndexOf('@')
            input = if (at >= 0) input.substring(0, at) + "@$path " else input + "@$path "
            feature.consumeMention()
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val youLabel = stringResource(R.string.oc_author_you)
    val codexLabel = stringResource(R.string.oc_author_codex)
    val atBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()
            last == null || last.index >= info.totalItemsCount - 2
        }
    }
    LaunchedEffect(messages.size, thinking) {
        if (messages.isNotEmpty()) {
            runCatching {
                listState.animateScrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
            }
        }
    }

    fun submit() {
        val text = input.trim()
        if (text.isBlank()) return
        if (thinking) {
            val steered = feature.steer(threadId, text)
            if (!steered) onSend(text)
        } else {
            onSend(text)
        }
        input = ""
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .imePadding(),
    ) {
        ChatTopBar(
            title = title,
            subtitle = if (thinking) {
                stringResource(R.string.oc_chat_status_working)
            } else {
                model ?: stringResource(R.string.oc_chat_status_ready)
            },
            thinking = thinking,
            onBack = onBack,
            onMenu = { menuOpen = true },
            menuOpen = menuOpen,
            onDismissMenu = { menuOpen = false },
            onOpenPanel = {
                menuOpen = false
                onOpenPanel()
            },
            onOpenChanges = {
                menuOpen = false
                onOpenChanges()
            },
            onOpenFiles = {
                menuOpen = false
                onOpenFiles()
            },
            onCopyConversation = {
                menuOpen = false
                val transcript = messages.joinToString("\n\n") { message ->
                    "${if (message.fromUser) youLabel else codexLabel}: ${message.body}"
                }
                if (transcript.isNotBlank()) {
                    clipboard.setText(AnnotatedString(transcript))
                }
            },
        )

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading && messages.isEmpty() -> ChatSkeleton()
                messages.isEmpty() && !thinking -> ChatEmptyState(
                    onPrompt = onSend,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = OCSpace.sm, bottom = OCSpace.md),
                ) {
                    items(messages, key = { it.id }, contentType = { it.kind.name }) { message ->
                        MessageBubble(message)
                    }
                    if (thinking) {
                        item(key = "thinking") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = OCSpace.xl, vertical = OCSpace.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ThinkingDots()
                                Spacer(Modifier.width(OCSpace.sm))
                                Text(
                                    stringResource(R.string.oc_chat_thinking),
                                    style = OCType.labelSmall,
                                    color = c.textMuted,
                                )
                            }
                        }
                    }
                }
            }

            if (error != null) {
                ErrorBanner(
                    message = error,
                    onRetry = onRetry,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm),
                )
            }

            val showScrollToBottom = !atBottom && messages.isNotEmpty()
            ScrollToBottomButton(
                visible = showScrollToBottom,
                onClick = {
                    scope.launch {
                        runCatching {
                            listState.animateScrollToItem(
                                (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0),
                            )
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = OCSpace.lg, bottom = OCSpace.md),
            )
        }

        // Comandos `/` filtrados enquanto o usuário digita.
        if (slashMatches.isNotEmpty()) {
            SlashSuggestions(
                commands = slashMatches,
                onPick = { command ->
                    input = ""
                    onCommand(command.id, feature, threadId, onOpenPanel)
                },
            )
        }

        // Menções `@` vindas do fuzzy search do app-server.
        if (mentionQuery != null && matches.isNotEmpty()) {
            MentionSuggestions(matches = matches.take(6), onPick = { feature.pickFile(it) })
        }

        ChatContextBar(
            model = model,
            effort = effort,
            approval = approval,
            sandbox = sandbox,
            thinking = thinking,
            onOpenModels = onOpenPanel,
            onOpenTools = { toolsOpen = true },
            onStop = onStop,
        )

        ComposerBar(
            value = input,
            onValueChange = { input = it },
            isBusy = thinking,
            placeholder = stringResource(R.string.oc_chat_hint),
            onSend = { submit() },
            onStop = onStop,
        )
        Spacer(Modifier.navigationBarsPadding())
    }

    if (toolsOpen) {
        ChatToolsSheet(
            commands = commands,
            onDismiss = { toolsOpen = false },
            onRun = { command ->
                toolsOpen = false
                onCommand(command.id, feature, threadId, onOpenPanel)
            },
        )
    }
}

@Composable
private fun ScrollToBottomButton(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OCColors.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)) + slideInVertically(tween(200)) { it / 2 },
        exit = fadeOut(tween(120)) + slideOutVertically(tween(160)) { it / 2 },
        modifier = modifier,
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(OCSize.touch)
                .clip(CircleShape)
                .background(c.surfaceHigh),
        ) {
            Icon(
                Icons.Default.ArrowDownward,
                contentDescription = stringResource(R.string.oc_chat_scroll_bottom),
                tint = c.text,
                modifier = Modifier.size(OCSize.icon),
            )
        }
    }
}

@Composable
private fun ChatTopBar(
    title: String,
    subtitle: String,
    thinking: Boolean,
    onBack: () -> Unit,
    onMenu: () -> Unit,
    menuOpen: Boolean,
    onDismissMenu: () -> Unit,
    onOpenPanel: () -> Unit,
    onOpenChanges: () -> Unit,
    onOpenFiles: () -> Unit,
    onCopyConversation: () -> Unit,
) {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = OCSpace.xs, end = OCSpace.sm, top = OCSpace.xs, bottom = OCSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OcBackButton(onClick = onBack)
        BlobAvatar(color = c.purple, size = 34.dp)
        Spacer(Modifier.width(OCSpace.sm))
        Column(
            Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) { heading() },
        ) {
            Text(
                title,
                style = OCType.titleMedium,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(OCSpace.xxs))
            OcStatusDot(
                color = if (thinking) c.amber else c.green,
                label = subtitle,
            )
        }
        Box {
            IconButton(onClick = onMenu, modifier = Modifier.size(OCSize.iconButton)) {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.oc_cd_more),
                    tint = c.textMuted,
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = onDismissMenu,
                containerColor = c.surfaceHigh,
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.oc_chat_menu_panel), style = OCType.bodyMedium) },
                    leadingIcon = { Icon(Icons.Default.Extension, contentDescription = null) },
                    onClick = onOpenPanel,
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.oc_chat_menu_changes), style = OCType.bodyMedium) },
                    leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) },
                    onClick = onOpenChanges,
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.oc_chat_menu_files), style = OCType.bodyMedium) },
                    leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                    onClick = onOpenFiles,
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.oc_chat_menu_copy), style = OCType.bodyMedium) },
                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                    onClick = onCopyConversation,
                )
            }
        }
    }
}

/** Sugestões de primeiro uso: cada cartão envia o prompt direto. */
@Composable
private fun ChatEmptyState(
    onPrompt: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OCColors.current
    val suggestions = listOf(
        R.string.oc_chat_suggestion_1 to R.string.oc_chat_suggestion_1_prompt,
        R.string.oc_chat_suggestion_2 to R.string.oc_chat_suggestion_2_prompt,
        R.string.oc_chat_suggestion_3 to R.string.oc_chat_suggestion_3_prompt,
        R.string.oc_chat_suggestion_4 to R.string.oc_chat_suggestion_4_prompt,
    )
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.xl, vertical = OCSpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BlobAvatar(color = c.purple, size = 56.dp)
        Spacer(Modifier.height(OCSpace.lg))
        Text(
            stringResource(R.string.oc_chat_empty_title),
            style = OCType.headlineMedium,
            color = c.text,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(OCSpace.sm))
        Text(
            stringResource(R.string.oc_chat_empty_subtitle),
            style = OCType.bodyMedium,
            color = c.textMuted,
        )
        Spacer(Modifier.height(OCSpace.xl))
        suggestions.forEach { (labelRes, promptRes) ->
            val label = stringResource(labelRes)
            val prompt = stringResource(promptRes)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = OCSize.touch)
                    .padding(vertical = OCSpace.xxs)
                    .clip(RoundedCornerShape(OCRadius.lg))
                    .clickable(role = Role.Button) { onPrompt(prompt) }
                    .padding(horizontal = OCSpace.lg, vertical = OCSpace.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    label,
                    style = OCType.bodyMedium,
                    color = c.text,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Default.ArrowForward,
                    contentDescription = null,
                    tint = c.textFaint,
                    modifier = Modifier.size(OCSize.iconInline),
                )
            }
        }
    }
}

@Composable
private fun ChatContextBar(
    model: String?,
    effort: String?,
    approval: String,
    sandbox: String?,
    thinking: Boolean,
    onOpenModels: () -> Unit,
    onOpenTools: () -> Unit,
    onStop: () -> Unit,
) {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OCSpace.sm),
    ) {
        val modelLabel = model ?: stringResource(R.string.oc_chat_model_default)
        val modelText = if (effort != null) {
            stringResource(R.string.oc_chat_model_effort, modelLabel, effort)
        } else {
            modelLabel
        }
        OcChip(label = modelText, leadingIcon = Icons.Default.Extension, onClick = onOpenModels)
        OcChip(
            label = if (approval == "never") {
                stringResource(R.string.oc_chat_approval_none)
            } else {
                stringResource(R.string.oc_chat_approval_ask)
            },
            leadingIcon = Icons.Default.Check,
            onClick = onOpenModels,
        )
        if (sandbox != null && sandbox != "danger-full-access") {
            OcChip(
                label = stringResource(R.string.oc_chat_sandbox_untrusted),
                onClick = onOpenModels,
            )
        }
        OcChip(label = stringResource(R.string.oc_chat_tools), onClick = onOpenTools)
        if (thinking) {
            IconButton(onClick = onStop, modifier = Modifier.size(OCSize.touch)) {
                Icon(
                    Icons.Default.Stop,
                    contentDescription = stringResource(R.string.oc_chat_stop),
                    tint = c.red,
                )
            }
        }
    }
}

@Composable
private fun SlashSuggestions(
    commands: List<app.opencodex.features.FeatureCommand>,
    onPick: (app.opencodex.features.FeatureCommand) -> Unit,
) {
    val c = OCColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceHigh),
    ) {
        commands.take(5).forEach { command ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = OCSize.touch)
                    .clickable(enabled = command.enabled, role = Role.Button) { onPick(command) }
                    .padding(horizontal = OCSpace.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    command.id.label,
                    style = OCType.labelMedium,
                    color = if (command.enabled) c.purple else c.textFaint,
                )
                Spacer(Modifier.width(OCSpace.md))
                Text(
                    commandLabel(command.id),
                    style = OCType.bodySmall,
                    color = if (command.enabled) c.text else c.textFaint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MentionSuggestions(
    matches: List<app.opencodex.features.FileMatch>,
    onPick: (String) -> Unit,
) {
    val c = OCColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceHigh),
    ) {
        Text(
            stringResource(R.string.oc_chat_mention_title),
            style = OCType.labelSmall,
            color = c.textFaint,
            modifier = Modifier.padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
        )
        matches.forEach { match ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = OCSize.touch)
                    .clickable(role = Role.Button) { onPick(match.path) }
                    .padding(horizontal = OCSpace.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    match.fileName,
                    style = OCType.bodySmall,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatToolsSheet(
    commands: List<app.opencodex.features.FeatureCommand>,
    onDismiss: () -> Unit,
    onRun: (app.opencodex.features.FeatureCommand) -> Unit,
) {
    val c = OCColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.surface,
        contentColor = c.text,
        shape = OCRadius.sheet,
    ) {
        Column(Modifier.padding(horizontal = OCSpace.xl, vertical = OCSpace.sm)) {
            Text(
                stringResource(R.string.oc_chat_tools_title),
                style = OCType.titleLarge,
                color = c.text,
            )
            Spacer(Modifier.height(OCSpace.xxs))
            Text(
                stringResource(R.string.oc_chat_tools_subtitle),
                style = OCType.bodySmall,
                color = c.textMuted,
            )
            Spacer(Modifier.height(OCSpace.lg))
            commands.forEach { command ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(OCRadius.md))
                        .clickable(enabled = command.enabled, role = Role.Button) { onRun(command) }
                        .padding(vertical = OCSpace.md, horizontal = OCSpace.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        command.id.label,
                        style = OCType.labelMedium,
                        color = if (command.enabled) c.purple else c.textFaint,
                        modifier = Modifier.width(88.dp),
                    )
                    Text(
                        commandLabel(command.id),
                        style = OCType.bodyMedium,
                        color = if (command.enabled) c.text else c.textFaint,
                        modifier = Modifier.weight(1f),
                    )
                    if (!command.enabled && command.reason != null) {
                        Text(
                            stringResource(R.string.oc_chat_tool_unavailable),
                            style = OCType.labelSmall,
                            color = c.textFaint,
                        )
                    }
                }
            }
            Spacer(Modifier.height(OCSpace.lg))
        }
    }
}

@Composable
private fun commandLabel(id: FeatureCommandId): String = stringResource(
    when (id) {
        FeatureCommandId.NEW -> R.string.oc_cmd_new
        FeatureCommandId.RESUME -> R.string.oc_cmd_resume
        FeatureCommandId.FORK -> R.string.oc_cmd_fork
        FeatureCommandId.COMPACT -> R.string.oc_cmd_compact
        FeatureCommandId.DIFF -> R.string.oc_cmd_diff
        FeatureCommandId.REVIEW -> R.string.oc_cmd_review
        FeatureCommandId.INIT -> R.string.oc_cmd_init
        FeatureCommandId.STATUS -> R.string.oc_cmd_status
    },
)

private fun onCommand(
    id: FeatureCommandId,
    feature: FeatureViewModel,
    threadId: String,
    openPanel: () -> Unit,
) {
    feature.runCommand(id, threadId)
    if (id == FeatureCommandId.RESUME || id == FeatureCommandId.DIFF ||
        id == FeatureCommandId.STATUS || id == FeatureCommandId.INIT
    ) {
        openPanel()
    }
}

@Composable
private fun ChatSkeleton() {
    val c = OCColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl, vertical = OCSpace.lg)) {
        repeat(3) { index ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = OCSpace.md),
                horizontalArrangement = if (index % 2 == 0) Arrangement.Start else Arrangement.End,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth(0.7f)
                        .clip(RoundedCornerShape(OCRadius.lg))
                        .background(c.surface)
                        .padding(OCSpace.md),
                ) {
                    SkeletonBar(width = 220.dp, height = 12.dp)
                    Spacer(Modifier.height(OCSpace.sm))
                    SkeletonBar(width = 160.dp, height = 10.dp)
                }
            }
        }
    }
}
