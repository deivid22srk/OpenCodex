package app.opencodex.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import android.content.res.Configuration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.data.ApprovalChoice
import app.opencodex.data.ApprovalRequest
import app.opencodex.data.ChatMessage
import app.opencodex.data.CommandInfo
import app.opencodex.data.CommandStatus
import app.opencodex.data.DiffInfo
import app.opencodex.data.MessageKind
import app.opencodex.ui.screens.fakeApprovalRequest
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OpenCodexTheme
import app.opencodex.ui.theme.rememberReducedMotion

/**
 * Bubble do chat. P3-2 (rodada 2): as cores vêm dos TOKENS
 * `authorUser/onAuthorUser` e `authorAgent/onAuthorAgent` (pareados por tema,
 * AA ≥ 4.5:1) — o campo `authorColor` foi removido do modelo e a inferência
 * `onColorFor` (com os hex 0xFF14131A/White fora do tema) foi removida.
 */
@Composable
fun MessageBubble(message: ChatMessage) {
    when {
        message.kind == MessageKind.COMMAND && message.command != null -> CommandCard(message.command)
        message.kind == MessageKind.DIFF && message.diff != null -> DiffCard(message.diff)
        else -> TextMessage(message)
    }
}

@Composable
private fun TextMessage(message: ChatMessage) {
    val c = OCColors.current
    val bubble = if (message.fromUser) c.authorUser else c.authorAgent
    val textColor = if (message.fromUser) c.onAuthorUser else c.onAuthorAgent

    Column(
        Modifier
            .messageEnter(message.id)
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs),
        horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start,
    ) {
        if (!message.fromUser) {
            Text(
                message.author,
                style = OCType.labelSmall,
                color = c.textMuted,
                modifier = Modifier.padding(start = OCSpace.xs, bottom = OCSpace.xs),
            )
        }
        Box(
            Modifier
                .then(
                    if (message.fromUser) {
                        Modifier
                            .fillMaxWidth(OCSize.bubbleMaxFraction)
                            .background(bubble, RoundedCornerShape(OCRadius.lg))
                            .padding(horizontal = OCSpace.lg, vertical = OCSpace.md)
                    } else {
                        // Prosa do agente: full-width, sem bolha (estilo Codex).
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = OCSpace.xs)
                    },
                ),
        ) {
            Column {
                if (message.fromUser) {
                    Text(
                        message.body,
                        style = OCType.bodyLarge,
                        color = textColor,
                    )
                } else {
                    // P1-1 (BUG #14): durante o streaming, o corpo que chega ao
                    // MarkdownText (e ao CodeBlock/CodeHighlighter dentro dele)
                    // é AMOSTRADO — re-parse limitado a ~8×/s em vez de a cada
                    // delta. Mensagem completa (streaming=false) renderiza o
                    // corpo EXATO direto; mensagens do usuário não passam por
                    // markdown e não precisam de throttle.
                    MarkdownText(
                        rememberSampledText(message.body, message.streaming, message.id),
                        onLink = null,
                    )
                }
                if (message.streaming) StreamingCursor()
            }
        }
        Row(
            Modifier.padding(top = OCSpace.xs, end = OCSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            message.turnSummary?.let { summary ->
                Text(
                    summary,
                    style = OCType.caption,
                    color = c.textFaint,
                )
                Text(" • ", style = OCType.caption, color = c.textFaint)
            }
            Text(
                message.time,
                style = OCType.caption,
                color = c.textFaint,
            )
        }
    }
}

@Composable
internal fun StreamingCursor() {
    val c = OCColors.current
    // Reduce motion: cursor estático (sem pulso infinito) — especificação §2.5.
    val reducedMotion = rememberReducedMotion()
    val alpha = if (reducedMotion) {
        0.85f
    } else {
        val transition = rememberInfiniteTransition(label = "cursor")
        transition.animateFloat(
            initialValue = 0.15f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(520, easing = FastOutSlowInEasing),
                RepeatMode.Reverse,
            ),
            label = "cursor-alpha",
        ).value
    }
    Spacer(
        Modifier
            .padding(top = OCSpace.xs)
            .size(width = 2.dp, height = 14.dp)
            .background(OCColors.current.purple)
            .graphicsLayer { this.alpha = alpha },
    )
}

/**
 * Célula de execução no formato do **Codex Desktop**:
 *
 * ```
 * ● Executando  git status            (durante)
 *   └ <últimas linhas de saída>
 * ● Ran  git status · 0,2 s           (ok)
 * ✗ Exited (1)  ./gradlew test        (falha)
 * ```
 *
 * Durante a execução o cabeçalho faz shimmer; a saída mostra as últimas
 * linhas (streaming) e "… N linhas omitidas" quando truncada. Expandir mostra
 * a saída completa com botão de copiar; recolher mantém a célula compacta
 * (padrão do Codex: histórico não vira parede de texto).
 */
@Composable
fun CommandCard(command: CommandInfo) {
    val c = OCColors.current
    var expanded by remember { mutableStateOf(false) }
    val running = command.status == CommandStatus.RUNNING
    val failed = command.status == CommandStatus.FAILED
    val accent = when (command.status) {
        CommandStatus.DONE -> c.green
        CommandStatus.FAILED -> c.red
        CommandStatus.RUNNING -> c.accent
    }
    val headline = when (command.status) {
        CommandStatus.DONE -> stringResource(R.string.oc_command_ran)
        CommandStatus.FAILED -> stringResource(
            R.string.oc_command_exited,
            command.exitCode?.toString() ?: stringResource(R.string.oc_command_status_failed),
        )
        CommandStatus.RUNNING -> stringResource(R.string.oc_command_running)
    }
    val lines = remember(command.output) {
        command.output.replace("\r\n", "\n").split('\n').filter { it.isNotEmpty() }
    }
    val collapsedPreview = if (expanded) emptyList() else lines.takeLast(PREVIEW_LINES)
    val hiddenCount = if (expanded) 0 else (lines.size - collapsedPreview.size).coerceAtLeast(0)

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.bgSoft)
            .clickable { expanded = !expanded }
            .animateContentSize()
            .padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
    ) {
        // Cabeçalho: marcador (•/✗) + verbo + comando em mono.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            StatusDot(accent = accent, running = running)
            Spacer(Modifier.width(OCSpace.sm))
            Text(headline, style = OCType.labelMedium, color = c.text)
            Spacer(Modifier.width(OCSpace.sm))
            val cmdScroll = rememberScrollState()
            Text(
                command.command,
                style = OCType.monoSmall.copy(color = c.text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .horizontalFadeEdge(cmdScroll, c.bgSoft)
                    .horizontalScroll(cmdScroll),
            )
            if (!running && command.durationMs > 0) {
                Spacer(Modifier.width(OCSpace.sm))
                Text("• ${formatDuration(command.durationMs)}", style = OCType.caption, color = c.textFaint)
            }
            Spacer(Modifier.width(OCSpace.xs))
            Text(
                if (expanded) "▾" else "▸",
                style = OCType.caption,
                color = c.textFaint,
            )
        }

        // Saída: últimas linhas com o prefixo └, como no Codex.
        if (collapsedPreview.isNotEmpty()) {
            Spacer(Modifier.height(OCSpace.xs))
            collapsedPreview.forEachIndexed { index, line ->
                OutputLine(
                    line = line,
                    prefix = if (index == 0) "└ " else "  ",
                    muted = failed || !running,
                )
            }
            if (hiddenCount > 0) {
                Text(
                    stringResource(R.string.oc_command_omit, hiddenCount),
                    style = OCType.caption,
                    color = c.textFaint,
                    modifier = Modifier.padding(start = OCSpace.lg, top = OCSpace.xxs),
                )
            }
        } else if (expanded) {
            Spacer(Modifier.height(OCSpace.xs))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.oc_command_output_lines, lines.size),
                    style = OCType.caption,
                    color = c.textFaint,
                )
                Spacer(Modifier.weight(1f))
                if (command.output.isNotBlank()) {
                    CopyButton(command.output, label = stringResource(R.string.oc_command_copy_output))
                }
            }
            Spacer(Modifier.height(OCSpace.xxs))
            val outScroll = rememberScrollState()
            Column(Modifier.fillMaxWidth().horizontalScroll(outScroll)) {
                lines.forEach { line -> OutputLine(line = line, prefix = "", muted = true) }
            }
        }
    }
}

private const val PREVIEW_LINES = 6

@Composable
private fun StatusDot(accent: androidx.compose.ui.graphics.Color, running: Boolean) {
    val reducedMotion = rememberReducedMotion()
    val alpha = if (running && !reducedMotion) {
        val t = rememberInfiniteTransition(label = "cmd-dot")
        t.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "cmd-dot-a",
        ).value
    } else {
        1f
    }
    Box(
        Modifier
            .size(8.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(accent.copy(alpha = alpha)),
    )
}

@Composable
private fun OutputLine(line: String, prefix: String, muted: Boolean) {
    val c = OCColors.current
    Row {
        Text(prefix, style = OCType.monoSmall, color = c.textFaint)
        Text(
            line,
            fontFamily = FontFamily.Monospace,
            style = OCType.monoSmall.copy(color = if (muted) c.textMuted else c.text),
            maxLines = if (prefix.isEmpty()) Int.MAX_VALUE else 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Duração do comando formatada com os recursos do app (unidades por locale). */
@Composable
private fun formatDuration(ms: Long): String = when {
    ms <= 0 -> stringResource(R.string.oc_duration_none)
    ms < 1_000 -> stringResource(R.string.oc_duration_ms, ms)
    ms < 60_000 -> stringResource(
        R.string.oc_duration_s,
        String.format(java.util.Locale.getDefault(), "%.1f", ms / 1_000f),
    )
    else -> stringResource(R.string.oc_duration_min_s, ms / 60_000, (ms % 60_000) / 1_000)
}

/**
 * Linhas de patch visíveis com o diff colapsado — R3 problema 6: diffs longos
 * não renderizam tudo de uma vez; o restante vira indicador "+N linhas ocultas"
 * que EXPANDE e RECOLHE (R5 problema 4 — toggle bidirecional). Diffs curtos
 * (≤ este valor) ficam intactos.
 */
private const val DIFF_COLLAPSED_LINES = 14

/** Diff com modo unificado e lado a lado. */
@Composable
fun DiffCard(diff: DiffInfo) {
    val c = OCColors.current
    var sideBySide by remember { mutableStateOf(false) }
    var expanded by remember(diff.patch) { mutableStateOf(false) }
    val patchLines = remember(diff.patch) { diff.patch.replace("\r\n", "\n").lineSequence().toList() }
    val visibleLines = if (expanded) patchLines else patchLines.take(DIFF_COLLAPSED_LINES)
    val hiddenLines = patchLines.size - visibleLines.size
    // R5 problema 4: o indicador é BIDIRECIONAL (expandir/recolher), então
    // precisa permanecer visível enquanto houver linhas recolhíveis — não só
    // enquanto faltam linhas (antes ele sumia ao expandir e não havia volta).
    val collapsible = patchLines.size > DIFF_COLLAPSED_LINES
    // Mesmo padrão do [CommandCard]: chevron gira 180° com o estado.
    val chevron by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "diff-chevron",
    )
    val unifiedScroll = rememberScrollState()
    val sideScroll = rememberScrollState()
    val pathScroll = rememberScrollState()
    // R3 problema 6: o card anuncia o TOTAL de linhas ao TalkBack — o viewport
    // pode estar colapsado (o indicador "+N linhas ocultas" complementa).
    val totalLinesDescription = pluralStringResource(
        R.plurals.oc_diff_line_count,
        patchLines.size,
        patchLines.size,
    )

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs)
            .background(c.surface, RoundedCornerShape(OCRadius.lg))
            .semantics { contentDescription = "${diff.path}, $totalLinesDescription" }
            .padding(OCSpace.lg),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                diff.path,
                style = OCType.labelMedium,
                color = c.text,
                modifier = Modifier
                    .weight(1f)
                    .horizontalFadeEdge(pathScroll, c.surface)
                    .horizontalScroll(pathScroll),
            )
            Spacer(Modifier.width(OCSpace.sm))
            Text("+${diff.added}", color = c.green, style = OCType.labelSmall)
            Spacer(Modifier.width(OCSpace.xs))
            Text("−${diff.removed}", color = c.red, style = OCType.labelSmall)
        }
        Spacer(Modifier.height(OCSpace.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmallPill(
                if (sideBySide) {
                    stringResource(R.string.oc_diff_side_by_side)
                } else {
                    stringResource(R.string.oc_diff_unified)
                },
                c.indigo,
                onClick = { sideBySide = !sideBySide },
            )
            Spacer(Modifier.weight(1f))
            Text(
                pluralStringResource(R.plurals.oc_diff_line_count, patchLines.size, patchLines.size),
                style = OCType.labelSmall,
                color = c.textFaint,
            )
        }
        Spacer(Modifier.height(OCSpace.md))
        if (sideBySide) {
            DiffSideBySide(visibleLines, c, sideScroll)
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .horizontalFadeEdge(unifiedScroll, c.surface)
                    .horizontalScroll(unifiedScroll),
            ) {
                visibleLines.forEach { line -> DiffLine(line, c) }
            }
        }
        if (collapsible) {
            // R5 problema 4 (antes R3 problema 6): affordance EXPLÍCITA das
            // linhas fora do bloco visível — o scroll horizontal permanece,
            // mas o corte seco não lê mais como truncamento. O MESMO alvo
            // alterna expandir/recolher (`expanded = !expanded`): colapsado
            // diz QUANTAS linhas faltam ("+N linhas ocultas"); expandido vira
            // "− Recolher" e o chevron gira (alvo ≥ 48 dp, papel Button).
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = OCSpace.xs)
                    .heightIn(min = OCSize.touch)
                    .clip(RoundedCornerShape(OCRadius.sm))
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(horizontal = OCSpace.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (expanded) {
                        stringResource(R.string.oc_diff_collapse)
                    } else {
                        pluralStringResource(R.plurals.oc_diff_hidden_lines, hiddenLines, hiddenLines)
                    },
                    style = OCType.labelMedium,
                    color = c.accent,
                )
                Spacer(Modifier.width(OCSpace.xs))
                Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier
                        .size(OCSize.iconInline)
                        .graphicsLayer { rotationZ = chevron },
                )
            }
        }
    }
}

@Composable
private fun DiffLine(line: String, c: app.opencodex.ui.theme.OCColors) {
    val prefix: Char
    val color: Color
    val background: Color
    when {
        line.startsWith("+++") || line.startsWith("---") -> {
            prefix = ' '; color = c.textFaint; background = Color.Transparent
        }
        line.startsWith("+") -> {
            // Cores canônicas de diff do Codex (#213A2B / #DAFBE1).
            prefix = '+'; color = c.diffAddFg; background = c.diffAddBg
        }
        line.startsWith("-") -> {
            prefix = '-'; color = c.diffDelFg; background = c.diffDelBg
        }
        line.startsWith("@@") -> {
            prefix = '@'; color = c.accent; background = c.accentSoft
        }
        else -> {
            prefix = ' '; color = c.textMuted; background = Color.Transparent
        }
    }
    Row(
        Modifier
            .background(background)
            .padding(vertical = 1.dp, horizontal = OCSpace.xs),
    ) {
        Text(prefix.toString(), style = OCType.mono, color = color)
        Spacer(Modifier.width(OCSpace.sm))
        Text(
            line.removePrefix(prefix.toString()),
            fontFamily = FontFamily.Monospace,
            style = OCType.mono.copy(color = color),
        )
    }
}

@Composable
private fun DiffSideBySide(
    lines: List<String>,
    c: app.opencodex.ui.theme.OCColors,
    scroll: ScrollState,
) {
    val old = mutableListOf<String>()
    val new = mutableListOf<String>()
    lines.forEach { line ->
        when {
            line.startsWith("@@") || line.startsWith("+++") || line.startsWith("---") -> {
                old += line
                new += line
            }
            line.startsWith("-") -> old += line
            line.startsWith("+") -> new += line
            else -> { old += line; new += line }
        }
    }
    val maxRows = maxOf(old.size, new.size)
    Column(
        Modifier
            .fillMaxWidth()
            .horizontalFadeEdge(scroll, c.surface)
            .horizontalScroll(scroll),
    ) {
        repeat(maxRows) { index ->
            Row {
                Box(Modifier.width(220.dp)) {
                    old.getOrNull(index)?.let { DiffLine(it, c) }
                }
                Box(Modifier.width(220.dp)) {
                    new.getOrNull(index)?.let { DiffLine(it, c) }
                }
            }
        }
    }
}

/**
 * Bottom sheet de aprovação: superfície clara sobre app escuro, como nas
 * referências. FECHAR NÃO NEGA (BUGS #2/#3/#8): o swipe-to-dismiss/handle
 * chama [onDismiss] e o comando fica pendente (o host mostra banner de
 * reabertura). Três ações explícitas ≥ 48 dp com cores/ícones semânticos:
 * permitir uma vez (`purple`/Check), sempre nesta sessão (`amber`/Schedule)
 * e negar (`red`/Close). Sem alpha < 0.7 sobre texto; sem emoji como ícone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApprovalSheet(
    request: ApprovalRequest,
    onChoice: (ApprovalChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = OCColors.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = rememberOcHaptic()
    val onSheet = c.text
    // Regra do design system: alpha sobre texto nunca abaixo de 0.7.
    val onSheetMuted = onSheet.copy(alpha = 0.7f)
    val onAccent = c.onAccent

    // Superfície de sheet do TEMA (não "clara sobre escuro"): no dark é #1B1B1B,
    // no light é branco — consistente com os sheets do Codex Desktop.
    ModalBottomSheet(
        onDismissRequest = { haptic(); onDismiss() },
        sheetState = state,
        containerColor = c.surface,
        contentColor = onSheet,
        shape = RoundedCornerShape(topStart = OCRadius.xl, topEnd = OCRadius.xl),
    ) {
        Column(Modifier.padding(horizontal = OCSpace.xl).padding(bottom = OCSpace.xl)) {
            Text(
                stringResource(R.string.oc_approval_requested_by, request.title),
                style = OCType.labelSmall,
                color = onSheetMuted,
            )
            Spacer(Modifier.height(OCSpace.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(OCSpace.xxxl)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(c.amber.copy(alpha = if (c.isDark) 0.18f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Security,
                        contentDescription = null,
                        tint = c.amber,
                        modifier = Modifier.size(OCSize.iconInline),
                    )
                }
                Spacer(Modifier.width(OCSpace.sm))
                Text(
                    request.title,
                    style = OCType.titleLarge,
                    color = onSheet,
                    textAlign = TextAlign.Start,
                )
            }
            Spacer(Modifier.height(OCSpace.lg))
            Text(
                request.command,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.surfaceHigh, RoundedCornerShape(OCRadius.md))
                    .padding(OCSpace.lg),
                fontFamily = FontFamily.Monospace,
                style = OCType.bodyMedium.copy(color = onSheet),
            )
            Spacer(Modifier.height(OCSpace.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    request.reason,
                    style = OCType.bodySmall,
                    color = onSheetMuted,
                    modifier = Modifier.weight(1f),
                )
                CopyButton(
                    text = request.command,
                    label = stringResource(R.string.oc_action_copy),
                    modifier = Modifier.heightIn(min = OCSize.touch),
                )
            }
            Spacer(Modifier.height(OCSpace.xl))
            Column(verticalArrangement = Arrangement.spacedBy(OCSpace.sm)) {
                SheetButton(
                    text = stringResource(R.string.oc_approval_allow_once),
                    icon = Icons.Default.Check,
                    color = c.accent,
                    contentColor = onAccent,
                ) { haptic(); onChoice(ApprovalChoice.ONCE) }
                SheetButton(
                    text = stringResource(R.string.oc_approval_always),
                    icon = Icons.Default.Schedule,
                    color = c.amber,
                    contentColor = onAccent,
                ) { haptic(); onChoice(ApprovalChoice.ALWAYS) }
                SheetButton(
                    text = stringResource(R.string.oc_approval_deny),
                    icon = Icons.Default.Close,
                    color = c.red,
                    contentColor = onAccent,
                ) { haptic(); onChoice(ApprovalChoice.DENY) }
            }
        }
    }
}

@Composable
private fun SheetButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    androidx.compose.material3.Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = OCSize.button),
        shape = RoundedCornerShape(OCRadius.md),
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = contentColor,
        ),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(OCSize.iconInline))
        Spacer(Modifier.width(OCSpace.sm))
        Text(text, style = OCType.labelMedium, textAlign = TextAlign.Center)
    }
}

// ---------------------------------------------------------------- Previews

private const val CARDS_PREVIEW_LIGHT_BG = 0xFFF7F6FA
private const val CARDS_PREVIEW_DARK_BG = 0xFF0A0910


@Preview(name = "ApprovalSheet · Light", showBackground = true, backgroundColor = CARDS_PREVIEW_LIGHT_BG, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun ApprovalSheetLightPreview() {
    OpenCodexTheme(darkTheme = false) {
        ApprovalSheet(request = fakeApprovalRequest, onChoice = {}, onDismiss = {})
    }
}

@Preview(name = "ApprovalSheet · Dark", showBackground = true, backgroundColor = CARDS_PREVIEW_DARK_BG, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ApprovalSheetDarkPreview() {
    OpenCodexTheme(darkTheme = true) {
        ApprovalSheet(request = fakeApprovalRequest, onChoice = {}, onDismiss = {})
    }
}
