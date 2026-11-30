package app.opencodex.github

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Response-shape tests for `GET /user`, `/user/repos` and repo creation.
 * These exercise [GitHubHttp]'s pure parsing without any network.
 */
class GitHubHttpParsingTest {

    @Test
    fun `parses authenticated user with scopes header`() {
        val body = """
            {"login":"octocat","id":1,"name":"The Octocat",
             "avatar_url":"https://avatars.githubusercontent.com/u/1?v=4",
             "email":"octocat@example.com","private_gists":7}
        """.trimIndent()
        val obj = JsonParserHarness.parseObject(body)
        val account = GitHubHttp.parseAccount(obj, "repo, read:org,workflow")
        assertEquals("octocat", account.login)
        assertEquals(1L, account.id)
        assertEquals("The Octocat", account.name)
        assertEquals(listOf("repo", "read:org", "workflow"), account.scopes)
        // Email/private fields must not be captured.
        assertFalse(account.display.contains("@"))
    }

    @Test
    fun `missing login raises invalid token`() {
        val obj = JsonParserHarness.parseObject("""{"message":"Bad credentials"}""")
        try {
            GitHubHttp.parseAccount(obj, null)
            error("expected GitHubException")
        } catch (e: GitHubException) {
            assertEquals(GitHubFlowError.INVALID_TOKEN, e.error)
        }
    }

    @Test
    fun `parses repository list`() {
        val body = """
            [{"id":10,"name":"demo","full_name":"octo/demo","private":true,
              "html_url":"https://github.com/octo/demo",
              "clone_url":"https://github.com/octo/demo.git",
              "default_branch":"main","description":"x"},
             {"id":11,"name":"pub","full_name":"octo/pub","private":false}]
        """.trimIndent()
        val array = JsonParserHarness.parseArray(body)
        val repos = GitHubHttp.parseRepoList(array)
        assertEquals(2, repos.size)
        assertEquals("octo/demo", repos[0].fullName)
        assertTrue(repos[0].private)
        assertEquals("https://github.com/octo/demo.git", repos[0].cloneUrl)
        assertFalse(repos[1].private)
    }

    @Test
    fun `classifies http status codes`() {
        assertEquals(GitHubFlowError.UNAUTHORIZED, classifyHttp(401))
        assertEquals(GitHubFlowError.FORBIDDEN, classifyHttp(403))
        assertEquals(GitHubFlowError.NOT_FOUND, classifyHttp(404))
        assertEquals(GitHubFlowError.VALIDATION, classifyHttp(422))
        assertEquals(GitHubFlowError.RATE_LIMITED, classifyHttp(429))
        assertEquals(GitHubFlowError.SERVER, classifyHttp(503))
        assertEquals(GitHubFlowError.UNKNOWN, classifyHttp(418))
    }
}

/** Small helper to reuse the production JSON instance in tests. */
internal object JsonParserHarness {
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    fun parseObject(body: String): kotlinx.serialization.json.JsonObject =
        json.parseToJsonElement(body) as kotlinx.serialization.json.JsonObject

    fun parseArray(body: String): kotlinx.serialization.json.JsonArray =
        json.parseToJsonElement(body) as kotlinx.serialization.json.JsonArray
}