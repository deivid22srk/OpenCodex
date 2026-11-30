package app.opencodex.virtualenv.tools

import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvException
import app.opencodex.virtualenv.model.VirtualEnvJson
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Declarative schema for a single tool parameter. Used both to describe the
 * tool to the AI and to validate incoming arguments.
 */
data class ToolParam(
    val name: String,
    val type: String,
    val required: Boolean = false,
    val description: String = "",
    val enumValues: List<String> = emptyList(),
    val defaultValue: String? = null,
)

/**
 * A tool the AI can call. [handler] receives the validated JSON object and
 * returns the tool's `data` element. It may throw [VirtualEnvException] for a
 * structured error; any other throwable becomes an INTERNAL error.
 */
class ToolSpec(
    val name: String,
    val description: String,
    val params: List<ToolParam>,
    val handler: suspend (JsonObject) -> JsonElement,
)

/**
 * Central registry of `vm_*` tools. It owns argument validation and the
 * `dispatch(name, argsJson) -> String` entry point. It has no Android
 * dependency itself — a session injects concrete handlers — which makes the
 * schema, validation and envelope serialization unit-testable on the JVM.
 */
class VirtualEnvTools(
    private val specs: List<ToolSpec>,
    /** Execution mode reported in every envelope's `meta.mode`. */
    private val modeProvider: () -> String = { app.opencodex.virtualenv.model.ExecutionMode.INSTRUMENTED },
) {

    private val byName: Map<String, ToolSpec> = specs.associateBy { it.name }

    /** Ordered tool names. */
    fun names(): List<String> = specs.map { it.name }

    fun spec(name: String): ToolSpec? = byName[name]

    /** JSON schema-ish description for the agent's system prompt / tool list. */
    fun describe(): JsonElement = buildJsonArray {
        specs.forEach { spec ->
            add(
                buildJsonObject {
                    put("name", spec.name)
                    put("description", spec.description)
                    put(
                        "parameters",
                        buildJsonArray {
                            spec.params.forEach { p ->
                                add(
                                    buildJsonObject {
                                        put("name", p.name)
                                        put("type", p.type)
                                        put("required", p.required)
                                        put("description", p.description)
                                        if (p.enumValues.isNotEmpty()) {
                                            put(
                                                "enum",
                                                buildJsonArray { p.enumValues.forEach { add(JsonPrimitive(it)) } },
                                            )
                                        }
                                        p.defaultValue?.let { put("default", it) }
                                    },
                                )
                            }
                        },
                    )
                },
            )
        }
    }

    /**
     * Validates [args] against the spec, coercing primitive types where safe.
     * Throws [VirtualEnvException] (INVALID_ARGS) when a required parameter is
     * missing or a value is not in an enum.
     */
    fun validate(spec: ToolSpec, args: JsonObject): JsonObject {
        val normalized = buildJsonObject {
            spec.params.forEach { p ->
                val raw = args[p.name]
                when {
                    raw == null || raw is kotlinx.serialization.json.JsonNull -> {
                        if (p.required) {
                            throw VirtualEnvException(
                                VirtualEnvErrorCode.INVALID_ARGS,
                                "missing required argument '${p.name}'",
                                hint = "expected type ${p.type}",
                            )
                        }
                        p.defaultValue?.let { put(p.name, coerce(it, p.type)) }
                    }

                    // Structured params are passed through untouched.
                    p.type == "object" || p.type == "array" -> {
                        if (p.type == "object" && raw !is JsonObject) {
                            throw VirtualEnvException(
                                VirtualEnvErrorCode.INVALID_ARGS,
                                "argument '${p.name}' must be a JSON object",
                            )
                        }
                        if (p.type == "array" && raw !is kotlinx.serialization.json.JsonArray) {
                            throw VirtualEnvException(
                                VirtualEnvErrorCode.INVALID_ARGS,
                                "argument '${p.name}' must be a JSON array",
                            )
                        }
                        put(p.name, raw)
                    }

                    else -> {
                        val value = (raw as? JsonPrimitive)?.contentOrNull()
                            ?: throw VirtualEnvException(
                                VirtualEnvErrorCode.INVALID_ARGS,
                                "argument '${p.name}' must be a primitive, not an object/array",
                            )
                        if (p.enumValues.isNotEmpty() && value !in p.enumValues) {
                            throw VirtualEnvException(
                                VirtualEnvErrorCode.INVALID_ARGS,
                                "argument '${p.name}'='$value' is not one of ${p.enumValues.joinToString()}",
                            )
                        }
                        put(p.name, coerce(value, p.type))
                    }
                }
            }
            // Preserve any extra arguments verbatim (handlers may accept advanced
            // fields not declared in the schema, e.g. nested step payloads).
            args.forEach { (key, value) ->
                if (spec.params.none { it.name == key }) put(key, value)
            }
        }
        return normalized
    }

    private fun coerce(value: String, type: String): JsonElement = when (type) {
        // Cuidado: `Long? ?: String` tem tipo comum `Any`, e NAO existe
        // JsonPrimitive(Any) -> o compilador cai no construtor protegido.
        // Por isso cada ramo converte explicitamente (Number/Boolean/String).
        "integer" -> value.toLongOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(value)
        "number" -> value.toDoubleOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(value)
        "boolean" -> value.toBooleanStrictOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(value)
        else -> JsonPrimitive(value)
    }

    /**
     * Parses [argsJson], validates it and runs the handler, returning the
     * serialized [app.opencodex.virtualenv.model.ToolEnvelope]. Never throws:
     * every failure path is converted into a structured JSON error.
     */
    suspend fun dispatch(name: String, argsJson: String?): String {
        val started = System.nanoTime()
        val spec = byName[name]
            ?: return VirtualEnvJson.failure(
                tool = name,
                code = VirtualEnvErrorCode.NOT_FOUND,
                message = "unknown tool '$name'",
                hint = "known tools: ${names().joinToString()}",
                elapsedMs = elapsed(started),
                mode = modeProvider(),
            )
        val args = parseArgs(argsJson)
            ?: return VirtualEnvJson.failure(
                tool = name,
                code = VirtualEnvErrorCode.INVALID_ARGS,
                message = "arguments must be a JSON object",
                elapsedMs = elapsed(started),
                mode = modeProvider(),
            )
        return try {
            val validated = validate(spec, args)
            val data = spec.handler(validated)
            VirtualEnvJson.success(tool = name, data = data, elapsedMs = elapsed(started), mode = modeProvider())
        } catch (e: VirtualEnvException) {
            VirtualEnvJson.failure(name, e, elapsed(started), modeProvider())
        } catch (e: Throwable) {
            VirtualEnvJson.failure(
                tool = name,
                code = VirtualEnvErrorCode.INTERNAL,
                message = e.message ?: e.javaClass.simpleName,
                elapsedMs = elapsed(started),
                mode = modeProvider(),
            )
        }
    }

    private fun parseArgs(argsJson: String?): JsonObject? {
        if (argsJson.isNullOrBlank()) return JsonObject(emptyMap())
        return VirtualEnvJson.parseObject(argsJson)
    }

    private fun elapsed(startNanos: Long): Long = (System.nanoTime() - startNanos) / 1_000_000

    private fun JsonPrimitive.contentOrNull(): String? =
        if (this is kotlinx.serialization.json.JsonNull) null else content
}
