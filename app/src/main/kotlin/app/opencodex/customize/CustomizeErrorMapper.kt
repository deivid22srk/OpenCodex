package app.opencodex.customize

import app.opencodex.codex.RpcException

/**
 * Classifies any failure from the Customize calls into a [CustomizeErrorKind].
 *
 * Evidence used (app-server `rust-v0.172.0`):
 * - `-32601` → `method_not_found` in `codex-rs/app-server/src/error_code.rs`
 * - experimental gate message → `experimental_result(...) requires experimentalApi capability`
 *   (`codex-rs/app-server-protocol/src/experimental_api.rs`)
 * - `"Not initialized"` / reconnect → `message_processor.rs`
 * - plugin handlers use `invalid_request` (`-32600`) with messages such as
 *   `"plugin/install requires exactly one of …"`, `"remote plugin catalog …"`,
 *   `"plugins are disabled"`, and auth failures from `RemotePluginCatalogError`.
 */
object CustomizeErrorMapper {
    fun classify(error: Throwable?): CustomizeErrorKind {
        if (error == null) return CustomizeErrorKind.UNKNOWN
        val message = error.message.orEmpty()
        val lower = message.lowercase()

        if (error is RpcException) {
            when (error.code) {
                // Only codes that are self-describing short-circuit the message
                // analysis; -32603 wraps many distinct causes (auth, marketplace,
                // config) and must be classified by its message.
                -32601 -> return CustomizeErrorKind.UNSUPPORTED
            }
            if (error.code == -32602) return CustomizeErrorKind.INVALID_REQUEST
        }
        return when {
            lower.contains("experimentalapi") -> CustomizeErrorKind.EXPERIMENTAL_REQUIRED
            lower.contains("not implemented") ||
                lower.contains("not supported") ||
                lower.contains("method not found") -> CustomizeErrorKind.UNSUPPORTED
            lower.contains("requires authentication") ||
                lower.contains("not logged in") ||
                lower.contains("auth required") ||
                lower.contains("unauthorized") ||
                lower.contains("unsupportedauthmode") ||
                lower.contains("unsupported auth mode") -> CustomizeErrorKind.AUTH_REQUIRED
            lower.contains("plugins are disabled") ||
                lower.contains("plugin is disabled") ||
                lower.contains("plugins_disabled") ||
                lower.contains("hooks are not enabled") ||
                lower.contains("skills are not enabled") -> CustomizeErrorKind.FEATURE_DISABLED
            error is IllegalArgumentException ||
                lower.contains("requires exactly one of") ||
                lower.contains("invalid request") ||
                lower.contains("invalid params") ||
                lower.contains("requires a non-blank") -> CustomizeErrorKind.INVALID_REQUEST
            lower.contains("marketplace") -> CustomizeErrorKind.MARKETPLACE_LOAD_FAILED
            lower.contains("not initialized") ||
                lower.contains("ambiente do codex foi reiniciado") ||
                error is java.io.IOException ||
                error is kotlinx.coroutines.TimeoutCancellationException ->
                CustomizeErrorKind.TRANSPORT
            else -> CustomizeErrorKind.UNKNOWN
        }
    }

    fun failure(error: Throwable?, method: String? = null): CustomizeResult.Failure =
        CustomizeResult.Failure(
            kind = classify(error),
            detail = error?.message?.takeIf { it.isNotBlank() } ?: error?.javaClass?.simpleName,
            method = method,
        )

    /** True when the method itself is missing on this server (safe to fall back). */
    fun isUnsupported(error: Throwable?): Boolean {
        val kind = classify(error)
        return kind == CustomizeErrorKind.UNSUPPORTED
    }
}