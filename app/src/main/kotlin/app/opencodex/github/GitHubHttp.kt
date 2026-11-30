package app.opencodex.github

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/**
 * Thin HTTP layer for GitHub over [HttpURLConnection] (no extra dependency).
 *
 * SECURITY: the access token only ever travels in the `Authorization` header
 * of a request built here. This class never logs, never serializes it and
 * never puts it in a URL/query string.
 */
object GitHubHttp {
    const val API_BASE = "https://api.github.com"
    const val DEVICE_CODE_URL = "https://github.com/login/device/code"
    const val ACCESS_TOKEN_URL = "https://github.com/login/oauth/access_token"
    const val API_VERSION = "2026-03-10"

    const val CONNECT_TIMEOUT_MS = 20_000
    const val READ_TIMEOUT_MS = 30_000

    private val json = Json { ignoreUnknownKeys = true }

    data class Response(val status: Int, val body: String, val headers: Map<String, List<String>>)

    /** `POST /login/device/code` — form encoded, JSON response requested. */
    suspend fun requestDeviceCode(clientId: String, scope: String): Response =
        postForm(
            DEVICE_CODE_URL,
            linkedMapOf("client_id" to clientId, "scope" to scope),
            bearer = null,
        )

    /**
     * Polls `POST /login/oauth/access_token` with the device grant.
     *
     * @param clientSecret only used by the optional minimal proxy flow; the
     *   official device flow for OAuth Apps needs just `client_id`.
     */
    suspend fun pollAccessToken(
        clientId: String,
        deviceCode: String,
        clientSecret: String? = null,
        endpoint: String = ACCESS_TOKEN_URL,
    ): Response {
        val fields = linkedMapOf(
            "client_id" to clientId,
            "device_code" to deviceCode,
            "grant_type" to "urn:ietf:params:oauth:grant-type:device_code",
        )
        clientSecret?.takeIf { it.isNotBlank() }?.let { fields["client_secret"] = it }
        return postForm(endpoint, fields, bearer = null)
    }

    /** Authenticated GET returning the parsed JSON object; throws [GitHubException]. */
    suspend fun getJson(path: String, token: String): Pair<JsonObject, Response> {
        val response = get(path, token)
        val element = runCatching { json.parseToJsonElement(response.body) }.getOrNull()
        val obj = element as? JsonObject
            ?: throw GitHubException(GitHubFlowError.SERVER, httpStatus = response.status, raw = "invalid json body")
        return obj to response
    }

    /** Authenticated GET returning a bare JSON array (`/user/repos`). */
    suspend fun getArray(path: String, token: String): List<JsonObject> {
        val response = get(path, token)
        val element = runCatching { json.parseToJsonElement(response.body) }.getOrNull()
        return (element as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
    }

    private suspend fun get(path: String, token: String): Response {
        val response = request(
            method = "GET",
            url = if (path.startsWith("http")) path else "$API_BASE$path",
            body = null,
            token = token,
            accept = "application/vnd.github+json",
        )
        if (response.status !in 200..299) {
            throw GitHubException(
                classifyHttp(response.status),
                httpStatus = response.status,
                raw = errorMessage(response.body),
            )
        }
        return response
    }

    /** Authenticated JSON POST; returns the parsed response object. */
    suspend fun postJson(path: String, token: String, body: JsonObject): JsonObject {
        val response = request(
            method = "POST",
            url = if (path.startsWith("http")) path else "$API_BASE$path",
            body = body.toString(),
            token = token,
            accept = "application/vnd.github+json",
            contentType = "application/json",
        )
        if (response.status !in 200..299) {
            throw GitHubException(
                classifyHttp(response.status),
                httpStatus = response.status,
                raw = errorMessage(response.body),
            )
        }
        return runCatching { json.parseToJsonElement(response.body) }.getOrNull() as? JsonObject
            ?: JsonObject(emptyMap())
    }

    /** Extracts GitHub's `message` (never contains a token) for diagnostics. */
    private fun errorMessage(body: String): String? =
        runCatching {
            ((json.parseToJsonElement(body) as? JsonObject)?.get("message") as? JsonPrimitive)?.content
        }.getOrNull()

    private suspend fun postForm(
        url: String,
        fields: Map<String, String>,
        bearer: String?,
    ): Response = request(
        method = "POST",
        url = url,
        body = fields.entries.joinToString("&") { (k, v) -> "${encode(k)}=${encode(v)}" },
        token = bearer,
        accept = "application/json",
        contentType = "application/x-www-form-urlencoded",
    )

    private suspend fun request(
        method: String,
        url: String,
        body: String?,
        token: String?,
        accept: String,
        contentType: String? = null,
    ): Response = withContext(Dispatchers.IO) {
        coroutineContext.ensureActive()
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", "OpenCodex-Android")
            if (method == "GET") setRequestProperty("X-GitHub-Api-Version", API_VERSION)
            token?.takeIf { it.isNotBlank() }?.let {
                setRequestProperty("Authorization", "Bearer $it")
            }
            contentType?.let { setRequestProperty("Content-Type", it) }
            if (body != null) doOutput = true
        }
        try {
            coroutineContext.ensureActive()
            if (body != null) {
                conn.outputStream.use { out -> out.write(body.toByteArray(Charsets.UTF_8)) }
            }
            coroutineContext.ensureActive()
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val text = runCatching {
                stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            val headers = LinkedHashMap<String, List<String>>()
            conn.headerFields?.forEach { (key, values) ->
                if (key != null && values != null) headers[key.lowercase()] = values.toList()
            }
            Response(status, text, headers)
        } catch (e: IOException) {
            throw GitHubException(GitHubFlowError.NETWORK, message = e.message, cause = e)
        } finally {
            conn.disconnect()
        }
    }

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8")

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)
            ?.takeIf { it.isString }
            ?.content
            ?.takeIf { it.isNotBlank() }

    /**
     * Parses `GET /user`. Private fields (email etc.) are ignored on purpose —
     * the app only needs the public identity + granted scopes.
     */
    fun parseAccount(obj: JsonObject, scopeHeader: String?): GitHubAccount {
        val login = obj.string("login") ?: throw GitHubException(GitHubFlowError.INVALID_TOKEN)
        return GitHubAccount(
            login = login,
            id = (obj["id"] as? JsonPrimitive)?.longOrNull ?: 0L,
            name = obj.string("name"),
            avatarUrl = obj.string("avatar_url"),
            scopes = scopeHeader.orEmpty().split(',', ' ')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct(),
        )
    }

    fun parseRepo(obj: JsonObject): GitHubRepo {
        val name = obj.string("name") ?: ""
        return GitHubRepo(
            id = (obj["id"] as? JsonPrimitive)?.longOrNull ?: 0L,
            name = name,
            fullName = obj.string("full_name") ?: name,
            private = (obj["private"] as? JsonPrimitive)?.booleanOrNull ?: false,
            htmlUrl = obj.string("html_url").orEmpty(),
            cloneUrl = obj.string("clone_url"),
            defaultBranch = obj.string("default_branch"),
            description = obj.string("description"),
        )
    }

    fun parseRepoList(array: JsonArray): List<GitHubRepo> =
        array.mapNotNull { (it as? JsonObject)?.let(::parseRepo) }
}