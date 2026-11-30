package app.opencodex.virtualenv.control

import android.content.Context
import android.os.Build
import app.opencodex.virtualenv.crash.DiagnosisFinding
import app.opencodex.virtualenv.crash.DiagnosisReport
import app.opencodex.virtualenv.crash.LogClassifier
import app.opencodex.virtualenv.model.VirtualEnvJson
import app.opencodex.virtualenv.session.DiagnosisFindingBundle
import app.opencodex.virtualenv.session.ScreenshotResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Orchestrates a diagnosis: gather logcat + a focused-window hint + an optional
 * screenshot, then run the pure [LogClassifier]. Returned reports are structured
 * so the AI can act on the category without parsing raw logs.
 */
class DiagnosticsController(
    private val context: Context,
    private val logcat: LogcatReader,
) {
    suspend fun diagnose(
        packageName: String?,
        pid: Int?,
        maxLines: Int,
        includeScreenshotCheck: Boolean,
        screenshot: suspend () -> ScreenshotResult?,
    ): DiagnosisReport = withContext(Dispatchers.IO) {
        val log = runCatching { logcat.read(pid, "verbose", maxLines) }.getOrNull()
        val lines = log?.entries?.map { it.raw }.orEmpty()

        val focused = AccessibilityController.currentFocus()
        val findings = ArrayList<DiagnosisFinding>()

        val base = LogClassifier.classify(lines, packageName, exitReasons = emptyList())
        findings += base.findings

        if (includeScreenshotCheck) {
            val shot = runCatching { screenshot() }.getOrNull()
            if (shot != null && shot.saved) {
                val black = shot.allBlack
                LogClassifier.classifyBlackScreen(
                    screenAllBlack = black,
                    focusedPackage = focused?.packageName,
                    targetPackage = packageName,
                    hasCrash = base.categories.contains("crash"),
                )?.let { findings += it }
            }
        }

        val categories = findings.map { it.category }.distinct()
        val merged = when {
            categories.isEmpty() -> base
            else -> base.copy(
                categories = categories,
                findings = findings,
                primary = primaryOf(categories),
            )
        }
        merged.copy(
            packageName = packageName,
            suggestions = buildList {
                addAll(merged.suggestions)
                if (focused?.packageName != null && packageName != null && focused.packageName != packageName) {
                    add("Foreground is ${focused.packageName}, not $packageName — relaunch the target before retrying.")
                }
            }.distinct(),
        )
    }

    suspend fun crashReport(packageName: String?, maxLines: Int): DiagnosisFindingBundle =
        withContext(Dispatchers.IO) {
            val pid = packageName?.let { runCatching { pidOf(it) }.getOrNull() }
            val log = runCatching { logcat.read(pid, "warn", maxLines) }.getOrNull()
            DiagnosisFindingBundle(
                packageName = packageName,
                exitReasons = log?.entries?.filter { it.level == 'E' || it.level == 'F' }?.map { it.raw }?.take(60)
                    ?: emptyList(),
                logcat = log?.entries?.joinToString("\n") { it.raw } ?: "",
                truncated = false,
            )
        }

    private fun pidOf(pkg: String): Int? {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        return am.runningAppProcesses?.firstOrNull { it.processName == pkg || it.processName.startsWith("$pkg:") }?.pid
    }

    private fun primaryOf(categories: List<String>): String = when {
        "crash" in categories -> "crash"
        "anr" in categories -> "anr"
        "black_screen" in categories -> "black_screen"
        "memory_leak" in categories -> "memory_leak"
        "permission_failure" in categories -> "permission_failure"
        "freeze" in categories -> "freeze"
        "network_failure" in categories -> "network_failure"
        "cpu_battery_anomaly" in categories -> "cpu_battery_anomaly"
        else -> "unknown"
    }

    /** Used by the session layer to write a stable, non-secret report file. */
    fun writeReport(report: DiagnosisReport, dir: File): File {
        dir.mkdirs()
        val file = File(dir, "diagnosis-${System.currentTimeMillis()}.json")
        file.writeText(VirtualEnvJson.json.encodeToString(DiagnosisReport.serializer(), report))
        return file
    }
}