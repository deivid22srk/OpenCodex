package app.opencodex.virtualenv.model

import app.opencodex.virtualenv.tools.ToolParam
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The JSON envelope every tool returns: shape, null-omission and round-trip. */
class VirtualEnvJsonTest {

    @Test
    fun `success envelope has ok, tool, data and meta`() {
        val data = buildJsonObject { put("value", 1) }
        val raw = VirtualEnvJson.success("vm_x", data, elapsedMs = 12)
        val obj = VirtualEnvJson.parseObject(raw)!!
        assertEquals("true", obj["ok"].toString())
        assertEquals("vm_x", obj.str("tool"))
        assertNotNull(obj["data"])
        assertEquals("12", (obj["meta"] as kotlinx.serialization.json.JsonObject)["elapsedMs"].toString())
        assertNull(obj["error"])
    }

    @Test
    fun `failure envelope carries a stable error code`() {
        val raw = VirtualEnvJson.failure(
            tool = "vm_x",
            code = VirtualEnvErrorCode.PERMISSION_DENIED,
            message = "no permission",
            hint = "grant it",
            requiresUserAction = true,
        )
        val obj = VirtualEnvJson.parseObject(raw)!!
        assertEquals("false", obj["ok"].toString())
        val error = obj["error"] as kotlinx.serialization.json.JsonObject
        assertEquals(VirtualEnvErrorCode.PERMISSION_DENIED, error.str("code"))
        assertEquals("grant it", error.str("hint"))
        assertEquals("true", error["requiresUserAction"].toString())
    }

    @Test
    fun `envelope deserializes back into the model`() {
        val raw = VirtualEnvJson.success("vm_x", buildJsonObject { put("a", 1) }, elapsedMs = 5)
        val decoded = VirtualEnvJson.json.decodeFromString(ToolEnvelope.serializer(), raw)
        assertTrue(decoded.ok)
        assertEquals("vm_x", decoded.tool)
        assertEquals(5L, decoded.meta?.elapsedMs)
    }

    @Test
    fun `domain exception maps to its code`() {
        val ex = VirtualEnvException(VirtualEnvErrorCode.NOT_FOUND, "missing", hint = "check name")
        val raw = VirtualEnvJson.failure("vm_x", ex, elapsedMs = 0, mode = ExecutionMode.INSTRUMENTED)
        val obj = VirtualEnvJson.parseObject(raw)!!
        assertEquals(VirtualEnvErrorCode.NOT_FOUND, obj.str("error.code"))
    }

    @Test
    fun `tolerant readers handle nulls and wrong types`() {
        val obj = buildJsonObject {
            put("s", "text")
            put("i", 42)
            put("b", true)
            put("n", JsonPrimitive(null as String?))
        }
        assertEquals("text", obj.str("s"))
        assertEquals(42, obj.int("i"))
        assertEquals(true, obj.bool("b"))
        assertNull(obj.str("missing"))
        assertNull(obj.int("missing"))
        assertNull(obj.bool("s"))
    }

    @Test
    fun `error codes are unique and stable`() {
        val codes = listOf(
            VirtualEnvErrorCode.INVALID_ARGS, VirtualEnvErrorCode.NOT_FOUND,
            VirtualEnvErrorCode.NOT_INSTALLED, VirtualEnvErrorCode.ALREADY_EXISTS,
            VirtualEnvErrorCode.PERMISSION_DENIED, VirtualEnvErrorCode.SERVICE_UNAVAILABLE,
            VirtualEnvErrorCode.UNSUPPORTED, VirtualEnvErrorCode.IO_ERROR,
            VirtualEnvErrorCode.TIMEOUT, VirtualEnvErrorCode.REQUIRES_USER_ACTION,
            VirtualEnvErrorCode.INTERNAL,
        )
        assertEquals(codes.size, codes.toSet().size)
    }

    @Test
    fun `tool param defaults are representable`() {
        val p = ToolParam("x", "integer", defaultValue = "720")
        assertEquals("720", p.defaultValue)
    }
}