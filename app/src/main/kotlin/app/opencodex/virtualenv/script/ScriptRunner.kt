package app.opencodex.virtualenv.script

import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvException
import app.opencodex.virtualenv.model.VirtualEnvJson
import app.opencodex.virtualenv.tools.VirtualEnvTools
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * Executes an [AutomationScript] by dispatching each step through [VirtualEnvTools]
 * (so every step reuses the same validation + JSON envelope as direct tool calls).
 *
 * The runner is Android-free: the only platform-dependent pieces are injected
 * as callbacks — [delayMs] (settle timing) and [clock] (timestamps) — which
 * makes step sequencing and result aggregation unit-testable without a device.
 */
class ScriptRunner(
    private val tools: VirtualEnvTools,
    private val delayMs: suspend (Long) -> Unit,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun run(script: AutomationScript, settleMs: Long = 250L): ScriptRunReport {
        ScriptValidation.validate(script)
        val started = clock()
        val results = ArrayList<StepResult>(script.steps.size)

        var stopped = false
        script.steps.forEachIndexed { index, step ->
            if (stopped) {
                results += StepResult(
                    index = index,
                    tool = step.tool,
                    ok = false,
                    durationMs = 0,
                    error = "skipped (previous step aborted the script)",
                )
                return@forEachIndexed
            }

            val stepStart = clock()
            val output = tools.dispatch(step.tool, step.args.toString())
            val duration = clock() - stepStart
            val parsed = VirtualEnvJson.parseObject(output)
            val ok = (parsed?.get("ok") as? JsonPrimitive)?.content?.toBooleanStrictOrNull() ?: false
            val errorMsg = (parsed?.get("error") as? JsonObject)
                ?.let { (it["message"] as? JsonPrimitive)?.content }

            results += StepResult(
                index = index,
                tool = step.tool,
                ok = ok,
                durationMs = duration,
                output = output,
                error = if (ok) null else errorMsg ?: "step failed",
            )

            if (!ok && !step.continueOnError) {
                stopped = true
            }

            val wait = if (step.waitAfterMs > 0) step.waitAfterMs else settleMs
            if (wait > 0 && index < script.steps.lastIndex) delayMs(wait)
        }

        val finished = clock()
        val passed = results.count { it.ok }
        val failed = results.count { !it.ok && it.error?.startsWith("skipped") != true }
        val skipped = results.size - passed - failed
        return ScriptRunReport(
            script = script.name,
            startedAtMs = started,
            finishedAtMs = finished,
            passed = passed,
            failed = failed,
            skipped = skipped,
            success = failed == 0 && skipped == 0,
            steps = results,
        )
    }

    companion object {
        /** Builds the inline-script JSON object shape used by `vm_script_run`. */
        fun scriptToJson(script: AutomationScript): JsonObject = buildJsonObject {
            put("name", JsonPrimitive(script.name))
        }

        fun requireNonBlank(value: String?, field: String): String =
            value?.takeIf { it.isNotBlank() }
                ?: throw VirtualEnvException(VirtualEnvErrorCode.INVALID_ARGS, "missing '$field'")
    }
}