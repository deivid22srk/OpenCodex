package app.opencodex.customize

/**
 * Minimal, dependency-free reader for the YAML frontmatter of `SKILL.md`.
 *
 * This is intentionally NOT a YAML parser: codex's own parser
 * (`codex-rs/skills/src/parser.rs`) only reads `name`, `description` and
 * `metadata.short-description`, and repairs unquoted scalars containing `:`.
 * We mirror that subset so the fallback list matches what the agent sees.
 *
 * Supported forms:
 * ```yaml
 * ---
 * name: skill-creator
 * description: Create or update a Codex skill.
 * metadata:
 *   short-description: Create or update a skill
 * ---
 * ```
 * plus quoted values, block scalars (`|`, `>`) and single-level indentation.
 * Anything unsupported is ignored rather than failing the whole file.
 */
object SkillFrontmatter {
    data class Parsed(
        val name: String,
        val description: String,
        val shortDescription: String? = null,
    )

    /**
     * @param contents full `SKILL.md` text
     * @param defaultName used when `name:` is missing (codex uses the folder name)
     * @return null when there is no frontmatter or `description` is missing
     *   (codex's parser treats a missing description as an error).
     */
    fun parse(contents: String, defaultName: String): Parsed? {
        val body = extractFrontmatter(contents) ?: return null
        val fields = readKeyValues(body)
        val name = fields["name"]?.let(::sanitizeSingleLine)?.takeIf { it.isNotEmpty() }
            ?: defaultName
        val description = fields["description"]?.let(::sanitizeSingleLine).orEmpty()
        if (description.isEmpty()) return null
        val shortDescription = fields["metadata.short-description"]
            ?.let(::sanitizeSingleLine)
            ?.takeIf { it.isNotEmpty() }
        return Parsed(
            name = name.take(64),
            description = description,
            shortDescription = shortDescription,
        )
    }

    /** Extracts the text between the first `---` lines; null when absent. */
    fun extractFrontmatter(contents: String): String? {
        val lines = contents.lineSequence().toList()
        if (lines.isEmpty() || lines.first().trim() != "---") return null
        val collected = mutableListOf<String>()
        var foundClosing = false
        for (index in 1 until lines.size) {
            val line = lines[index]
            if (line.trim() == "---") {
                foundClosing = true
                break
            }
            collected += line
        }
        if (collected.isEmpty() || !foundClosing) return null
        return collected.joinToString("\n")
    }

    /**
     * Reads `key: value` pairs. Nested maps are flattened to `parent.child`
     * (codex only nests `metadata:`), and block scalars are joined with spaces
     * (the wire description is a single line anyway).
     */
    fun readKeyValues(frontmatter: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        var parent: String? = null
        var blockKey: String? = null
        var blockIndent = 0
        val block = StringBuilder()

        fun flushBlock() {
            val key = blockKey ?: return
            val value = sanitizeSingleLine(block.toString())
            if (value.isNotEmpty()) result[key] = value
            blockKey = null
            block.clear()
        }

        for (raw in frontmatter.lines()) {
            if (blockKey != null) {
                val indent = raw.length - raw.trimStart().length
                if (raw.isBlank() || indent > blockIndent) {
                    block.append(' ').append(raw.trim())
                    continue
                }
                flushBlock()
            }
            if (raw.isBlank() || raw.trimStart().startsWith("#")) continue
            val indent = raw.length - raw.trimStart().length
            if (indent == 0) parent = null
            val (rawKey, rawValue) = splitKeyValue(raw.trim()) ?: continue
            val key = if (indent > 0 && parent != null) "$parent.$rawKey" else rawKey
            if (indent == 0 && rawValue.isEmpty()) {
                // Nested map header (`metadata:`); only one level is flattened.
                parent = rawKey
                continue
            }
            val value = rawValue.trim()
            if (value == "|" || value == ">" || value.startsWith("|") || value.startsWith(">")) {
                blockKey = key
                blockIndent = indent
                continue
            }
            val unquoted = unquote(value)
            if (unquoted.isNotEmpty()) result[key] = unquoted
        }
        flushBlock()
        return result
    }

    /** Splits on the first `:` that is followed by whitespace or end-of-line. */
    fun splitKeyValue(line: String): Pair<String, String>? {
        var index = 0
        while (index < line.length) {
            val char = line[index]
            if (char == ':' && (index + 1 == line.length || line[index + 1].isWhitespace())) {
                val key = line.substring(0, index).trim()
                if (key.isEmpty()) return null
                return key to line.substring(index + 1)
            }
            // A quoted key is not part of codex's supported subset.
            if (char == '\'' || char == '"') return null
            index++
        }
        return null
    }

    /** Strips surrounding quotes and trailing YAML comments. */
    fun unquote(value: String): String {
        val trimmed = value.trim()
        if (trimmed.length >= 2) {
            val first = trimmed.first()
            val last = trimmed.last()
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return sanitizeSingleLine(trimmed.substring(1, trimmed.length - 1))
            }
        }
        // Unquoted scalar: drop an inline comment (` #...`).
        val commentAt = trimmed.indexOf(" #")
        val scalar = if (commentAt >= 0) trimmed.substring(0, commentAt) else trimmed
        return sanitizeSingleLine(scalar)
    }

    fun sanitizeSingleLine(raw: String): String =
        raw.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
}