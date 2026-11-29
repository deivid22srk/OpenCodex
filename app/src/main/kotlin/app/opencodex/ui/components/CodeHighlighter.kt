package app.opencodex.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import app.opencodex.ui.theme.OCColors

/**
 * Syntax highlighting leve, feito à mão: nenhuma biblioteca de parser é
 * necessária para os blocos curtos que o Codex devolve no chat.
 *
 * A ordem de aplicação evita colorir palavras-chave dentro de strings e
 * comentários. Este é um realçador "de leitura", não um compilador.
 */
object CodeHighlighter {
    private val lineComment = Regex("""//[^\n]*|/\*[\s\S]*?\*/""")
    private val hashComment = Regex("""(?m)^\s*#[^\n]*""")
    private val strings = Regex("""("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|`(?:\\.|[^`\\])*`)""")
    private val numbers = Regex("""\b(?:0x[0-9a-fA-F]+|\d+(?:\.\d+)?[fLdD]?)\b""")
    private val annotations = Regex("""@[A-Za-z_][A-Za-z0-9_]*""")
    private val keywordNames = listOf(
        "fun", "val", "var", "class", "object", "interface", "enum", "sealed", "data",
        "annotation", "override", "suspend", "inline", "tailrec", "import", "package",
        "if", "else", "when", "for", "while", "do", "return", "break", "continue",
        "throw", "try", "catch", "finally", "in", "is", "as", "null", "true", "false",
        "this", "super", "new", "public", "private", "protected", "internal", "static",
        "final", "abstract", "void", "int", "long", "float", "double", "boolean", "bool",
        "char", "byte", "short", "String", "let", "const", "def", "lambda", "async",
        "await", "from", "yield", "with", "except", "raise", "pass", "function", "export",
        "default", "echo", "local", "struct", "impl", "trait", "match", "use", "pub",
        "fn", "type", "where", "self", "Self", "module", "end", "then", "fi", "esac",
    )
    private val keywords = Regex("\\b(${keywordNames.joinToString("|")})\\b")

    data class Span(val start: Int, val end: Int, val style: SpanStyle, val priority: Int)

    fun highlight(source: String, language: String?, c: OCColors): AnnotatedString {
        val spans = mutableListOf<Span>()
        fun add(regex: Regex, style: SpanStyle, priority: Int) {
            regex.findAll(source).forEach { match ->
                spans += Span(match.range.first, match.range.last + 1, style, priority)
            }
        }

        add(lineComment, SpanStyle(color = c.codeComment), priority = 0)
        val lower = language?.lowercase().orEmpty()
        if (lower in setOf("sh", "bash", "shell", "py", "python", "yaml", "yml")) {
            add(hashComment, SpanStyle(color = c.codeComment), priority = 0)
        }
        add(strings, SpanStyle(color = c.codeString), priority = 1)
        add(numbers, SpanStyle(color = c.codeNumber), priority = 2)
        add(annotations, SpanStyle(color = c.codeKeyword), priority = 3)
        add(
            keywords,
            SpanStyle(color = c.codeKeyword, fontWeight = FontWeight.SemiBold),
            priority = 4,
        )

        val claimed = BooleanArray(source.length)
        val builder = AnnotatedString.Builder(source)
        spans.sortedWith(compareBy<Span> { it.priority }.thenBy { it.start }).forEach { span ->
            if (span.start >= span.end) return@forEach
            var free = true
            for (i in span.start until span.end) {
                if (claimed[i]) { free = false; break }
            }
            if (!free) return@forEach
            for (i in span.start until span.end) claimed[i] = true
            builder.addStyle(span.style, span.start, span.end)
        }
        return builder.toAnnotatedString()
    }

    /** Realce simples para inline code dentro de parágrafos markdown. */
    fun inline(text: String, c: OCColors): AnnotatedString = AnnotatedString(
        text,
        spanStyles = listOf(
            AnnotatedString.Range(
                SpanStyle(
                    color = c.codeString,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    background = c.surfaceHigh,
                ),
                0,
                text.length,
            ),
        ),
    )

    /** Cores de link com sublinhado, usado pelo renderizador markdown. */
    fun linkStyle(c: OCColors) = SpanStyle(
        color = c.blue,
        textDecoration = TextDecoration.Underline,
    )
}
