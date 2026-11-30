package app.opencodex.virtualenv.session

import android.content.Context
import android.content.Intent
import android.net.Uri
import app.opencodex.virtualenv.control.AccessibilityController
import app.opencodex.virtualenv.control.AppProcessController
import app.opencodex.virtualenv.control.CaptureController
import app.opencodex.virtualenv.control.DiagnosticsController
import app.opencodex.virtualenv.control.LogcatReader
import app.opencodex.virtualenv.crash.DiagnosisReport
import app.opencodex.virtualenv.executor.InstrumentedExecutor
import app.opencodex.virtualenv.model.ExecutionMode
import app.opencodex.virtualenv.model.FocusedActivity
import app.opencodex.virtualenv.model.SnapshotInfo
import app.opencodex.virtualenv.model.StagedApp
import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvException
import app.opencodex.virtualenv.sandbox.AndroidPackageParser
import app.opencodex.virtualenv.sandbox.SandboxPaths
import app.opencodex.virtualenv.sandbox.SandboxStore
import app.opencodex.virtualenv.sandbox.SnapshotManager
import app.opencodex.virtualenv.sandbox.SourceResolver
import app.opencodex.virtualenv.script.AutomationScript
import app.opencodex.virtualenv.script.ScriptRunReport
import app.opencodex.virtualenv.script.ScriptRunner
import app.opencodex.virtualenv.script.ScriptStore
import app.opencodex.virtualenv.tools.VirtualEnvCatalog
import app.opencodex.virtualenv.tools.VirtualEnvTools
import app.opencodex.virtualenv.ui.UiDump
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.util.Base64

/**
 * Concrete, Android-backed [VirtualEnvSession] in **instrumented** mode.
 *
 * It wires the sandbox store (private staging), the accessibility controller
 * (control/observe), the capture service (screenshots), logcat, diagnostics,
 * snapshots and the automation runner into one object the tools can call.
 */
class AndroidVirtualEnvSession(
    private val context: Context,
    rootDir: File,
) : VirtualEnvSession {

    private val paths = SandboxPaths(rootDir.absolutePath)
    private val parser = AndroidPackageParser(context)
    private val processes = AppProcessController(context)
    private val executor = InstrumentedExecutor(processes)
    private val resolver = ContextSourceResolver(context)
    private val store = SandboxStore(paths, resolver, parser) { pkg -> processes.isInstalled(pkg) }
    private val snapshots = SnapshotManager(paths)
    private val logcatReader = LogcatReader(context)
    private val diagnostics = DiagnosticsController(context, logcatReader)
    private val scripts = ScriptStore(paths.scriptsDir)

    private val tools: VirtualEnvTools = VirtualEnvCatalog.build(this)
    private val runner = ScriptRunner(
        tools = tools,
        delayMs = { delay(it) },
        clock = { System.currentTimeMillis() },
    )

    /** The pid/package most recently launched, used as a default for debug tools. */
    @Volatile
    private var lastLaunchedPackage: String? = null

    fun tools(): VirtualEnvTools = tools

    fun executionMode(): String = ExecutionMode.INSTRUMENTED

    // ---------- Readiness ----------

    override fun isAccessibilityReady(): Boolean = AccessibilityController.isReady()

    override fun isCaptureReady(): Boolean = CaptureController.isReady()

    // ---------- Manage ----------

    override suspend fun install(request: InstallRequest): StagedApp = store.install(request)

    override suspend fun list(packageFilter: String?): List<StagedApp> = store.list(packageFilter)

    override suspend fun launch(
        packageName: String,
        activity: String?,
        extras: JsonObject?,
    ): LaunchResult {
        val staged = resolveStaged(packageName)
        val extraMap = extras?.mapValues { (_, v) -> (v as? JsonPrimitive)?.content.orEmpty() }.orEmpty()
        val outcome = executor.launch(packageName, activity, extraMap)
        lastLaunchedPackage = packageName
        return LaunchResult(
            packageName = packageName,
            activity = activity ?: staged.metadata?.mainActivity,
            launched = outcome.launched,
            via = outcome.via,
            note = outcome.note,
        )
    }

    override suspend fun stop(packageName: String): StopResult {
        val outcome = executor.stop(packageName)
        return StopResult(
            packageName = packageName,
            stopped = outcome.stopped,
            killedPids = outcome.killedPids,
            note = outcome.note,
        )
    }

    override suspend fun clearData(packageName: String): ClearDataResult {
        val cleared = store.clearData(packageName)
        return ClearDataResult(
            packageName = packageName,
            cleared = true,
            clearedPaths = cleared,
            note = "Only sandbox-managed data was cleared; system app data needs root.",
        )
    }

    override suspend fun uninstall(packageName: String): UninstallResult {
        val removed = store.remove(packageName)
        val requested = runCatching {
            context.startActivity(
                Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)
        return UninstallResult(
            packageName = packageName,
            removedFromSandbox = removed,
            systemUninstallRequested = requested,
            note = if (requested) "System uninstall dialog requested (requires user confirmation)." else null,
        )
    }

    // ---------- Control ----------

    override suspend fun tap(x: Int, y: Int) {
        requireAccessibility()
        withContext(Dispatchers.Main) { AccessibilityController.tap(x, y) }
    }

    override suspend fun swipe(fromX: Int, fromY: Int, toX: Int, toY: Int, durationMs: Long) {
        requireAccessibility()
        withContext(Dispatchers.Main) {
            AccessibilityController.swipe(fromX, fromY, toX, toY, durationMs)
        }
    }

    override suspend fun type(text: String): TypeResult {
        requireAccessibility()
        val injected = withContext(Dispatchers.Main) { AccessibilityController.type(text) }
        return TypeResult(
            injected = injected,
            length = text.length,
            note = if (injected) null else "no focused editable field was found",
        )
    }

    override suspend fun key(key: String): KeyResult {
        requireAccessibility()
        val keyCode = keyCodeFor(key)
        val injected = withContext(Dispatchers.Main) { AccessibilityController.key(keyCode) }
        return KeyResult(key = key, injected = injected)
    }

    override suspend fun rotate(orientation: String): RotateResult {
        // A plain app cannot rotate the system without a UiAutomation/shell.
        // Report honestly so the AI does not loop.
        return RotateResult(
            requested = orientation,
            applied = false,
            note = "Screen rotation requires a UiAutomation/shell injector; " +
                "target apps that honour requestedOrientation can be relaunched instead",
        )
    }

    override suspend fun sendIntent(action: String, data: String?, extras: JsonObject?): IntentResult {
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            data?.let { setData(Uri.parse(it)) }
            extras?.forEach { (k, v) -> putExtra(k, (v as? JsonPrimitive)?.content.orEmpty()) }
        }
        return try {
            context.startActivity(intent)
            IntentResult(action = action, dispatched = true)
        } catch (e: Exception) {
            throw VirtualEnvException(
                VirtualEnvErrorCode.PERMISSION_DENIED,
                "intent $action could not be dispatched: ${e.message ?: e.javaClass.simpleName}",
                hint = "Android 10+ restricts background activity starts; some actions require a visible foreground",
                cause = e,
            )
        }
    }

    // ---------- Observe ----------

    override suspend fun screenshot(maxWidth: Int): ScreenshotResult {
        if (!CaptureController.isReady()) {
            throw VirtualEnvException(
                VirtualEnvErrorCode.REQUIRES_USER_ACTION,
                "screen capture consent is required",
                hint = "show the MediaProjection consent prompt (VirtualEnvViewModel.createCaptureConsentIntent())",
                requiresUserAction = true,
            )
        }
        val bitmap = CaptureController.capture(maxWidth) ?: throw VirtualEnvException(
            VirtualEnvErrorCode.TIMEOUT,
            "no frame was captured within the timeout",
        )
        val allBlack = CaptureController.isAllBlack(bitmap)
        val png = CaptureController.toPng(bitmap)
        val dir = File(paths.sandboxRoot, "screens").apply { mkdirs() }
        val file = File(dir, "shot-${System.currentTimeMillis()}.png")
        withContext(Dispatchers.IO) { file.writeBytes(png) }
        val base64 = if (png.size <= 900_000) Base64.getEncoder().encodeToString(png) else null
        return ScreenshotResult(
            saved = true,
            path = file.absolutePath,
            base64 = base64,
            width = bitmap.width,
            height = bitmap.height,
            allBlack = allBlack,
            note = if (base64 == null) "PNG too large for inline base64; read it from the path" else null,
        )
    }

    override suspend fun uiDump(maxDepth: Int, maxNodes: Int): UiDumpResult {
        requireAccessibility()
        val root = withContext(Dispatchers.Main) {
            AccessibilityController.dumpHierarchy(
                AccessibilityController.rootInActiveWindow(),
                maxDepth,
                maxNodes,
            )
        }
        val focus = AccessibilityController.currentFocus()
        val flatAll = UiDump.flatten(root)
        val flat = flatAll.mapIndexed { index, node ->
            FlatNode(
                index = index,
                depth = node.depth,
                className = node.className,
                text = node.text,
                contentDescription = node.contentDescription,
                viewId = node.viewId,
                bounds = node.bounds?.let { "(${it.left},${it.top},${it.right},${it.bottom})" },
                clickable = node.clickable,
                editable = node.editable,
                scrollable = node.scrollable,
            )
        }
        return UiDumpResult(
            packageName = focus?.packageName,
            activityName = focus?.activityName,
            nodeCount = flatAll.size,
            truncated = flatAll.size >= maxNodes,
            root = root,
            flat = flat,
            note = if (focus == null) "no focused window observed yet" else null,
        )
    }

    override suspend fun activities(packageFilter: String?): ActivitiesResult {
        val focus: FocusedActivity? = AccessibilityController.currentFocus()
        val procs = withContext(Dispatchers.IO) { processes.processes(packageFilter) }
        return ActivitiesResult(
            focused = focus,
            processes = procs,
            note = if (focus == null) "focus is only available while the accessibility service is connected" else null,
        )
    }

    // ---------- Debug ----------

    override suspend fun logcat(pid: Int?, packageName: String?, minLevel: String, maxLines: Int): LogcatResult {
        val resolvedPid = pid ?: packageName?.let { withContext(Dispatchers.IO) { processes.pidOf(it) } }
        return logcatReader.read(resolvedPid, minLevel, maxLines).copy(packageName = packageName)
    }

    override suspend fun crashReport(packageName: String?, maxLines: Int): DiagnosisFindingBundle {
        val pkg = packageName ?: lastLaunchedPackage
        return diagnostics.crashReport(pkg, maxLines)
    }

    // ---------- Diagnose ----------

    override suspend fun diagnose(
        packageName: String?,
        maxLines: Int,
        includeScreenshotCheck: Boolean,
    ): DiagnosisReport {
        val pkg = packageName ?: lastLaunchedPackage
        val pid = pkg?.let { withContext(Dispatchers.IO) { processes.pidOf(it) } }
        return diagnostics.diagnose(
            packageName = pkg,
            pid = pid,
            maxLines = maxLines,
            includeScreenshotCheck = includeScreenshotCheck,
            screenshot = { runCatching { screenshot(480) }.getOrNull() },
        )
    }

    // ---------- Snapshot ----------

    override suspend fun snapshot(packageName: String, note: String?): SnapshotInfo {
        val staged = resolveStaged(packageName)
        return snapshots.create(
            packageName = packageName,
            dataDir = File(paths.dataDir(packageName)),
            note = note,
            installedOnDevice = staged.installedOnDevice,
        )
    }

    override suspend fun restore(snapshotId: String): RestoreResult {
        val manifest = snapshots.list(null).firstOrNull { it.id == snapshotId }
            ?: throw VirtualEnvException(VirtualEnvErrorCode.NOT_FOUND, "snapshot not found: $snapshotId")
        return snapshots.restore(snapshotId, File(paths.dataDir(manifest.packageName)))
    }

    // ---------- Automation ----------

    override suspend fun runScript(script: AutomationScript, settleMs: Long): ScriptRunReport =
        runner.run(script, settleMs)

    override suspend fun saveScript(script: AutomationScript) = scripts.save(script)

    override suspend fun listScripts(): List<String> = scripts.list()

    override suspend fun loadScript(name: String): AutomationScript = scripts.load(name)

    override suspend fun deleteScript(name: String): Boolean = scripts.delete(name)

    // ---------- Internals ----------

    private suspend fun resolveStaged(packageName: String): StagedApp =
        store.get(packageName) ?: StagedApp(
            packageName = packageName,
            appDir = paths.appDir(packageName),
        )

    private fun requireAccessibility() {
        if (!AccessibilityController.isReady()) {
            throw VirtualEnvException(
                VirtualEnvErrorCode.SERVICE_UNAVAILABLE,
                "accessibility service is not connected",
                hint = "enable OpenCodex sandbox accessibility in system settings",
                requiresUserAction = true,
            )
        }
    }

    private fun keyCodeFor(key: String): Int {
        val upper = key.trim().uppercase()
        upper.toIntOrNull()?.let { return it }
        return when (upper) {
            "BACK" -> android.view.KeyEvent.KEYCODE_BACK
            "HOME" -> android.view.KeyEvent.KEYCODE_HOME
            "RECENTS", "APP_SWITCH" -> android.view.KeyEvent.KEYCODE_APP_SWITCH
            "NOTIFICATIONS" -> android.view.KeyEvent.KEYCODE_NOTIFICATION
            "ENTER" -> android.view.KeyEvent.KEYCODE_ENTER
            "TAB" -> android.view.KeyEvent.KEYCODE_TAB
            "DEL", "BACKSPACE" -> android.view.KeyEvent.KEYCODE_DEL
            "DPAD_UP" -> android.view.KeyEvent.KEYCODE_DPAD_UP
            "DPAD_DOWN" -> android.view.KeyEvent.KEYCODE_DPAD_DOWN
            "DPAD_LEFT" -> android.view.KeyEvent.KEYCODE_DPAD_LEFT
            "DPAD_RIGHT" -> android.view.KeyEvent.KEYCODE_DPAD_RIGHT
            else -> throw VirtualEnvException(
                VirtualEnvErrorCode.INVALID_ARGS,
                "unknown key '$key'",
                hint = "use BACK/HOME/RECENTS/NOTIFICATIONS or a numeric keycode",
            )
        }
    }
}

/**
 * Resolves APK/OBB sources. Handles plain absolute paths and (read-only)
 * `content://` URIs by copying them into a temp file the store can hash/copy.
 * Android 10+ forbids `file://` from external dirs; content URIs are the
 * supported path for files the user picked via SAF.
 */
class ContextSourceResolver(private val context: Context) : SourceResolver {
    override fun resolve(source: String): File? {
        if (source.startsWith("content://")) {
            val uri = Uri.parse(source)
            val tmp = File(context.cacheDir, "vc-import-${System.currentTimeMillis()}-${safeName(uri)}")
            return runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                } ?: return null
                tmp
            }.getOrNull()
        }
        if (source.startsWith("file://")) {
            return File(Uri.parse(source).path ?: return null)
        }
        return File(source)
    }

    private fun safeName(uri: Uri): String =
        (uri.lastPathSegment ?: "import").substringAfterLast('/').take(40)
            .map { if (it.isLetterOrDigit() || it in "._-") it else '_' }
            .joinToString("")
            .ifEmpty { "import" }
}