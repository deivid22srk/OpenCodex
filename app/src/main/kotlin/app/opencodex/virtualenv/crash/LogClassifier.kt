package app.opencodex.virtualenv.crash

import kotlinx.serialization.Serializable

/**
 * Diagnosis categories. The classifier maps a raw logcat/crash signal onto one
 * of these so the AI can act without parsing stack traces itself.
 */
object DiagnosisCategory {
    const val CRASH = "crash"
    const val ANR = "anr"
    const val FREEZE = "freeze"
    const val BLACK_SCREEN = "black_screen"
    const val MEMORY_LEAK = "memory_leak"
    const val CPU_BATTERY = "cpu_battery_anomaly"
    const val PERMISSION_FAILURE = "permission_failure"
    const val NETWORK_FAILURE = "network_failure"
    const val UNKNOWN = "unknown"
}

@Serializable
data class DiagnosisFinding(
    val category: String,
    val severity: String,
    val summary: String,
    val evidence: List<String> = emptyList(),
)

@Serializable
data class DiagnosisReport(
    val packageName: String? = null,
    val categories: List<String> = emptyList(),
    val findings: List<DiagnosisFinding> = emptyList(),
    val primary: String = DiagnosisCategory.UNKNOWN,
    val analyzedLines: Int = 0,
    val suggestions: List<String> = emptyList(),
)

/**
 * Pure, deterministic classifier: synthetic logcat in → structured diagnosis
 * out. No Android dependency so the heuristics are unit-tested. The rules are
 * intentionally conservative (a finding is only raised when its signature is
 * present) and each finding carries the exact evidence lines it matched.
 */
object LogClassifier {

    private const val SEV_CRITICAL = "critical"
    private const val SEV_HIGH = "high"
    private const val SEV_MEDIUM = "medium"
    private const val SEV_LOW = "low"

    private val fatalSignatures = listOf(
        "FATAL EXCEPTION",
        "*** FATAL EXCEPTION",
        "Fatal signal",
        "BEGIN:VEVENT",
    )

    private val anrSignatures = listOf(
        "ANR in ",
        "Application Not Responding",
        "Input dispatching timed out",
        "am_anr",
    )

    private val permissionSignatures = listOf(
        "SecurityException",
        "Permission Denial",
        "requires android.permission",
        "Permission denied",
        "EACCES",
        "is not granted",
    )

    private val networkSignatures = listOf(
        "UnknownHostException",
        "ConnectException",
        "SocketTimeoutException",
        "SSLHandshakeException",
        "Network is unreachable",
        "ETIMEDOUT",
        "ENETUNREACH",
    )

    private val oomSignatures = listOf(
        "OutOfMemoryError",
        "Could not allocate",
        "java.lang.OutOfMemoryError",
        "Failed to allocate",
    )

    private val lowMemorySignatures = listOf(
        "LowMemoryKiller",
        "lmkd",
        "lowmemorykiller",
        "onTrimMemory",
    )

    private val freezeSignatures = listOf(
        "Application froze",
        "frozen",
        "Watchdog",
        "SIGSTOP",
    )

    private val cpuSignatures = listOf(
        "CPU usage",
        "excessive cpu",
        "cpu_usage_high",
        "Thermal",
        "binder: starved",
    )

    /**
     * Classify a batch of log lines. [lines] are the raw lines (any order); the
     * returned report preserves the matched evidence for each category.
     */
    fun classify(
        lines: List<String>,
        packageName: String? = null,
        exitReasons: List<String> = emptyList(),
    ): DiagnosisReport {
        val findings = ArrayList<DiagnosisFinding>()
        val all = lines + exitReasons

        val fatal = matches(all, fatalSignatures)
        if (fatal.isNotEmpty()) {
            findings += DiagnosisFinding(
                category = DiagnosisCategory.CRASH,
                severity = SEV_CRITICAL,
                summary = "Uncaught exception / native crash detected",
                evidence = fatal.take(12),
            )
        }

        val anr = matches(all, anrSignatures)
        if (anr.isNotEmpty()) {
            findings += DiagnosisFinding(
                category = DiagnosisCategory.ANR,
                severity = SEV_HIGH,
                summary = "Application Not Responding — main thread blocked",
                evidence = anr.take(12),
            )
        }

        val permission = matches(all, permissionSignatures)
        if (permission.isNotEmpty()) {
            findings += DiagnosisFinding(
                category = DiagnosisCategory.PERMISSION_FAILURE,
                severity = SEV_HIGH,
                summary = "Missing runtime permission or app-op denied by the system",
                evidence = permission.take(12),
            )
        }

        val oom = matches(all, oomSignatures)
        if (oom.isNotEmpty()) {
            findings += DiagnosisFinding(
                category = DiagnosisCategory.MEMORY_LEAK,
                severity = SEV_HIGH,
                summary = "Heap exhaustion — likely memory leak or oversized allocation",
                evidence = oom.take(12),
            )
        } else {
            val lowMem = matches(all, lowMemorySignatures)
            if (lowMem.isNotEmpty()) {
                findings += DiagnosisFinding(
                    category = DiagnosisCategory.MEMORY_LEAK,
                    severity = SEV_MEDIUM,
                    summary = "System low-memory killer activity — pressure on the device heap",
                    evidence = lowMem.take(12),
                )
            }
        }

        val network = matches(all, networkSignatures)
        if (network.isNotEmpty()) {
            findings += DiagnosisFinding(
                category = DiagnosisCategory.NETWORK_FAILURE,
                severity = SEV_MEDIUM,
                summary = "Network I/O failure (DNS, socket, TLS)",
                evidence = network.take(12),
            )
        }

        val freeze = matches(all, freezeSignatures)
        if (freeze.isNotEmpty()) {
            findings += DiagnosisFinding(
                category = DiagnosisCategory.FREEZE,
                severity = SEV_MEDIUM,
                summary = "Process frozen or watchdog-triggered stall",
                evidence = freeze.take(12),
            )
        }

        val cpu = matches(all, cpuSignatures)
        if (cpu.isNotEmpty()) {
            findings += DiagnosisFinding(
                category = DiagnosisCategory.CPU_BATTERY,
                severity = SEV_LOW,
                summary = "Abnormal CPU/thermal signal — suspected busy loop or wake lock",
                evidence = cpu.take(12),
            )
        }

        val categories = findings.map { it.category }.distinct()
        val primary = primaryOf(categories)
        return DiagnosisReport(
            packageName = packageName,
            categories = categories,
            findings = findings,
            primary = primary,
            analyzedLines = lines.size,
            suggestions = suggestionsFor(categories),
        )
    }

    /**
     * Screen-level diagnosis for a capture that yielded no UI signal:
     * black_screen requires a screenshot analysis callback, so callers pass
     * [screenAllBlack] and [focusedPackageMatchesTarget] from the capture layer.
     */
    fun classifyBlackScreen(
        screenAllBlack: Boolean,
        focusedPackage: String?,
        targetPackage: String?,
        hasCrash: Boolean,
    ): DiagnosisFinding? {
        if (!screenAllBlack) return null
        if (hasCrash) return null
        val summary = when {
            focusedPackage == null ->
                "Screen is black and no activity is focused — app may have exited or failed to draw"

            targetPackage != null && focusedPackage != targetPackage ->
                "Screen is black; foreground is $focusedPackage, not the target $targetPackage"

            else ->
                "Screen is black while the target activity is focused — first-frame stall or GPU surface failure"
        }
        return DiagnosisFinding(
            category = DiagnosisCategory.BLACK_SCREEN,
            severity = SEV_HIGH,
            summary = summary,
            evidence = listOf("screenAllBlack=true", "focusedPackage=${focusedPackage ?: "none"}"),
        )
    }

    private fun matches(lines: List<String>, signatures: List<String>): List<String> =
        lines.filter { line -> signatures.any { line.contains(it, ignoreCase = false) } }

    private fun primaryOf(categories: List<String>): String = when {
        DiagnosisCategory.CRASH in categories -> DiagnosisCategory.CRASH
        DiagnosisCategory.ANR in categories -> DiagnosisCategory.ANR
        DiagnosisCategory.BLACK_SCREEN in categories -> DiagnosisCategory.BLACK_SCREEN
        DiagnosisCategory.MEMORY_LEAK in categories -> DiagnosisCategory.MEMORY_LEAK
        DiagnosisCategory.PERMISSION_FAILURE in categories -> DiagnosisCategory.PERMISSION_FAILURE
        DiagnosisCategory.FREEZE in categories -> DiagnosisCategory.FREEZE
        DiagnosisCategory.NETWORK_FAILURE in categories -> DiagnosisCategory.NETWORK_FAILURE
        DiagnosisCategory.CPU_BATTERY in categories -> DiagnosisCategory.CPU_BATTERY
        else -> DiagnosisCategory.UNKNOWN
    }

    private fun suggestionsFor(categories: List<String>): List<String> = buildList {
        if (DiagnosisCategory.CRASH in categories) add("vm_logcat with the target pid; correlate the FATAL EXCEPTION with the last vm_ui_dump.")
        if (DiagnosisCategory.ANR in categories) add("Check main-thread work; increase the script step timeout and retry.")
        if (DiagnosisCategory.PERMISSION_FAILURE in categories) add("Grant the missing runtime permission (or app-op) and relaunch.")
        if (DiagnosisCategory.MEMORY_LEAK in categories) add("Reduce load / clear data; capture a vm_snapshot before retrying.")
        if (DiagnosisCategory.NETWORK_FAILURE in categories) add("Verify connectivity; the target may need the host to be online.")
        if (DiagnosisCategory.FREEZE in categories) add("Force-stop the target (vm_stop) and relaunch (vm_launch).")
        if (DiagnosisCategory.CPU_BATTERY in categories) add("Inspect frequent wake-ups; consider vm_stop to break a busy loop.")
        if (DiagnosisCategory.BLACK_SCREEN in categories) add("vm_screenshot again after a rotate; if still black, relaunch the activity.")
        if (isEmpty()) add("No known failure signature found — collect more logcat lines or a screenshot.")
    }
}
