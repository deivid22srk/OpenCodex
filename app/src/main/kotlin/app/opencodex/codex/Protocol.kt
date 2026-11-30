package app.opencodex.codex

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Wire types for the Codex app-server. Tolerant of unknown/evolving fields. */
@Serializable
data class RpcMessage(
    val id: Long? = null,
    val method: String? = null,
    val params: JsonElement? = null,
    val result: JsonElement? = null,
    val error: RpcError? = null,
)

@Serializable
data class RpcError(val code: Int = 0, val message: String = "")

/** A JSON-RPC error response. Kept as an exception so callers see the real message. */
class RpcException(val code: Int, message: String) : Exception("[$code] $message")

@Serializable
data class ThreadRef(val id: String = "", val name: String? = null, val preview: String? = null)

@Serializable
data class ThreadParams(val thread: ThreadRef? = null)

@Serializable
data class ThreadSummary(
    val id: String = "",
    val name: String? = null,
    val preview: String? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
)

@Serializable
data class ThreadListResult(val data: List<ThreadSummary> = emptyList())

/**
 * Payload EXATO de `thread/list` (BUG-003, revisado pelo Crítico R1 — A1):
 * extraído como função PURA para teste de regressão sem Android. NÃO deve
 * conter `sourceKinds` — threads criadas pelo app-server ficam com
 * `source = "vscode"` e o filtro antigo excluía as conversas do usuário.
 */
fun threadListParams(): JsonElement = buildJsonObject {
    put("limit", 50)
    put("sortKey", "updated_at")
    put("sortDirection", "desc")
}

@Serializable
data class ItemRecord(val turnId: String? = null, val item: ItemInfo? = null)

@Serializable
data class ItemsListResult(val data: List<ItemRecord> = emptyList())

@Serializable
data class TurnRef(val id: String = "", val status: String? = null)

@Serializable
data class TurnParams(val turn: TurnRef? = null)

@Serializable
data class CommandExecution(
    val command: String? = null,
    val output: String? = null,
    val cwd: String? = null,
    val status: String? = null,
    val exitCode: Int? = null,
    val durationMs: Long? = null,
)

@Serializable
data class FileChangeEntry(
    val path: String? = null,
    val diff: String? = null,
    val status: String? = null,
)

@Serializable
data class FileChange(val changes: List<FileChangeEntry> = emptyList())

/** One `UserInput` entry of a persisted `userMessage` item. */
@Serializable
data class UserContent(val type: String? = null, val text: String? = null, val path: String? = null)

/**
 * Flat shape of a `ThreadItem` in app-server 0.172 (`agentMessage.text`,
 * `commandExecution.command`/`aggregatedOutput`, `fileChange.changes` all live
 * at the top level). The nested variants are kept for older/legacy payloads.
 */
@Serializable
data class ItemInfo(
    val id: String = "",
    val type: String = "",
    val text: String? = null,
    val content: List<UserContent> = emptyList(),
    val command: String? = null,
    val aggregatedOutput: String? = null,
    val output: String? = null,
    val exitCode: Int? = null,
    val durationMs: Long? = null,
    val cwd: String? = null,
    val changes: List<FileChangeEntry> = emptyList(),
    val commandExecution: CommandExecution? = null,
    val fileChange: FileChange? = null,
    val status: String? = null,
) {
    val effectiveText: String
        get() = text ?: content.mapNotNull { it.text }.joinToString("\n")

    val effectiveCommand: String?
        get() = command ?: commandExecution?.command

    val effectiveOutput: String?
        get() = aggregatedOutput ?: output ?: commandExecution?.output

    val effectiveStatus: String?
        get() = status ?: commandExecution?.status

    val effectiveChanges: List<FileChangeEntry>
        get() = if (changes.isNotEmpty()) changes else fileChange?.changes.orEmpty()

    val effectiveDurationMs: Long
        get() = durationMs ?: commandExecution?.durationMs ?: 0L
}

@Serializable
data class ItemParams(
    val item: ItemInfo? = null,
    val delta: String? = null,
    val itemId: String? = null,
    val threadId: String? = null,
    val turnId: String? = null,
)

@Serializable
data class ApprovalParams(
    val command: String? = null,
    val reason: String? = null,
    val cwd: String? = null,
    val item: ItemInfo? = null,
    val changes: List<FileChangeEntry>? = null,
    val approvalId: String? = null,
    val kind: String? = null,
    val threadId: String? = null,
    val turnId: String? = null,
)

@Serializable
data class LoginStartResult(
    val type: String? = null,
    val loginId: String? = null,
    val authUrl: String? = null,
    val verificationUrl: String? = null,
    val userCode: String? = null,
)

@Serializable
data class AccountState(
    val type: String? = null,
    val email: String? = null,
    val planType: String? = null,
    val requiresOpenaiAuth: Boolean = true,
) {
    val display: String
        get() = listOfNotNull(type, email?.takeIf { it.isNotBlank() }, planType).joinToString(" · ")
}

data class DeviceLogin(val loginId: String, val url: String, val code: String?)

/**
 * Stable identifier for the approval sheet title (P2-1, rodada 2): the codex
 * layer never emits UI text — AppViewModel/notifications map each kind to
 * localized `oc_approval_title_*` resources.
 */
enum class ApprovalTitleKind { COMMAND, FILE_CHANGE }

sealed interface UiEvent {
    data class ThreadStarted(val id: String, val threadId: String? = null) : UiEvent
    data class TurnStarted(val id: String, val threadId: String? = null) : UiEvent
    data class MessageDelta(
        val itemId: String,
        val delta: String,
        val threadId: String? = null,
        val turnId: String? = null,
    ) : UiEvent
    data class CommandOutput(
        val itemId: String,
        val chunk: String,
        val threadId: String? = null,
        val turnId: String? = null,
    ) : UiEvent
    data class ItemStarted(
        val item: ItemInfo,
        val threadId: String? = null,
        val turnId: String? = null,
    ) : UiEvent
    data class ItemCompleted(
        val item: ItemInfo,
        val threadId: String? = null,
        val turnId: String? = null,
    ) : UiEvent
    data class TurnCompleted(
        val status: String,
        val message: String?,
        val turnId: String? = null,
        val threadId: String? = null,
    ) : UiEvent
    data class Approval(
        val requestId: Long,
        /** Stable id — the UI resolves the localized title (`oc_approval_title_*`). */
        val titleKind: ApprovalTitleKind,
        val command: String,
        /** Server-provided reason; null = UI shows the localized default. */
        val reason: String?,
        val kind: String,
        val threadId: String? = null,
        val turnId: String? = null,
    ) : UiEvent
    data class LoginCompleted(
        val success: Boolean,
        val error: String?,
        val loginId: String? = null,
    ) : UiEvent
    data class AccountUpdated(
        val authMode: String?,
        val planType: String?,
        val reason: String? = null,
    ) : UiEvent
    data class Error(val message: String) : UiEvent
    /** The app-server process died; the UI must leave the "thinking" state. */
    data class RuntimeExited(val code: Int) : UiEvent
}
