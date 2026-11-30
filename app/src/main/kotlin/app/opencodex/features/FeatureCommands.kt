package app.opencodex.features

/** Slash-menu entries. These are app-server operations, never shell commands. */
enum class FeatureCommandId {
    NEW, RESUME, FORK, COMPACT, DIFF, REVIEW, INIT, STATUS;

    /** Wire label (`/new`, `/diff`): command syntax, locale-neutral by design. */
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

/**
 * Local availability block. The features layer NEVER emits UI text: the UI
 * maps these ids to localized resources (P2-1, rodada 2).
 */
enum class FeatureCommandBlock {
    /** Needs an open thread (e.g. fork/compact/diff/review/init). */
    NEEDS_THREAD,

    /** Needs an idle turn — another turn is streaming. */
    TURN_BUSY,
}

data class FeatureCommand(
    val id: FeatureCommandId,
    val method: String,
    val enabled: Boolean,
    /** Raw reason from the app-server capability map — technical detail, shown as-is. */
    val serverReason: String? = null,
    /** Local block reason — the UI resolves the localized message. */
    val blocked: FeatureCommandBlock? = null,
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
    data class State(val enabled: Boolean, val serverReason: String?, val blocked: FeatureCommandBlock?)

    fun state(method: String, needsThread: Boolean = false, needsIdle: Boolean = false): State {
        val reason = disabled[method]
        val noThread = needsThread && threadId.isNullOrBlank()
        val busy = needsIdle && thinking
        return when {
            reason != null -> State(false, reason, null)
            noThread -> State(false, null, FeatureCommandBlock.NEEDS_THREAD)
            busy -> State(false, null, FeatureCommandBlock.TURN_BUSY)
            else -> State(true, null, null)
        }
    }

    fun cmd(id: FeatureCommandId, method: String, st: State) =
        FeatureCommand(id, method, st.enabled, st.serverReason, st.blocked)

    return listOf(
        cmd(FeatureCommandId.NEW, FeatureProtocol.THREAD_START, state(FeatureProtocol.THREAD_START)),
        cmd(FeatureCommandId.RESUME, "thread/resume", state("thread/resume")),
        cmd(FeatureCommandId.FORK, FeatureProtocol.THREAD_FORK, state(FeatureProtocol.THREAD_FORK, needsThread = true)),
        cmd(FeatureCommandId.COMPACT, FeatureProtocol.THREAD_COMPACT_START,
            state(FeatureProtocol.THREAD_COMPACT_START, needsThread = true)),
        cmd(FeatureCommandId.DIFF, FeatureProtocol.THREAD_TURNS_LIST,
            state(FeatureProtocol.THREAD_TURNS_LIST, needsThread = true)),
        cmd(FeatureCommandId.REVIEW, FeatureProtocol.REVIEW_START,
            state(FeatureProtocol.REVIEW_START, needsThread = true, needsIdle = true)),
        cmd(FeatureCommandId.INIT, FeatureProtocol.FS_WRITE_FILE, state(FeatureProtocol.FS_WRITE_FILE, needsThread = true)),
        cmd(FeatureCommandId.STATUS, FeatureProtocol.CONFIG_READ, state(FeatureProtocol.CONFIG_READ)),
    )
}

/**
 * BUG-004: filtro do menu `/` digitado (paridade com o `command_popup` do
 * Codex TUI). Regra pura e testável: ignora o `/` inicial e a caixa; comandos
 * cujo nome COMEÇA com a busca vêm primeiro, os que só CONTÊM vêm depois
 * (`/mo` mostra `/model` antes de qualquer outro match parcial). Query vazia
 * = lista completa na ordem do registro (mais usados primeiro).
 */
fun filterSlashCommands(commands: List<FeatureCommand>, query: String): List<FeatureCommand> {
    val q = query.trim().trimStart('/').lowercase()
    if (q.isEmpty()) return commands
    val (prefix, contains) = commands.partition { command ->
        command.id.label.removePrefix("/").lowercase().startsWith(q)
    }
    val rest = commands.filter { command ->
        val name = command.id.label.removePrefix("/").lowercase()
        !name.startsWith(q) && name.contains(q)
    }
    return prefix + rest
}

/**
 * Achado A3 do Crítico (R1): a SUBMISSÃO do texto (botão Enviar/IME) com o
 * menu `/` aberto deve EXECUTAR o comando — no Codex TUI submeter `/new`
 * executa, nunca envia o literal ao modelo. Regra pura e testável: o texto
 * trimado casa EXATAMENTE com o label de um comando selecionável do popup
 * (habilitado) → retorna o comando; caso contrário → null (envio normal).
 * A rota por Enter/tab do teclado físico usa o índice selecionado; por toque/
 * IME usa o texto exato — as duas rotas convergem em `pickSlash`.
 */
fun resolveSlashSubmission(
    text: String,
    commands: List<FeatureCommand>,
    popupOpen: Boolean,
): FeatureCommand? {
    if (!popupOpen) return null
    val submitted = text.trim()
    if (submitted.isEmpty()) return null
    return commands
        .filter { it.enabled }
        .firstOrNull { it.id.label.equals(submitted, ignoreCase = true) }
}
