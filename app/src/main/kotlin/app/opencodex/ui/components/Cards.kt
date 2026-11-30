package app.opencodex.ui.components

import android.content.res.Configuration
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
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
import app.opencodex.ui.theme.OCMotion
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OpenCodexTheme
import app.opencodex.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay

/**
 * Bolha do chat.
 *
 * - **Usuário**: bolha alinhada à direita, cantos 24/24/24/6 (cauda no envio),
 *   fundo `authorUser` com hairline de acento, largura máxima 88%.
 * - **Agente**: prosa full-width sem bolha (padrão de leitura), com o nome
 *   acima em overline discreto e a hora abaixo.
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
            .padding(horizontal = OCSpace.lg, vertical = if (message.fromUser) OCSpace.sm else OCSpace.xs),
        horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start,
    ) {
        if (!message.fromUser) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(size = 18.dp)
                Spacer(Modifier.width(OCSpace.sm))
                Text(
                    message.author,
                    style = OCType.overline,
                    color = c.textFaint,
                )
            }
            Spacer(Modifier.height(OCSpace.xs))
        }
        Box(
            Modifier.then(
                if (message.fromUser) {
                    Modifier
                        .fillMaxWidth(OCSize.bubbleMaxFraction)
                        .clip(OCRadius.userBubble())
                        .background(bubble)
                        .border(OCSize.divider, c.userBubbleBorder, OCRadius.userBubble())
                        .padding(horizontal = OCSpace.lg, vertical = OCSpace.md)
                } else {
                    // Prosa do agente: full-width, sem bolha, largura de leitura.
                    Modifier.fillMaxWidth().padding(vertical = OCSpace.xxs)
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
                    MarkdownText(
                        rememberSampledText(message.body, message.streaming, message.id),
                        onLink = null,
                    )
                }
                if (message.streaming) StreamingCursor()
            }
        }
        Row(
            Modifier.padding(top = OCSpace.xs, start = if (message.fromUser) 0.dp else OCSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            message.turnSummary?.let { summary ->
                Text(
                    summary,
                    style = OCType.caption,
                    color = c.textFaint,
                )
                Text(" · ", style = OCType.caption, color = c.textFaint)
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
            .size(width = 8.dp, height = 16.dp)
            .background(c.accent.copy(alpha = alpha), RoundedCornerShape(2.dp)),
    )
}

/**
 * Célula de execução de comando, no espírito do terminal:
 *
 * ```
 * ● Executando  git status            (durante)
 *   └ <últimas linhas de saída>
 * ● Executou  git status · 0,2 s      (ok, verde)
 * ✗ Saiu (1)  ./gradlew test          (falha, vermelho)
 * ```
 *
 * Cabeçalho com dot de status, verbo + comando em mono e chevron; a saída é
 * um poço (`surfaceSunken`) com gutter, preview de 6 linhas e copiar ao
 * expandir.
 */
@Composable
fun CommandCard(command: CommandInfo) {
    val c = OCColors.current
    var expanded by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val haptic = rememberOcHaptic()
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
    val chevron by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "cmd-chevron",
    )
    LaunchedEffect(copied) {
        if (copied) {
            delay(1_600)
            copied = false
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.xs)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceElevated)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.md))
            .animateContentSize(),
    ) {
        // Cabeçalho clicável (expandir/recolher).
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .heightIn(min = OCSize.touch)
                .padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(accent = accent, running = running)
            Spacer(Modifier.width(OCSpace.sm))
            Text(headline, style = OCType.labelMedium, color = accent)
            Spacer(Modifier.width(OCSpace.sm))
            val cmdScroll = rememberScrollState()
            Text(
                command.command,
                style = OCType.monoSmall.copy(color = c.text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .horizontalFadeEdge(cmdScroll, c.surfaceElevated)
                    .horizontalScroll(cmdScroll),
            )
            if (!running && command.durationMs > 0) {
                Spacer(Modifier.width(OCSpace.sm))
                Text("· ${formatDuration(command.durationMs)}", style = OCType.caption, color = c.textFaint)
            }
            Spacer(Modifier.width(OCSpace.xs))
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) {
                    stringResource(R.string.oc_command_collapse)
                } else {
                    stringResource(R.string.oc_command_expand)
                },
                tint = c.textFaint,
                modifier = Modifier.size(OCSize.iconInline).graphicsLayer { rotationZ = chevron },
            )
        }

        if (collapsedPreview.isNotEmpty()) {
            OutputSink(
                lines = collapsedPreview,
                firstPrefix = "└ ",
                muted = !running,
                hiddenCount = hiddenCount,
                header = null,
            )
        } else if (expanded) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = OCSpace.md, end = OCSpace.xs, bottom = OCSpace.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.oc_command_output_lines, lines.size),
                    style = OCType.caption,
                    color = c.textFaint,
                )
                Spacer(Modifier.weight(1f))
                if (command.output.isNotBlank()) {
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(command.output))
                            haptic()
                            copied = true
                        },
                        modifier = Modifier.size(OCSize.iconButton),
                    ) {
                        Icon(
                            if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.oc_command_copy_output),
                            tint = if (copied) c.green else c.textMuted,
                            modifier = Modifier.size(OCSize.iconInline),
                        )
                    }
                }
            }
            val outScroll = rememberScrollState()
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = OCSpace.md, end = OCSpace.md, bottom = OCSpace.sm)
                    .clip(RoundedCornerShape(OCRadius.sm))
                    .background(c.surfaceSunken)
                    .horizontalScroll(outScroll)
                    .padding(OCSpace.sm),
            ) {
                lines.forEach { line -> OutputLine(line = line, prefix = "", muted = false) }
            }
        }
    }
}

private const val PREVIEW_LINES = 6

@Composable
private fun StatusDot(accent: Color, running: Boolean) {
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
    Box(Modifier.size(8.dp), contentAlignment = Alignment.Center) {
        if (running) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = alpha * 0.25f)),
            )
        }
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = alpha)),
        )
    }
}

/** Poço de saída (surfaceSunken) com glow superior e linhas em mono. */
@Composable
private fun OutputSink(
    lines: List<String>,
    firstPrefix: String,
    muted: Boolean,
    hiddenCount: Int,
    header: String?,
) {
    val c = OCColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = OCSpace.md, end = OCSpace.md, bottom = OCSpace.sm)
            .clip(RoundedCornerShape(OCRadius.sm))
            .background(c.surfaceSunken)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.sm))
            .padding(vertical = OCSpace.xs, horizontal = OCSpace.sm),
    ) {
        header?.let {
            Text(it, style = OCType.caption, color = c.textFaint)
        }
        lines.forEachIndexed { index, line ->
            OutputLine(
                line = line,
                prefix = if (index == 0) firstPrefix else "  ",
                muted = muted,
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
    }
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
 * Linhas de patch visíveis com o diff colapsado. Diffs longos não renderizam
 * tudo de uma vez; o restante vira "+N linhas ocultas" que EXPANDE e RECOLHE.
 */
private const val DIFF_COLLAPSED_LINES = 14

/** Diff com modo unificado e lado a lado, cabeçalho de arquivo e contadores. */
@Composable
fun DiffCard(diff: DiffInfo) {
    val c = OCColors.current
    var sideBySide by remember { mutableStateOf(false) }
    var expanded by remember(diff.patch) { mutableStateOf(false) }
    val patchLines = remember(diff.patch) { diff.patch.replace("\r\n", "\n").lineSequence().toList() }
    val visibleLines = if (expanded) patchLines else patchLines.take(DIFF_COLLAPSED_LINES)
    val hiddenLines = patchLines.size - visibleLines.size
    val collapsible = patchLines.size > DIFF_COLLAPSED_LINES
    val chevron by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "diff-chevron",
    )
    val unifiedScroll = rememberScrollState()
    val sideScroll = rememberScrollState()
    val pathScroll = rememberScrollState()
    val totalLinesDescription = pluralStringResource(
        R.plurals.oc_diff_line_count,
        patchLines.size,
        patchLines.size,
    )
    val fileName = diff.path.substringAfterLast('/')
    val dirName = diff.path.substringBeforeLast('/', missingDelimiterValue = "")

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OCSpace.lg, vertical = OCSpace.sm)
            .clip(RoundedCornerShape(OCRadius.md))
            .background(c.surfaceElevated)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.md))
            .semantics { contentDescription = "${diff.path}, $totalLinesDescription" },
    ) {
        // Cabeçalho do arquivo.
        Row(
            Modifier
                .fillMaxWidth()
                .background(c.surfaceHigh.copy(alpha = if (c.isDark) 1f else 0.6f))
                .padding(start = OCSpace.md, end = OCSpace.xs, top = OCSpace.sm, bottom = OCSpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.Terminal,
                contentDescription = null,
                tint = c.textFaint,
                modifier = Modifier.size(OCSize.iconInline),
            )
            Spacer(Modifier.width(OCSpace.sm))
            Column(
                Modifier
                    .weight(1f)
                    .horizontalFadeEdge(pathScroll, c.surfaceHigh)
                    .horizontalScroll(pathScroll),
            ) {
                Text(fileName, style = OCType.labelMedium, color = c.text, maxLines = 1)
                if (dirName.isNotEmpty()) {
                    Text(
                        dirName,
                        style = OCType.caption,
                        color = c.textFaint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(OCSpace.sm))
            DiffStat(added = diff.added, removed = diff.removed)
        }
        // Barra de controles: modo + contagem.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OCSpace.md, vertical = OCSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallPill(
                if (sideBySide) {
                    stringResource(R.string.oc_diff_side_by_side)
                } else {
                    stringResource(R.string.oc_diff_unified)
                },
                c.accent,
                onClick = { sideBySide = !sideBySide },
            )
            Spacer(Modifier.weight(1f))
            Text(
                pluralStringResource(R.plurals.oc_diff_line_count, patchLines.size, patchLines.size),
                style = OCType.caption,
                color = c.textFaint,
            )
        }
        if (sideBySide) {
            DiffSideBySide(visibleLines, c, sideScroll)
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .horizontalFadeEdge(unifiedScroll, c.surfaceElevated)
                    .horizontalScroll(unifiedScroll),
            ) {
                visibleLines.forEach { line -> DiffLine(line, c) }
            }
        }
        if (collapsible) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = OCSize.touch)
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(horizontal = OCSpace.md),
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

/** Estatística +N/−M em dois tons, com barras de proporção. */
@Composable
private fun DiffStat(added: Int, removed: Int) {
    val c = OCColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("+$added", color = c.diffAddFg, style = OCType.labelMedium)
        Spacer(Modifier.width(OCSpace.sm))
        Text("−$removed", color = c.diffDelFg, style = OCType.labelMedium)
        Spacer(Modifier.width(OCSpace.sm))
        MiniBars(added, removed)
    }
}

@Composable
private fun MiniBars(added: Int, removed: Int) {
    val c = OCColors.current
    val total = (added + removed).coerceAtLeast(1)
    Row(Modifier.height(10.dp), verticalAlignment = Alignment.CenterVertically) {
        val addW = (added.toFloat() / total * 28f).dp
        val delW = (removed.toFloat() / total * 28f).dp
        Box(Modifier.width(addW.coerceAtLeast(2.dp)).height(4.dp).background(c.diffAddFg, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(2.dp))
        Box(Modifier.width(delW.coerceAtLeast(2.dp)).height(4.dp).background(c.diffDelFg, RoundedCornerShape(2.dp)))
    }
}

@Composable
private fun DiffLine(line: String, c: OCColors) {
    val prefix: Char
    val color: Color
    val background: Color
    when {
        line.startsWith("+++") || line.startsWith("---") -> {
            prefix = ' '; color = c.textFaint; background = Color.Transparent
        }
        line.startsWith("+") -> {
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
            .fillMaxWidth()
            .background(background)
            .padding(vertical = 1.dp, horizontal = OCSpace.sm),
    ) {
        Text(prefix.toString(), style = OCType.mono.copy(color = color), modifier = Modifier.width(8.dp))
        Spacer(Modifier.width(OCSpace.xs))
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
    c: OCColors,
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
            .horizontalFadeEdge(scroll, c.surfaceElevated)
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
 * Bottom sheet de aprovação. FECHAR NÃO NEGA: o swipe-to-dismiss/handle chama
 * [onDismiss] e o comando fica pendente. Três ações explícitas ≥ 48 dp com
 * cores/ícones semânticos.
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
    val onSheetMuted = c.textMuted

    ModalBottomSheet(
        onDismissRequest = { haptic(); onDismiss() },
        sheetState = state,
        containerColor = c.surface,
        contentColor = onSheet,
        shape = RoundedCornerShape(topStart = OCRadius.overlay, topEnd = OCRadius.overlay),
    ) {
        Column(Modifier.padding(horizontal = OCSpace.xl).padding(bottom = OCSpace.xl)) {
            Text(
                stringResource(R.string.oc_approval_requested_by, request.title),
                style = OCType.overline,
                color = onSheetMuted,
            )
            Spacer(Modifier.height(OCSpace.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(OCSpace.xxxl)
                        .clip(CircleShape)
                        .background(c.warningTint),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Security,
                        contentDescription = null,
                        tint = c.amber,
                        modifier = Modifier.size(OCSize.iconInline),
                    )
                }
                Spacer(Modifier.width(OCSpace.md))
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
                    .clip(RoundedCornerShape(OCRadius.md))
                    .background(c.surfaceSunken)
                    .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.md))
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
                    contentColor = c.onAccent,
                ) { haptic(); onChoice(ApprovalChoice.ONCE) }
                SheetButton(
                    text = stringResource(R.string.oc_approval_always),
                    icon = Icons.Default.Schedule,
                    color = c.amber,
                    contentColor = c.onAccent,
                ) { haptic(); onChoice(ApprovalChoice.ALWAYS) }
                SheetButton(
                    text = stringResource(R.string.oc_approval_deny),
                    icon = Icons.Default.Close,
                    color = c.surfaceHigh,
                    contentColor = c.red,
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
        Text(text, style = OCType.labelLarge, textAlign = TextAlign.Center)
    }
}

// ---------------------------------------------------------------- Previews

private const val CARDS_PREVIEW_LIGHT_BG = 0xFFF4F6F9
private const val CARDS_PREVIEW_DARK_BG = 0xFF0B0D11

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