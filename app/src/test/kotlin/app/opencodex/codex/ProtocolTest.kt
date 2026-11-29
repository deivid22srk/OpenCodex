package app.opencodex.codex

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProtocolTest {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    @Test
    fun `notification with unknown fields is parsed`() {
        val line = """{"method":"item/agentMessage/delta","params":{"itemId":"i1","delta":"Olá","futureField":42}}"""
        val msg = json.decodeFromString<RpcMessage>(line)
        assertEquals("item/agentMessage/delta", msg.method)
        val params = json.decodeFromJsonElement(ItemParams.serializer(), msg.params!!)
        assertEquals("Olá", params.delta)
        assertEquals("i1", params.itemId)
    }

    @Test
    fun `approval request is parsed`() {
        val line = """{"id":7,"method":"item/commandExecution/requestApproval","params":{"command":"git status","reason":"read only","extra":true}}"""
        val msg = json.decodeFromString<RpcMessage>(line)
        assertEquals(7L, msg.id)
        val params = json.decodeFromJsonElement(ApprovalParams.serializer(), msg.params!!)
        assertEquals("git status", params.command)
        assertEquals("read only", params.reason)
    }

    @Test
    fun `rpc error does not break the parser`() {
        val msg = json.decodeFromString<RpcMessage>("""{"id":3,"error":{"code":-32601,"message":"Not initialized"}}""")
        assertEquals(3L, msg.id)
        assertNull(msg.method)
        assertEquals("Not initialized", msg.error?.message)
    }

    @Test
    fun `browser and device login results are parsed`() {
        val browser = """{"type":"chatgpt","loginId":"abc","authUrl":"https://auth.openai.com/oauth/authorize?x=1"}"""
        val b = json.decodeFromString<LoginStartResult>(browser)
        org.junit.Assert.assertEquals("https://auth.openai.com/oauth/authorize?x=1", b.authUrl)
        val device = """{"type":"chatgptDeviceCode","loginId":"def","verificationUrl":"https://auth.openai.com/codex/device","userCode":"ABCD-1234"}"""
        val d = json.decodeFromString<LoginStartResult>(device)
        org.junit.Assert.assertEquals("ABCD-1234", d.userCode)
    }

    @Test
    fun `account read envelope is parsed`() {
        val line = """{"id":1,"result":{"account":{"type":"chatgpt","email":"a@b.com","planType":"pro"},"requiresOpenaiAuth":true}}"""
        val msg = json.decodeFromString<RpcMessage>(line)
        val envelope = msg.result as kotlinx.serialization.json.JsonObject
        val nested = envelope["account"] as kotlinx.serialization.json.JsonObject
        val state = json.decodeFromJsonElement(AccountState.serializer(), nested)
        assertEquals("chatgpt · a@b.com · pro", state.display)
    }

    @Test
    fun `item completed with command execution`() {
        val line = """{"method":"item/completed","params":{"item":{"id":"c1","type":"commandExecution","commandExecution":{"command":"ls","status":"completed","durationMs":120}}}}"""
        val msg = json.decodeFromString<RpcMessage>(line)
        val params = json.decodeFromJsonElement(ItemParams.serializer(), msg.params!!)
        assertEquals("ls", params.item?.commandExecution?.command)
        assertEquals(120L, params.item?.commandExecution?.durationMs)
    }
}
