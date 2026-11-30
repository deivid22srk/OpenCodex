package app.opencodex.github

/**
 * Wire/domain models for GitHub authentication and the REST API used by the
 * agent. Kept free of Android types so the parsers below are unit-testable on
 * the JVM (see `app/src/test/kotlin/app/opencodex/github/`).
 */

/** Result of `GET https://api.github.com/user`. */
data class GitHubAccount(
    val login: String,
    val id: Long = 0L,
    val name: String? = null,
    val avatarUrl: String? = null,
    /** OAuth scopes granted to the token (`X-OAuth-Scopes` / token response `scope`). */
    val scopes: List<String> = emptyList(),
) {
    /** Stable display line: `login · repo,workflow` (no secrets involved). */
    val display: String
        get() = if (scopes.isEmpty()) login else "$login · ${scopes.joinToString(",")}"
}

/** Minimal repository shape used by [GitHubClient.createRepo] / [GitHubClient.listRepos]. */
data class GitHubRepo(
    val id: Long = 0L,
    val name: String,
    val fullName: String,
    val private: Boolean = false,
    val htmlUrl: String = "",
    val cloneUrl: String? = null,
    val defaultBranch: String? = null,
    val description: String? = null,
)

/**
 * `POST https://github.com/login/device/code` response
 * (see docs/github/AUTH.md for the source link).
 */
data class GitHubDeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresInSeconds: Int,
    val intervalSeconds: Int,
)

/** Successful token exchange (`access_token`), optionally with refresh data. */
data class GitHubToken(
    val accessToken: String,
    val tokenType: String? = null,
    val scope: String? = null,
    val refreshToken: String? = null,
    val expiresInSeconds: Long? = null,
) {
    val scopes: List<String>
        get() = scope.orEmpty().split(',', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}

/**
 * Stable error identifiers for the UI. The UI resolves each one to an
 * `oc_github_error_*` string resource; no user-facing text lives here.
 */
enum class GitHubFlowError {
    MISSING_CLIENT_ID,
    DEVICE_FLOW_DISABLED,
    ACCESS_DENIED,
    EXPIRED_TOKEN,
    INVALID_CLIENT,
    INVALID_DEVICE_CODE,
    UNSUPPORTED_GRANT,
    RATE_LIMITED,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    VALIDATION,
    NETWORK,
    SERVER,
    INVALID_TOKEN,
    UNKNOWN,
}

/** State machine of the GitHub device flow, exposed to the UI. */
sealed interface GitHubFlowState {
    data object Idle : GitHubFlowState

    /** Waiting for the user to enter [userCode] at [verificationUri]. */
    data class Waiting(
        val userCode: String,
        val verificationUri: String,
        val expiresAtMs: Long,
        val intervalSeconds: Int,
    ) : GitHubFlowState

    data class Success(val account: GitHubAccount) : GitHubFlowState

    data class Failed(val error: GitHubFlowError, val detail: String? = null) : GitHubFlowState
}

/**
 * Exception for GitHub API/OAuth failures. [error] is the raw machine code
 * (`authorization_pending`, `bad_credentials`, ...) and never contains a token.
 */
class GitHubException(
    val error: GitHubFlowError,
    val raw: String? = null,
    val httpStatus: Int? = null,
    message: String? = null,
    cause: Throwable? = null,
) : Exception(message ?: raw ?: error.name, cause)

/** OAuth-specific failure: the JSON body carried `error`/`error_description`. */
class GitHubOAuthException(
    val error: String,
    val description: String? = null,
    val httpStatus: Int? = null,
) : Exception(description ?: error)