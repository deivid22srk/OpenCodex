package app.opencodex.github

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Minimal GitHub REST client used by the app UI (`whoAmI`, `listRepos`,
 * `createRepo`). The agent itself uses `git`/`opencodex-gh` inside the rootfs;
 * this client covers the in-app account screen and repository actions.
 *
 * The token is passed per-instance and never stored here beyond the call.
 */
class GitHubClient(private val token: String) {

    /** `GET /user` — validates the token and returns login + granted scopes. */
    suspend fun whoAmI(): Result<GitHubAccount> = wrap {
        val (body, response) = GitHubHttp.getJson("/user", token)
        val scopes = response.headers["x-oauth-scopes"]?.firstOrNull()
        GitHubHttp.parseAccount(body, scopes)
    }

    /** `GET /user/repos` — most recently updated first. */
    suspend fun listRepos(limit: Int = 30): Result<List<GitHubRepo>> = wrap {
        val safeLimit = limit.coerceIn(1, 100)
        val array = GitHubHttp.getArray(
            "/user/repos?per_page=$safeLimit&sort=updated&affiliation=owner,collaborator,organization_member",
            token,
        )
        array.map(GitHubHttp::parseRepo)
    }

    /** `POST /user/repos` — creates a repository for the authenticated user. */
    suspend fun createRepo(
        name: String,
        private: Boolean = true,
        description: String? = null,
        autoInit: Boolean = false,
    ): Result<GitHubRepo> = wrap {
        val cleaned = name.trim()
        if (cleaned.isBlank()) throw GitHubException(GitHubFlowError.VALIDATION, raw = "nome vazio")
        val payload = buildJsonObject {
            put("name", cleaned)
            put("private", private)
            put("auto_init", autoInit)
            description?.takeIf { it.isNotBlank() }?.let { put("description", it.trim()) }
        }
        val obj = GitHubHttp.postJson("/user/repos", token, payload)
        if (obj.isEmpty()) throw GitHubException(GitHubFlowError.SERVER, httpStatus = 201)
        GitHubHttp.parseRepo(obj)
    }

    /**
     * Runs [block], mapping [GitHubException]/HTTP failures to a stable error
     * identifier. Cancellation is always propagated untouched.
     */
    private suspend fun <T> wrap(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: GitHubException) {
        Result.failure(e)
    } catch (e: Exception) {
        Result.failure(GitHubException(GitHubFlowError.UNKNOWN, message = e.message, cause = e))
    }
}

/** Maps an HTTP status code + GitHub error body to a stable flow error. */
internal fun classifyHttp(status: Int): GitHubFlowError = when (status) {
    401 -> GitHubFlowError.UNAUTHORIZED
    403 -> GitHubFlowError.FORBIDDEN
    404 -> GitHubFlowError.NOT_FOUND
    422 -> GitHubFlowError.VALIDATION
    429 -> GitHubFlowError.RATE_LIMITED
    in 500..599 -> GitHubFlowError.SERVER
    else -> GitHubFlowError.UNKNOWN
}