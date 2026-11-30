package app.opencodex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.opencodex.R
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCRadius
import app.opencodex.ui.theme.OCSize
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import kotlinx.coroutines.delay

/** Blocos suportados pelo renderizador markdown próprio (sem dependência pesada). */
sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Bullets(val items: List<String>, val ordered: Boolean) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val code: String, val language: String?) : MdBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data object Rule : MdBlock
}

/** Parser de linhas: suficiente para o markdown produzido por modelos de código. */
object MarkdownParser {
    private val heading = Regex("""^(#{1,6})\s+(.*)$""")
    private val bullet = Regex("""^(\s*)([-*+]|\d+[.)])\s+(.*)$""")
    private val quote = Regex("""^>\s?(.*)$""")
    private val tableSeparator = Regex("""^\s*\|?\s*:?-{2,}:?\s*(\|\s*:?-{2,}:?\s*)+\|?\s*$""")

    fun parse(source: String): List<MdBlock> {
        val lines = source.replace("\r\n", "\n").lineSequence().toList()
        val out = mutableListOf<MdBlock>()
        var paragraph = StringBuilder()
        var i = 0

        fun flushParagraph() {
            if (paragraph.isNotBlank()) {
                out += MdBlock.Paragraph(paragraph.toString().trim())
                paragraph = StringBuilder()
            }
        }

        while (i < lines.size) {
            val line = lines[i]
            when {
                line.isBlank() -> flushParagraph()

                line.startsWith("```") || line.startsWith("~~~") -> {
                    flushParagraph()
                    val fence = line.take(3)
                    val language = line.removePrefix(fence).trim().ifBlank { null }
                    val code = StringBuilder()
                    i++
                    while (i < lines.size && !lines[i].trimStart().startsWith(fence)) {
                        code.append(lines[i]).append('\n')
                        i++
                    }
                    out += MdBlock.Code(code.toString().trimEnd(), language)
                }

                heading.matchEntire(line) != null -> {
                    flushParagraph()
                    val m = heading.matchEntire(line)!!
                    out += MdBlock.Heading(m.groupValues[1].length, m.groupValues[2])
                }

                line.trim().let { it == "---" || it == "***" || it == "___" } -> {
                    flushParagraph()
                    out += MdBlock.Rule
                }

                i + 1 < lines.size && line.contains('|') && tableSeparator.matches(lines[i + 1]) -> {
                    flushParagraph()
                    val headers = splitRow(line)
                    i += 2
                    val rows = mutableListOf<List<String>>()
                    while (i < lines.size && lines[i].contains('|') && lines[i].isNotBlank()) {
                        rows += splitRow(lines[i])
                        i++
                    }
                    out += MdBlock.Table(headers, rows)
                    i-- // o loop externo avançará
                }

                quote.matchEntire(line) != null -> {
                    flushParagraph()
                    val quoted = StringBuilder()
                    while (i < lines.size) {
                        val m = quote.matchEntire(lines[i]) ?: break
                        quoted.append(m.groupValues[1]).append('\n')
                        i++
                    }
                    out += MdBlock.Quote(quoted.toString().trimEnd())
                    i--
                }

                bullet.matchEntire(line) != null -> {
                    flushParagraph()
                    val items = mutableListOf<String>()
                    var ordered = false
                    while (i < lines.size) {
                        val m = bullet.matchEntire(lines[i]) ?: break
                        val indent = m.groupValues[1].length / 2
                        ordered = m.groupValues[2].length > 1
                        val marker = if (ordered) {
                            val number = m.groupValues[2].dropLast(1)
                            "$number."
                        } else "•"
                        items += "${"  ".repeat(indent)}$marker ${m.groupValues[3]}"
                        i++
                    }
                    out += MdBlock.Bullets(items, ordered)
                    i--
                }

                else -> {
                    if (paragraph.isNotEmpty()) paragraph.append('\n')
                    paragraph.append(line)
                }
            }
            i++
        }
        flushParagraph()
        return out
    }

    private fun splitRow(line: String): List<String> = line
        .trim()
        .removePrefix("|")
        .removeSuffix("|")
        .split(Regex("\\s*\\|\\s*"))
        .map { it.trim() }
}

/**
 * Janela de amostragem do streaming (P1-1/BUG #14): o texto visual muda no
 * máximo a cada 120 ms (~8 fps) enquanto chegam deltas — janela dentro da
 * faixa 100–150 ms exigida na revisão da rodada 1.
 */
const val STREAM_SAMPLE_MS = 120L

/**
 * P1-1 (rodada 1, problema 1 / BUG #14): throttle do RE-PARSE de markdown no
 * RENDER. Durante o streaming, `MarkdownText` faz `remember(source) { parse }`
 * que invalidaria a CADA delta (O(n²) no texto inteiro). Aqui o corpo que
 * chega ao parser é AMOSTRADO no máximo uma vez por [intervalMs]; o VM segue
 * concatenando deltas sem throttle (dado barato, fidelidade total).
 *
 * Estado final exato: quando `sampling` vira `false` (FinishStream publica
 * corpo final + streaming = false atomicamente em `AppViewModel.applyTurnEffects`),
 * esta função retorna [source] DIRETO — a UI final nunca depende do sampler.
 * O efeito é descartado junto (o LaunchedEffect sai da composição e é
 * cancelado); reentradas com o mesmo [key] recomeçam do texto atual.
 *
 * Implementação: [sampleStreamedText] (pura, testada em StreamSamplerTest) +
 * `rememberUpdatedState` para o loop ler o corpo mais recente sem relançar o
 * efeito a cada delta.
 */
@Composable
fun rememberSampledText(
    source: String,
    sampling: Boolean,
    key: String,
    intervalMs: Long = STREAM_SAMPLE_MS,
): String {
    if (!sampling) return source
    var shown by remember(key) { mutableStateOf(source) }
    val latest by rememberUpdatedState(source)
    LaunchedEffect(key) {
        sampleStreamedText(
            intervalMs = intervalMs,
            isStreaming = { sampling },
            latest = { latest },
            sink = { shown = it },
        )
    }
    return shown
}

/** Texto markdown com links clicáveis, negrito, itálico, código e strikethrough. */
@Composable
fun MarkdownText(
    source: String,
    modifier: Modifier = Modifier,
    onLink: ((String) -> Unit)? = null,
) {
    val c = OCColors.current
    val blocks = remember(source) { MarkdownParser.parse(source) }
    Column(modifier) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                is MdBlock.Heading -> {
                    if (index != 0) Spacer(Modifier.height(OCSpace.sm))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (block.level <= 2) {
                            Box(
                                Modifier
                                    .size(width = 3.dp, height = 16.dp)
                                    .background(c.accent, RoundedCornerShape(2.dp)),
                            )
                            Spacer(Modifier.width(OCSpace.sm))
                        }
                        Text(
                            inlineMarkdown(block.text, c),
                            style = when (block.level) {
                                1 -> OCType.headlineMedium
                                2 -> OCType.titleLarge
                                else -> OCType.titleMedium
                            },
                            color = c.text,
                        )
                    }
                }

                is MdBlock.Paragraph -> MarkdownParagraph(block.text, c, onLink)

                is MdBlock.Bullets -> {
                    Spacer(Modifier.height(OCSpace.xs))
                    block.items.forEach { item ->
                        MarkdownBullet(item, c, onLink)
                    }
                    Spacer(Modifier.height(OCSpace.xs))
                }

                is MdBlock.Quote -> Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = OCSpace.xs)
                        .clip(RoundedCornerShape(OCRadius.sm))
                        .background(c.surfaceHigh.copy(alpha = if (c.isDark) 0.5f else 0.6f))
                        .padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
                ) {
                    MarkdownParagraph(block.text, c, onLink)
                }

                is MdBlock.Code -> CodeBlock(block.code, block.language)

                is MdBlock.Table -> MarkdownTable(block)

                MdBlock.Rule -> Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = OCSpace.sm)
                        .heightIn(min = 1.dp)
                        .background(c.borderSubtle),
                )
            }
            if (index != blocks.lastIndex) Spacer(Modifier.height(OCSpace.xs))
        }
    }
}

/**
 * Item de lista: marcador colorido (bullet/numeral) + parágrafo alinhado, para
 * que a continuação de uma linha longa "pende" sob o texto, não sob o bullet.
 */
@Composable
private fun MarkdownBullet(
    item: String,
    c: app.opencodex.ui.theme.OCColors,
    onLink: ((String) -> Unit)?,
) {
    val indent = item.takeWhile { it == ' ' }.length / 2
    val trimmed = item.trimStart()
    val marker: String
    val text: String
    val ordered = trimmed.firstOrNull()?.isDigit() == true
    if (ordered) {
        val space = trimmed.indexOf(' ')
        marker = trimmed.take(space.coerceAtLeast(1))
        text = trimmed.drop(space.coerceAtLeast(1)).trimStart()
    } else {
        marker = "•"
        text = trimmed.removePrefix("•").trimStart()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = (indent * 16).dp, top = 1.dp, bottom = 1.dp),
    ) {
        Box(Modifier.widthIn(min = 20.dp), contentAlignment = Alignment.TopStart) {
            if (ordered) {
                Text(marker, style = OCType.bodyLarge, color = c.textMuted)
            } else {
                Text("•", style = OCType.bodyLarge, color = c.accent)
            }
        }
        Spacer(Modifier.width(OCSpace.xs))
        MarkdownParagraph(text, c, onLink, Modifier.weight(1f))
    }
}

@Suppress("DEPRECATION") // ClickableText é estável no Compose 1.7; substituir por LinkAnnotation quando o BOM subir.
@Composable
private fun MarkdownParagraph(
    text: String,
    c: app.opencodex.ui.theme.OCColors,
    onLink: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val annotated = remember(text, c) { inlineMarkdown(text, c) }
    ClickableText(
        text = annotated,
        modifier = modifier,
        style = OCType.bodyLarge.copy(color = c.text),
        onClick = { offset ->
            annotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let { annotation ->
                if (onLink != null) onLink(annotation.item)
                else runCatching { uriHandler.openUri(annotation.item) }
            }
        },
    )
}

/** Construtor de AnnotatedString para o inline markdown. */
fun inlineMarkdown(text: String, c: app.opencodex.ui.theme.OCColors): AnnotatedString = buildAnnotatedString {
    fun appendPlain(from: Int, to: Int) {
        if (to > from) append(text.substring(from, to))
    }

    val push = SpanStyle(color = c.text, fontWeight = FontWeight.Bold)
    val emphasis = SpanStyle(color = c.text, fontStyle = FontStyle.Italic)
    val strike = SpanStyle(color = c.textMuted, textDecoration = TextDecoration.LineThrough)
    val codeSpan = SpanStyle(
        color = c.codeString,
        fontFamily = FontFamily.Monospace,
        background = c.surfaceHigh,
    )

    var i = 0
    var plainStart = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) || text.startsWith("__", i) -> {
                val mark = text.substring(i, i + 2)
                val end = text.indexOf(mark, i + 2)
                if (end > i + 2) {
                    appendPlain(plainStart, i)
                    pushStyle(push)
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                    plainStart = i
                } else i++
            }

            text.startsWith("~~", i) -> {
                val end = text.indexOf("~~", i + 2)
                if (end > i + 2) {
                    appendPlain(plainStart, i)
                    pushStyle(strike)
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                    plainStart = i
                } else i++
            }

            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    appendPlain(plainStart, i)
                    pushStyle(codeSpan)
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                    plainStart = i
                } else i++
            }

            text[i] == '[' -> {
                val labelEnd = text.indexOf(']', i + 1)
                val urlStart = if (labelEnd >= 0 && labelEnd + 1 < text.length && text[labelEnd + 1] == '(') labelEnd + 2 else -1
                val urlEnd = if (urlStart > 0) text.indexOf(')', urlStart) else -1
                if (urlStart > 0 && urlEnd > urlStart) {
                    appendPlain(plainStart, i)
                    val url = text.substring(urlStart, urlEnd)
                    pushStringAnnotation("URL", url)
                    pushStyle(CodeHighlighter.linkStyle(c))
                    append(text.substring(i + 1, labelEnd))
                    pop()
                    pop()
                    i = urlEnd + 1
                    plainStart = i
                } else i++
            }

            text[i] == '*' || text[i] == '_' -> {
                val mark = text[i]
                val end = text.indexOf(mark, i + 1)
                if (end > i + 1) {
                    appendPlain(plainStart, i)
                    pushStyle(emphasis)
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                    plainStart = i
                } else i++
            }

            else -> i++
        }
    }
    appendPlain(plainStart, text.length)
}

/** Bloco de código com barra de título (linguagem + linhas), realce e copiar. */
@Composable
fun CodeBlock(
    code: String,
    language: String?,
    modifier: Modifier = Modifier,
) {
    val c = OCColors.current
    val clipboard = LocalClipboardManager.current
    val haptic = rememberOcHaptic()
    var copied by remember { mutableStateOf(false) }
    val highlighted = remember(code, language, c) { CodeHighlighter.highlight(code, language, c) }
    val lineCount = remember(code) { code.count { it == '\n' } + 1 }
    val codeShape = RoundedCornerShape(OCRadius.md)

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_600)
            copied = false
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = OCSpace.xs)
            .clip(codeShape)
            .background(c.codeBg)
            .border(OCSize.divider, c.borderSubtle, codeShape),
    ) {
        // Barra de título: 3 "luzes" + linguagem + linhas + copiar.
        Row(
            Modifier
                .fillMaxWidth()
                .background(c.codeHeader)
                .padding(start = OCSpace.md, end = OCSpace.xs, top = OCSpace.xs, bottom = OCSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(c.red, c.amber, c.green).forEach { dot ->
                    Box(Modifier.size(8.dp).clip(CircleShape).background(dot.copy(alpha = 0.65f)))
                }
            }
            Spacer(Modifier.width(OCSpace.md))
            Text(
                language?.uppercase() ?: stringResource(R.string.oc_code_label),
                style = OCType.overline,
                color = c.textFaint,
            )
            Spacer(Modifier.weight(1f))
            Text("$lineCount", style = OCType.caption, color = c.textFaint)
            IconButton(
                onClick = {
                    clipboard.setText(AnnotatedString(code))
                    haptic()
                    copied = true
                },
                modifier = Modifier.size(OCSize.iconButton),
            ) {
                Icon(
                    if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                    contentDescription = stringResource(if (copied) R.string.oc_copied else R.string.oc_action_copy),
                    tint = if (copied) c.green else c.textMuted,
                    modifier = Modifier.size(OCSize.iconInline),
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(OCSize.divider).background(c.borderSubtle))
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .horizontalScroll(rememberScrollState())
                .verticalScroll(rememberScrollState())
                .padding(OCSpace.md),
        ) {
            Text(
                highlighted,
                style = OCType.mono.copy(fontFamily = FontFamily.Monospace, color = c.text),
            )
        }
    }
}

@Composable
private fun MarkdownTable(block: MdBlock.Table) {
    val c = OCColors.current
    val columns = maxOf(block.headers.size, block.rows.maxOfOrNull { it.size } ?: 0).coerceAtMost(5)
    if (columns == 0) return
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .clip(RoundedCornerShape(OCRadius.sm))
            .background(c.surfaceElevated)
            .border(OCSize.divider, c.borderSubtle, RoundedCornerShape(OCRadius.sm)),
    ) {
        repeat(columns) { col ->
            Column(Modifier.widthIn(min = 130.dp)) {
                val header = block.headers.getOrNull(col).orEmpty()
                Text(
                    inlineMarkdown(header, c),
                    style = OCType.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.surfaceHigh)
                        .padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
                )
                block.rows.forEach { row ->
                    val cell = row.getOrNull(col).orEmpty()
                    Box(Modifier.height(OCSize.divider).fillMaxWidth().background(c.borderSubtle))
                    Text(
                        inlineMarkdown(cell, c),
                        style = OCType.labelSmall,
                        color = c.textMuted,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = OCSpace.md, vertical = OCSpace.sm),
                    )
                }
            }
            if (col < columns - 1) {
                Box(Modifier.width(OCSize.divider).height(IntrinsicSize.Min).background(c.borderSubtle))
            }
        }
    }
}

/**
 * Botão reutilizável de copiar texto (comando, código, código de dispositivo).
 * Sem [label], usa o recurso compartilhado `oc_action_copy` — nenhum literal
 * de UI no código (pt-BR/en).
 */
@Composable
fun CopyButton(
    text: String,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val clipboard = LocalClipboardManager.current
    val c = OCColors.current
    val haptic = rememberOcHaptic()
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1_600)
            copied = false
        }
    }
    androidx.compose.material3.Button(
        onClick = {
            clipboard.setText(AnnotatedString(text))
            haptic()
            copied = true
        },
        modifier = modifier.heightIn(min = 48.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(OCRadius.md),
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = c.surfaceHigh,
            contentColor = c.text,
        ),
    ) {
        Icon(
            if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
            contentDescription = stringResource(if (copied) R.string.oc_copied else R.string.oc_action_copy),
            modifier = androidx.compose.ui.Modifier.size(18.dp),
        )
        Spacer(androidx.compose.ui.Modifier.width(OCSpace.xs))
        Text(
            if (copied) stringResource(R.string.oc_copied) else (label ?: stringResource(R.string.oc_action_copy)),
            style = OCType.labelMedium,
        )
    }
}
