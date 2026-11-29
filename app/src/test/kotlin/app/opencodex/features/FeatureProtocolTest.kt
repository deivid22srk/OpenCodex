package app.opencodex.features

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureProtocolTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `model list params are bounded and hide hidden models`() {
        val params = FeatureProtocol.modelListParams(999).jsonObject
        assertEquals(200, params["limit"]?.toString()?.toInt())
        assertEquals("false", params["includeHidden"]?.toString())
    }

    @Test
    fun `config batch write only accepts whitelisted keys and upsert strategy`() {
        val params = FeatureProtocol.configBatchWriteParams(
            listOf(
                "model" to JsonPrimitive("gpt-5-codex"),
                "model_reasoning_effort" to JsonPrimitive("high"),
            ),
        ).jsonObject
        val edits = params["edits"]!!.jsonArray
        assertEquals(2, edits.size)
        edits.forEach { edit ->
            val obj = edit.jsonObject
            assertTrue(obj["keyPath"]!!.toString().trim('"') in FeatureProtocol.WRITABLE_CONFIG_KEYS)
            assertEquals("\"upsert\"", obj["mergeStrategy"]?.toString())
            assertNotNull(obj["value"])
        }
        assertEquals("true", params["reloadUserConfig"]?.toString())

        assertCatch { FeatureProtocol.configBatchWriteParams(listOf("api_key" to JsonPrimitive("x"))) }
        assertCatch { FeatureProtocol.configBatchWriteParams(emptyList()) }
    }

    @Test
    fun `thread start uses real schema fields - effort belongs to turn start`() {
        val start = FeatureProtocol.threadStartParams(
            cwd = "/root/workspace",
            model = "gpt-5-codex",
            approvalPolicy = "on-request",
            sandbox = "danger-full-access",
        ).jsonObject
        assertEquals("\"/root/workspace\"", start["cwd"]?.toString())
        assertEquals("\"gpt-5-codex\"", start["model"]?.toString())
        assertEquals("\"on-request\"", start["approvalPolicy"]?.toString())
        assertEquals("\"danger-full-access\"", start["sandbox"]?.toString())
        assertNull(start["effort"]) // not a field of thread/start in 0.172 schema

        val turn = FeatureProtocol.turnStartParams("thr_1", "hi", model = "gpt-5-codex", effort = "low").jsonObject
        assertEquals("\"low\"", turn["effort"]?.toString())
        assertEquals("text", turn["input"]!!.jsonArray[0].jsonObject["type"]?.toString()?.trim('"'))
        assertCatch { FeatureProtocol.threadStartParams("relative/path") }
        assertCatch { FeatureProtocol.turnStartParams(" ", "hi") }
        assertCatch { FeatureProtocol.turnStartParams("thr_1", "") }
    }

    @Test
    fun `steer requires the exact active turn id`() {
        val params = FeatureProtocol.turnSteerParams("thr_1", "turn_2", "mude o foco").jsonObject
        assertEquals("\"turn_2\"", params["expectedTurnId"]?.toString())
        assertEquals("\"thr_1\"", params["threadId"]?.toString())
        assertEquals("mude o foco", params["input"]!!.jsonArray[0].jsonObject["text"]?.toString()?.trim('"'))
        assertCatch { FeatureProtocol.turnSteerParams("thr_1", "", "oi") }
    }

    @Test
    fun `fuzzy search roots are absolute and agents file is base64 encoded`() {
        val search = FeatureProtocol.fuzzySearchParams("read", "/root/workspace").jsonObject
        assertEquals("/root/workspace", search["roots"]!!.jsonArray[0].toString().trim('"'))
        assertCatch { FeatureProtocol.fuzzySearchParams("x", "workspace") }

        val write = FeatureProtocol.writeAgentsParams("/root/workspace", "hi").jsonObject
        assertEquals("/root/workspace/AGENTS.md", write["path"]?.toString()?.trim('"'))
        val decoded = java.util.Base64.getDecoder().decode(write["dataBase64"]?.toString()?.trim('"'))
        assertEquals("hi", String(decoded, Charsets.UTF_8))
    }

    @Test
    fun `policy validation rejects unsupported and unknown values`() {
        assertEquals("never", FeatureProtocol.requireApproval("never"))
        assertCatch { FeatureProtocol.requireApproval("untrusted") }
        assertCatch { FeatureProtocol.requireApproval("on-failure") }
        assertEquals("read-only", FeatureProtocol.requireSandbox("read-only"))
        assertCatch { FeatureProtocol.requireSandbox("workspace") }
    }

    @Test
    fun `risk warnings are explicit about proot and disabled approvals`() {
        val warning = FeatureProtocol.riskWarning("never", "danger-full-access")
        assertNotNull(warning)
        assertTrue(warning!!.contains("sem confirmação"))
        assertTrue(FeatureProtocol.riskWarning("on-request", "workspace-write")!!.contains("proot"))
        assertNull(FeatureProtocol.riskWarning("on-request", "danger-full-access"))
    }

    @Test
    fun `command menu maps to app-server methods and degrades gracefully`() {
        val commands = featureCommands(null, thinking = false, disabled = emptyMap())
        assertEquals(8, commands.size)
        assertEquals(listOf("/new", "/resume", "/fork", "/compact", "/diff", "/review", "/init", "/status"),
            commands.map { it.id.label })
        assertFalse(commands.first { it.id == FeatureCommandId.FORK }.enabled)
        assertTrue(commands.first { it.id == FeatureCommandId.NEW }.enabled)

        val blocked = featureCommands(
            "thr_1",
            thinking = true,
            disabled = mapOf(FeatureProtocol.THREAD_TURNS_LIST to "not supported yet"),
        )
        assertFalse(blocked.first { it.id == FeatureCommandId.REVIEW }.enabled)
        val diff = blocked.first { it.id == FeatureCommandId.DIFF }
        assertFalse(diff.enabled)
        assertEquals("not supported yet", diff.reason)
    }

    private fun assertCatch(block: () -> Unit) {
        var threw = false
        try { block() } catch (e: IllegalArgumentException) { threw = true }
        assertTrue("Esperava IllegalArgumentException", threw)
    }
}
