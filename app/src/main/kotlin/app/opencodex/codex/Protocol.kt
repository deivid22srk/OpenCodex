package app.opencodex.codex

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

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

@Serializable
data class ItemInfo(
    val id: String = "",
    val type: String = "",
    val text: String? = null,
    val commandExecution: CommandExecution? = null,
    val fileChange: FileChange? = null,
    val status: String? = null,
)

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

sealed interface UiEvent {
    data class ThreadStarted(val id: String) : UiEvent
    data class TurnStarted(val id: String) : UiEvent
    data class MessageDelta(val itemId: String, val delta: String) : UiEvent
    data class CommandOutput(val itemId: String, val chunk: String) : UiEvent
    data class ItemCompleted(val item: ItemInfo) : UiEvent
    data class ItemStarted(val item: ItemInfo) : UiEvent
    data class TurnCompleted(val status: String, val message: String?) : UiEvent
    data class Approval(
        val requestId: Long,
        val title: String,
        val command: String,
        val reason: String,
        val kind: String,
    ) : UiEvent
    data class LoginCompleted(val success: Boolean, val error: String?) : UiEvent
    data class AccountUpdated(val authMode: String?, val planType: String?) : UiEvent
    data class Error(val message: String) : UiEvent
}
