package app.opencodex.github

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Polling math: `interval`, `slow_down` (+5s each) and expiry, per RFC 8628
 * §3.5 and GitHub's device-flow rate-limit rules.
 */
class GitHubPollingPolicyTest {

    @Test
    fun `first poll never fires instantly`() {
        assertEquals(5L, GitHubPollingPolicy.nextDelaySeconds(intervalSeconds = 5, pollCount = 0, slowDown = 0))
        assertEquals(5L, GitHubPollingPolicy.nextDelaySeconds(intervalSeconds = 1, pollCount = 0, slowDown = 0))
    }

    @Test
    fun `subsequent polls honour the interval`() {
        assertEquals(5L, GitHubPollingPolicy.nextDelaySeconds(5, pollCount = 1, slowDown = 0))
        assertEquals(10L, GitHubPollingPolicy.nextDelaySeconds(10, pollCount = 3, slowDown = 0))
    }

    @Test
    fun `slow down adds five seconds per occurrence`() {
        assertEquals(10L, GitHubPollingPolicy.nextDelaySeconds(5, pollCount = 1, slowDown = 1))
        assertEquals(15L, GitHubPollingPolicy.nextDelaySeconds(5, pollCount = 1, slowDown = 2))
    }

    @Test
    fun `interval is coerced to at least one second`() {
        // interval is coerceAtLeast(1) for later polls; the first poll floors at 5s.
        assertEquals(1L, GitHubPollingPolicy.nextDelaySeconds(0, pollCount = 1, slowDown = 0))
        assertEquals(1L, GitHubPollingPolicy.nextDelaySeconds(-5, pollCount = 1, slowDown = 0))
        assertEquals(5L, GitHubPollingPolicy.nextDelaySeconds(0, pollCount = 0, slowDown = 0))
    }

    @Test
    fun `expiry compares elapsed against expires_in`() {
        val start = 1_000_000L
        assertFalse(GitHubPollingPolicy.isExpired(start, 900, start + 899_000L))
        assertTrue(GitHubPollingPolicy.isExpired(start, 900, start + 900_000L))
        assertTrue(GitHubPollingPolicy.isExpired(start, 0, start))
    }

    @Test
    fun `classifies every documented device flow error`() {
        assertEquals(GitHubFlowError.ACCESS_DENIED, GitHubPollingPolicy.classify("access_denied"))
        assertEquals(GitHubFlowError.EXPIRED_TOKEN, GitHubPollingPolicy.classify("expired_token"))
        assertEquals(GitHubFlowError.EXPIRED_TOKEN, GitHubPollingPolicy.classify("token_expired"))
        assertEquals(GitHubFlowError.INVALID_CLIENT, GitHubPollingPolicy.classify("incorrect_client_credentials"))
        assertEquals(GitHubFlowError.INVALID_DEVICE_CODE, GitHubPollingPolicy.classify("incorrect_device_code"))
        assertEquals(GitHubFlowError.UNSUPPORTED_GRANT, GitHubPollingPolicy.classify("unsupported_grant_type"))
        assertEquals(GitHubFlowError.DEVICE_FLOW_DISABLED, GitHubPollingPolicy.classify("device_flow_disabled"))
        assertEquals(GitHubFlowError.RATE_LIMITED, GitHubPollingPolicy.classify("rate_limited"))
        assertEquals(GitHubFlowError.UNKNOWN, GitHubPollingPolicy.classify(null))
        assertEquals(GitHubFlowError.UNKNOWN, GitHubPollingPolicy.classify("authorization_pending"))
        assertEquals(GitHubFlowError.UNKNOWN, GitHubPollingPolicy.classify("slow_down"))
    }

    @Test
    fun `only pending and slow down are non-terminal`() {
        assertFalse(GitHubPollingPolicy.isTerminal("authorization_pending"))
        assertFalse(GitHubPollingPolicy.isTerminal("slow_down"))
        assertTrue(GitHubPollingPolicy.isTerminal("access_denied"))
        assertTrue(GitHubPollingPolicy.isTerminal("expired_token"))
        assertTrue(GitHubPollingPolicy.isTerminal(null))
    }
}