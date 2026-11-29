package app.opencodex.features

/** Slash-menu entries. These are app-server operations, never shell commands. */
enum class FeatureCommandId {
    NEW, RESUME, FORK, COMPACT, DIFF, REVIEW, INIT, STATUS;

    val label: String
        get() = when (this) {
            NEW -> "/new"
            RESUME -> "/resume"
            FORK -> "/fork"
            COMPACT -> "/compact"
            DIFF -> "/diff"
            REVIEW -> "/review"
            INIT -> "/init"
            STATUS -> "/status"
        }
}

data class FeatureCommand(
    val id: FeatureCommandId,
    val description: String,
    val method: String,
    val enabled: Boolean,
    val reason: String? = null,
)

/**
 * Availability is computed from the generated-schema capability map: if the
 * server rejected a method on this connection, the button is disabled and
 * explains why instead of failing silently.
 */
fun featureCommands(
    threadId: String?,
    thinking: Boolean,
    disabled: Map<String, String>,
): List<FeatureCommand> {
    fun state(method: String, needsThread: Boolean = false, needsIdle: Boolean = false): Pair<Boolean, String?> {
        val reason = disabled[method]
        val noThread = needsThread && threadId.isNullOrBlank()
        val busy = needsIdle && thinking
        return when {
            reason != null -> false to reason
            noThread -> false to "Abra uma conversa para usar este comando."
            busy -> false to "Espere o turno atual terminar."
            else -> true to null
        }
    }

    fun cmd(
        id: FeatureCommandId,
        description: String,
        method: String,
        st: Pair<Boolean, String?>,
    ) = FeatureCommand(id, description, method, st.first, st.second)

    return listOf(
        cmd(FeatureCommandId.NEW, "Nova conversa", FeatureProtocol.THREAD_START, state(FeatureProtocol.THREAD_START)),
        cmd(FeatureCommandId.RESUME, "Reabrir conversa", "thread/resume", state("thread/resume")),
        cmd(FeatureCommandId.FORK, "Bifurcar conversa", FeatureProtocol.THREAD_FORK,
            state(FeatureProtocol.THREAD_FORK, needsThread = true)),
        cmd(FeatureCommandId.COMPACT, "Compactar histórico", FeatureProtocol.THREAD_COMPACT_START,
            state(FeatureProtocol.THREAD_COMPACT_START, needsThread = true)),
        cmd(FeatureCommandId.DIFF, "Ver diffs da conversa", FeatureProtocol.THREAD_TURNS_LIST,
            state(FeatureProtocol.THREAD_TURNS_LIST, needsThread = true)),
        cmd(FeatureCommandId.REVIEW, "Revisar alterações", FeatureProtocol.REVIEW_START,
            state(FeatureProtocol.REVIEW_START, needsThread = true, needsIdle = true)),
        cmd(FeatureCommandId.INIT, "Criar AGENTS.md", FeatureProtocol.FS_WRITE_FILE,
            state(FeatureProtocol.FS_WRITE_FILE, needsThread = true)),
        cmd(FeatureCommandId.STATUS, "Status da conta e modelo", FeatureProtocol.CONFIG_READ,
            state(FeatureProtocol.CONFIG_READ)),
    )
}
