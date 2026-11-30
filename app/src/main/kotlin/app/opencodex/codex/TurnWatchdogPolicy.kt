package app.opencodex.codex

/**
 * Política PURA do watchdog de turno (BUG-001a, revisada pelo Crítico R1 —
 * achados A1/A2). Unit-testável sem Android: [TurnStateMachineTest]-style.
 *
 * Regra: um turno ativo só é morto por OCIOSIDADE. Toda atividade pertencente
 * ao turno ativo (aceita por [TurnStateMachine]) REARMA o watchdog; eventos
 * órfãos de outro thread/turno NÃO provam vida e não rearmam.
 */
object TurnWatchdogPolicy {

    /**
     * @param event      evento recebido do app-server.
     * @param accepted   o TurnStateMachine aceitou o evento (pertence ao
     *                   thread/turno ativo — `ownsEvent`).
     * @param turnActive o snapshot do turno está ativo.
     * @return true se o watchdog deve ser REARMADO após o evento.
     */
    fun reArmAfter(event: UiEvent, accepted: Boolean, turnActive: Boolean): Boolean {
        if (!turnActive || !accepted) return false
        return when (event) {
            is UiEvent.TurnStarted -> true
            is UiEvent.MessageDelta -> true
            is UiEvent.ItemStarted -> true
            is UiEvent.ItemCompleted -> true
            // BUG-001a: output de comando prova vida — `apt-get install` longo
            // emite apenas outputDelta; sem rearm aqui o turno morria aos 3 min.
            is UiEvent.CommandOutput -> true
            is UiEvent.Approval -> true
            is UiEvent.TurnCompleted -> false
            is UiEvent.RuntimeExited -> false
            is UiEvent.Error -> false
            is UiEvent.ThreadStarted -> false
            is UiEvent.LoginCompleted -> false
            is UiEvent.AccountUpdated -> false
        }
    }
}
