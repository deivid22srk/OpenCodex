package app.opencodex.customize

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parsing of `plugin/list`, `plugin/installed`, `plugin/search` and `plugin/install`. */
class PluginParsingTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun element(raw: String): JsonElement = json.parseToJsonElement(raw)

    private val pluginListSample = """
        {
          "marketplaces": [
            {
              "name": "openai-curated",
              "path": "/root/.codex/marketplaces/openai/.agents/plugins/marketplace.json",
              "interface": { "displayName": "Official" },
              "plugins": [
                {
                  "id": "pdf@openai-curated",
                  "remotePluginId": null,
                  "version": null,
                  "localVersion": "1.2.0",
                  "name": "pdf",
                  "source": { "type": "local", "path": "/root/.codex/marketplaces/openai/plugins/pdf" },
                  "installed": true,
                  "enabled": true,
                  "installPolicy": "AVAILABLE",
                  "installPolicySource": null,
                  "authPolicy": "ON_INSTALL",
                  "availability": "AVAILABLE",
                  "interface": {
                    "displayName": "PDF Toolkit",
                    "shortDescription": "Read and edit PDFs.",
                    "longDescription": null,
                    "developerName": "OpenAI",
                    "category": "productivity",
                    "capabilities": ["read", "write"],
                    "websiteUrl": null,
                    "defaultPrompt": ["Summarize this PDF"],
                    "brandColor": null,
                    "screenshots": [],
                    "screenshotUrls": []
                  },
                  "keywords": ["pdf", "document"],
                  "shareContext": null,
                  "mustShowInstallationInterstitial": null,
                  "disabledReason": null,
                  "eligiblePlanTypes": null
                },
                {
                  "id": "slides@openai-curated",
                  "name": "slides",
                  "remotePluginId": null,
                  "version": null,
                  "localVersion": null,
                  "source": { "type": "git", "url": "https://example.com/slides.git", "path": null,
                              "refName": null, "sha": null },
                  "installed": false,
                  "enabled": false,
                  "installPolicy": "NOT_AVAILABLE",
                  "installPolicySource": null,
                  "authPolicy": "ON_USE",
                  "availability": "DISABLED_BY_ADMIN",
                  "interface": null,
                  "keywords": [],
                  "shareContext": null,
                  "mustShowInstallationInterstitial": null,
                  "disabledReason": "disabled_by_admin",
                  "eligiblePlanTypes": null
                }
              ]
            },
            {
              "name": "openai-global",
              "path": null,
              "interface": null,
              "plugins": [
                {
                  "id": "pdf-global",
                  "remotePluginId": "remote_pdf_123",
                  "version": "2.0.0",
                  "localVersion": null,
                  "name": "pdf",
                  "source": { "type": "remote" },
                  "installed": false,
                  "enabled": false,
                  "installPolicy": "AVAILABLE",
                  "installPolicySource": null,
                  "authPolicy": "ON_INSTALL",
                  "availability": "ENABLED",
                  "interface": { "displayName": "PDF (remote)", "shortDescription": null,
                                 "longDescription": null, "developerName": null, "category": null,
                                 "capabilities": [], "websiteUrl": null, "defaultPrompt": null,
                                 "brandColor": null, "screenshots": [], "screenshotUrls": [] },
                  "keywords": ["pdf"],
                  "shareContext": null,
                  "mustShowInstallationInterstitial": null,
                  "disabledReason": null,
                  "eligiblePlanTypes": null
                }
              ]
            }
          ],
          "marketplaceLoadErrors": [
            { "marketplacePath": "/root/workspace/.agents/plugins/marketplace.json",
              "message": "invalid marketplace file" }
          ],
          "featuredPluginIds": ["pdf@openai-curated"]
        }
    """.trimIndent()

    @Test
    fun `parses local and remote marketplaces`() {
        val list = CustomizeParsers.parsePluginList(element(pluginListSample))
        assertNotNull(list)
        assertEquals(3, list!!.plugins.size)
        assertEquals(1, list.loadErrors.size)
        assertEquals(listOf("pdf@openai-curated"), list.featuredPluginIds)

        val pdf = list.plugins.first()
        assertEquals("pdf@openai-curated", pdf.id)
        assertEquals("PDF Toolkit", pdf.displayName)
        assertTrue(pdf.installed)
        assertTrue(pdf.enabled)
        assertEquals(PluginSource.LOCAL, pdf.source)
        assertEquals("openai-curated", pdf.marketplaceName)
        assertEquals("/root/.codex/marketplaces/openai/.agents/plugins/marketplace.json", pdf.marketplacePath)
        assertFalse(pdf.isRemote)
        assertEquals(listOf("read", "write"), pdf.interfaceInfo!!.capabilities)
        assertFalse(pdf.canInstall)
    }

    @Test
    fun `marks disabled-by-admin plugins as not installable`() {
        val slides = CustomizeParsers.parsePluginList(element(pluginListSample))!!.plugins[1]
        assertEquals("NOT_AVAILABLE", slides.installPolicy)
        assertEquals("DISABLED_BY_ADMIN", slides.availability)
        assertEquals(PluginSource.GIT, slides.source)
        assertFalse(slides.canInstall)
    }

    @Test
    fun `remote plugin without path is flagged as remote and uses remote identity`() {
        val remote = CustomizeParsers.parsePluginList(element(pluginListSample))!!.plugins[2]
        assertTrue(remote.isRemote)
        assertEquals("ENABLED", remote.availability)
        assertEquals("remote_pdf_123", remote.identity)
        assertEquals(PluginSource.REMOTE, remote.source)
        assertTrue(remote.canInstall)
    }

    @Test
    fun `installed payload parses through the same reader`() {
        val installedPayload = """
            { "marketplaces": [ { "name": "m", "path": "/m/plugins/marketplace.json",
              "plugins": [ { "id": "a@m", "name": "a", "installed": true, "enabled": true,
                "source": { "type": "local", "path": "/m/a" }, "installPolicy": "AVAILABLE",
                "authPolicy": "ON_USE", "availability": "AVAILABLE", "keywords": [] } ] } ],
              "marketplaceLoadErrors": [] }
        """.trimIndent()
        val list = CustomizeParsers.parsePluginList(element(installedPayload))!!
        assertEquals(1, list.plugins.size)
        assertTrue(list.plugins.single().installed)
    }

    @Test
    fun `search page with cursor`() {
        val raw = """
            { "data": [
                { "plugin": { "id": "pdf@openai-curated", "name": "pdf", "installed": false,
                    "enabled": false, "source": { "type": "local", "path": "/p" },
                    "installPolicy": "AVAILABLE", "authPolicy": "ON_USE",
                    "availability": "AVAILABLE", "keywords": ["pdf"] },
                  "marketplaceName": "openai-curated",
                  "marketplacePath": "/m/plugins/marketplace.json" }
              ],
              "nextCursor": "page-2" }
        """.trimIndent()
        val page = CustomizeParsers.parsePluginSearch(element(raw))
        assertNotNull(page)
        assertEquals(1, page!!.data.size)
        assertTrue(page.hasMore)
        assertEquals("page-2", page.nextCursor)
        assertEquals("pdf", page.data[0].plugin.name)
        assertEquals("openai-curated", page.data[0].marketplaceName)
    }

    @Test
    fun `search page without cursor signals the end`() {
        val page = CustomizeParsers.parsePluginSearch(element("""{"data":[],"nextCursor":null}"""))
        assertNotNull(page)
        assertTrue(page!!.data.isEmpty())
        assertFalse(page.hasMore)
    }

    @Test
    fun `search response missing data is invalid`() {
        assertNull(CustomizeParsers.parsePluginSearch(element("""{"nextCursor":"x"}""")))
        assertNull(CustomizeParsers.parsePluginSearch(null))
    }

    @Test
    fun `install response exposes auth policy and apps needing auth`() {
        val raw = """
            { "authPolicy": "ON_INSTALL",
              "appsNeedingAuth": [
                { "id": "gdrive", "name": "Google Drive", "description": "Files", "installUrl": null,
                  "category": "storage" }
              ] }
        """.trimIndent()
        val result = CustomizeParsers.parsePluginInstall(element(raw))
        assertNotNull(result)
        assertEquals("ON_INSTALL", result!!.authPolicy)
        assertEquals(1, result.appsNeedingAuth.size)
        assertEquals("gdrive", result.appsNeedingAuth[0].id)
        assertEquals("Google Drive", result.appsNeedingAuth[0].name)
    }

    @Test
    fun `install response with no apps`() {
        val result = CustomizeParsers.parsePluginInstall(
            element("""{"authPolicy":"ON_USE","appsNeedingAuth":[]}"""),
        )!!
        assertEquals("ON_USE", result.authPolicy)
        assertTrue(result.appsNeedingAuth.isEmpty())
    }

    @Test
    fun `plugin detail includes skills hooks and mcp servers`() {
        val raw = """
            { "plugin": {
                "marketplaceName": "openai-curated",
                "marketplacePath": "/m/plugins/marketplace.json",
                "summary": { "id": "pdf@openai-curated", "name": "pdf", "installed": true,
                  "enabled": true, "source": { "type": "local", "path": "/m/pdf" },
                  "installPolicy": "AVAILABLE", "authPolicy": "ON_USE",
                  "availability": "AVAILABLE", "keywords": [] },
                "description": "Read and edit PDFs.",
                "skills": [ { "name": "pdf-reader", "description": "Read a PDF.",
                              "shortDescription": "Read", "path": "/m/pdf/skills/pdf-reader",
                              "enabled": true } ],
                "hooks": [ { "key": "pdf-pre", "eventName": "preToolUse" } ],
                "mcpServers": ["pdf-tools"],
                "apps": [], "appTemplates": [], "shareUrl": null,
                "onboardingSkill": null, "scheduledTasks": null } }
        """.trimIndent()
        val detail = CustomizeParsers.parsePluginDetail(element(raw))
        assertNotNull(detail)
        assertEquals("pdf@openai-curated", detail!!.plugin.id)
        assertEquals("Read and edit PDFs.", detail.description)
        assertEquals("pdf-reader", detail.skills.single().name)
        assertEquals("preToolUse", detail.hooks.single().eventName)
        assertEquals(listOf("pdf-tools"), detail.mcpServers)
    }

    @Test
    fun `sorting puts installed plugins first`() {
        val list = CustomizeParsers.parsePluginList(element(pluginListSample))!!
        val sorted = CustomizeFilter.sortPlugins(list.plugins)
        assertTrue(sorted.first().installed)
    }
}