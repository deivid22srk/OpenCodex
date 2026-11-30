package app.opencodex.virtualenv.control

import android.content.Context
import android.os.Build
import app.opencodex.virtualenv.crash.LogcatLine
import app.opencodex.virtualenv.crash.LogcatParser
import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvException
import app.opencodex.virtualenv.session.LogcatResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/**
 * Reads logcat through the `logcat` binary and parses it into structured
 * entries. On Android 10+ a non-root app cannot read other apps' logs
 * (`READ_LOGS` is a signature permission), so the output may be limited to the
 * host process. This is reported honestly via [LogcatResult.note] instead of
 * pretending the dump is complete.
 *
 * Rationale for exec: `Runtime.exec("logcat")` runs in the app's SELinux domain
 * and only returns what the logd socket allows that domain to see; it is not an
 * escalation and never runs target-app code.
 */
class LogcatReader(private val context: Context) {

    suspend fun read(pid: Int?, minLevel: String, maxLines: Int): LogcatResult = withContext(Dispatchers.IO) {
        val levelChar = levelToChar(minLevel)
        val cmd = buildList {
            add("logcat")
            add("-d") // dump and exit
            add("-v")
            add("threadtime")
            add("-t")
            add(maxLines.coerceIn(10, 5_000).toString())
            if (pid != null) {
                add("--pid")
                add(pid.toString())
            }
        }
        val raw = try {
            exec(cmd)
        } catch (e: Exception) {
            throw VirtualEnvException(
                VirtualEnvErrorCode.IO_ERROR,
                "failed to run logcat: ${e.message ?: e.javaClass.simpleName}",
                hint = "logcat may be unavailable in this environment",
                cause = e,
            )
        }
        val parsed = LogcatParser.parseAll(raw)
            .let { LogcatParser.byPid(it, pid) }
            .let { LogcatParser.atLeast(it, levelChar) }
            .takeLast(maxLines)

        val note = when {
            parsed.isEmpty() && raw.isBlank() ->
                "logcat returned no output; READ_LOGS is restricted since Android 10 — " +
                    "only the host process logs are visible"

            pid == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                "Android 10+ hides other apps' logs from non-root apps; results may only include the host process"

            else -> null
        }
        LogcatResult(
            pid = pid,
            minLevel = minLevel,
            count = parsed.size,
            entries = parsed,
            note = note,
        )
    }

    /** Recent "am_crash"/"am_anr" style exit reasons visible to this app. */
    suspend fun crashSignals(pid: Int?, maxLines: Int): List<String> = withContext(Dispatchers.IO) {
        val result = runCatching { read(pid, "warn", maxLines) }.getOrNull() ?: return@withContext emptyList()
        result.entries.map { it.raw }
    }

    private fun exec(cmd: List<String>): String {
        val process = ProcessBuilder(cmd).redirectErrorStream(true).start()
        val out = StringBuilder()
        // Drain on a worker thread so process.waitFor()'s timeout is meaningful
        // even if logcat keeps the pipe open after the dump.
        val drain = Thread {
            runCatching {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    var line = reader.readLine()
                    var guard = 0
                    while (line != null && guard < 50_000) {
                        synchronized(out) { out.append(line).append('\n') }
                        line = reader.readLine()
                        guard++
                    }
                }
            }
        }
        drain.isDaemon = true
        drain.start()
        if (!process.waitFor(5, TimeUnit.SECONDS)) {
            process.destroyForcibly()
        }
        drain.join(500)
        return synchronized(out) { out.toString() }
    }

    private fun levelToChar(level: String): Char = when (level.lowercase()) {
        "verbose" -> 'V'
        "debug" -> 'D'
        "info" -> 'I'
        "warn" -> 'W'
        "error" -> 'E'
        "fatal" -> 'F'
        else -> 'I'
    }

    companion object {
        /** Exposed for tests: lines -> parsed entries with a level filter. */
        fun filter(lines: List<String>, minLevel: String): List<LogcatLine> {
            val parsed = lines.map(LogcatParser::parse)
            return LogcatParser.atLeast(parsed, levelToCharStatic(minLevel))
        }

        private fun levelToCharStatic(level: String): Char = when (level.lowercase()) {
            "verbose" -> 'V'
            "debug" -> 'D'
            "info" -> 'I'
            "warn" -> 'W'
            "error" -> 'E'
            "fatal" -> 'F'
            else -> 'I'
        }
    }
}