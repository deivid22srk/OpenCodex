package app.opencodex.features

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureModelsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `model list response from 0 172 is parsed with efforts`() {
        val element = json.parseToJsonElement(
            """{"data":[{"id":"gpt-6.2-sol","displayName":"GPT-6.2-Sol","hidden":false,"isDefault":true,"defaultReasoningEffort":"low","supportedReasoningEfforts":[{"reasoningEffort":"low","description":"fast"},{"reasoningEffort":"high","description":"deep"}],"futureField":1}],"nextCursor":null}""",
        )
        val models = parseModels(element)!!
        assertEquals(1, models.size)
        assertEquals("gpt-6.2-sol", models[0].id)
        assertEquals("GPT-6.2-Sol", models[0].displayName)
        assertEquals(listOf("low", "high"), models[0].efforts)
        assertEquals("low", models[0].defaultEffort)
        assertTrue(models[0].isDefault)
        assertNull(parseModels(JsonNull))
    }

    @Test
    fun `config read exposes model approval and sandbox`() {
        val element = json.parseToJsonElement(
            """{"config":{"model":"gpt-5-codex","model_reasoning_effort":"high","approval_policy":"on-request","sandbox_mode":"danger-full-access","future":true},"origins":{}}""",
        )
        val config = parseConfig(element)!!
        assertEquals("gpt-5-codex", config.model)
        assertEquals("high", config.effort)
        assertEquals("on-request", config.approvalPolicy)
        assertEquals("danger-full-access", config.sandboxMode)
        assertNull(parseConfig(JsonNull))
    }

    @Test
    fun `rate limits read the backward compatible primary bucket`() {
        val element = json.parseToJsonElement(
            """{"rateLimits":{"limitId":"codex","primary":{"usedPercent":25,"windowDurationMins":15,"resetsAt":1730947200},"secondary":null},"rateLimitsByLimitId":{"codex":{"primary":{"usedPercent":25}}}}""",
        )
        val usage = parseRateLimits(element)!!
        assertEquals(25, usage.usedPercent)
        assertEquals(15L, usage.windowMinutes)
        assertEquals(1730947200L, usage.resetsAt)
    }

    @Test
    fun `fuzzy search and thread list are parsed from real wire shapes`() {
        val files = parseFuzzy(
            json.parseToJsonElement(
                """{"files":[{"root":"/root/workspace","path":"README.md","file_name":"README.md","match_type":"file","score":65645,"indices":[0,1]}]}""",
            ),
        )!!
        assertEquals("README.md", files[0].path)
        assertEquals(65645, files[0].score)

        val threads = parseThreads(
            json.parseToJsonElement("""{"data":[{"id":"thr_1","name":"Bug bash","preview":"fix tests"}],"nextCursor":null}"""),
        )!!
        assertEquals("thr_1", threads[0].id)
        assertEquals("Bug bash", threads[0].name)
    }

    @Test
    fun `diffs are collected from stored turns with wrapped or raw items`() {
        val element = json.parseToJsonElement(
            """{"data":[{"items":[{"item":{"type":"fileChange","fileChange":{"changes":[{"path":"a.kt","diff":"@@ -1 +1 @@\n-old\n+new"}]}}},{"type":"text","text":"ok"}]}]}""",
        )
        val diffs = parseDiffs(element)!!
        assertEquals(1, diffs.size)
        assertEquals("a.kt", diffs[0].path)
        assertTrue(diffs[0].patch.contains("+new"))
        assertEquals(emptyList<DiffEntry>(), parseDiffs(json.parseToJsonElement("""{"data":[]}""")))
    }

    @Test
    fun `empty json rpc error result is detected`() {
        assertTrue(isEmptyResult(JsonNull))
        assertTrue(isEmptyResult(null))
        assertEquals("thr_9", parseThreadId(json.parseToJsonElement("""{"thread":{"id":"thr_9"}}""")))
    }
}
