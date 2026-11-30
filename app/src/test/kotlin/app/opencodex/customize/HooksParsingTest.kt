package app.opencodex.customize

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parsing of the read-only `hooks/list` inventory. */
class HooksParsingTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun element(raw: String): JsonElement = json.parseToJsonElement(raw)

    private val sample = """
        {
          "data": [
            {
              "cwd": "/root/workspace",
              "hooks": [
                {
                  "key": "pre-tool-guard",
                  "eventName": "preToolUse",
                  "handlerType": "command",
                  "command": "/root/.codex/hooks/guard.sh",
                  "async": false,
                  "matcher": "apply_patch",
                  "timeoutSec": 30,
                  "statusMessage": "checking patch",
                  "additionalContextLimit": null,
                  "sourcePath": "/root/.codex/config.toml",
                  "source": "user",
                  "pluginId": null,
                  "environmentId": null,
                  "displayOrder": 0,
                  "enabled": true,
                  "isManaged": false,
                  "currentHash": "abc",
                  "trustStatus": "trusted"
                },
                {
                  "key": "pdf-hook",
                  "eventName": "sessionStart",
                  "handlerType": "mcpTool",
                  "server": "pdf-tools",
                  "tool": "prepare",
                  "matcher": null,
                  "timeoutSec": 10,
                  "statusMessage": null,
                  "additionalContextLimit": null,
                  "sourcePath": "/m/pdf/hooks.json",
                  "source": "plugin",
                  "pluginId": "pdf@openai-curated",
                  "environmentId": null,
                  "displayOrder": 1,
                  "enabled": true,
                  "isManaged": false,
                  "currentHash": "def",
                  "trustStatus": "untrusted"
                }
              ],
              "warnings": ["hook trust is unknown"],
              "errors": []
            },
            {
              "cwd": "/other",
              "hooks": [],
              "warnings": [],
              "errors": [ { "path": "/other", "message": "failed to reload config" } ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `parses command and mcp tool hooks`() {
        val hooks = CustomizeParsers.parseHooks(element(sample))
        assertEquals(2, hooks!!.size)

        val command = hooks[0]
        assertEquals("pre-tool-guard", command.key)
        assertEquals("preToolUse", command.eventName)
        assertEquals("command", command.handlerType)
        assertEquals("/root/.codex/hooks/guard.sh", command.handlerDetail)
        assertEquals("apply_patch", command.matcher)
        assertEquals("user", command.source)
        assertEquals("trusted", command.trustStatus)
        assertEquals(30L, command.timeoutSec)

        val mcp = hooks[1]
        assertEquals("pdf-tools/prepare", mcp.handlerDetail)
        assertEquals("pdf@openai-curated", mcp.pluginId)
        assertEquals("untrusted", mcp.trustStatus)
    }

    @Test
    fun `hooks list missing data is invalid`() {
        assertNull(CustomizeParsers.parseHooks(element("""{"nope":true}""")))
        assertNull(CustomizeParsers.parseHooks(null))
    }

    @Test
    fun `empty hooks list is valid`() {
        assertEquals(emptyList<HookSummary>(), CustomizeParsers.parseHooks(element("""{"data":[]}""")))
    }

    @Test
    fun `enabled defaults to true when the field is missing`() {
        val raw = """
            { "data": [ { "cwd": "/", "hooks": [
              { "key": "k", "eventName": "stop", "handlerType": "prompt" } ],
              "warnings": [], "errors": [] } ] }
        """.trimIndent()
        val hook = CustomizeParsers.parseHooks(element(raw))!!.single()
        assertTrue(hook.enabled)
        assertNull(hook.handlerDetail)
    }

    @Test
    fun `hooks sorting is by event then key`() {
        val hooks = CustomizeParsers.parseHooks(element(sample))!!
        val sorted = CustomizeFilter.sortHooks(hooks)
        // preToolUse sorts before sessionStart alphabetically.
        assertEquals(listOf("pre-tool-guard", "pdf-hook"), sorted.map { it.key })
    }

    @Test
    fun `skill contents are extracted from plugin skill read`() {
        val raw = """{"contents":"---\nname: x\ndescription: d\n---\n# Body"}"""
        assertTrue(CustomizeParsers.parseSkillContents(element(raw))!!.startsWith("---"))
        assertNull(CustomizeParsers.parseSkillContents(element("""{"contents":null}""")))
    }

    @Test
    fun `boolean parser tolerates non-boolean payloads`() {
        assertFalse(CustomizeParsers.bool(element("\"false\""))!!)
        assertNull(CustomizeParsers.bool(element("\"maybe\"")))
    }
}