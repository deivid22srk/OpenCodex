package app.opencodex.codex

/**
 * Pure turn state machine shared by the client event handler and the UI.
 *
 * It owns the ordering/deduplication rules (deltas, item completion, stale
 * events from another thread/turn) and returns a list of effects the ViewModel
 * applies to its message list. No Android/Coroutine dependency on purpose:
 * every rule is unit tested.
 */
class TurnStateMachine {
    data class State(
        val turnId: String? = null,
        val active: Boolean = false,
        val streamingItemId: String? = null,
        val threadId: String? = null,
        val seenItems: Set<String> = emptySet(),
        val pendingApprovalId: Long? = null,
    )

    sealed interface Effect {
        data class BeginStream(val itemId: String, val delta: String) : Effect
        data class AppendStream(val itemId: String, val delta: String) : Effect
        /** The completed item text is authoritative; replace streamed deltas. */
        data class FinishStream(val itemId: String, val finalText: String) : Effect
        data class DropStream(val itemId: String) : Effect
        /**
         * Insert or replace by item id — a repeated completion never duplicates.
         * [threadId] é o threadId REAL do evento (achado A5b do Crítico R1):
         * propagado até o VM para a mensagem nascer na thread certa mesmo se
         * `activeThread` mudou no meio do turno.
         */
        data class UpsertItem(val item: ItemInfo, val threadId: String? = null) : Effect
        data object EndTurn : Effect
    }

    private var state = State()
    fun snapshot(): State = state

    /** Called when the user opens/creates another conversation. */
    fun selectThread(threadId: String?): List<Effect> {
        val effects = closeStream()
        state = State(threadId = threadId)
        return effects + Effect.EndTurn
    }

    /** Arms the watchdog when `turn/start` succeeded but `turn/started` is late. */
    fun arm(threadId: String?) {
        state = state.copy(active = true, turnId = null, threadId = threadId ?: state.threadId)
    }

    fun onTurnStarted(turnId: String, threadId: String?): List<Effect> {
        if (!accepts(threadId, null)) return emptyList()
        state = state.copy(
            turnId = turnId,
            active = true,
            streamingItemId = null,
            threadId = threadId ?: state.threadId,
        )
        return emptyList()
    }

    fun onItemStarted(itemId: String, threadId: String?, turnId: String?): List<Effect> {
        if (!accepts(threadId, turnId)) return emptyList()
        state = state.copy(seenItems = state.seenItems + itemId)
        return emptyList()
    }

    fun onDelta(itemId: String, delta: String, threadId: String?, turnId: String?): List<Effect> {
        if (!accepts(threadId, turnId) || delta.isEmpty()) return emptyList()
        val current = state.streamingItemId
        state = state.copy(seenItems = state.seenItems + itemId)
        return when (current) {
            itemId -> listOf(Effect.AppendStream(itemId, delta))
            null -> {
                state = state.copy(streamingItemId = itemId)
                listOf(Effect.BeginStream(itemId, delta))
            }
            else -> {
                // A second message started before the first completed: close
                // the old bubble instead of appending to the wrong one.
                state = state.copy(streamingItemId = itemId)
                listOf(Effect.DropStream(current), Effect.BeginStream(itemId, delta))
            }
        }
    }

    fun onItemCompleted(item: ItemInfo, threadId: String?, turnId: String?): List<Effect> {
        if (!accepts(threadId, turnId)) return emptyList()
        val effects = mutableListOf<Effect>()
        val streaming = state.streamingItemId
        if (streaming == item.id) {
            state = state.copy(streamingItemId = null)
            if (item.type == "agentMessage" && item.effectiveText.isNotBlank()) {
                effects += Effect.FinishStream(item.id, item.effectiveText)
            } else {
                effects += Effect.DropStream(item.id)
            }
        }
        when (item.type) {
            "agentMessage" -> {
                if (item.effectiveText.isNotBlank() && streaming != item.id) {
                    effects += Effect.UpsertItem(item, threadId)
                }
            }
            "userMessage", "commandExecution", "fileChange" ->
                effects += Effect.UpsertItem(item, threadId)
        }
        state = state.copy(seenItems = state.seenItems + item.id)
        return effects
    }

    fun onTurnCompleted(
        status: String,
        message: String?,
        turnId: String?,
        threadId: String?,
    ): List<Effect> {
        if (!accepts(threadId, turnId)) return emptyList()
        val effects = closeStream().toMutableList()
        state = state.copy(active = false, turnId = null, pendingApprovalId = null)
        effects += Effect.EndTurn
        return effects
    }

    fun onTimeout(): List<Effect> {
        if (!state.active) return emptyList()
        return onTurnCompleted("failed", "Tempo esgotado", state.turnId, state.threadId)
    }

    fun onTransportClosed(): List<Effect> {
        val effects = closeStream().toMutableList()
        state = State(threadId = state.threadId)
        effects += Effect.EndTurn
        return effects
    }

    fun onApprovalRequested(requestId: Long) {
        state = state.copy(pendingApprovalId = requestId)
    }

    /** Clears and returns the approval the UI must answer before interrupting. */
    fun onApprovalResolved(): Long? {
        val id = state.pendingApprovalId
        state = state.copy(pendingApprovalId = null)
        return id
    }

    private fun closeStream(): List<Effect> =
        state.streamingItemId?.let { listOf(Effect.DropStream(it)) } ?: emptyList()

    private fun accepts(threadId: String?, turnId: String?): Boolean {
        val current = state
        if (threadId != null && current.threadId != null && threadId != current.threadId) return false
        if (turnId != null && current.turnId != null && turnId != current.turnId) return false
        return true
    }

    /**
     * Achado A2 do Crítico (R1): expõe a regra de aceitação para o VM
     * condicionar o REARM do watchdog aos eventos que pertencem de fato ao
     * turno ativo — eventos órfãos de outro thread/turno NÃO provam vida.
     */
    fun ownsEvent(threadId: String?, turnId: String?): Boolean = accepts(threadId, turnId)
}
