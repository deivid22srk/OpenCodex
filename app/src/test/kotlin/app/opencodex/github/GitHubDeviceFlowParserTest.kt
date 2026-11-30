package app.opencodex.github

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Pure JVM tests for the device-flow wire parsers. No network, no Android.
 * Cases mirror the response shapes documented at
 * https://docs.github.com/en/apps/oauth-apps/building-oauth-apps/authorizing-oauth-apps
 */
class GitHubDeviceFlowParserTest {

    @Test
    fun `parses form encoded device code`() {
        val body = "device_code=3584d83530557fdd1f46af8289938c8ef79f9dc5" +
            "&expires_in=900&interval=5&user_code=WDJB-MJHT" +
            "&verification_uri=https%3A%2F%2Fgithub.com%2Flogin%2Fdevice"
        val parsed = GitHubDeviceFlowParser.parseDeviceCode(body)!!
        assertEquals("3584d83530557fdd1f46af8289938c8ef79f9dc5", parsed.deviceCode)
        assertEquals("WDJB-MJHT", parsed.userCode)
        assertEquals("https://github.com/login/device", parsed.verificationUri)
        assertEquals(900, parsed.expiresInSeconds)
        assertEquals(5, parsed.intervalSeconds)
    }

    @Test
    fun `parses json device code`() {
        val body = """
            {"device_code":"abc","user_code":"ABCD-1234",
             "verification_uri":"https://github.com/login/device",
             "expires_in":900,"interval":5}
        """.trimIndent()
        val parsed = GitHubDeviceFlowParser.parseDeviceCode(body)!!
        assertEquals("abc", parsed.deviceCode)
        assertEquals("ABCD-1234", parsed.userCode)
        assertEquals(5, parsed.intervalSeconds)
    }

    @Test
    fun `defaults interval and expiry when omitted`() {
        val body = "device_code=d&user_code=U&verification_uri=https%3A%2F%2Fgithub.com%2Flogin%2Fdevice"
        val parsed = GitHubDeviceFlowParser.parseDeviceCode(body)!!
        assertEquals(900, parsed.expiresInSeconds)
        assertEquals(5, parsed.intervalSeconds)
    }

    @Test
    fun `rejects device code without required fields`() {
        assertNull(GitHubDeviceFlowParser.parseDeviceCode("expires_in=900&interval=5"))
        assertNull(GitHubDeviceFlowParser.parseDeviceCode(""))
    }

    @Test
    fun `parses access token form response`() {
        val body = "access_token=gho_example&scope=repo%2Cgist&token_type=bearer"
        val token = GitHubDeviceFlowParser.parseTokenResponse(body)
        assertEquals("gho_example", token.accessToken)
        assertEquals("bearer", token.tokenType)
        assertEquals(listOf("repo", "gist"), token.scopes)
    }

    @Test
    fun `parses access token json response with refresh`() {
        val body = """
            {"access_token":"ghu_x","token_type":"bearer","scope":"repo,workflow",
             "refresh_token":"ghr_y","expires_in":28800}
        """.trimIndent()
        val token = GitHubDeviceFlowParser.parseTokenResponse(body)
        assertEquals("ghu_x", token.accessToken)
        assertEquals("ghr_y", token.refreshToken)
        assertEquals(28800L, token.expiresInSeconds)
        assertEquals(listOf("repo", "workflow"), token.scopes)
    }

    @Test
    fun `pending error is surfaced as oauth exception`() {
        val body = "error=authorization_pending&error_description=Waiting+for+authorization"
        try {
            GitHubDeviceFlowParser.parseTokenResponse(body)
            fail("expected GitHubOAuthException")
        } catch (e: GitHubOAuthException) {
            assertEquals("authorization_pending", e.error)
            assertEquals("Waiting for authorization", e.description)
        }
    }

    @Test
    fun `slow down and expired token errors are parsed`() {
        val slow = catchOAuth("error=slow_down")
        assertEquals("slow_down", slow.error)

        val expired = catchOAuth("""{"error":"expired_token","error_description":"code expired"}""")
        assertEquals("expired_token", expired.error)
        assertEquals("code expired", expired.description)
    }

    @Test
    fun `missing access token and error is invalid response`() {
        val e = catchOAuth("scope=repo")
        assertEquals("invalid_response", e.error)
    }

    @Test
    fun `xml response is not parsed as fields`() {
        assertTrue(GitHubDeviceFlowParser.parseFields("<OAuth><access_token>x</access_token></OAuth>").isEmpty())
    }

    @Test
    fun `parse fields decodes plus and percent`() {
        val map = GitHubDeviceFlowParser.parseFields("error_description=a+b%20c")
        assertEquals("a b c", map["error_description"])
    }

    private fun catchOAuth(body: String): GitHubOAuthException = try {
        GitHubDeviceFlowParser.parseTokenResponse(body)
        fail("expected GitHubOAuthException")
        error("unreachable")
    } catch (e: GitHubOAuthException) {
        e
    }
}