package app.opencodex.codex

import app.opencodex.codex.TurnStateMachine.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TurnStateMachineTest {
    private fun machineInTurn(thread: String = "t1"): TurnStateMachine =
        TurnStateMachine().apply { onTurnStarted("turn-1", thread) }

    @Test
    fun `deltas accumulate in order and completion replaces them with authoritative text`() {
        val machine = machineInTurn()
        assertEquals(
            listOf(Effect.BeginStream("i1", "Olá"), Effect.AppendStream("i1", " mundo")),
            machine.onDelta("i1", "Olá", "t1", "turn-1") +
                machine.onDelta("i1", " mundo", "t1", "turn-1"),
        )
        val item = ItemInfo(id = "i1", type = "agentMessage", text = "Olá mundo")
        assertEquals(
            listOf(Effect.FinishStream("i1", "Olá mundo")),
            machine.onItemCompleted(item, "t1", "turn-1"),
        )
        assertTrue(machine.snapshot().active)
        assertEquals(null, machine.snapshot().streamingItemId)
    }

    @Test
    fun `stale events from another thread or turn are ignored`() {
        val machine = machineInTurn()
        assertTrue(machine.onDelta("old", "x", "t0", "turn-0").isEmpty())
        assertTrue(machine.onDelta("new", "ok", "t1", "turn-1").isNotEmpty())
        assertTrue(machine.onItemCompleted(ItemInfo("old", "agentMessage", text = "x"), "t0", null).isEmpty())
        assertEquals("new", machine.snapshot().streamingItemId)
    }

    @Test
    fun `second streaming item drops the first one`() {
        val machine = machineInTurn()
        machine.onDelta("i1", "a", "t1", "turn-1")
        assertEquals(
            listOf(Effect.DropStream("i1"), Effect.BeginStream("i2", "b")),
            machine.onDelta("i2", "b", "t1", "turn-1"),
        )
    }

    @Test
    fun `repeated item completion upserts the same id instead of duplicating`() {
        val machine = machineInTurn()
        val item = ItemInfo(id = "c1", type = "commandExecution", command = "ls", status = "completed")
        val first = machine.onItemCompleted(item, "t1", "turn-1")
        val second = machine.onItemCompleted(item, "t1", "turn-1")
        assertEquals(first, second)
        assertTrue(first.single() is Effect.UpsertItem)
        assertEquals(1, machine.snapshot().seenItems.size)
    }

    @Test
    fun `flat command and file items are understood`() {
        val machine = machineInTurn()
        val command = ItemInfo(
            id = "c1",
            type = "commandExecution",
            command = "git status",
            aggregatedOutput = "clean",
            exitCode = 0,
            status = "completed",
        )
        val file = ItemInfo(
            id = "f1",
            type = "fileChange",
            changes = listOf(FileChangeEntry("/a.txt", "+linha")),
            status = "completed",
        )
        val effects = machine.onItemCompleted(command, "t1", "turn-1") +
            machine.onItemCompleted(file, "t1", "turn-1")
        assertEquals(2, effects.size)
        assertEquals("git status", (effects[0] as Effect.UpsertItem).item.effectiveCommand)
        assertEquals("clean", (effects[0] as Effect.UpsertItem).item.effectiveOutput)
        assertEquals("/a.txt", (effects[1] as Effect.UpsertItem).item.effectiveChanges.first().path)
        assertEquals("+linha", (effects[1] as Effect.UpsertItem).item.effectiveChanges.first().diff)
    }

    @Test
    fun `timeout and transport close always end the turn`() {
        val machine = machineInTurn()
        machine.onDelta("i1", "parcial", "t1", "turn-1")
        assertEquals(
            listOf(Effect.DropStream("i1"), Effect.EndTurn),
            machine.onTimeout(),
        )
        assertFalse(machine.snapshot().active)

        machine.onTurnStarted("turn-2", "t1")
        machine.onDelta("i2", "x", "t1", "turn-2")
        assertEquals(listOf(Effect.DropStream("i2"), Effect.EndTurn), machine.onTransportClosed())
        assertFalse(machine.snapshot().active)
    }

    @Test
    fun `approval id is remembered and cleared once`() {
        val machine = machineInTurn()
        machine.onApprovalRequested(42L)
        assertEquals(42L, machine.onApprovalResolved())
        assertEquals(null, machine.onApprovalResolved())
    }

    @Test
    fun `user message history text comes from flat content`() {
        val item = ItemInfo(
            id = "u1",
            type = "userMessage",
            content = listOf(UserContent(type = "text", text = "pergunta")),
        )
        assertEquals("pergunta", item.effectiveText)
    }
}
