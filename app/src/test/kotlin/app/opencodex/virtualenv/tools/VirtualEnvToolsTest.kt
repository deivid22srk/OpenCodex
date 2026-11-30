package app.opencodex.virtualenv.tools

import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvJson
import app.opencodex.virtualenv.model.bool
import app.opencodex.virtualenv.model.str
import app.opencodex.virtualenv.script.AutomationScript
import app.opencodex.virtualenv.script.ScriptRunReport
import app.opencodex.virtualenv.session.ActivitiesResult
import app.opencodex.virtualenv.session.ClearDataResult
import app.opencodex.virtualenv.session.DiagnosisFindingBundle
import app.opencodex.virtualenv.session.InstallRequest
import app.opencodex.virtualenv.session.IntentResult
import app.opencodex.virtualenv.session.KeyResult
import app.opencodex.virtualenv.session.LaunchResult
import app.opencodex.virtualenv.session.LogcatResult
import app.opencodex.virtualenv.session.RestoreResult
import app.opencodex.virtualenv.session.RotateResult
import app.opencodex.virtualenv.session.ScreenshotResult
import app.opencodex.virtualenv.session.StopResult
import app.opencodex.virtualenv.session.TypeResult
import app.opencodex.virtualenv.session.UiDumpResult
import app.opencodex.virtualenv.session.UninstallResult
import app.opencodex.virtualenv.session.VirtualEnvSession
import app.opencodex.virtualenv.crash.DiagnosisReport
import app.opencodex.virtualenv.model.SnapshotInfo
import app.opencodex.virtualenv.model.StagedApp
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Validates the `vm_*` schema, argument validation, envelope shape and error
 * serialization. Uses a fake [VirtualEnvSession] so no Android is involved.
 */
class VirtualEnvToolsTest {

    private fun tools(session: VirtualEnvSession = FakeSession()) =
        VirtualEnvCatalog.build(session)

    @Test
    fun `registry exposes every required tool`() {
        val names = tools().names()
        listOf(
            "vm_install_apk", "vm_list", "vm_launch", "vm_stop", "vm_clear_data", "vm_uninstall",
            "vm_tap", "vm_swipe", "vm_type", "vm_key", "vm_rotate", "vm_intent",
            "vm_screenshot", "vm_ui_dump", "vm_activities",
            "vm_logcat", "vm_crash_report", "vm_diagnose",
            "vm_snapshot", "vm_restore",
            "vm_script_run", "vm_script_save", "vm_script_list", "vm_script_delete",
        ).forEach { expected ->
            assertTrue("missing tool $expected", names.contains(expected))
        }
    }

    @Test
    fun `describe produces a non-empty schema for every tool`() {
        val described = tools().describe()
        assertTrue(described.toString().contains("vm_install_apk"))
        assertTrue(described.toString().contains("parameters"))
    }

    @Test
    fun `unknown tool returns NOT_FOUND envelope, never throws`() = runTest {
        val json = tools().dispatch("vm_does_not_exist", "{}")
        val obj = VirtualEnvJson.parseObject(json)!!
        assertEquals("false", obj["ok"].toString())
        assertEquals(VirtualEnvErrorCode.NOT_FOUND, obj.str("error.code"))
        assertTrue(obj.str("error.hint")!!.contains("vm_install_apk"))
    }

    @Test
    fun `missing required argument returns INVALID_ARGS`() = runTest {
        val json = tools().dispatch("vm_tap", """{"x":10}""")
        val obj = VirtualEnvJson.parseObject(json)!!
        assertEquals(VirtualEnvErrorCode.INVALID_ARGS, obj.str("error.code"))
        assertTrue(obj.str("error.message")!!.contains("y"))
    }

    @Test
    fun `enum argument is validated`() = runTest {
        val json = tools().dispatch("vm_rotate", """{"orientation":"sideways"}""")
        val obj = VirtualEnvJson.parseObject(json)!!
        assertEquals(VirtualEnvErrorCode.INVALID_ARGS, obj.str("error.code"))
    }

    @Test
    fun `successful call returns ok=true with data`() = runTest {
        val json = tools().dispatch("vm_list", "{}")
        val obj = VirtualEnvJson.parseObject(json)!!
        assertEquals("true", obj["ok"].toString())
        assertNotNull(obj["data"])
        assertEquals("0", (obj["data"] as JsonObject)["count"]!!.toString())
    }

    @Test
    fun `invalid JSON arguments fail cleanly`() = runTest {
        val json = tools().dispatch("vm_list", "{not json")
        val obj = VirtualEnvJson.parseObject(json)!!
        assertEquals(VirtualEnvErrorCode.INVALID_ARGS, obj.str("error.code"))
    }

    @Test
    fun `handler exception becomes INTERNAL envelope`() = runTest {
        val failing = object : FakeSession() {
            override suspend fun tap(x: Int, y: Int) {
                error("boom")
            }
        }
        val json = tools(failing).dispatch("vm_tap", """{"x":1,"y":2}""")
        val obj = VirtualEnvJson.parseObject(json)!!
        assertEquals(VirtualEnvErrorCode.INTERNAL, obj.str("error.code"))
        assertTrue(obj.str("error.message")!!.contains("boom"))
    }

    @Test
    fun `script_run without script or name returns INVALID_ARGS`() = runTest {
        val json = tools().dispatch("vm_script_run", "{}")
        val obj = VirtualEnvJson.parseObject(json)!!
        assertEquals(VirtualEnvErrorCode.INVALID_ARGS, obj.str("error.code"))
    }

    @Test
    fun `script_save requires a script object`() = runTest {
        val json = tools().dispatch("vm_script_save", """{"name":"x"}""")
        val obj = VirtualEnvJson.parseObject(json)!!
        assertEquals(VirtualEnvErrorCode.INVALID_ARGS, obj.str("error.code"))
    }

    @Test
    fun `script_save persists and lists via the session`() = runTest {
        val session = FakeSession()
        val script = buildJsonObject {
            put("name", "smoke")
            put(
                "steps",
                buildJsonArray {
                    add(buildJsonObject { put("tool", "vm_list"); put("args", buildJsonObject { }) })
                },
            )
        }
        val saved = tools(session).dispatch("vm_script_save", buildJsonObject { put("script", script) }.toString())
        assertTrue(VirtualEnvJson.parseObject(saved)!!.bool("ok") == true)
        val list = tools(session).dispatch("vm_script_list", "{}")
        assertTrue(VirtualEnvJson.parseObject(list)!!["data"].toString().contains("smoke"))
    }
}

/** In-memory fake implementing every session capability with benign defaults. */
private open class FakeSession : VirtualEnvSession {
    private val scripts = linkedMapOf<String, AutomationScript>()

    override fun isAccessibilityReady() = true
    override fun isCaptureReady() = true
    override suspend fun install(request: InstallRequest): StagedApp =
        StagedApp(packageName = "com.example.app", appDir = "/sandbox/com.example.app")
    override suspend fun list(packageFilter: String?): List<StagedApp> = emptyList()
    override suspend fun launch(packageName: String, activity: String?, extras: JsonObject?) =
        LaunchResult(packageName, activity, launched = true, via = "test")
    override suspend fun stop(packageName: String) = StopResult(packageName, stopped = true)
    override suspend fun clearData(packageName: String) = ClearDataResult(packageName, cleared = true)
    override suspend fun uninstall(packageName: String) =
        UninstallResult(packageName, removedFromSandbox = true, systemUninstallRequested = false)
    override suspend fun tap(x: Int, y: Int) = Unit
    override suspend fun swipe(fromX: Int, fromY: Int, toX: Int, toY: Int, durationMs: Long) = Unit
    override suspend fun type(text: String) = TypeResult(injected = true, length = text.length)
    override suspend fun key(key: String) = KeyResult(key, injected = true)
    override suspend fun rotate(orientation: String) = RotateResult(orientation, applied = false)
    override suspend fun sendIntent(action: String, data: String?, extras: JsonObject?) =
        IntentResult(action, dispatched = true)
    override suspend fun screenshot(maxWidth: Int) = ScreenshotResult(saved = true)
    override suspend fun uiDump(maxDepth: Int, maxNodes: Int) = UiDumpResult()
    override suspend fun activities(packageFilter: String?) = ActivitiesResult()
    override suspend fun logcat(pid: Int?, packageName: String?, minLevel: String, maxLines: Int) =
        LogcatResult(pid, packageName, minLevel)
    override suspend fun crashReport(packageName: String?, maxLines: Int) = DiagnosisFindingBundle(packageName)
    override suspend fun diagnose(packageName: String?, maxLines: Int, includeScreenshotCheck: Boolean) =
        DiagnosisReport(packageName = packageName)
    override suspend fun snapshot(packageName: String, note: String?) =
        SnapshotInfo(id = "snap-0", packageName = packageName, createdAtMs = 0, sizeBytes = 0, entries = 0, path = "", note = "")
    override suspend fun restore(snapshotId: String) = RestoreResult(snapshotId, restored = true)
    override suspend fun runScript(script: AutomationScript, settleMs: Long) = ScriptRunReport(script.name, 0, 0, 0, 0, 0, true)
    override suspend fun saveScript(script: AutomationScript) { scripts[script.name] = script }
    override suspend fun listScripts(): List<String> = scripts.keys.toList()
    override suspend fun loadScript(name: String) = scripts[name] ?: AutomationScript(name)
    override suspend fun deleteScript(name: String) = scripts.remove(name) != null
}