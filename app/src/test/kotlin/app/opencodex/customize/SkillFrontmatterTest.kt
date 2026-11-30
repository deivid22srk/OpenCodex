package app.opencodex.customize

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fallback reader: YAML frontmatter subset + rootfs path → scope mapping. */
class SkillFrontmatterTest {
    private val skillCreator = """
        ---
        name: skill-creator
        description: Create or update a Codex skill with appropriately scoped instructions and any needed supporting resources.
        metadata:
          short-description: Create or update a skill
        ---

        # Skill Creator

        Body text is not metadata.
    """.trimIndent()

    @Test
    fun `parses the real skill-creator frontmatter`() {
        val parsed = SkillFrontmatter.parse(skillCreator, "fallback")!!
        assertEquals("skill-creator", parsed.name)
        assertTrue(parsed.description.startsWith("Create or update a Codex skill"))
        assertEquals("Create or update a skill", parsed.shortDescription)
    }

    @Test
    fun `quoted values are unquoted`() {
        val raw = """
            ---
            name: "imagegen"
            description: "Generate or edit raster images."
            ---
        """.trimIndent()
        val parsed = SkillFrontmatter.parse(raw, "x")!!
        assertEquals("imagegen", parsed.name)
        assertEquals("Generate or edit raster images.", parsed.description)
    }

    @Test
    fun `unquoted description containing a colon is kept`() {
        val raw = """
            ---
            name: deploy
            description: Build for AWS: ECS and deploy.
            ---
        """.trimIndent()
        val parsed = SkillFrontmatter.parse(raw, "x")!!
        assertEquals("Build for AWS: ECS and deploy.", parsed.description)
    }

    @Test
    fun `block scalar description is joined into one line`() {
        val raw = """
            ---
            name: long
            description: >
              First line
              second line
            ---
        """.trimIndent()
        val parsed = SkillFrontmatter.parse(raw, "x")!!
        assertEquals("First line second line", parsed.description)
    }

    @Test
    fun `missing name falls back to the folder name`() {
        val raw = """
            ---
            description: No name here.
            ---
        """.trimIndent()
        val parsed = SkillFrontmatter.parse(raw, "my-folder")!!
        assertEquals("my-folder", parsed.name)
    }

    @Test
    fun `missing description is invalid like codex parser`() {
        val raw = """
            ---
            name: broken
            ---
        """.trimIndent()
        assertNull(SkillFrontmatter.parse(raw, "x"))
    }

    @Test
    fun `missing frontmatter is invalid`() {
        assertNull(SkillFrontmatter.parse("# Just markdown", "x"))
        assertNull(SkillFrontmatter.extractFrontmatter("no frontmatter"))
    }

    @Test
    fun `unterminated frontmatter is invalid`() {
        val raw = """
            ---
            name: x
            description: y
        """.trimIndent()
        assertNull(SkillFrontmatter.extractFrontmatter(raw))
        assertNull(SkillFrontmatter.parse(raw, "fallback"))
    }

    @Test
    fun `inline comments are stripped from unquoted scalars`() {
        val raw = """
            ---
            name: x # the name
            description: Does things. # trailing note
            ---
        """.trimIndent()
        val parsed = SkillFrontmatter.parse(raw, "x")!!
        assertEquals("x", parsed.name)
        assertEquals("Does things.", parsed.description)
    }

    @Test
    fun `nested keys are flattened and unrelated keys ignored`() {
        val raw = """
            ---
            name: x
            description: d
            policy:
              allow_implicit_invocation: false
            metadata:
              short-description: short
            ---
        """.trimIndent()
        val parsed = SkillFrontmatter.parse(raw, "x")!!
        assertEquals("short", parsed.shortDescription)
    }

    @Test
    fun `name longer than 64 chars is truncated like the server`() {
        val longName = "a".repeat(80)
        val raw = """
            ---
            name: $longName
            description: d
            ---
        """.trimIndent()
        assertEquals(64, SkillFrontmatter.parse(raw, "x")!!.name.length)
    }

    @Test
    fun `crlf files parse`() {
        val raw = "---\r\nname: x\r\ndescription: d\r\n---\r\n"
        val parsed = SkillFrontmatter.parse(raw, "fallback")!!
        assertEquals("x", parsed.name)
        assertEquals("d", parsed.description)
    }
}

class SkillDiskLayoutTest {
    @Test
    fun `system skills are not classified as user skills`() {
        val located = SkillDiskLayout.locate("/root/.codex/skills/.system/skill-creator/SKILL.md")!!
        assertEquals(SkillScope.SYSTEM, located.scope)
        assertEquals("skill-creator/SKILL.md", located.rootfsPath)
    }

    @Test
    fun `user skills come from CODEX_HOME`() {
        val located = SkillDiskLayout.locate("/root/.codex/skills/my-skill/SKILL.md")!!
        assertEquals(SkillScope.USER, located.scope)
        assertEquals("my-skill/SKILL.md", located.rootfsPath)
    }

    @Test
    fun `user skills also come from the agents directory`() {
        assertEquals(
            SkillScope.USER,
            SkillDiskLayout.locate("/root/.agents/skills/x/SKILL.md")!!.scope,
        )
    }

    @Test
    fun `repo skills come from the workspace`() {
        assertEquals(
            SkillScope.REPO,
            SkillDiskLayout.locate("/root/workspace/.codex/skills/x/SKILL.md")!!.scope,
        )
        assertEquals(
            SkillScope.REPO,
            SkillDiskLayout.locate("/root/workspace/.agents/skills/x/SKILL.md")!!.scope,
        )
    }

    @Test
    fun `unknown roots return null`() {
        assertNull(SkillDiskLayout.locate("/etc/skills/x/SKILL.md"))
        assertNull(SkillDiskLayout.locate("/root/.codex/skills-extra/x/SKILL.md"))
    }

    @Test
    fun `summary keeps the absolute path as stable id`() {
        val summary = SkillDiskLayout.toSummary(
            rootfsPath = "/root/.codex/skills/x/SKILL.md",
            relativePath = "x/SKILL.md",
            frontmatter = SkillFrontmatter.Parsed("x", "d"),
            scope = SkillScope.USER,
        )
        assertEquals("/root/.codex/skills/x/SKILL.md", summary.id)
        assertEquals("x", summary.name)
        assertEquals("d", summary.description)
        assertTrue(summary.fromFallback)
        assertTrue(summary.enabled)
    }

    @Test
    fun `broken skill is listed but marked disabled`() {
        val summary = SkillDiskLayout.toSummary(
            rootfsPath = "/root/.codex/skills/x/SKILL.md",
            relativePath = "x/SKILL.md",
            frontmatter = null,
            scope = SkillScope.USER,
        )
        assertEquals("x", summary.name)
        assertEquals("", summary.description)
        org.junit.Assert.assertFalse(summary.enabled)
    }
}