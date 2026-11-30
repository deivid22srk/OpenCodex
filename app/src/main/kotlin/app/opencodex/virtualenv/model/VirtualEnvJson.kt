package app.opencodex.virtualenv.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement

/**
 * Stable error identifiers returned to the AI inside the `error.code` field.
 * The agent should branch on the code (never on the human message) and use the
 * optional `hint` / `requiresUserAction` fields to decide the next step.
 */
object VirtualEnvErrorCode {
    /** A required argument is missing, mistyped or out of range. */
    const val INVALID_ARGS = "INVALID_ARGS"

    /** The requested entity (package, snapshot, script) does not exist. */
    const val NOT_FOUND = "NOT_FOUND"

    /** The package is not staged in the sandbox (and not installed on the device). */
    const val NOT_INSTALLED = "NOT_INSTALLED"

    /** A staged entity with that identity already exists. */
    const val ALREADY_EXISTS = "ALREADY_EXISTS"

    /** A runtime permission or a special app-op is missing. */
    const val PERMISSION_DENIED = "PERMISSION_DENIED"

    /** The accessibility service / screen-capture service is not running. */
    const val SERVICE_UNAVAILABLE = "SERVICE_UNAVAILABLE"

    /** The capability exists but is not supported on this API level / ABI. */
    const val UNSUPPORTED = "UNSUPPORTED"

    /** Filesystem or process I/O failed. */
    const val IO_ERROR = "IO_ERROR"

    /** The operation did not finish in time (script step, logcat dump, ...). */
    const val TIMEOUT = "TIMEOUT"

    /** Android requires an interactive confirmation that the AI cannot perform. */
    const val REQUIRES_USER_ACTION = "REQUIRES_USER_ACTION"

    /** Unexpected internal failure (should be rare; report as a bug). */
    const val INTERNAL = "INTERNAL"
}

/** Execution modes. Only [INSTRUMENTED] is implemented; [VIRTUAL] is the documented upgrade path. */
object ExecutionMode {
    /** Default: target app is a real installed app driven via Accessibility + MediaProjection + logcat. */
    const val INSTRUMENTED = "instrumented"

    /** Upgrade path: stub activities + AMS/PMS hooking. Documented only, not implemented. */
    const val VIRTUAL = "virtual"
}

/**
 * Domain exception carrying a stable [code]. Tools translate this into the
 * `error` object of the JSON envelope; anything else becomes `INTERNAL`.
 */
class VirtualEnvException(
    val code: String,
    message: String,
    val hint: String? = null,
    val requiresUserAction: Boolean = false,
    cause: Throwable? = null,
) : Exception(message, cause)

/** Machine-readable error payload. */
@Serializable
data class ErrorInfo(
    val code: String,
    val message: String,
    val hint: String? = null,
    val requiresUserAction: Boolean = false,
)

/** Non-fatal context about a successful call (timings, mode, warnings). */
@Serializable
data class MetaInfo(
    val elapsedMs: Long,
    /** Always encoded (no default) so every envelope states the execution mode. */
    val mode: String,
    val warnings: List<String> = emptyList(),
)

/** Uniform response shape for every `vm_*` tool. */
@Serializable
data class ToolEnvelope(
    val ok: Boolean,
    val tool: String,
    val data: JsonElement? = null,
    val error: ErrorInfo? = null,
    val meta: MetaInfo? = null,
)

/**
 * Single source of truth for JSON (de)serialization in the sandbox package.
 * Tolerant on input (`ignoreUnknownKeys`) and terse on output (defaults and
 * explicit nulls are omitted so the AI gets compact, readable payloads).
 */
object VirtualEnvJson {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
        prettyPrint = false
        isLenient = true
    }

    fun encodeEnvelope(envelope: ToolEnvelope): String =
        json.encodeToString(ToolEnvelope.serializer(), envelope)

    fun success(
        tool: String,
        data: JsonElement,
        elapsedMs: Long,
        mode: String = ExecutionMode.INSTRUMENTED,
        warnings: List<String> = emptyList(),
    ): String = encodeEnvelope(
        ToolEnvelope(
            ok = true,
            tool = tool,
            data = data,
            meta = MetaInfo(
                elapsedMs = elapsedMs,
                mode = mode,
                warnings = warnings,
            ),
        ),
    )

    fun failure(
        tool: String,
        code: String,
        message: String,
        hint: String? = null,
        requiresUserAction: Boolean = false,
        elapsedMs: Long = 0,
        mode: String = ExecutionMode.INSTRUMENTED,
    ): String = encodeEnvelope(
        ToolEnvelope(
            ok = false,
            tool = tool,
            error = ErrorInfo(
                code = code,
                message = message,
                hint = hint,
                requiresUserAction = requiresUserAction,
            ),
            meta = MetaInfo(elapsedMs = elapsedMs, mode = mode),
        ),
    )

    fun failure(tool: String, error: VirtualEnvException, elapsedMs: Long, mode: String): String =
        failure(
            tool = tool,
            code = error.code,
            message = error.message.orEmpty(),
            hint = error.hint,
            requiresUserAction = error.requiresUserAction,
            elapsedMs = elapsedMs,
            mode = mode,
        )

    fun parseObject(text: String): JsonObject? =
        runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()

    /** Serializes any @Serializable value straight to a [JsonElement]. */
    inline fun <reified T> encodeElement(value: T): JsonElement =
        json.encodeToJsonElement(value)
}

/**
 * Tolerant JSON readers. Never throw; return null when the shape is not what we expect.
 *
 * `key` may be a dotted path (`"error.code"`, `"data.items"`) to read a nested
 * value; a key without dots behaves exactly like a plain lookup.
 */
fun JsonObject?.str(key: String): String? = primitive(key)?.contentOrNullSafe()

fun JsonObject?.int(key: String): Int? = primitive(key)?.contentOrNullSafe()?.toIntOrNull()

fun JsonObject?.long(key: String): Long? = primitive(key)?.contentOrNullSafe()?.toLongOrNull()

fun JsonObject?.double(key: String): Double? = primitive(key)?.contentOrNullSafe()?.toDoubleOrNull()

fun JsonObject?.bool(key: String): Boolean? = primitive(key)?.contentOrNullSafe()?.toBooleanStrictOrNull()

fun JsonObject?.obj(key: String): JsonObject? = element(key) as? JsonObject

/** Resolves a (possibly dotted) key to its raw [JsonElement], or null. */
private fun JsonObject?.element(key: String): JsonElement? {
    var node: JsonElement = this ?: return null
    for (part in key.split('.')) {
        node = (node as? JsonObject)?.get(part) ?: return null
    }
    return node
}

private fun JsonObject?.primitive(key: String): JsonPrimitive? = element(key) as? JsonPrimitive

private fun JsonPrimitive.contentOrNullSafe(): String? =
    if (this is JsonNull) null else content
