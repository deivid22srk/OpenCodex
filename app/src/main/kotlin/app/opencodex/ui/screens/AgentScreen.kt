package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.opencodex.codex.ThreadSummary
import app.opencodex.data.ApprovalChoice
import app.opencodex.data.ApprovalRequest
import app.opencodex.data.ChatMessage
import app.opencodex.ui.components.AgentTopBar
import app.opencodex.ui.components.ApprovalSheet
import app.opencodex.ui.components.BlobAvatar
import app.opencodex.ui.components.EmptyState
import app.opencodex.ui.components.MessageBubble
import app.opencodex.ui.components.PrimaryButton
import app.opencodex.ui.components.SmallPill
import app.opencodex.ui.components.ThinkingDots
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCWindow
import app.opencodex.ui.theme.OCType

/**
 * Chat do agente. Em telas largas (≥ 840 dp) mostra o painel de conversas ao
 * lado do chat. Os parâmetros extras têm valores padrão para não alterar a
 * assinatura usada pelo orquestrador.
 */
@Composable
fun AgentScreen(
    threadId: String,
    title: String,
    messages: List<ChatMessage>,
    thinking: Boolean,
    approval: ApprovalRequest?,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onChoice: (ApprovalChoice) -> Unit,
    onOpenChanges: () -> Unit,
    threads: List<ThreadSummary> = emptyList(),
    onOpenThread: (String) -> Unit = {},
    onNewThread: () -> Unit = {},
) {
    var input by remember(threadId) { mutableStateOf("") }
    val c = OCColors.current

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        val expanded = maxWidth >= OCWindow.expandedMin
        if (expanded && threads.isNotEmpty()) {
            Row(Modifier.fillMaxSize()) {
                ConversationRail(
                    threads = threads,
                    activeId = threadId,
                    onOpenThread = onOpenThread,
                    onNewThread = onNewThread,
                    modifier = Modifier
                        .width(280.dp)
                        .fillMaxSize()
                        .background(c.bgSoft),
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .background(c.bg),
                ) {
                    ChatColumn(
                        threadId = threadId,
                        title = title,
                        messages = messages,
                        thinking = thinking,
                        input = input,
                        onInput = { input = it },
                        onBack = onBack,
                        onSend = {
                            if (input.isNotBlank()) { onSend(input); input = "" }
                        },
                        onStop = onStop,
                        onOpenChanges = onOpenChanges,
                        compact = false,
                    )
                }
            }
        } else {
            ChatColumn(
                threadId = threadId,
                title = title,
                messages = messages,
                thinking = thinking,
                input = input,
                onInput = { input = it },
                onBack = onBack,
                onSend = {
                    if (input.isNotBlank()) { onSend(input); input = "" }
                },
                onStop = onStop,
                onOpenChanges = onOpenChanges,
                compact = true,
            )
        }
    }

    approval?.let { ApprovalSheet(it, onChoice) }
}

@Suppress("DEPRECATION") // Send não tem equivalente AutoMirrored nesta versão do material-icons.
@Composable
private fun ChatColumn(
    threadId: String,
    title: String,
    messages: List<ChatMessage>,
    thinking: Boolean,
    input: String,
    onInput: (String) -> Unit,
    onBack: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onOpenChanges: () -> Unit,
    compact: Boolean,
) {
    val c = OCColors.current
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, thinking) {
        val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        if (last >= messages.size - 2) {
            runCatching { listState.animateScrollToItem(messages.size - 1 + if (thinking) 1 else 0) }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        AgentTopBar(
            title = title,
            subtitle = "Codex · ${threadId.take(8)}",
            color = c.indigo,
            onBack = onBack,
            onMenu = onOpenChanges,
        )

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty() && !thinking) {
                EmptyState(
                    title = "Uma conversa nova",
                    message = "Descreva o que você quer que o Codex faça. Comandos, diffs e aprovações aparecem aqui — sem terminal.",
                    accent = c.indigo,
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        top = OCSpace.sm,
                        bottom = OCSpace.lg,
                    ),
                ) {
                    items(messages, key = { it.id }) { message ->
                        MessageBubble(message)
                    }
                    if (thinking) {
                        item(key = "thinking-indicator") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = OCSize.touch)
                                    .padding(horizontal = OCSpace.xl),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ThinkingDots()
                                Spacer(Modifier.width(OCSpace.sm))
                                Text(
                                    "Codex está pensando…",
                                    style = OCType.labelSmall,
                                    color = c.textMuted,
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallPill("gpt-5-codex", c.purple)
            Spacer(Modifier.width(OCSpace.xs))
            SmallPill("pedir aprovação", c.amber)
            Spacer(Modifier.weight(1f))
            if (thinking) {
                IconButton(onClick = onStop, modifier = Modifier.size(OCSize.touch)) {
                    Icon(
                        Icons.Default.Stop,
                        contentDescription = "Interromper resposta",
                        tint = c.red,
                    )
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { },
                modifier = Modifier
                    .size(OCSize.touch)
                    .background(c.surfaceHigh, CircleShape),
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Anexar arquivo",
                    tint = c.textMuted,
                )
            }
            Spacer(Modifier.width(OCSpace.sm))
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = OCSize.input, max = if (compact) 112.dp else 84.dp)
                    .background(c.surfaceHigh, RoundedCornerShape(OCRadius.lg))
                    .padding(horizontal = OCSpace.lg, vertical = OCSpace.md),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = input,
                    onValueChange = onInput,
                    maxLines = 4,
                    textStyle = OCType.bodyMedium.copy(color = c.text),
                    decorationBox = { inner ->
                        if (input.isEmpty()) {
                            Text(
                                "Pergunte ao Codex",
                                style = OCType.bodyMedium,
                                color = c.textFaint,
                            )
                        }
                        inner()
                    },
                )
            }
            Spacer(Modifier.width(OCSpace.sm))
            IconButton(
                onClick = onSend,
                modifier = Modifier
                    .size(OCSize.touch)
                    .background(c.purple, CircleShape),
            ) {
                Icon(
                    if (input.isBlank()) Icons.Default.Mic else Icons.Default.Send,
                    contentDescription = if (input.isBlank()) "Ditar mensagem" else "Enviar mensagem",
                    tint = if (c.isDark) c.bg else androidx.compose.ui.graphics.Color.White,
                )
            }
        }
        Spacer(Modifier.height(OCSpace.sm))
    }
}

@Composable
private fun ConversationRail(
    threads: List<ThreadSummary>,
    activeId: String,
    onOpenThread: (String) -> Unit,
    onNewThread: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OCColors.current
    Column(modifier) {
        Spacer(Modifier.height(OCSpace.lg))
        Row(Modifier.fillMaxWidth().padding(horizontal = OCSpace.lg), verticalAlignment = Alignment.CenterVertically) {
            BlobAvatar(c.orange, size = 32.dp)
            Spacer(Modifier.width(OCSpace.sm))
            Text(
                "Conversas",
                style = OCType.titleLarge,
                color = c.text,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(OCSpace.md))
        PrimaryButton(
            text = "Nova conversa",
            modifier = Modifier.fillMaxWidth().padding(horizontal = OCSpace.lg),
            color = c.purple,
            onClick = onNewThread,
        )
        Spacer(Modifier.height(OCSpace.md))
        LazyColumn {
            items(threads, key = { it.id }) { thread ->
                val active = thread.id == activeId
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = OCSize.row)
                        .background(if (active) c.surfaceHigh else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { onOpenThread(thread.id) }
                        .padding(horizontal = OCSpace.lg, vertical = OCSpace.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        thread.name ?: thread.preview ?: thread.id.take(8),
                        style = OCType.titleSmall,
                        color = if (active) c.text else c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
