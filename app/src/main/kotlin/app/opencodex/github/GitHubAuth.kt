package app.opencodex.github

import app.opencodex.data.Prefs
import app.opencodex.data.SecureStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File

/** How many `slow_down` answers to tolerate before aborting as rate limited. */
private const val MAX_SLOW_DOWNS = 10

/**
 * GitHub authentication for OpenCodex.
 *
 * Two supported paths:
 * 1. **Personal Access Token (recommended, no secret in the APK).** The user
 *    pastes a fine-grained/classic PAT; it is verified with `GET /user`.
 * 2. **OAuth device flow** for a public OAuth App whose `client_id` is
 *    configured. No `client_secret` is embedded: GitHub's device flow only
 *    requires the client ID. An optional proxy endpoint (which injects the
 *    secret server-side) can be configured for private apps.
 *
 * The token lives in [SecureStore] (Android Keystore AES-GCM) and is only ever
 * handed to the runtime through the child process environment.
 */
class GitHubAuth(
    private val secure: SecureStore,
    private val prefs: Prefs,
) {
    val isLoggedIn: Boolean
        get() = !secure.get(SecureStore.GITHUB_TOKEN).isNullOrBlank()

    /** The bare token, or null. Callers must NOT log the return value. */
    fun token(): String? = secure.get(SecureStore.GITHUB_TOKEN)?.takeIf { it.isNotBlank() }

    // ---------------------------------------------------------------- PAT path

    /**
     * Validates [pat] against `GET /user` and, on success, persists it.
     * Returns the authenticated account (login + scopes).
     */
    suspend fun loginWithToken(pat: String): Result<GitHubAccount> {
        val clean = pat.trim()
        if (clean.isEmpty()) {
            return Result.failure(GitHubException(GitHubFlowError.INVALID_TOKEN))
        }
        val account = GitHubClient(clean).whoAmI()
        return account.mapCatching { acc ->
            persist(clean, account = acc)
            acc
        }
    }

    /** Re-validates the stored token (used on startup / settings refresh). */
    suspend fun refreshStatus(): Result<GitHubAccount> {
        val current = token() ?: return Result.failure(GitHubException(GitHubFlowError.UNAUTHORIZED))
        return GitHubClient(current).whoAmI()
    }

    // -------------------------------------------------------- Device-flow path

    /**
     * Runs the official device flow until the user authorises, the code
     * expires, or the coroutine is cancelled.
     *
     * [onState] is invoked on a background dispatcher; callers marshal to the
     * main thread if needed. Polling honours the server `interval`, adds 5s on
     * every `slow_down`, and stops at `expires_in`.
     */
    suspend fun loginWithDeviceFlow(
        onState: (GitHubFlowState) -> Unit,
    ): Result<GitHubAccount> = withContext(Dispatchers.IO) {
        val config = GitHubDeviceConfig.load(prefs)
        val clientId = config.clientId
        if (clientId.isBlank()) {
            val state = GitHubFlowState.Failed(GitHubFlowError.MISSING_CLIENT_ID)
            onState(state)
            return@withContext Result.failure(GitHubException(GitHubFlowError.MISSING_CLIENT_ID))
        }

        val startedAt = System.currentTimeMillis()
        val device = try {
            val response = GitHubHttp.requestDeviceCode(clientId, config.scopes)
            if (response.status !in 200..299) {
                val error = parseFlowError(response.body, response.status)
                onState(error)
                return@withContext Result.failure(GitHubException(error.error, raw = error.detail))
            }
            GitHubDeviceFlowParser.parseDeviceCode(response.body)
                ?: run {
                    val state = GitHubFlowState.Failed(GitHubFlowError.UNKNOWN, "device/code sem campos")
                    onState(state)
                    return@withContext Result.failure(GitHubException(GitHubFlowError.UNKNOWN))
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GitHubException) {
            val state = GitHubFlowState.Failed(e.error, e.message)
            onState(state)
            return@withContext Result.failure(e)
        }

        val expiresAt = startedAt + device.expiresInSeconds * 1000L
        onState(
            GitHubFlowState.Waiting(
                userCode = device.userCode,
                verificationUri = device.verificationUri,
                expiresAtMs = expiresAt,
                intervalSeconds = device.intervalSeconds,
            ),
        )

        var polls = 0
        var slowDowns = 0
        val interval = device.intervalSeconds

        while (currentCoroutineContext().isActive) {
            // Wait first (never poll instantly), then check expiry.
            delay(GitHubPollingPolicy.nextDelaySeconds(interval, polls, slowDowns) * 1000L)
            if (GitHubPollingPolicy.isExpired(startedAt, device.expiresInSeconds, System.currentTimeMillis())) {
                val state = GitHubFlowState.Failed(GitHubFlowError.EXPIRED_TOKEN)
                onState(state)
                return@withContext Result.failure(GitHubException(GitHubFlowError.EXPIRED_TOKEN))
            }

            val response = try {
                GitHubHttp.pollAccessToken(
                    clientId = clientId,
                    deviceCode = device.deviceCode,
                    // The optional proxy injects client_secret server-side; for the
                    // official endpoint GitHub's device flow needs only client_id.
                    endpoint = config.tokenEndpoint,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: GitHubException) {
                // Transient network error: keep polling until expiry.
                polls++
                continue
            }
            polls++

            val token = try {
                GitHubDeviceFlowParser.parseTokenResponse(response.body)
            } catch (e: GitHubOAuthException) {
                when (e.error) {
                    "authorization_pending" -> continue
                    "slow_down" -> {
                        // RFC 8628 §3.5: every slow_down adds 5s to the interval
                        // (GitHubPollingPolicy accounts for the count). Bail out
                        // if the server keeps throttling instead of looping forever.
                        slowDowns++
                        if (slowDowns > MAX_SLOW_DOWNS) {
                            val state = GitHubFlowState.Failed(GitHubFlowError.RATE_LIMITED)
                            onState(state)
                            return@withContext Result.failure(GitHubException(GitHubFlowError.RATE_LIMITED))
                        }
                        continue
                    }

                    else -> {
                        val state = GitHubFlowState.Failed(
                            GitHubPollingPolicy.classify(e.error),
                            e.description ?: e.error,
                        )
                        onState(state)
                        return@withContext Result.failure(GitHubException(state.error, raw = e.error))
                    }
                }
            }

            // Success: verify identity before persisting (guards account swaps).
            val identityResult = GitHubClient(token.accessToken).whoAmI()
            val account = identityResult.getOrElse { e ->
                val state = GitHubFlowState.Failed(GitHubFlowError.INVALID_TOKEN, e.message)
                onState(state)
                return@withContext Result.failure(e)
            }
            persist(token.accessToken, token.refreshToken, account)
            val state = GitHubFlowState.Success(account)
            onState(state)
            return@withContext Result.success(account)
        }
        Result.failure(CancellationException("fluxo GitHub cancelado"))
    }

    private fun parseFlowError(body: String, status: Int): GitHubFlowState.Failed {
        val fields = runCatching { GitHubDeviceFlowParser.parseFields(body) }.getOrDefault(emptyMap())
        val code = fields["error"]
            ?: when (status) {
                401 -> "incorrect_client_credentials"
                403 -> "rate_limited"
                else -> null
            }
        return GitHubFlowState.Failed(
            GitHubPollingPolicy.classify(code),
            fields["error_description"] ?: code,
        )
    }

    private fun persist(accessToken: String, refreshToken: String? = null, account: GitHubAccount? = null) {
        secure.put(SecureStore.GITHUB_TOKEN, accessToken)
        if (refreshToken.isNullOrBlank()) {
            secure.remove(SecureStore.GITHUB_REFRESH_TOKEN)
        } else {
            secure.put(SecureStore.GITHUB_REFRESH_TOKEN, refreshToken)
        }
        prefs.githubLogin = account?.login.orEmpty()
        prefs.githubScopes = account?.scopes.orEmpty().joinToString(",")
    }

    // -------------------------------------------------------------- Logout

    /**
     * Clears the token from the Keystore and removes the generated `gh` state
     * from the rootfs (`hosts.yml`, `.gitconfig` credential entries). The
     * helper scripts stay (they contain no secret) and become inert without
     * the environment variable.
     */
    suspend fun logout(rootfs: File) = withContext(Dispatchers.IO) {
        secure.remove(SecureStore.GITHUB_TOKEN)
        secure.remove(SecureStore.GITHUB_REFRESH_TOKEN)
        prefs.githubLogin = ""
        prefs.githubScopes = ""
        GitHubAuthFiles.clear(rootfs)
    }

    /**
     * Installs the runtime helper scripts under the rootfs `bin` directory.
     * Idempotent; called after setup and after a successful login. The files
     * contain no secret (only `$GITHUB_TOKEN` references).
     */
    suspend fun installRuntimeHelpers(rootfs: File) = withContext(Dispatchers.IO) {
        GitHubAuthFiles.install(rootfs)
    }
}

/**
 * Configuration for the OAuth device flow, read from [Prefs]. Keeping it out
 * of the APK means build-time secrets are never required; a maintainer can
 * ship a public `client_id` (not a secret) as the default.
 */
data class GitHubDeviceConfig(
    val clientId: String,
    val scopes: String,
    /** Endpoint that returns an access token; overridable for the optional proxy. */
    val tokenEndpoint: String,
    /** True when [tokenEndpoint] is a proxy that injects `client_secret` server-side. */
    val viaProxy: Boolean,
) {
    companion object {
        /** Public OAuth App client id configured for OpenCodex builds (not a secret). */
        const val DEFAULT_CLIENT_ID = ""

        fun load(prefs: Prefs): GitHubDeviceConfig {
            val clientId = prefs.githubClientId.ifBlank { DEFAULT_CLIENT_ID }
            val endpoint = prefs.githubTokenEndpoint.ifBlank { GitHubHttp.ACCESS_TOKEN_URL }
            return GitHubDeviceConfig(
                clientId = clientId,
                scopes = prefs.githubScopes.ifBlank { GitHubRuntimeEnv.DEFAULT_SCOPES },
                tokenEndpoint = endpoint,
                viaProxy = endpoint != GitHubHttp.ACCESS_TOKEN_URL,
            )
        }
    }
}