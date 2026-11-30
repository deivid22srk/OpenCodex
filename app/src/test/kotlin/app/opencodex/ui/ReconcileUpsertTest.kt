package app.opencodex.ui

import app.opencodex.data.ChatMessage
import app.opencodex.data.MessageKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regressão do BUG-002 (docs/bugfix/BUG_REPORT.md): o app-server faz ECO do
 * userMessage (item/started + item/completed com ID do servidor — evidência
 * em scripts/bugfix/app_server_matrix.py, events-*.jsonl). A reconciliação
 * pura [reconcileUpsert] substitui a mensagem otimista (`u-*`) pelo eco em
 * vez de anexar uma segunda bolha.
 */
class ReconcileUpsertTest {

    private fun user(id: String, body: String, thread: String = "t1") = ChatMessage(
        id = id, threadId = thread, author = "Você", body = body, fromUser = true,
    )

    private fun agent(id: String, body: String, thread: String = "t1") = ChatMessage(
        id = id, threadId = thread, author = "Codex", body = body, fromUser = false,
    )

    @Test
    fun `eco do userMessage substitui a mensagem otimista em vez de duplicar`() {
        val messages = listOf(
            agent("a1", "resposta anterior"),
            user("u-1700000000000", "ola"),
        )
        val echo = user("item_server_01", "ola")
        val result = reconcileUpsert(messages, echo)
        assertEquals(2, result.size)
        assertEquals("item_server_01", result[1].id)
        assertTrue(result.none { it.id.startsWith("u-") })
    }

    @Test
    fun `envios repetidos com mesmo corpo são reconciliados um a um (FIFO)`() {
        val messages = listOf(
            user("u-1", "ola"),
            agent("a1", "resposta 1"),
            user("u-2", "ola"),
        )
        // Primeiro eco: substitui a OTIMISTA MAIS ANTIGA (u-1).
        var result = reconcileUpsert(messages, user("srv-1", "ola"))
        assertEquals(listOf("srv-1", "a1", "u-2"), result.map { it.id })
        // Segundo eco: substitui a otimista restante (u-2).
        result = reconcileUpsert(result, user("srv-2", "ola"))
        assertEquals(listOf("srv-1", "a1", "srv-2"), result.map { it.id })
    }

    @Test
    fun `upsert por id existente substitui sem anexar`() {
        val messages = listOf(user("u-1", "ola"), agent("srv-a", "parcial"))
        val result = reconcileUpsert(messages, agent("srv-a", "parcial + final"))
        assertEquals(2, result.size)
        assertEquals("parcial + final", result[1].body)
    }

    @Test
    fun `mensagem do servidor sem otimista pendente é anexada normalmente`() {
        val result = reconcileUpsert(emptyList(), user("srv-1", "importada do histórico"))
        assertEquals(1, result.size)
    }

    @Test
    fun `eco de OUTRA thread não substitui otimista desta thread`() {
        val messages = listOf(user("u-1", "ola", thread = "t1"))
        val result = reconcileUpsert(messages, user("srv-x", "ola", thread = "t9"))
        assertEquals(2, result.size)
    }

    @Test
    fun `whitespace divergente entre otimista e eco NÃO duplica bolha (A5a)`() {
        val messages = listOf(user("u-1", "ola mundo"))
        val result = reconcileUpsert(messages, user("srv-2", "ola mundo "))
        assertEquals(1, result.size)
        assertEquals("srv-2", result[0].id)
    }

    @Test
    fun `whitespace interno divergente também é normalizado (A5a)`() {
        val messages = listOf(user("u-1", "ola  mundo"))
        val result = reconcileUpsert(messages, user("srv-2", "ola mundo"))
        assertEquals(1, result.size)
    }

    @Test
    fun `item de comando nunca é reconciliado por conteúdo`() {
        val messages = listOf(user("u-1", "ls"))
        val commandItem = ChatMessage(
            id = "srv-cmd", threadId = "t1", author = "Codex", body = "",
            fromUser = false, kind = MessageKind.COMMAND,
        )
        val result = reconcileUpsert(messages, commandItem)
        assertEquals(2, result.size)
    }
}
