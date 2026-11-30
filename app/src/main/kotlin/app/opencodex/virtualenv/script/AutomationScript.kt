package app.opencodex.virtualenv.script

import app.opencodex.virtualenv.model.VirtualEnvException
import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * A declarative automation script: an ordered list of steps, each invoking a
 * `vm_*` tool. The runner executes them sequentially, recording a per-step
 * result. Free of `android.*` so the model + validation + result aggregation
 * can be unit-tested.
 */

@Serializable
data class ScriptStep(
    val tool: String,
    val args: JsonObject = JsonObject(emptyMap()),
    val description: String? = null,
    /** When true, a failure stops the script (default) — set false to continue. */
    val continueOnError: Boolean = false,
    /** Milliseconds to wait after the step, to let the UI settle. */
    val waitAfterMs: Long = 0,
)

@Serializable
data class AutomationScript(
    val name: String,
    val description: String? = null,
    val createdAtMs: Long = 0,
    val steps: List<ScriptStep> = emptyList(),
)

@Serializable
data class StepResult(
    val index: Int,
    val tool: String,
    val ok: Boolean,
    val durationMs: Long,
    val output: String? = null,
    val error: String? = null,
)

@Serializable
data class ScriptRunReport(
    val script: String,
    val startedAtMs: Long,
    val finishedAtMs: Long,
    val passed: Int,
    val failed: Int,
    val skipped: Int,
    val success: Boolean,
    val steps: List<StepResult> = emptyList(),
)

object ScriptValidation {
    private const val MAX_STEPS = 500

    /**
     * Validates that a script only calls `vm_*` tools with object arguments.
     * Throws [VirtualEnvException] with [VirtualEnvErrorCode.INVALID_ARGS].
     */
    fun validate(script: AutomationScript): AutomationScript {
        if (script.name.isBlank()) {
            throw VirtualEnvException(VirtualEnvErrorCode.INVALID_ARGS, "script name must not be blank")
        }
        if (script.steps.isEmpty()) {
            throw VirtualEnvException(VirtualEnvErrorCode.INVALID_ARGS, "script has no steps")
        }
        if (script.steps.size > MAX_STEPS) {
            throw VirtualEnvException(
                VirtualEnvErrorCode.INVALID_ARGS,
                "script has ${script.steps.size} steps; the limit is $MAX_STEPS",
            )
        }
        script.steps.forEachIndexed { i, step ->
            if (!step.tool.startsWith("vm_")) {
                throw VirtualEnvException(
                    VirtualEnvErrorCode.INVALID_ARGS,
                    "step $i: tool '${step.tool}' is not a vm_* tool",
                )
            }
            if (step.waitAfterMs < 0 || step.waitAfterMs > 60_000) {
                throw VirtualEnvException(
                    VirtualEnvErrorCode.INVALID_ARGS,
                    "step $i: waitAfterMs must be between 0 and 60000",
                )
            }
        }
        return script
    }

    /** Extracts a required string argument from a step's JSON args. */
    fun requireString(args: JsonObject, key: String): String {
        val value = (args[key] as? JsonPrimitive)?.contentOrNull()
        if (value.isNullOrBlank()) {
            throw VirtualEnvException(
                VirtualEnvErrorCode.INVALID_ARGS,
                "missing required string argument '$key'",
            )
        }
        return value
    }

    fun optionalInt(args: JsonObject, key: String, default: Int): Int =
        (args[key] as? JsonPrimitive)?.contentOrNull()?.toIntOrNull() ?: default

    fun optionalArray(args: JsonObject, key: String): JsonArray? = args[key] as? JsonArray

    private fun JsonPrimitive.contentOrNull(): String? = if (this is kotlinx.serialization.json.JsonNull) null else content
}
