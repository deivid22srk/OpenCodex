package app.opencodex.virtualenv.crash

import kotlinx.serialization.Serializable

/**
 * A single parsed logcat entry. Parsing is pure so filtering by pid/package and
 * severity can be unit-tested without a device.
 */
@Serializable
data class LogcatLine(
    val raw: String,
    val timestamp: String? = null,
    val pid: Int? = null,
    val tid: Int? = null,
    val level: Char? = null,
    val tag: String? = null,
    val message: String? = null,
) {
    val isCrashLike: Boolean
        get() = level == 'F' || (message?.contains("FATAL", ignoreCase = true) == true)
}

object LogcatParser {
    /**
     * Parses the "threadtime" format emitted by `logcat -v threadtime`:
     *
     * ```
     * 06-14 16:20:31.123  1234  5678 I ActivityManager: message
     * ```
     *
     * Lines that do not match (e.g. the `--------- beginning of main` banner)
     * are kept with only [LogcatLine.raw] populated so nothing is silently lost.
     */
    private val LINE = Regex(
        "^\\d{2}-\\d{2}\\s+(\\d{2}:\\d{2}:\\d{2}\\.\\d{3})\\s+(\\d+)\\s+(\\d+)\\s+([VDIWEFAS])\\s+([^:]*?)\\s*: (.*)$",
    )

    fun parse(line: String): LogcatLine {
        val m = LINE.matchEntire(line) ?: return LogcatLine(raw = line)
        return LogcatLine(
            raw = line,
            timestamp = m.groupValues[1],
            pid = m.groupValues[2].toIntOrNull(),
            tid = m.groupValues[3].toIntOrNull(),
            level = m.groupValues[4].firstOrNull(),
            tag = m.groupValues[5].trim().ifEmpty { null },
            message = m.groupValues[6],
        )
    }

    fun parseAll(text: String): List<LogcatLine> =
        text.lineSequence().filter { it.isNotBlank() }.map(::parse).toList()

    /** Filters to a single process id (when known). */
    fun byPid(lines: List<LogcatLine>, pid: Int?): List<LogcatLine> =
        if (pid == null) lines else lines.filter { it.pid == pid }

    /** Filters to a minimum severity. Order: V<D<I<W<E<F<A. */
    fun atLeast(lines: List<LogcatLine>, level: Char): List<LogcatLine> {
        val rank = rankOf(level)
        return lines.filter { it.level != null && rankOf(it.level) >= rank }
    }

    fun rankOf(level: Char): Int = when (level) {
        'V' -> 0
        'D' -> 1
        'I' -> 2
        'W' -> 3
        'E' -> 4
        'F' -> 5
        'A' -> 6
        else -> -1
    }

    /** Human-readable label used in tool output. */
    fun levelLabel(level: Char?): String = when (level) {
        'V' -> "verbose"
        'D' -> "debug"
        'I' -> "info"
        'W' -> "warn"
        'E' -> "error"
        'F' -> "fatal"
        'A' -> "assert"
        else -> "unknown"
    }
}
