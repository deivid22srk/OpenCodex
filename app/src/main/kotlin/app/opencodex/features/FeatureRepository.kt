package app.opencodex.features

import android.content.Context
import app.opencodex.R
import app.opencodex.codex.CodexClient
import app.opencodex.codex.UiEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * All optional features go through the public [CodexClient.request] escape hatch.
 *
 * The client collapses a JSON-RPC error into `JsonNull` with a success Result,
 * so we validate every response ourselves and remember which methods are
 * unavailable on this connection. The UI then disables those features with an
 * explanation (graceful degradation) instead of showing a fake capability.
 */
class FeatureRepository(private val codex: CodexClient, private val appContext: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _disabled = MutableStateFlow<Map<String, String>>(emptyMap())
    val disabled: StateFlow<Map<String, String>> = _disabled

    private var lastServerError = ""
    private var lastServerErrorAt = 0L

    init {
        scope.launch {
            codex.events.collect { event ->
                if (event is UiEvent.Error && event.message.isNotBlank()) {
                    lastServerError = event.message
                    lastServerErrorAt = System.currentTimeMillis()
                }
            }
        }
    }

    fun close() = scope.cancel()

    fun reason(method: String): String? = _disabled.value[method]

    suspend fun <T> call(
        method: String,
        params: JsonElement?,
        emptyReason: String = appContext.getString(R.string.oc_repo_method_unavailable),
        parse: (JsonElement?) -> T?,
    ): Result<T> {
        val result = runCatching { codex.request(method, params) }
            .getOrElse { return Result.failure(it) }
        val value = runCatching { parse(result.getOrNull()) }.getOrNull()
        if (result.isFailure || value == null) {
            val detail = recentError() ?: result.exceptionOrNull()?.message
            disable(method, detail ?: emptyReason)
            return Result.failure(IllegalStateException(detail ?: emptyReason))
        }
        _disabled.value = _disabled.value - method
        return Result.success(value)
    }

    /** For methods whose successful response is just `{}`. */
    suspend fun ack(method: String, params: JsonElement?): Result<JsonObject> =
        call(method, params, appContext.getString(R.string.oc_repo_method_rejected)) { it as? JsonObject }

    private fun recentError(): String? {
        val age = System.currentTimeMillis() - lastServerErrorAt
        return lastServerError.takeIf { it.isNotBlank() && age in 0..5_000 }
    }

    private fun disable(method: String, reason: String) {
        _disabled.value = _disabled.value + (method to reason.take(160))
    }
}
