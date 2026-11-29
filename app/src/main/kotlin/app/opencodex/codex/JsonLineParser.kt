package app.opencodex.codex

/**
 * Incremental newline parser for the app-server JSONL stream.
 *
 * The process stdout is a byte/char stream: a single JSON document can be
 * delivered in many chunks and several documents can arrive in one chunk.
 * `BufferedReader.readLine()` hides most of that, but it silently drops a
 * trailing fragment when the pipe closes and has no bound for a giant line.
 * This parser keeps an explicit per-line buffer, is independent of Android and
 * can therefore be unit tested with fragmented/oversized input.
 */
class JsonLineParser(private val maxLineLength: Int = DEFAULT_MAX_LINE_LENGTH) {
    private val buffer = StringBuilder()
    private var discarded = false

    /** Number of oversized/corrupt lines dropped so far (useful for diagnostics). */
    var discardedLines: Int = 0
        private set

    /** Feeds an arbitrary chunk and returns every complete line found in it. */
    fun feed(chunk: String): List<String> {
        val lines = mutableListOf<String>()
        var start = 0
        while (start < chunk.length) {
            val newline = chunk.indexOf('\n', start)
            if (newline < 0) {
                append(chunk.substring(start))
                break
            }
            append(chunk.substring(start, newline))
            lines += takeLine()
            start = newline + 1
        }
        return lines
    }

    /** Emits a trailing line that arrived without a terminating newline. */
    fun flush(): List<String> {
        if (buffer.isEmpty() && !discarded) return emptyList()
        return listOf(takeLine())
    }

    private fun append(part: String) {
        if (discarded) return
        if (buffer.length + part.length > maxLineLength) {
            // A malformed/giant line must never grow without bound or stall
            // the reader: drop everything until the next newline.
            buffer.setLength(0)
            discarded = true
            discardedLines++
        } else {
            buffer.append(part)
        }
    }

    private fun takeLine(): String {
        val line = if (discarded) {
            discarded = false
            ""
        } else {
            // JSON tolerates surrounding whitespace; strip CR from CRLF.
            buffer.toString().trim()
        }
        buffer.setLength(0)
        return line
    }

    companion object {
        const val DEFAULT_MAX_LINE_LENGTH = 4 * 1024 * 1024
    }
}
