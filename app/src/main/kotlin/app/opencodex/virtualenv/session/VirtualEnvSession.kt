package app.opencodex.virtualenv.session

import app.opencodex.virtualenv.crash.DiagnosisFinding
import app.opencodex.virtualenv.crash.LogcatLine
import app.opencodex.virtualenv.model.FocusedActivity
import app.opencodex.virtualenv.model.ProcessInfo
import app.opencodex.virtualenv.model.SnapshotInfo
import app.opencodex.virtualenv.model.StagedApp
import app.opencodex.virtualenv.model.UiNode
import app.opencodex.virtualenv.script.AutomationScript
import app.opencodex.virtualenv.script.ScriptRunReport
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Android-free contract between the [app.opencodex.virtualenv.tools.VirtualEnvTools]
 * registry and the concrete Android implementation. Everything the tools can do
 * flows through here, which keeps the catalog and its validation testable and
 * lets a future "virtual mode" executor be swapped in behind the same surface.
 */
interface VirtualEnvSession {

    // ---------- Lifecycle ----------

    /** True when the accessibility service is connected and can inject events. */
    fun isAccessibilityReady(): Boolean

    /** True when a MediaProjection consent grant is currently held. */
    fun isCaptureReady(): Boolean

    // ---------- Manage ----------

    /** Stages an APK (+ splits + OBB) copying it into the private sandbox store. */
    suspend fun install(request: InstallRequest): StagedApp

    suspend fun list(packageFilter: String? = null): List<StagedApp>

    suspend fun launch(packageName: String, activity: String? = null, extras: JsonObject? = null): LaunchResult

    suspend fun stop(packageName: String): StopResult

    suspend fun clearData(packageName: String): ClearDataResult

    suspend fun uninstall(packageName: String): UninstallResult

    // ---------- Control ----------

    suspend fun tap(x: Int, y: Int)
    suspend fun swipe(fromX: Int, fromY: Int, toX: Int, toY: Int, durationMs: Long)
    suspend fun type(text: String): TypeResult
    suspend fun key(keyCode: String): KeyResult
    suspend fun rotate(orientation: String): RotateResult
    suspend fun sendIntent(action: String, data: String?, extras: JsonObject?): IntentResult

    // ---------- Observe ----------

    suspend fun screenshot(maxWidth: Int): ScreenshotResult
    suspend fun uiDump(maxDepth: Int, maxNodes: Int): UiDumpResult
    suspend fun activities(packageFilter: String?): ActivitiesResult

    // ---------- Debug ----------

    suspend fun logcat(pid: Int?, packageName: String?, minLevel: String, maxLines: Int): LogcatResult
    suspend fun crashReport(packageName: String?, maxLines: Int): DiagnosisFindingBundle

    // ---------- Diagnose ----------

    suspend fun diagnose(
        packageName: String?,
        maxLines: Int,
        includeScreenshotCheck: Boolean,
    ): app.opencodex.virtualenv.crash.DiagnosisReport

    // ---------- Snapshot ----------

    suspend fun snapshot(packageName: String, note: String?): SnapshotInfo
    suspend fun restore(snapshotId: String): RestoreResult

    // ---------- Automation ----------

    suspend fun runScript(script: AutomationScript, settleMs: Long): ScriptRunReport
    suspend fun saveScript(script: AutomationScript)
    suspend fun listScripts(): List<String>
    suspend fun loadScript(name: String): AutomationScript
    suspend fun deleteScript(name: String): Boolean
}

// ---------- Request / result payloads (all serializable, no android.*) ----------

data class InstallRequest(
    val baseSource: String,
    val splitSources: List<String> = emptyList(),
    val obbSources: List<String> = emptyList(),
    val label: String? = null,
    val strategy: String = InstallStrategy.REPLACE,
)

@Serializable
data class LaunchResult(
    val packageName: String,
    val activity: String? = null,
    val launched: Boolean,
    val via: String,
    val note: String? = null,
)

@Serializable
data class StopResult(
    val packageName: String,
    val stopped: Boolean,
    val killedPids: List<Int> = emptyList(),
    val note: String? = null,
)

@Serializable
data class ClearDataResult(
    val packageName: String,
    val cleared: Boolean,
    val clearedPaths: List<String> = emptyList(),
    val note: String? = null,
)

@Serializable
data class UninstallResult(
    val packageName: String,
    val removedFromSandbox: Boolean,
    val systemUninstallRequested: Boolean,
    val note: String? = null,
)

@Serializable
data class TypeResult(
    val injected: Boolean,
    val length: Int,
    val note: String? = null,
)

@Serializable
data class KeyResult(
    val key: String,
    val injected: Boolean,
    val note: String? = null,
)

@Serializable
data class RotateResult(
    val requested: String,
    val applied: Boolean,
    val note: String? = null,
)

@Serializable
data class IntentResult(
    val action: String,
    val dispatched: Boolean,
    val note: String? = null,
)

@Serializable
data class ScreenshotResult(
    val saved: Boolean,
    val path: String? = null,
    val base64: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val allBlack: Boolean = false,
    val note: String? = null,
)

@Serializable
data class UiDumpResult(
    val packageName: String? = null,
    val activityName: String? = null,
    val nodeCount: Int = 0,
    val truncated: Boolean = false,
    val root: UiNode? = null,
    val flat: List<FlatNode> = emptyList(),
    val note: String? = null,
)

@Serializable
data class FlatNode(
    val index: Int,
    val depth: Int,
    val className: String? = null,
    val text: String? = null,
    val contentDescription: String? = null,
    val viewId: String? = null,
    val bounds: String? = null,
    val clickable: Boolean = false,
    val editable: Boolean = false,
    val scrollable: Boolean = false,
)

@Serializable
data class ActivitiesResult(
    val focused: FocusedActivity? = null,
    val processes: List<ProcessInfo> = emptyList(),
    val note: String? = null,
)

@Serializable
data class LogcatResult(
    val pid: Int? = null,
    val packageName: String? = null,
    val minLevel: String,
    val count: Int = 0,
    val entries: List<LogcatLine> = emptyList(),
    val note: String? = null,
)

@Serializable
data class DiagnosisFindingBundle(
    val packageName: String? = null,
    val exitReasons: List<String> = emptyList(),
    val logcat: String = "",
    val truncated: Boolean = false,
)

@Serializable
data class RestoreResult(
    val snapshotId: String,
    val restored: Boolean,
    val packageName: String? = null,
    val entries: Int = 0,
    val note: String? = null,
)
