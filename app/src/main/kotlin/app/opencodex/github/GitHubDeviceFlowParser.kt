package app.opencodex.github

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * Pure parsing of GitHub OAuth device-flow bodies.
 *
 * GitHub answers `application/x-www-form-urlencoded` by default and
 * `application/json` when the request carries `Accept: application/json`.
 * Both shapes are supported here so the parsers stay unit-testable without
 * network access. No token is ever logged by these functions.
 */
object GitHubDeviceFlowParser {

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Parses `POST /login/device/code`. Returns `null` when a required field
     * (`device_code`, `user_code`, `verification_uri`) is missing.
     */
    fun parseDeviceCode(body: String): GitHubDeviceCode? {
        val map = parseFields(body)
        val deviceCode = map["device_code"].orEmpty()
        val userCode = map["user_code"].orEmpty()
        val verificationUri = map["verification_uri"].orEmpty()
        if (deviceCode.isBlank() || userCode.isBlank() || verificationUri.isBlank()) return null
        return GitHubDeviceCode(
            deviceCode = deviceCode,
            userCode = userCode,
            verificationUri = verificationUri,
            expiresInSeconds = map["expires_in"]?.toIntOrNull()?.takeIf { it > 0 } ?: DEFAULT_EXPIRES_IN,
            intervalSeconds = map["interval"]?.toIntOrNull()?.takeIf { it > 0 } ?: DEFAULT_INTERVAL,
        )
    }

    /**
     * Parses the polling answer of `POST /login/oauth/access_token`.
     *
     * Returns a [GitHubToken] when `access_token` is present; otherwise throws
     * [GitHubOAuthException] carrying the raw `error` code (e.g.
     * `authorization_pending`, `slow_down`, `expired_token`, `access_denied`)
     * so callers can decide whether to keep polling.
     */
    fun parseTokenResponse(body: String): GitHubToken {
        val map = parseFields(body)
        val token = map["access_token"]
        if (!token.isNullOrBlank()) {
            return GitHubToken(
                accessToken = token,
                tokenType = map["token_type"]?.takeIf { it.isNotBlank() },
                scope = map["scope"]?.takeIf { it.isNotBlank() },
                refreshToken = map["refresh_token"]?.takeIf { it.isNotBlank() },
                expiresInSeconds = map["expires_in"]?.toLongOrNull(),
            )
        }
        val error = map["error"]?.takeIf { it.isNotBlank() }
            ?: throw GitHubOAuthException("invalid_response", "missing access_token and error")
        throw GitHubOAuthException(
            error = error,
            description = map["error_description"]?.takeIf { it.isNotBlank() },
        )
    }

    /**
     * Flattens a JSON object or an `a=b&c=d` form body into a string map.
     * Values are decoded (`%xx` + `+` for forms) but the raw token is only
     * ever returned to the caller — nothing is logged.
     */
    fun parseFields(body: String): Map<String, String> {
        val trimmed = body.trim()
        if (trimmed.startsWith("{")) return parseJson(trimmed)
        if (trimmed.startsWith("<")) return emptyMap() // XML response: unsupported on purpose
        val out = LinkedHashMap<String, String>()
        if (trimmed.isEmpty()) return out
        for (pair in trimmed.split('&')) {
            if (pair.isBlank()) continue
            val index = pair.indexOf('=')
            val rawKey = if (index >= 0) pair.substring(0, index) else pair
            val rawValue = if (index >= 0) pair.substring(index + 1) else ""
            out[decode(rawKey)] = decode(rawValue)
        }
        return out
    }

    private fun parseJson(body: String): Map<String, String> {
        val obj = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: return emptyMap()
        val out = LinkedHashMap<String, String>()
        for ((key, value) in obj) {
            val primitive = (value as? JsonPrimitive) ?: continue
            // Numbers/booleans are normalised to their string form for a
            // uniform map (a JSON string keeps its unquoted content too).
            out[key] = primitive.content
        }
        return out
    }

    private fun decode(value: String): String {
        if ('%' !in value && '+' !in value) return value
        return try {
            java.net.URLDecoder.decode(value, "UTF-8")
        } catch (e: Exception) {
            value
        }
    }

    private const val DEFAULT_EXPIRES_IN = 900
    private const val DEFAULT_INTERVAL = 5
}

/**
 * Polling policy for the device flow. Pure math so the interval/slow_down/
 * expiry rules are provable without a clock or a network.
 *
 * Sources: RFC 8628 §3.5 and GitHub's device-flow docs. GitHub adds 5s to the
 * interval on every `slow_down`; the device code expires after `expires_in`
 * (900s by default).
 */
object GitHubPollingPolicy {

    const val SLOW_DOWN_INCREMENT_SECONDS = 5
    /** Minimum wait before the FIRST poll, so it never fires instantly (RFC 8628 §3.5). */
    private const val FIRST_POLL_MIN_SECONDS = 5L

    /**
     * Delay before the next poll.
     *
     * @param intervalSeconds interval advertised by the server.
     * @param pollCount how many polls already happened (0 = none).
     * @param slowDown how many `slow_down` responses were received so far.
     */
    fun nextDelaySeconds(intervalSeconds: Int, pollCount: Int, slowDown: Int): Long {
        val base = intervalSeconds.coerceAtLeast(1).toLong() +
            slowDown.coerceAtLeast(0) * SLOW_DOWN_INCREMENT_SECONDS
        // The very first request should not fire instantly; GitHub expects the
        // device to give the user a moment to type the code.
        return if (pollCount <= 0) maxOf(base, FIRST_POLL_MIN_SECONDS) else base
    }

    /** `true` once the device code lifetime (`expires_in` from the device-code step) elapsed. */
    fun isExpired(startedAtMs: Long, expiresInSeconds: Int, nowMs: Long): Boolean {
        if (expiresInSeconds <= 0) return true
        return nowMs - startedAtMs >= expiresInSeconds * 1000L
    }

    /** Maps a raw OAuth `error` code to a stable UI error identifier. */
    fun classify(error: String?): GitHubFlowError = when (error?.trim()?.lowercase()) {
        "authorization_pending" -> GitHubFlowError.UNKNOWN // caller keeps polling
        null, "" -> GitHubFlowError.UNKNOWN
        "slow_down" -> GitHubFlowError.UNKNOWN // caller increases the interval
        "access_denied" -> GitHubFlowError.ACCESS_DENIED
        "expired_token", "token_expired" -> GitHubFlowError.EXPIRED_TOKEN
        "incorrect_client_credentials" -> GitHubFlowError.INVALID_CLIENT
        "incorrect_device_code" -> GitHubFlowError.INVALID_DEVICE_CODE
        "unsupported_grant_type" -> GitHubFlowError.UNSUPPORTED_GRANT
        "device_flow_disabled" -> GitHubFlowError.DEVICE_FLOW_DISABLED
        "bad_verification_code" -> GitHubFlowError.INVALID_DEVICE_CODE
        "rate_limited", "rate_limit_exceeded" -> GitHubFlowError.RATE_LIMITED
        else -> GitHubFlowError.UNKNOWN
    }

    /** Errors that mean the device code is dead and a new one must be requested. */
    fun isTerminal(error: String?): Boolean = when (error?.trim()?.lowercase()) {
        "authorization_pending", "slow_down" -> false
        else -> true
    }
}