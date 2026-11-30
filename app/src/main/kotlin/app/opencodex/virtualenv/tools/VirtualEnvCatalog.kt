package app.opencodex.virtualenv.tools

import app.opencodex.virtualenv.model.InstallStrategy
import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvException
import app.opencodex.virtualenv.model.VirtualEnvJson
import app.opencodex.virtualenv.model.bool
import app.opencodex.virtualenv.model.int
import app.opencodex.virtualenv.model.obj
import app.opencodex.virtualenv.model.str
import app.opencodex.virtualenv.script.AutomationScript
import app.opencodex.virtualenv.session.InstallRequest
import app.opencodex.virtualenv.session.VirtualEnvSession
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Stable tool names. The AI and any UI should reference these constants. */
object VirtualEnvToolNames {
    const val INSTALL_APK = "vm_install_apk"
    const val LIST = "vm_list"
    const val LAUNCH = "vm_launch"
    const val STOP = "vm_stop"
    const val CLEAR_DATA = "vm_clear_data"
    const val UNINSTALL = "vm_uninstall"

    const val TAP = "vm_tap"
    const val SWIPE = "vm_swipe"
    const val TYPE = "vm_type"
    const val KEY = "vm_key"
    const val ROTATE = "vm_rotate"
    const val INTENT = "vm_intent"

    const val SCREENSHOT = "vm_screenshot"
    const val UI_DUMP = "vm_ui_dump"
    const val ACTIVITIES = "vm_activities"

    const val LOGCAT = "vm_logcat"
    const val CRASH_REPORT = "vm_crash_report"
    const val DIAGNOSE = "vm_diagnose"

    const val SNAPSHOT = "vm_snapshot"
    const val RESTORE = "vm_restore"

    const val SCRIPT_RUN = "vm_script_run"
    const val SCRIPT_SAVE = "vm_script_save"
    const val SCRIPT_LIST = "vm_script_list"
    const val SCRIPT_DELETE = "vm_script_delete"
}

/**
 * Builds the complete `vm_*` catalog bound to a concrete [VirtualEnvSession].
 * This is the only place that knows both the schema and the handler wiring;
 * [VirtualEnvTools] handles validation + envelope serialization.
 */
object VirtualEnvCatalog {

    fun build(session: VirtualEnvSession): VirtualEnvTools = VirtualEnvTools(specs(session))

    fun specs(session: VirtualEnvSession): List<ToolSpec> = listOf(
        installApk(session),
        list(session),
        launch(session),
        stop(session),
        clearData(session),
        uninstall(session),
        tap(session),
        swipe(session),
        type(session),
        key(session),
        rotate(session),
        intent(session),
        screenshot(session),
        uiDump(session),
        activities(session),
        logcat(session),
        crashReport(session),
        diagnose(session),
        snapshot(session),
        restore(session),
        scriptRun(session),
        scriptSave(session),
        scriptList(session),
        scriptDelete(session),
    )

    // -------- Manage --------

    private fun installApk(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.INSTALL_APK,
        description = "Stage an APK (plus optional split APKs and OBB files) into the private sandbox. " +
            "Copies files into filesDir/sandbox/apps/<pkg>/; never writes to /data/app. " +
            "Returns parsed manifest metadata, hashes and staged paths.",
        params = listOf(
            ToolParam("path", "string", required = true, description = "Absolute path or content:// URI of the base APK."),
            ToolParam("splits", "array", description = "Absolute paths of split APKs (config.<abi>, config.<lang>, ...)."),
            ToolParam("obb", "array", description = "Absolute paths of OBB expansion files."),
            ToolParam("label", "string", description = "Friendly label override shown in the sandbox UI."),
            ToolParam(
                "strategy",
                "string",
                description = "Behaviour when the package is already staged.",
                enumValues = InstallStrategy.ALL.toList(),
                defaultValue = InstallStrategy.REPLACE,
            ),
        ),
    ) { args ->
        val request = InstallRequest(
            baseSource = args.requireString("path"),
            splitSources = args.stringList("splits"),
            obbSources = args.stringList("obb"),
            label = args.str("label"),
            strategy = args.str("strategy") ?: InstallStrategy.REPLACE,
        )
        VirtualEnvJson.encodeElement(s.install(request))
    }

    private fun list(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.LIST,
        description = "List staged apps in the sandbox, optionally filtered by package name substring.",
        params = listOf(ToolParam("pkg", "string", description = "Package name or substring filter.")),
    ) { args ->
        val apps = s.list(args.str("pkg"))
        buildJsonObject {
            put("count", apps.size)
            put("apps", VirtualEnvJson.encodeElement(apps))
        }
    }

    private fun launch(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.LAUNCH,
        description = "Launch the target app (instrumented mode: starts the installed app by package/activity). " +
            "Returns the resolved activity and the launch channel used.",
        params = listOf(
            ToolParam("pkg", "string", required = true, description = "Package name to launch."),
            ToolParam("activity", "string", description = "Explicit activity class; defaults to the launcher activity."),
            ToolParam("extras", "object", description = "String extras merged into the launch Intent."),
        ),
    ) { args ->
        VirtualEnvJson.encodeElement(
            s.launch(args.requireString("pkg"), args.str("activity"), args.obj("extras")),
        )
    }

    private fun stop(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.STOP,
        description = "Stop the target app: force-stop via ActivityManager (root-free) and kill any tracked pids.",
        params = listOf(ToolParam("pkg", "string", required = true, description = "Package name to stop.")),
    ) { args ->
        VirtualEnvJson.encodeElement(s.stop(args.requireString("pkg")))
    }

    private fun clearData(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.CLEAR_DATA,
        description = "Clear the sandbox-managed data directory for a package (virtual-mode data) " +
            "and request the system clear-data where permitted.",
        params = listOf(ToolParam("pkg", "string", required = true, description = "Package name to clear.")),
    ) { args ->
        VirtualEnvJson.encodeElement(s.clearData(args.requireString("pkg")))
    }

    private fun uninstall(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.UNINSTALL,
        description = "Remove the package from the sandbox store and (best-effort) request system uninstall.",
        params = listOf(ToolParam("pkg", "string", required = true, description = "Package name to uninstall.")),
    ) { args ->
        VirtualEnvJson.encodeElement(s.uninstall(args.requireString("pkg")))
    }

    // -------- Control --------

    private fun tap(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.TAP,
        description = "Inject a tap at absolute screen coordinates via the accessibility service.",
        params = listOf(
            ToolParam("x", "integer", required = true, description = "X coordinate in pixels."),
            ToolParam("y", "integer", required = true, description = "Y coordinate in pixels."),
        ),
    ) { args ->
        s.tap(args.requireInt("x"), args.requireInt("y"))
        buildJsonObject { put("tapped", true); put("x", args.requireInt("x")); put("y", args.requireInt("y")) }
    }

    private fun swipe(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.SWIPE,
        description = "Inject a swipe/scroll gesture between two points.",
        params = listOf(
            ToolParam("fromX", "integer", required = true, description = "Start X."),
            ToolParam("fromY", "integer", required = true, description = "Start Y."),
            ToolParam("toX", "integer", required = true, description = "End X."),
            ToolParam("toY", "integer", required = true, description = "End Y."),
            ToolParam("durationMs", "integer", description = "Gesture duration in ms.", defaultValue = "300"),
        ),
    ) { args ->
        val duration = args.int("durationMs")?.toLong() ?: 300L
        s.swipe(args.requireInt("fromX"), args.requireInt("fromY"), args.requireInt("toX"), args.requireInt("toY"), duration)
        buildJsonObject { put("swiped", true); put("durationMs", duration) }
    }

    private fun type(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.TYPE,
        description = "Set the text of the focused editable field via the accessibility service.",
        params = listOf(ToolParam("text", "string", required = true, description = "Text to enter.")),
    ) { args ->
        VirtualEnvJson.encodeElement(s.type(args.requireString("text")))
    }

    private fun key(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.KEY,
        description = "Send a key event. Accepts semantic names (BACK, HOME, ENTER, TAB, ...) or a raw keycode.",
        params = listOf(ToolParam("key", "string", required = true, description = "Key name or numeric keycode.")),
    ) { args ->
        VirtualEnvJson.encodeElement(s.key(args.requireString("key")))
    }

    private fun rotate(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.ROTATE,
        description = "Rotate the screen. Direction is applied via UiAutomation when available " +
            "(otherwise reported as requiring user action).",
        params = listOf(
            ToolParam(
                "orientation",
                "string",
                description = "Target orientation.",
                enumValues = listOf("portrait", "landscape", "reverse_portrait", "reverse_landscape"),
                defaultValue = "landscape",
            ),
        ),
    ) { args ->
        VirtualEnvJson.encodeElement(s.rotate(args.str("orientation") ?: "landscape"))
    }

    private fun intent(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.INTENT,
        description = "Dispatch an explicit/implicit Intent (best-effort; background-launch restrictions apply on Android 10+).",
        params = listOf(
            ToolParam("action", "string", required = true, description = "Intent action, e.g. android.intent.action.VIEW."),
            ToolParam("data", "string", description = "Optional data URI."),
            ToolParam("extras", "object", description = "String extras."),
        ),
    ) { args ->
        VirtualEnvJson.encodeElement(s.sendIntent(args.requireString("action"), args.str("data"), args.obj("extras")))
    }

    // -------- Observe --------

    private fun screenshot(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.SCREENSHOT,
        description = "Capture the screen via MediaProjection. Returns a saved path and, when small enough, base64 PNG.",
        params = listOf(
            ToolParam("maxWidth", "integer", description = "Downscale to this max width (px).", defaultValue = "720"),
        ),
    ) { args ->
        VirtualEnvJson.encodeElement(s.screenshot(args.int("maxWidth") ?: 720))
    }

    private fun uiDump(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.UI_DUMP,
        description = "Dump the accessibility hierarchy of the focused window: nested tree plus a flat list of actionable nodes.",
        params = listOf(
            ToolParam("maxDepth", "integer", description = "Max tree depth.", defaultValue = "12"),
            ToolParam("maxNodes", "integer", description = "Max nodes in the flat list.", defaultValue = "400"),
        ),
    ) { args ->
        VirtualEnvJson.encodeElement(s.uiDump(args.int("maxDepth") ?: 12, args.int("maxNodes") ?: 400))
    }

    private fun activities(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.ACTIVITIES,
        description = "Report the focused activity (via accessibility) and running processes for the target package.",
        params = listOf(ToolParam("pkg", "string", description = "Package name filter.")),
    ) { args ->
        VirtualEnvJson.encodeElement(s.activities(args.str("pkg")))
    }

    // -------- Debug --------

    private fun logcat(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.LOGCAT,
        description = "Read logcat filtered by pid/package and minimum level (parsed, structured). " +
            "Falls back to the public log buffer when READ_LOGS is unavailable.",
        params = listOf(
            ToolParam("pid", "integer", description = "Only entries from this process id."),
            ToolParam("pkg", "string", description = "Resolve the pid from this package first."),
            ToolParam(
                "minLevel",
                "string",
                description = "Minimum severity.",
                enumValues = listOf("verbose", "debug", "info", "warn", "error", "fatal"),
                defaultValue = "info",
            ),
            ToolParam("maxLines", "integer", description = "Maximum entries.", defaultValue = "400"),
        ),
    ) { args ->
        VirtualEnvJson.encodeElement(
            s.logcat(args.int("pid"), args.str("pkg"), args.str("minLevel") ?: "info", args.int("maxLines") ?: 400),
        )
    }

    private fun crashReport(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.CRASH_REPORT,
        description = "Collect a crash/stability report for a package: exit reasons plus recent logcat.",
        params = listOf(
            ToolParam("pkg", "string", description = "Package name (defaults to the last launched app)."),
            ToolParam("maxLines", "integer", description = "Logcat lines to include.", defaultValue = "400"),
        ),
    ) { args ->
        VirtualEnvJson.encodeElement(s.crashReport(args.str("pkg"), args.int("maxLines") ?: 400))
    }

    private fun diagnose(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.DIAGNOSE,
        description = "Classify a failure into crash / ANR / freeze / black screen / memory leak / CPU-battery / " +
            "permission. Returns a structured report with evidence and next-step suggestions.",
        params = listOf(
            ToolParam("pkg", "string", description = "Package name (defaults to the last launched app)."),
            ToolParam("maxLines", "integer", description = "Logcat lines to analyze.", defaultValue = "500"),
            ToolParam("includeScreenshotCheck", "boolean", description = "Also test the screen for a black frame.", defaultValue = "true"),
        ),
    ) { args ->
        VirtualEnvJson.encodeElement(
            s.diagnose(args.str("pkg"), args.int("maxLines") ?: 500, args.bool("includeScreenshotCheck") ?: true),
        )
    }

    // -------- Snapshot --------

    private fun snapshot(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.SNAPSHOT,
        description = "Snapshot the sandbox-managed data of a package (data dir + recorded state) into an archive.",
        params = listOf(
            ToolParam("pkg", "string", required = true, description = "Package name to snapshot."),
            ToolParam("note", "string", description = "Optional note stored with the snapshot."),
        ),
    ) { args ->
        VirtualEnvJson.encodeElement(s.snapshot(args.requireString("pkg"), args.str("note")))
    }

    private fun restore(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.RESTORE,
        description = "Restore a previously created snapshot, replacing the package's sandbox data directory.",
        params = listOf(ToolParam("snapshotId", "string", required = true, description = "Snapshot id.")),
    ) { args ->
        VirtualEnvJson.encodeElement(s.restore(args.requireString("snapshotId")))
    }

    // -------- Automation --------

    private fun scriptRun(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.SCRIPT_RUN,
        description = "Run an automation script (ordered vm_* steps). Either pass an inline `script` object or a saved `name`. " +
            "Records per-step results.",
        params = listOf(
            ToolParam("name", "string", description = "Name of a saved script to run."),
            ToolParam("settleMs", "integer", description = "Default wait after each step.", defaultValue = "250"),
        ),
    ) { args ->
        val script = args.scriptObject()
            ?: args.str("name")?.let { s.loadScript(it) }
            ?: throw VirtualEnvException(
                VirtualEnvErrorCode.INVALID_ARGS,
                "provide either an inline 'script' object or a saved 'name'",
            )
        VirtualEnvJson.encodeElement(s.runScript(script, args.int("settleMs")?.toLong() ?: 250L))
    }

    private fun scriptSave(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.SCRIPT_SAVE,
        description = "Persist (or overwrite) a named automation script in the sandbox.",
        params = listOf(
            ToolParam("name", "string", description = "Override the script name."),
            ToolParam("script", "object", required = true, description = "The script object with `name` and `steps`."),
        ),
    ) { args ->
        val script = args.scriptObject()
            ?: throw VirtualEnvException(VirtualEnvErrorCode.INVALID_ARGS, "'script' must be a JSON object")
        val named = args.str("name")?.let { script.copy(name = it) } ?: script
        s.saveScript(named)
        buildJsonObject { put("saved", true); put("name", named.name); put("steps", named.steps.size) }
    }

    private fun scriptList(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.SCRIPT_LIST,
        description = "List saved automation scripts.",
        params = emptyList(),
    ) {
        val names = s.listScripts()
        buildJsonObject {
            put("count", names.size)
            put("scripts", VirtualEnvJson.encodeElement(names))
        }
    }

    private fun scriptDelete(s: VirtualEnvSession) = ToolSpec(
        name = VirtualEnvToolNames.SCRIPT_DELETE,
        description = "Delete a saved automation script.",
        params = listOf(ToolParam("name", "string", required = true, description = "Script name.")),
    ) { args ->
        val removed = s.deleteScript(args.requireString("name"))
        buildJsonObject { put("deleted", removed); put("name", args.requireString("name")) }
    }

    // -------- Helpers --------

    private fun JsonObject.requireString(key: String): String =
        str(key) ?: throw VirtualEnvException(VirtualEnvErrorCode.INVALID_ARGS, "missing required argument '$key'")

    private fun JsonObject.requireInt(key: String): Int =
        int(key) ?: throw VirtualEnvException(VirtualEnvErrorCode.INVALID_ARGS, "argument '$key' must be an integer")

    private fun JsonObject.stringList(key: String): List<String> {
        val array = this[key] as? JsonArray ?: return emptyList()
        return array.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p !is JsonNull }?.content }
    }

    private fun JsonObject.scriptObject(): AutomationScript? {
        val obj = this["script"] as? JsonObject ?: return null
        return runCatching { VirtualEnvJson.json.decodeFromJsonElement(AutomationScript.serializer(), obj) }.getOrNull()
    }
}