package app.opencodex.customize

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** `CustomizeProtocol` request shapes checked against the v0.172 JSON schema. */
class CustomizeProtocolTest {
    @Test
    fun `skills list omits empty cwds and false forceReload`() {
        val params = app.opencodex.codex.CustomizeProtocol.skillsListParams()
        assertEquals("{}", params.toString())
    }

    @Test
    fun `skills list includes cwds and forceReload when set`() {
        val params = app.opencodex.codex.CustomizeProtocol.skillsListParams(
            cwds = listOf("/root/workspace"),
            forceReload = true,
        )
        assertEquals("""{"cwds":["/root/workspace"],"forceReload":true}""", params.toString())
    }

    @Test
    fun `skill config write rejects both selectors`() {
        val error = runCatching {
            app.opencodex.codex.CustomizeProtocol.skillConfigWriteParams(
                enabled = true, path = "/p/SKILL.md", name = "x",
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `skill config write requires one selector`() {
        val error = runCatching {
            app.opencodex.codex.CustomizeProtocol.skillConfigWriteParams(enabled = false)
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `skill config write by name`() {
        val params = app.opencodex.codex.CustomizeProtocol.skillConfigWriteParams(
            enabled = false, name = " skill-creator ",
        )
        assertEquals("""{"name":"skill-creator","enabled":false}""", params.toString())
    }

    @Test
    fun `skill config write by path`() {
        val params = app.opencodex.codex.CustomizeProtocol.skillConfigWriteParams(
            enabled = true, path = "/root/.codex/skills/x/SKILL.md",
        )
        assertEquals(
            """{"path":"/root/.codex/skills/x/SKILL.md","enabled":true}""",
            params.toString(),
        )
    }

    @Test
    fun `hooks list never sends both threadId and cwds`() {
        val error = runCatching {
            app.opencodex.codex.CustomizeProtocol.hooksListParams(
                cwds = listOf("/root/workspace"), threadId = "abc",
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `hooks list with thread id only`() {
        val params = app.opencodex.codex.CustomizeProtocol.hooksListParams(threadId = "t-1")
        assertEquals("""{"threadId":"t-1"}""", params.toString())
    }

    @Test
    fun `plugin list omits marketplaceKinds to allow the implicit remote catalog`() {
        val params = app.opencodex.codex.CustomizeProtocol.pluginListParams(
            cwds = listOf("/root/workspace"),
        )
        assertEquals("""{"cwds":["/root/workspace"]}""", params.toString())
        assertFalse(params.toString().contains("marketplaceKinds"))
    }

    @Test
    fun `plugin list validates marketplace kinds`() {
        val error = runCatching {
            app.opencodex.codex.CustomizeProtocol.pluginListParams(marketplaceKinds = listOf("bogus"))
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `plugin search trims and clamps`() {
        val params = app.opencodex.codex.CustomizeProtocol.pluginSearchParams(
            searchTerm = "  pdf  ",
            limit = 5000,
        )
        assertEquals("""{"searchTerm":"pdf","limit":1000}""", params.toString())
    }

    @Test
    fun `plugin search rejects a blank term`() {
        val error = runCatching {
            app.opencodex.codex.CustomizeProtocol.pluginSearchParams(searchTerm = "   ")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `plugin search validates scope`() {
        val error = runCatching {
            app.opencodex.codex.CustomizeProtocol.pluginSearchParams(searchTerm = "x", scope = "everywhere")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `plugin search with cursor and scope`() {
        val params = app.opencodex.codex.CustomizeProtocol.pluginSearchParams(
            searchTerm = "pdf",
            scope = "workspace",
            cursor = "c2",
        )
        assertTrue(params.toString().contains(""""scope":"workspace""""))
        assertTrue(params.toString().contains(""""cursor":"c2""""))
    }

    @Test
    fun `install prefers marketplacePath for local and name for remote`() {
        val local = app.opencodex.codex.CustomizeProtocol.installParamsFor(
            pluginName = "docs",
            marketplacePath = "/root/.codex/marketplaces/m/.agents/plugins/marketplace.json",
            marketplaceName = "m",
        )
        assertTrue(local.toString().contains(""""marketplacePath":""""))
        assertFalse(local.toString().contains("remoteMarketplaceName"))

        val remote = app.opencodex.codex.CustomizeProtocol.installParamsFor(
            pluginName = "pdf",
            marketplacePath = null,
            marketplaceName = "openai-curated-remote",
        )
        assertTrue(remote.toString().contains(""""remoteMarketplaceName":"openai-curated-remote""""))
        assertFalse(remote.toString().contains("marketplacePath"))
    }

    @Test
    fun `install requires exactly one marketplace selector`() {
        val error = runCatching {
            app.opencodex.codex.CustomizeProtocol.pluginInstallParams(pluginName = "x")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `install rejects a relative marketplace path`() {
        val error = runCatching {
            app.opencodex.codex.CustomizeProtocol.pluginInstallParams(
                pluginName = "x", marketplacePath = "plugins/marketplace.json",
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `install attempt id is forwarded when present`() {
        val params = app.opencodex.codex.CustomizeProtocol.pluginInstallParams(
            pluginName = "x",
            remoteMarketplaceName = "remote",
            installAttemptId = "attempt-1",
        )
        assertTrue(params.toString().contains(""""installAttemptId":"attempt-1""""))
    }

    @Test
    fun `uninstall validates local plugin ids`() {
        assertEquals(
            """{"pluginId":"docs@openai-curated"}""",
            app.opencodex.codex.CustomizeProtocol.pluginUninstallParams("docs@openai-curated").toString(),
        )
        val error = runCatching {
            app.opencodex.codex.CustomizeProtocol.pluginUninstallParams("docs@")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `uninstall accepts a remote plugin id`() {
        val params = app.opencodex.codex.CustomizeProtocol.pluginUninstallParams("remote_plugin_9f3")
        assertEquals("""{"pluginId":"remote_plugin_9f3"}""", params.toString())
    }

    @Test
    fun `extra roots require absolute paths`() {
        val error = runCatching {
            app.opencodex.codex.CustomizeProtocol.skillsExtraRootsParams(listOf("relative/dir"))
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertEquals(
            """{"extraRoots":["/opt/skills"]}""",
            app.opencodex.codex.CustomizeProtocol.skillsExtraRootsParams(listOf("/opt/skills")).toString(),
        )
    }

    @Test
    fun `read file requires an absolute path`() {
        assertNull(
            runCatching { app.opencodex.codex.CustomizeProtocol.readFileParams("SKILL.md") }.exceptionOrNull()
                ?.let { null },
        )
        val error = runCatching {
            app.opencodex.codex.CustomizeProtocol.readFileParams("SKILL.md")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `remote skill read requires all three fields`() {
        val error = runCatching {
            app.opencodex.codex.CustomizeProtocol.remoteSkillReadParams("m", "p", " ")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }
}