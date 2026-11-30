package app.opencodex.virtualenv.script

import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvException
import app.opencodex.virtualenv.model.VirtualEnvJson
import app.opencodex.virtualenv.tools.ToolParam
import app.opencodex.virtualenv.tools.ToolSpec
import app.opencodex.virtualenv.tools.VirtualEnvTools
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptRunnerTest {

    private fun tools(behavior: MutableMap<String, Boolean>) = VirtualEnvTools(
        listOf(
            ToolSpec("vm_ok", "always ok", emptyList()) { buildJsonObject { put("done", true) } },
            ToolSpec("vm_flaky", "fails when flagged", emptyList()) {
                if (behavior["fail"] == true) {
                    throw VirtualEnvException(VirtualEnvErrorCode.UNSUPPORTED, "nope")
                }
                buildJsonObject { put("done", true) }
            },
        ),
    )

    private fun step(tool: String, waitMs: Long = 0, continueOnError: Boolean = false) =
        ScriptStep(tool = tool, waitAfterMs = waitMs, continueOnError = continueOnError)

    @Test
    fun `all passing steps yield success`() = runTest {
        val delays = mutableListOf<Long>()
        val runner = ScriptRunner(
            tools(mutableMapOf()),
            delayMs = { delays.add(it) },
            clock = { 1000L },
        )
        val report = runner.run(
            AutomationScript(
                name = "happy",
                steps = listOf(step("vm_ok", waitMs = 50), step("vm_ok")),
            ),
        )
        assertTrue(report.success)
        assertEquals(2, report.passed)
        assertEquals(0, report.failed)
        assertEquals(1, delays.size) // no delay after the last step
    }

    @Test
    fun `failure aborts subsequent steps by default`() = runTest {
        val behavior = mutableMapOf("fail" to true)
        val runner = ScriptRunner(tools(behavior), delayMs = {}, clock = { 0 })
        val report = runner.run(
            AutomationScript(
                name = "abort",
                steps = listOf(step("vm_flaky"), step("vm_ok"), step("vm_ok")),
            ),
        )
        assertFalse(report.success)
        assertEquals(1, report.failed)
        assertEquals(2, report.skipped)
        assertTrue(report.steps[1].error!!.startsWith("skipped"))
    }

    @Test
    fun `continueOnError keeps going`() = runTest {
        val behavior = mutableMapOf("fail" to true)
        val runner = ScriptRunner(tools(behavior), delayMs = {}, clock = { 0 })
        val report = runner.run(
            AutomationScript(
                name = "continue",
                steps = listOf(step("vm_flaky", continueOnError = true), step("vm_ok")),
            ),
        )
        assertEquals(1, report.failed)
        assertEquals(1, report.passed)
        assertEquals(0, report.skipped)
    }

    @Test
    fun `validate rejects non-vm tools and empty scripts`() {
        assertThrows {
            ScriptValidation.validate(AutomationScript(name = "x", steps = listOf(step("exec"))))
        }
        assertThrows {
            ScriptValidation.validate(AutomationScript(name = "x", steps = emptyList()))
        }
        assertThrows {
            ScriptValidation.validate(AutomationScript(name = "", steps = listOf(step("vm_ok"))))
        }
    }

    @Test
    fun `validate rejects out-of-range waits`() {
        assertThrows {
            ScriptValidation.validate(
                AutomationScript(name = "x", steps = listOf(step("vm_ok", waitMs = 60_001))),
            )
        }
    }

    @Test
    fun `report serializes to JSON the AI can parse`() = runTest {
        val runner = ScriptRunner(tools(mutableMapOf()), delayMs = {}, clock = { 0 })
        val report = runner.run(AutomationScript(name = "s", steps = listOf(step("vm_ok"))))
        val json = VirtualEnvJson.json.encodeToString(ScriptRunReport.serializer(), report)
        val obj = VirtualEnvJson.parseObject(json)
        assertEquals(true, (obj?.get("success") as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBoolean())
    }

    private fun assertThrows(block: () -> Unit) {
        val ok = runCatching(block).isFailure
        assertTrue("expected a VirtualEnvException", ok)
    }

    // Keeps JsonObject referenced for clarity if assertions change.
    @Suppress("unused")
    private fun emptyObj(): JsonObject = JsonObject(emptyMap())
}