package app.opencodex.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import app.opencodex.ui.theme.OCColors

/**
 * Realce de sintaxe próprio, leve e sem dependência.
 *
 * Estratégia em duas fases:
 * 1. **Varredura léxica** de uma passada que separa comentários, strings e
 *    números do resto (respeitando a linguagem: `//`, `#`, `--` conforme o
 *    family). O resultado é uma lista de "slots" já atribuídos.
 * 2. **Classes de token** por regex sobre o texto LIVRE (fora de comentário/
 *    string): palavras-chave, tipos, funções (nome antes de `(`), números,
 *    propriedades (`foo:`), operadores e anotações.
 *
 * Não é um parser completo — é um realçador de LEITURA para os blocos curtos
 * que o agente devolve no chat. A ordem de prioridade garante que uma keyword
 * dentro de uma string nunca é recolorida.
 */
object CodeHighlighter {

    private enum class Family { C_LIKE, HASH, DASH, MARKUP, PLAIN }

    private fun familyFor(language: String?): Family = when (language?.lowercase()) {
        "sh", "bash", "zsh", "shell", "py", "python", "yaml", "yml", "toml",
        "rb", "ruby", "dockerfile", "docker", "makefile", "make", "r", "ini",
        "conf", "properties", "perl", "pl" -> Family.HASH
        "sql", "lua", "haskell", "hs" -> Family.DASH
        "html", "xml", "svg", "vue" -> Family.MARKUP
        "json", "js", "ts", "jsx", "tsx", "jsx", "javascript", "typescript",
        "kt", "kts", "kotlin", "java", "cs", "csharp", "c", "cpp", "c++", "h",
        "hpp", "go", "golang", "rs", "rust", "swift", "scala", "dart", "php",
        "css", "scss", "less", "gradle", "groovy" -> Family.C_LIKE
        else -> Family.PLAIN
    }

    private val keywordSets = mapOf(
        Family.C_LIKE to setOf(
            "if", "else", "when", "for", "while", "do", "return", "break", "continue",
            "function", "fun", "func", "fn", "def", "class", "struct", "object",
            "interface", "enum", "sealed", "data", "trait", "impl", "record",
            "new", "var", "val", "let", "const", "static", "final", "public",
            "private", "protected", "internal", "abstract", "override", "open",
            "suspend", "inline", "import", "package", "from", "export", "default",
            "try", "catch", "finally", "throw", "throws", "raise", "except",
            "switch", "case", "break", "match", "with", "as", "is", "in", "of",
            "this", "self", "super", "null", "nil", "true", "false", "void",
            "int", "long", "float", "double", "boolean", "bool", "char", "byte",
            "short", "string", "String", "async", "await", "yield", "defer",
            "go", "select", "chan", "type", "module", "namespace", "using",
            "end", "then", "where", "unsafe", "mutable", "lazy", "lateinit",
        ),
        Family.HASH to setOf(
            "if", "then", "else", "elif", "fi", "for", "while", "do", "done",
            "case", "esac", "function", "return", "break", "continue", "local",
            "export", "readonly", "declare", "echo", "printf", "import", "from",
            "as", "def", "class", "lambda", "yield", "try", "except", "finally",
            "raise", "with", "pass", "in", "is", "not", "and", "or", "None",
            "True", "False", "self", "async", "await", "global", "nonlocal",
            "assert", "del", "elif", "set", "get", "true", "false", "null",
        ),
        Family.DASH to setOf(
            "select", "from", "where", "insert", "into", "update", "delete",
            "create", "table", "drop", "alter", "join", "left", "right", "inner",
            "outer", "on", "group", "by", "order", "having", "limit", "offset",
            "as", "and", "or", "not", "null", "is", "in", "like", "between",
            "values", "set", "primary", "key", "foreign", "references", "index",
            "view", "distinct", "union", "all", "exists", "case", "when", "then",
            "else", "end", "local", "function", "return", "if", "for", "while",
        ),
    )

    private val typeWords = setOf(
        "Int", "Long", "Float", "Double", "Boolean", "String", "Char", "Byte",
        "Short", "Unit", "Any", "Nothing", "List", "Map", "Set", "Array",
        "Optional", "Result", "Flow", "StateFlow", "MutableStateFlow", "View",
        "ViewGroup", "Context", "Intent", "Bundle", "Uri", "Text", "Color",
        "Modifier", "Composable", "suspend", "CoroutineScope", "Job", "Deferred",
        "Promise", "Record", "Vec", "HashMap", "HashSet", "Option", "Some",
    )

    private val numbers = Regex("""\b(?:0[xX][0-9a-fA-F_]+|0[bB][01_]+|\d[\d_]*(?:\.[\d_]+)?(?:[eE][+-]?\d+)?[fFlLdD]?)\b""")
    private val annotations = Regex("""@[A-Za-z_][A-Za-z0-9_]*""")
    private val functions = Regex("""\b([A-Za-z_][A-Za-z0-9_]*)\s*\(""")
    private val property = Regex("""(?:^|[\s{,(])([A-Za-z_][A-Za-z0-9_]*)\s*:""")
    private val operators = Regex("""[+\-*/%=<>!&|^~?:]+""")

    data class Span(val start: Int, val end: Int, val style: SpanStyle, val priority: Int)

    /**
     * Realça [source] para o [language] informado, usando a paleta [c].
     * Retorna um [AnnotatedString] pronto para `Text`.
     */
    fun highlight(source: String, language: String?, c: OCColors): AnnotatedString {
        if (source.isEmpty()) return AnnotatedString(source)
        val family = familyFor(language)
        val spans = mutableListOf<Span>()
        val claimed = BooleanArray(source.length)

        // --- Fase 1: comentários e strings (prioridade máxima, "claim").
        fun addLiteral(regex: Regex, style: SpanStyle) {
            regex.findAll(source).forEach { m ->
                spans += Span(m.range.first, m.range.last + 1, style, priority = 0)
            }
        }
        when (family) {
            Family.HASH -> addLiteral(Regex("""(?m)#[^\n]*"""), SpanStyle(color = c.codeComment, fontStyle = FontStyle.Italic))
            Family.DASH -> addLiteral(Regex("""--[^\n]*"""), SpanStyle(color = c.codeComment, fontStyle = FontStyle.Italic))
            else -> addLiteral(Regex("""//[^\n]*|/\*[\s\S]*?\*/"""), SpanStyle(color = c.codeComment, fontStyle = FontStyle.Italic))
        }
        addLiteral(
            Regex("""(?:[rbfu]{0,2})(?:"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'|`(?:\\.|[^`\\])*`)"""),
            SpanStyle(color = c.codeString),
        )

        // "Claim" por prioridade: comentários/strings vencem tudo.
        spans.sortedBy { it.priority }.forEach { span ->
            if (span.start < 0 || span.end > source.length) return@forEach
            for (i in span.start until span.end) claimed[i] = true
        }

        // --- Fase 2: tokens sobre regiões livres.
        fun addClassified(regex: Regex, style: SpanStyle, priority: Int, group: Int = 1) {
            regex.findAll(source).forEach { m ->
                val g = m.groups[group] ?: return@forEach
                val start = g.range.first
                val end = g.range.last + 1
                if (start < 0 || end > source.length) return@forEach
                for (i in start until end) if (claimed[i]) return@forEach
                spans += Span(start, end, style, priority)
            }
        }

        val keywordStyle = SpanStyle(color = c.codeKeyword, fontWeight = FontWeight.Medium)
        val typeStyle = SpanStyle(color = c.codeType)
        val funcStyle = SpanStyle(color = c.codeFunction)
        val propStyle = SpanStyle(color = c.codeProperty)
        val numberStyle = SpanStyle(color = c.codeNumber)

        addClassified(numbers, numberStyle, priority = 2)
        addClassified(annotations, SpanStyle(color = c.codeKeyword, fontStyle = FontStyle.Italic), priority = 2)
        addClassified(property, propStyle, priority = 3)
        addClassified(functions, funcStyle, priority = 3)

        val keywords = keywordSets[family].orEmpty()
        if (keywords.isNotEmpty()) {
            val kwRegex = Regex("""\b(${keywords.joinToString("|") { Regex.escape(it) }})\b""")
            addClassified(kwRegex, keywordStyle, priority = 4)
        }
        val typesRegex = Regex("""\b(${typeWords.joinToString("|") { Regex.escape(it) }})\b""")
        addClassified(typesRegex, typeStyle, priority = 4)

        // Operadores: baixa prioridade visual (só cor, sem peso).
        addClassified(operators, SpanStyle(color = c.codeOperator), priority = 5, group = 0)

        // --- Compõe.
        return buildAnnotatedString {
            append(source)
            spans
                .sortedWith(compareBy<Span> { it.priority }.thenBy { it.start })
                .forEach { span ->
                    if (span.start >= 0 && span.end <= source.length && span.start < span.end) {
                        addStyle(span.style, span.start, span.end)
                    }
                }
        }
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