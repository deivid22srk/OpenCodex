package app.opencodex.customize

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parsing of the real `skills/list` payload (app-server `rust-v0.172.0`). */
class SkillsParsingTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun element(raw: String): JsonElement = json.parseToJsonElement(raw)

    /** Shape produced by `SkillsListResponse` with one cwd and two skills. */
    private val sample = """
        {
          "data": [
            {
              "cwd": "/root/workspace",
              "skills": [
                {
                  "name": "skill-creator",
                  "description": "Create or update a Codex skill with appropriately scoped instructions.",
                  "shortDescription": "Create or update a skill",
                  "interface": {
                    "displayName": "Skill Creator",
                    "shortDescription": "Create a skill",
                    "iconSmall": null,
                    "iconSmallUrl": null,
                    "iconLargeUrl": null,
                    "defaultPrompt": "Help me create a skill"
                  },
                  "dependencies": { "tools": [ { "type": "mcp", "value": "docs" } ] },
                  "path": "/root/.codex/skills/.system/skill-creator/SKILL.md",
                  "scope": "system",
                  "enabled": true,
                  "pluginId": null,
                  "futureField": 42
                },
                {
                  "name": "openai-docs",
                  "description": "Look up official OpenAI documentation.",
                  "path": "file:///root/.codex/skills/openai-docs/SKILL.md",
                  "scope": "user",
                  "enabled": false,
                  "pluginId": "docs@openai-curated"
                }
              ],
              "errors": [
                { "path": "/root/workspace/.agents/skills/broken", "message": "missing description" }
              ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `parses a full skills list entry`() {
        val skills = CustomizeParsers.parseSkillsList(element(sample))
        assertNotNull(skills)
        assertEquals(2, skills!!.size)

        val creator = skills[0]
        assertEquals("skill-creator", creator.name)
        assertEquals(SkillScope.SYSTEM, creator.scope)
        assertEquals("/root/.codex/skills/.system/skill-creator/SKILL.md", creator.path)
        assertEquals("Skill Creator", creator.displayName)
        assertEquals("Create or update a skill", creator.shortDescription)
        assertTrue(creator.enabled)
        assertTrue(creator.description.startsWith("Create or update"))
    }

    @Test
    fun `normalizes file uri paths from LegacyAppPathString`() {
        val skills = CustomizeParsers.parseSkillsList(element(sample))!!
        val docs = skills[1]
        assertEquals("/root/.codex/skills/openai-docs/SKILL.md", docs.path)
        assertFalse(docs.enabled)
        assertEquals("docs@openai-curated", docs.pluginId)
        // id is the canonical path, stable across refreshes
        assertEquals(docs.path, docs.id)
    }

    @Test
    fun `collects per-cwd skill errors`() {
        val errors = CustomizeParsers.parseSkillErrors(element(sample))
        assertEquals(1, errors.size)
        assertEquals("/root/workspace/.agents/skills/broken", errors[0].path)
        assertEquals("missing description", errors[0].message)
    }

    @Test
    fun `deduplicates the same skill reported for multiple cwds`() {
        val duplicated = """
            { "data": [
              { "cwd": "/a", "skills": [ { "name": "x", "description": "d",
                  "path": "/root/.codex/skills/x/SKILL.md", "scope": "user", "enabled": true } ], "errors": [] },
              { "cwd": "/b", "skills": [ { "name": "x", "description": "d",
                  "path": "/root/.codex/skills/x/SKILL.md", "scope": "user", "enabled": true } ], "errors": [] }
            ] }
        """.trimIndent()
        val skills = CustomizeParsers.parseSkillsList(element(duplicated))!!
        assertEquals(1, skills.size)
    }

    @Test
    fun `unknown scope degrades to UNKNOWN`() {
        val raw = """
            { "data": [ { "cwd": "/", "skills": [
              { "name": "s", "description": "d", "path": "/p/SKILL.md", "scope": "future-scope", "enabled": true } ],
              "errors": [] } ] }
        """.trimIndent()
        val skill = CustomizeParsers.parseSkillsList(element(raw))!!.single()
        assertEquals(SkillScope.UNKNOWN, skill.scope)
    }

    @Test
    fun `missing data array is not a valid response`() {
        assertNull(CustomizeParsers.parseSkillsList(element("""{"data":null}""")))
        assertNull(CustomizeParsers.parseSkillsList(element("""{"unexpected":true}""")))
        assertNull(CustomizeParsers.parseSkillsList(null))
    }

    @Test
    fun `empty data array is a valid empty list`() {
        assertEquals(emptyList<SkillSummary>(), CustomizeParsers.parseSkillsList(element("""{"data":[]}""")))
    }

    @Test
    fun `entries missing name are skipped instead of failing the list`() {
        val raw = """
            { "data": [ { "cwd": "/", "skills": [
              { "description": "no name" },
              { "name": "ok", "description": "d", "path": "/p/SKILL.md", "scope": "user", "enabled": true } ],
              "errors": [] } ] }
        """.trimIndent()
        val skills = CustomizeParsers.parseSkillsList(element(raw))!!
        assertEquals(listOf("ok"), skills.map { it.name })
    }
}