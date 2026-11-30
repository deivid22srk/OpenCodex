package app.opencodex.codex

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regressão do BUG-001a (docs/bugfix/BUG_REPORT.md) — política PURA do
 * watchdog, exigida pelo Crítico R1 (achado A1: suíte citada que não existia;
 * achado A2: ItemStarted sem rearm + rearm incondicional em eventos órfãos).
 */
class TurnWatchdogPolicyTest {

    private fun machineInTurn(thread: String = "t1", turn: String = "turn-1"): TurnStateMachine =
        TurnStateMachine().apply { onTurnStarted(turn, thread) }

    @Test
    fun `output de comando prova vida e rearma o watchdog`() {
        val event = UiEvent.CommandOutput("item-1", "chunk", "t1", "turn-1")
        assertTrue(TurnWatchdogPolicy.reArmAfter(event, accepted = true, turnActive = true))
    }

    @Test
    fun `item que INICIA prova vida (build silencioso sem output)`() {
        val item = ItemInfo(id = "i1", type = "commandExecution", command = "make")
        val event = UiEvent.ItemStarted(item, "t1", "turn-1")
        assertTrue(TurnWatchdogPolicy.reArmAfter(event, accepted = true, turnActive = true))
    }

    @Test
    fun `item concluído prova vida`() {
        val item = ItemInfo(id = "i1", type = "commandExecution", command = "ls", status = "completed")
        val event = UiEvent.ItemCompleted(item, "t1", "turn-1")
        assertTrue(TurnWatchdogPolicy.reArmAfter(event, accepted = true, turnActive = true))
    }

    @Test
    fun `evento órfão de outro thread ou turno NÃO rearma (A2)`() {
        val event = UiEvent.CommandOutput("item-1", "chunk", "outro-thread", "turn-1")
        assertFalse(TurnWatchdogPolicy.reArmAfter(event, accepted = false, turnActive = true))
        val machine = machineInTurn()
        assertFalse(
            "ownsEvent deve recusar evento de outro thread",
            machine.ownsEvent("outro-thread", null),
        )
    }

    @Test
    fun `turno encerrado não rearma mais`() {
        val event = UiEvent.CommandOutput("item-1", "chunk", "t1", "turn-1")
        assertFalse(TurnWatchdogPolicy.reArmAfter(event, accepted = true, turnActive = false))
    }

    @Test
    fun `fim de turno e morte de transporte encerram o ciclo de rearm`() {
        val machine = machineInTurn()
        val completed = UiEvent.TurnCompleted("completed", null, "turn-1", "t1")
        assertFalse(TurnWatchdogPolicy.reArmAfter(completed, accepted = true, turnActive = machine.snapshot().active))
        val exited = UiEvent.RuntimeExited(0)
        assertFalse(TurnWatchdogPolicy.reArmAfter(exited, accepted = true, turnActive = true))
    }

    @Test
    fun `aprovação pendente também prova vida (usuário decidindo não mata o turno)`() {
        val event = UiEvent.Approval(
            requestId = 1L, titleKind = ApprovalTitleKind.COMMAND,
            command = "apt", reason = null, kind = "item/commandExecution/requestApproval",
            threadId = "t1", turnId = "turn-1",
        )
        assertTrue(TurnWatchdogPolicy.reArmAfter(event, accepted = true, turnActive = true))
    }
}
