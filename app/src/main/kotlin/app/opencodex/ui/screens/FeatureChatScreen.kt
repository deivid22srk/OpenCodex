package app.opencodex.ui.screens

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.opencodex.R
import app.opencodex.data.ChatMessage
import app.opencodex.features.FeatureCommandBlock
import app.opencodex.features.FeatureCommandId
import app.opencodex.features.FeatureCommand
import app.opencodex.features.FeatureViewModel
import app.opencodex.features.featureCommands
import app.opencodex.features.filterSlashCommands
import app.opencodex.features.resolveSlashSubmission
import app.opencodex.ui.components.ComposerBar
import app.opencodex.ui.components.BrandMark
import app.opencodex.ui.components.MessageBubble
import app.opencodex.ui.components.OfflineBanner
import app.opencodex.ui.components.OcChip
import app.opencodex.ui.components.OcStatusTone
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.components.SlashCommandPopup
import app.opencodex.ui.components.LiveActivityIndicator
import app.opencodex.ui.components.StatusPill
import app.opencodex.ui.components.ThinkingDots
import app.opencodex.ui.components.horizontalFadeEdge
import app.opencodex.ui.components.rememberIsOnline
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OCWindow
import app.opencodex.ui.theme.OpenCodexTheme
import app.opencodex.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay

/**
 * Chat com barra de comandos `/` (chips acessíveis ≥ 48 dp), menções `@`
 * (dropdown sobre o composer com debounce de 250 ms), pills de status
 * ([StatusPill]) e [ComposerBar] com insets de IME/NavigationBar. Voltar
 * retorna à Home; banner de offline acima do composer.
 */
@Composable
fun FeatureChatScreen(
    threadId: String,
    title: String,
    messages: List<ChatMessage>,
    thinking: Boolean,
    activity: app.opencodex.data.TurnActivity? = null,
    feature: FeatureViewModel,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onOpenPanel: () -> Unit,
    draftRestore: String? = null,
    onDraftRestored: () -> Unit = {},
) {
    val c = OCColors.current
    // BUG #19: o rascunho sobrevive a rotação/process death (por thread).
    var input by rememberSaveable(threadId) { mutableStateOf("") }
    val disabled by feature.disabled.collectAsStateWithLifecycle()
    val model by feature.model.collectAsStateWithLifecycle()
    val effort by feature.effort.collectAsStateWithLifecycle()
    val approval by feature.approval.collectAsStateWithLifecycle()
    val sandbox by feature.sandbox.collectAsStateWithLifecycle()
    val matches by feature.matches.collectAsStateWithLifecycle()
    val pendingMention by feature.pendingMention.collectAsStateWithLifecycle()
    val isOnline = rememberIsOnline()

    val commands = remember(threadId, thinking, disabled) {
        featureCommands(threadId, thinking, disabled)
    }
    val mentionQuery = remember(input) {
        val at = input.lastIndexOf('@')
        if (at >= 0) {
            val q = input.substring(at + 1)
            q.takeIf { it.isNotEmpty() && !it.contains(' ') && !it.contains('\n') }
        } else null
    }

    // Debounce (BUG #13): a busca dispara 250 ms após a última tecla; mudar o
    // query cancela o efeito anterior (lógica do FeatureViewModel intacta).
    LaunchedEffect(mentionQuery) {
        if (mentionQuery.isNullOrBlank()) {
            feature.clearSearch()
        } else {
            delay(250)
            feature.searchFiles(mentionQuery)
        }
    }
    LaunchedEffect(pendingMention) {
        pendingMention?.let { path ->
            val at = input.lastIndexOf('@')
            input = if (at >= 0) input.substring(0, at) + "@$path " else input + "@$path "
            feature.consumeMention()
        }
    }

    // BUG-006: envio falhou no VM → rascunho devolvido ao composer (nada
    // engolido, nada falso-positivo de "enviado").
    LaunchedEffect(draftRestore) {
        draftRestore?.let {
            input = it
            onDraftRestored()
        }
    }

    // ----------------------------------------------------------------------
    // BUG-004: menu de comandos `/` (paridade com o command_popup do Codex).
    // Abre com `/` no início do campo, filtra em tempo real (`/mo` →
    // `/model`), navega por ↑/↓/Enter/Tab/Esc (teclado físico) e por toque;
    // fecha ao apagar o `/`, ao digitar espaço, ao digitar `@` (A8: modos
    // exclusivos) ou ao Esc. Só HABILITADOS aparecem no popup (A4 — paridade:
    // o TUI oculta indisponíveis; os chips continuam com o motivo).
    var slashDismissed by rememberSaveable { mutableStateOf(false) }
    val slashActive = input.startsWith("/") &&
        !input.contains(' ') && !input.contains('\n') &&
        mentionQuery == null && !slashDismissed
    val slashQuery = if (input.startsWith("/")) input.drop(1) else ""
    val popupCommands = remember(commands, slashQuery) {
        filterSlashCommands(commands.filter { it.enabled }, slashQuery)
    }
    var slashIndex by remember(slashQuery) { mutableStateOf(0) }
    LaunchedEffect(popupCommands) {
        if (slashIndex >= popupCommands.size) slashIndex = 0
    }
    // Apagar o `/` (ou qualquer edição que saia do modo comando) reabre o
    // menu na próxima `/` — o dismiss é válido só enquanto a query vive.
    LaunchedEffect(input) {
        if (!input.startsWith("/")) slashDismissed = false
    }

    fun pickSlash(command: FeatureCommand) {
        // Executa a AÇÃO REAL (não insere texto): mesmo caminho dos chips.
        onCommand(command.id, feature, threadId, onOpenPanel)
        input = ""
        slashDismissed = false
    }

    val slashKeyHandler: (KeyEvent) -> Boolean = { event ->
        if (!slashActive || popupCommands.isEmpty()) {
            false
        } else {
            when {
                event.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                    event.key == Key.DirectionDown -> {
                    slashIndex = (slashIndex + 1).coerceAtMost(popupCommands.size - 1)
                    true
                }
                event.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                    event.key == Key.DirectionUp -> {
                    slashIndex = (slashIndex - 1).coerceAtLeast(0)
                    true
                }
                event.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                    (event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.Tab) -> {
                    popupCommands.getOrNull(slashIndex)?.let { pickSlash(it) }
                    true
                }
                event.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                    event.key == Key.Escape -> {
                    slashDismissed = true
                    true
                }
                else -> false
            }
        }
    }

    val commandDescription: @Composable (FeatureCommand) -> String = { command ->
        stringResource(
            when (command.id) {
                FeatureCommandId.NEW -> R.string.oc_cmd_desc_new
                FeatureCommandId.RESUME -> R.string.oc_cmd_desc_resume
                FeatureCommandId.FORK -> R.string.oc_cmd_desc_fork
                FeatureCommandId.COMPACT -> R.string.oc_cmd_desc_compact
                FeatureCommandId.DIFF -> R.string.oc_cmd_desc_diff
                FeatureCommandId.REVIEW -> R.string.oc_cmd_desc_review
                FeatureCommandId.INIT -> R.string.oc_cmd_desc_init
                FeatureCommandId.STATUS -> R.string.oc_cmd_desc_status
            },
        )
    }

    BackHandler { onBack() }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        OcTopBar(
            title = title,
            subtitle = stringResource(R.string.oc_chat_subtitle, threadId.take(8)),
            onBack = onBack,
            leading = { BrandMark(size = 30.dp) },
            showDivider = true,
            actions = {
                IconButton(onClick = onOpenPanel, modifier = Modifier.size(OCSize.touch)) {
                    Icon(
                        Icons.Default.Extension,
                        contentDescription = stringResource(R.string.oc_panel_title),
                        tint = c.textMuted,
                    )
                }
            },
        )

        // P3-3: conteúdo centralizado com largura máxima (720 dp) — a coluna de
        // mensagens e o composer não esticam em tablet/paisagem.
        androidx.compose.foundation.layout.Box(
            Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .widthIn(max = OCWindow.contentMax)
                    .fillMaxWidth()
                    // BUG-004: navegação do menu `/` por teclado — o handler
                    // fica num ANCESTRAL do campo focado (preview pass).
                    .onPreviewKeyEvent(slashKeyHandler),
            ) {
                ChatMessageList(
                    messages = messages,
                    thinking = thinking,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    activity = activity,
                    onStop = onStop,
                )

                val modelLabel = model ?: stringResource(R.string.oc_chat_model_default)
                val effortValue = effort
                val modelPill = if (effortValue != null) {
                    stringResource(R.string.oc_chat_model_effort, modelLabel, effortValue)
                } else modelLabel

                ChatHintRow()
                StatusPillsRow(
                    modelPill = modelPill,
                    approvalPill = if (approval == "never") {
                        stringResource(R.string.oc_chat_approval_none)
                    } else {
                        stringResource(R.string.oc_chat_approval_ask)
                    },
                    sandboxUntrusted = sandbox != null && sandbox != "danger-full-access",
                )

                OfflineBanner(visible = !isOnline, modifier = Modifier.padding(horizontal = OCSpace.lg))

                MentionDropdown(
                    visible = mentionQuery != null,
                    matches = matches,
                    onPick = { feature.pickFile(it) },
                )

                // BUG-004: popup do menu `/` ancorado ao composer (acima dele),
                // filtrado, navegável e com seleção que EXECUTA o comando.
                SlashCommandPopup(
                    visible = slashActive,
                    commands = popupCommands,
                    selectedIndex = slashIndex,
                    descriptionOf = commandDescription,
                    onPick = ::pickSlash,
                    animated = !rememberReducedMotion(),
                )

                ComposerBar(
                    value = input,
                    onValueChange = { input = it },
                    isBusy = thinking,
                    placeholder = stringResource(R.string.oc_chat_hint),
                    sendContentDescription = if (thinking) {
                        stringResource(R.string.oc_chat_send_steer)
                    } else {
                        stringResource(R.string.oc_chat_send)
                    },
                    onSend = { text ->
                        val steered = if (thinking) feature.steer(threadId, text) else false
                        if (!steered) {
                            val submitted = resolveSlashSubmission(text, popupCommands, slashActive)
                            if (submitted != null) {
                                pickSlash(submitted)
                            } else {
                                onSend(text)
                            }
                        }
                        input = ""
                    },
                    onStop = onStop,
                )

                CommandChipsRow(
                    commands = commands,
                    onCommand = { id -> onCommand(id, feature, threadId, onOpenPanel) },
                )
                Spacer(Modifier.height(OCSpace.sm))
            }
        }
    }
}

/** Lista de mensagens + indicador "pensando" (tokens, keys estáveis). */
@Composable
internal fun ChatMessageList(
    messages: List<ChatMessage>,
    thinking: Boolean,
    modifier: Modifier = Modifier,
    activity: app.opencodex.data.TurnActivity? = null,
    onStop: (() -> Unit)? = null,
) {
    val c = OCColors.current
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(vertical = OCSpace.sm),
    ) {
        if (messages.isEmpty() && !thinking) {
            item(key = "chat-empty") {
                EmptyState(
                    title = stringResource(R.string.oc_chat_empty_title),
                    message = stringResource(R.string.oc_chat_empty_message),
                    accent = c.accent,
                )
            }
        }
        items(messages, key = { it.id }) { message -> MessageBubble(message) }
        if (thinking) {
            item(key = "chat-thinking") {
                val current = activity ?: app.opencodex.data.TurnActivity(
                    label = stringResource(R.string.oc_chat_thinking),
                    startedAtMs = System.currentTimeMillis(),
                )
                LiveActivityIndicator(activity = current, onStop = onStop)
            }
        }
    }
}

/** Pills de status (modelo/aprovação/sandbox) — cor + ícone, nunca só cor. */
@Composable
internal fun StatusPillsRow(
    modelPill: String,
    approvalPill: String,
    sandboxUntrusted: Boolean,
) {
    val c = OCColors.current
    val pillsScroll = rememberScrollState()
    Row(
        Modifier
            .fillMaxWidth()
            // R3 problema 7: fade de continuação — pills fora do viewport não
            // cortam "a seco" na borda (a cor é o fundo real do chat).
            .horizontalFadeEdge(pillsScroll, c.bg)
            .horizontalScroll(pillsScroll)
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs),
        horizontalArrangement = Arrangement.spacedBy(OCSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusPill(modelPill, OcStatusTone.Info)
        StatusPill(approvalPill, OcStatusTone.Warn)
        if (sandboxUntrusted) {
            StatusPill(stringResource(R.string.oc_chat_sandbox_untrusted), OcStatusTone.Error)
        }
    }
}

/** Barra de comandos `/` com [OcChip] (≥ 48 dp); desabilitado com motivo abaixo. */
@Composable
internal fun CommandChipsRow(
    commands: List<FeatureCommand>,
    onCommand: (FeatureCommandId) -> Unit,
) {
    val c = OCColors.current
    val chipsScroll = rememberScrollState()
    Row(
        Modifier
            .fillMaxWidth()
            // R3 problema 7: fade de continuação — o último chip visível não
            // corta "a seco" na borda (a cor é o fundo real do chat).
            .horizontalFadeEdge(chipsScroll, c.bg)
            .horizontalScroll(chipsScroll)
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs),
        horizontalArrangement = Arrangement.spacedBy(OCSpace.xs),
    ) {
        commands.forEach { command ->
            OcChip(
                label = command.id.label,
                enabled = command.enabled,
                onClick = { onCommand(command.id) },
            )
        }
    }
    // P2-1: o motivo é LOCALIZADO na UI — bloqueios locais viram recursos via
    // [FeatureCommandBlock]. P2-6 (rodada 3): `serverReason` (texto cru do
    // app-server, possivelmente em outro idioma) entra em TEMPLATE localizado
    // ("Indisponível neste servidor: %s") — a estrutura da frase é do locale;
    // o conteúdo do servidor segue como detalhe.
    commands.firstOrNull { !it.enabled }?.let { disabledCommand ->
        val reason = disabledCommand.serverReason
            ?.takeIf { it.isNotBlank() }
            ?.let { serverReason ->
                stringResource(R.string.oc_command_server_unavailable, serverReason)
            } ?: when (disabledCommand.blocked) {
                FeatureCommandBlock.NEEDS_THREAD -> stringResource(R.string.oc_command_block_no_thread)
                FeatureCommandBlock.TURN_BUSY -> stringResource(R.string.oc_command_block_busy)
                null -> null
            }
        if (reason != null) {
            StatusPill(
                text = stringResource(R.string.oc_chat_command_reason, reason),
                tone = OcStatusTone.Warn,
                modifier = Modifier.padding(horizontal = OCSpace.lg, vertical = OCSpace.xxs),
            )
        }
    }
}

/** Dropdown de menções `@` sobre o composer: rows ≥ 48 dp, vazio textual. */
@Composable
private fun MentionDropdown(
    visible: Boolean,
    matches: List<app.opencodex.features.FileMatch>,
    onPick: (String) -> Unit,
) {
    val c = OCColors.current
    if (!visible) return
    val currentMatches = matches
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg)
            .background(c.surface, RoundedCornerShape(OCRadius.md)),
    ) {
        if (currentMatches.isEmpty()) {
            Text(
                stringResource(R.string.oc_chat_mention_empty),
                style = OCType.labelSmall,
                color = c.textFaint,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = OCSpace.lg, vertical = OCSpace.md),
            )
        } else {
            currentMatches.take(6).forEach { match ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = OCSize.touch)
                        .clickable(role = Role.Button) { onPick(match.path) }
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
                    Column {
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
        }
    }
}

private fun onCommand(
    id: FeatureCommandId,
    feature: FeatureViewModel,
    threadId: String,
    openPanel: () -> Unit,
) {
    feature.runCommand(id, threadId)
    if (id == FeatureCommandId.RESUME || id == FeatureCommandId.DIFF ||
        id == FeatureCommandId.STATUS || id == FeatureCommandId.INIT
    ) openPanel()
}

// ---------------------------------------------------------------- Previews

private const val CHAT_PREVIEW_LIGHT_BG = 0xFFF7F6FA
private const val CHAT_PREVIEW_DARK_BG = 0xFF0A0910

@Preview(name = "Chat · Light", showBackground = true, backgroundColor = CHAT_PREVIEW_LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun FeatureChatLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        Column(Modifier.fillMaxSize().background(OCColors.current.bg)) {
            ChatMessageList(
                messages = fakeChatMessages,
                thinking = false,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            StatusPillsRow(
                modelPill = "gpt-5-codex · high",
                approvalPill = stringResource(R.string.oc_chat_approval_ask),
                sandboxUntrusted = false,
            )
            CommandChipsRow(
                commands = featureCommands(threadId = "thread-1", thinking = false, disabled = emptyMap()),
                onCommand = {},
            )
            ComposerBar(
                value = "",
                onValueChange = {},
                placeholder = stringResource(R.string.oc_chat_hint),
            )
        }
    }
}

@Preview(name = "Chat · Dark (pensando)", showBackground = true, backgroundColor = CHAT_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FeatureChatDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        Column(Modifier.fillMaxSize().background(OCColors.current.bg)) {
            ChatMessageList(
                messages = fakeChatMessages.take(1),
                thinking = true,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            StatusPillsRow(
                modelPill = stringResource(R.string.oc_chat_model_default),
                approvalPill = stringResource(R.string.oc_chat_approval_none),
                sandboxUntrusted = true,
            )
            CommandChipsRow(
                commands = featureCommands(threadId = null, thinking = true, disabled = emptyMap()),
                onCommand = {},
            )
            ComposerBar(
                value = "Escreva um resumo do que mudou",
                onValueChange = {},
                placeholder = stringResource(R.string.oc_chat_hint),
                isBusy = true,
            )
        }
    }
}


/**
 * Dica de composer: chips de atalho (`/` comandos, `@` arquivos) numa linha
 * discreta acima dos pills de status — mantém o campo limpo e ensina os
 * atalhos sem um placeholder poluído.
 */
@Composable
internal fun ChatHintRow() {
    val c = OCColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = OCSpace.lg + OCSpace.xs, end = OCSpace.lg, bottom = OCSpace.xs),
        horizontalArrangement = Arrangement.spacedBy(OCSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HintKey("/", stringResource(R.string.oc_chat_hint_commands), c)
        HintKey("@", stringResource(R.string.oc_chat_hint_files), c)
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun HintKey(key: String, label: String, c: OCColors) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .clip(RoundedCornerShape(OCRadius.xs))
                .background(c.surfaceHigh)
                .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.xs))
                .padding(horizontal = 5.dp, vertical = 1.dp),
        ) {
            Text(key, style = OCType.monoSmall, color = c.textMuted)
        }
        Spacer(Modifier.width(OCSpace.xs))
        Text(label, style = OCType.caption, color = c.textFaint, maxLines = 1)
    }
}
