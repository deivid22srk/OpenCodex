package app.opencodex.customize

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Local filtering/ranking + pagination merge (no server involved). */
class CustomizeFilterTest {
    private fun skill(name: String, description: String, display: String? = null) = SkillSummary(
        id = "/p/$name/SKILL.md",
        name = name,
        description = description,
        displayName = display,
    )

    private fun plugin(
        name: String,
        display: String? = null,
        description: String? = null,
        keywords: List<String> = emptyList(),
        installed: Boolean = false,
    ) = PluginSummary(
        id = "$name@m",
        name = name,
        installed = installed,
        interfaceInfo = PluginInterface(displayName = display, shortDescription = description),
        keywords = keywords,
    )

    @Test
    fun `empty query keeps the original list`() {
        val skills = listOf(skill("b", "d"), skill("a", "d"))
        assertEquals(skills, CustomizeFilter.filterSkills(skills, ""))
    }

    @Test
    fun `exact name match ranks above description match`() {
        val skills = listOf(
            skill("pdf-tools", "Unrelated helper"),
            skill("docs", "Everything about pdf documents"),
            skill("pdf", "The pdf skill"),
        )
        val filtered = CustomizeFilter.filterSkills(skills, "pdf")
        assertEquals(listOf("pdf", "pdf-tools", "docs"), filtered.map { it.name })
    }

    @Test
    fun `filter is case and separator insensitive`() {
        val skills = listOf(skill("skill-creator", "Build skills"))
        assertEquals(1, CustomizeFilter.filterSkills(skills, "SKILL Creator").size)
        assertEquals(1, CustomizeFilter.filterSkills(skills, "  skill-creator  ").size)
    }

    @Test
    fun `no match returns an empty list`() {
        assertTrue(CustomizeFilter.filterSkills(listOf(skill("x", "y")), "zzz").isEmpty())
    }

    @Test
    fun `plugins match display name and keywords`() {
        val plugins = listOf(
            plugin("pdf", display = "PDF Toolkit", description = "Read PDFs", keywords = listOf("document")),
            plugin("slides", display = "Slides", description = "Presentations", keywords = listOf("deck")),
        )
        assertEquals(listOf("pdf"), CustomizeFilter.filterPlugins(plugins, "toolkit").map { it.name })
        assertEquals(listOf("slides"), CustomizeFilter.filterPlugins(plugins, "deck").map { it.name })
        assertEquals(listOf("pdf"), CustomizeFilter.filterPlugins(plugins, "document").map { it.name })
    }

    @Test
    fun `hooks filter on event and handler`() {
        val hooks = listOf(
            HookSummary(key = "a", eventName = "preToolUse", handlerDetail = "git status"),
            HookSummary(key = "b", eventName = "sessionStart", handlerDetail = "echo hi"),
        )
        assertEquals(listOf("a"), CustomizeFilter.filterHooks(hooks, "pre").map { it.key })
        assertEquals(listOf("b"), CustomizeFilter.filterHooks(hooks, "echo").map { it.key })
    }

    @Test
    fun `mergeSearchResults appends new pages and drops duplicates`() {
        val first = listOf(
            PluginSearchHit(plugin("pdf"), "m1", "/m1/marketplace.json"),
            PluginSearchHit(plugin("docs"), "m1", "/m1/marketplace.json"),
        )
        val second = listOf(
            PluginSearchHit(plugin("docs"), "m2", null),
            PluginSearchHit(plugin("slides"), "m2", null),
        )
        val merged = CustomizeFilter.mergeSearchResults(first, second)
        assertEquals(listOf("pdf", "docs", "slides"), merged.map { it.plugin.name })
    }

    @Test
    fun `identity prefers the remote id`() {
        val local = plugin("pdf")
        val remote = local.copy(remotePluginId = "remote_pdf_1")
        assertEquals("pdf@m", local.identity)
        assertEquals("remote_pdf_1", remote.identity)
    }

    @Test
    fun `normalize collapses punctuation into single spaces`() {
        assertEquals("pdf toolkit", CustomizeFilter.normalize("  PDF--Toolkit!! "))
        assertEquals("skill creator 2", CustomizeFilter.normalize("skill_creator/2"))
    }

    @Test
    fun `plugin sorting is installed first then alphabetical`() {
        val sorted = CustomizeFilter.sortPlugins(
            listOf(plugin("zeta"), plugin("alpha", installed = true), plugin("beta")),
        )
        assertEquals(listOf("alpha", "beta", "zeta"), sorted.map { it.name })
    }

    @Test
    fun `skill sorting groups by scope`() {
        val sorted = CustomizeFilter.sortSkills(
            listOf(
                skill("repo-skill", "d").copy(scope = SkillScope.REPO),
                skill("sys-skill", "d").copy(scope = SkillScope.SYSTEM),
                skill("user-skill", "d").copy(scope = SkillScope.USER),
            ),
        )
        assertEquals(
            listOf("user-skill", "repo-skill", "sys-skill"),
            sorted.map { it.name },
        )
    }
}