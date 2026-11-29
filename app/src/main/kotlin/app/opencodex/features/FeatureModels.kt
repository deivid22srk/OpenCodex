package app.opencodex.features

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/** Tolerant readers for the small subset of app-server responses used by the feature UI. */

data class ModelOption(
    val id: String,
    val displayName: String,
    val efforts: List<String>,
    val defaultEffort: String?,
    val isDefault: Boolean,
)

data class ConfigState(
    val model: String? = null,
    val effort: String? = null,
    val approvalPolicy: String? = null,
    val sandboxMode: String? = null,
)

data class UsageView(
    val usedPercent: Int,
    val windowMinutes: Long?,
    val resetsAt: Long?,
)

data class FileMatch(val path: String, val fileName: String, val score: Int)

data class DiffEntry(val path: String, val patch: String)

data class ThreadOption(val id: String, val name: String?, val preview: String?)

private fun asObject(e: JsonElement?): JsonObject? = e as? JsonObject
private fun asArray(e: JsonElement?): JsonArray? = e as? JsonArray

private fun string(e: JsonElement?, key: String): String? =
    (e as? JsonObject)?.get(key)?.takeIf { it !is JsonNull }?.toString()?.trim('"')?.takeIf { it.isNotBlank() }

private fun bool(e: JsonElement?, key: String): Boolean =
    (e as? JsonObject)?.get(key)?.toString()?.toBooleanStrictOrNull() ?: false

private fun int(e: JsonElement?, key: String): Int? =
    (e as? JsonObject)?.get(key)?.toString()?.toIntOrNull()

private fun long(e: JsonElement?, key: String): Long? =
    (e as? JsonObject)?.get(key)?.toString()?.toLongOrNull()

/** Null means "no usable result" (the client collapses JSON-RPC errors to JsonNull). */
fun parseModels(element: JsonElement?): List<ModelOption>? {
    val data = asArray(asObject(element)?.get("data")) ?: return null
    return data.mapNotNull { entry ->
        val id = string(entry, "id") ?: return@mapNotNull null
        val efforts = asArray(entry.let { asObject(it)?.get("supportedReasoningEfforts") })
            ?.mapNotNull { string(it, "reasoningEffort") }
            ?: emptyList()
        ModelOption(
            id = id,
            displayName = string(entry, "displayName") ?: id,
            efforts = efforts,
            defaultEffort = string(entry, "defaultReasoningEffort"),
            isDefault = bool(entry, "isDefault"),
        )
    }
}

fun parseConfig(element: JsonElement?): ConfigState? {
    val config = asObject(element)?.get("config") ?: return null
    return ConfigState(
        model = string(config, "model"),
        effort = string(config, "model_reasoning_effort"),
        approvalPolicy = string(config, "approval_policy"),
        sandboxMode = string(config, "sandbox_mode"),
    )
}

fun parseRateLimits(element: JsonElement?): UsageView? {
    val snapshot = asObject(asObject(element)?.get("rateLimits")) ?: return null
    val primary = asObject(snapshot["primary"])
    val used = int(primary, "usedPercent") ?: return null
    return UsageView(
        usedPercent = used,
        windowMinutes = long(primary, "windowDurationMins"),
        resetsAt = long(primary, "resetsAt"),
    )
}

fun parseThreads(element: JsonElement?): List<ThreadOption>? {
    val data = asArray(asObject(element)?.get("data")) ?: return null
    return data.mapNotNull { entry ->
        val id = string(entry, "id") ?: return@mapNotNull null
        ThreadOption(id, string(entry, "name"), string(entry, "preview"))
    }
}

fun parseFuzzy(element: JsonElement?): List<FileMatch>? {
    val files = asArray(asObject(element)?.get("files")) ?: return null
    return files.mapNotNull { entry ->
        val path = string(entry, "path") ?: return@mapNotNull null
        FileMatch(
            path = path,
            fileName = string(entry, "file_name") ?: path.substringAfterLast('/'),
            score = int(entry, "score") ?: 0,
        )
    }
}

/** Diffs are read from stored turns: `turn/diff/updated` is a notification we cannot re-request. */
fun parseDiffs(element: JsonElement?): List<DiffEntry>? {
    val data = asArray(asObject(element)?.get("data")) ?: return null
    val result = mutableListOf<DiffEntry>()
    data.forEach { turn ->
        val items = asArray(asObject(turn)?.get("items")) ?: return@forEach
        items.forEach { wrapper ->
            val item = asObject(wrapper)?.get("item")?.let { asObject(it) } ?: asObject(wrapper)
            val changes = asArray(asObject(item?.get("fileChange"))?.get("changes")) ?: return@forEach
            changes.forEach { change ->
                val path = string(change, "path") ?: return@forEach
                val patch = string(change, "diff")
                if (patch != null) result += DiffEntry(path, patch)
            }
        }
    }
    return result
}

fun parseThreadId(element: JsonElement?): String? = string(asObject(element)?.get("thread"), "id")

fun isEmptyResult(element: JsonElement?): Boolean = element == null || element is JsonNull
