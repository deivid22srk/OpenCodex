package app.opencodex.data

/** A coloured "blob" agent, as shown in the reference screenshots. */
data class Agent(
    val id: String,
    val name: String,
    val role: String,
    val color: Long,
    val badge: Int = 0,
)

data class Thread(
    val id: String,
    val agentId: String,
    val title: String,
    val preview: String,
    val time: String,
    val unread: Int = 0,
)

enum class MessageKind { TEXT, COMMAND, DIFF, PLAN, SYSTEM }

enum class CommandStatus { RUNNING, DONE, FAILED }

/**
 * Estado vivo do turno, no espírito do indicador do Codex Desktop:
 * rótulo curto do que o agente está fazendo AGORA ("Executando comando",
 * "Editando arquivo", "Analisando"), contagem e linha `Working (12s)`.
 */
data class TurnActivity(
    val label: String,
    val detail: String? = null,
    val startedAtMs: Long = 0L,
)

data class CommandInfo(
    val command: String,
    val output: String = "",
    val status: CommandStatus = CommandStatus.RUNNING,
    val durationMs: Long = 0,
    /** Exit code quando o Codex informa (usado no selo "Saiu (N)"). */
    val exitCode: Int? = null,
)

data class DiffInfo(
    val path: String,
    val patch: String,
    val added: Int = 0,
    val removed: Int = 0,
)

data class ChatMessage(
    val id: String,
    val threadId: String,
    val author: String,
    val body: String,
    val fromUser: Boolean,
    val time: String = "9:30",
    val kind: MessageKind = MessageKind.TEXT,
    val command: CommandInfo? = null,
    val diff: DiffInfo? = null,
    val streaming: Boolean = false,
    /** Resumo de turno concluído ("Trabalhou por 2 min 30 s"), como o Codex. */
    val turnSummary: String? = null,
)

data class ApprovalRequest(
    val id: String,
    val title: String,
    val command: String,
    val reason: String,
    val kind: String = "command_execution",
)

enum class ApprovalChoice { ONCE, ALWAYS, DENY }

data class Project(
    val id: String,
    val name: String,
    val path: String,
    val updated: String,
)

data class SetupStep(
    val title: String,
    val detail: String,
    val progress: Float = 0f,
    val state: State = State.PENDING,
) {
    enum class State { PENDING, RUNNING, DONE, ERROR }
}
