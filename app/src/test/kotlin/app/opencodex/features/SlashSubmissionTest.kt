package app.opencodex.features

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Regressão do achado A3 do Crítico R1 (BUG-004/paridade): SUBMETER texto
 * com o menu `/` aberto EXECUTA o comando — nunca envia o literal "/cmd" ao
 * modelo (comportamento do command_popup do Codex TUI).
 */
class SlashSubmissionTest {

    private val commands = featureCommands(
        threadId = "t1",
        thinking = false,
        disabled = emptyMap(),
    )

    @Test
    fun `texto exato do comando com popup aberto executa o comando`() {
        val command = resolveSlashSubmission("/new", commands, popupOpen = true)
        assertEquals(FeatureCommandId.NEW, command?.id)
    }

    @Test
    fun `submissão é insensível à caixa e aceita trailing whitespace (IME)`() {
        // O IME Android insere "\n" — o ComposerBar trimA antes do onSend.
        assertEquals(FeatureCommandId.NEW, resolveSlashSubmission(" /NEW ", commands, true)?.id)
    }

    @Test
    fun `texto que não casa com comando nenhum segue como mensagem normal`() {
        assertNull(resolveSlashSubmission("/novo", commands, true))
        assertNull(resolveSlashSubmission("explica o /new", commands, true))
    }

    @Test
    fun `popup fechado nunca intercepta (usuário quer enviar o literal)`() {
        assertNull(resolveSlashSubmission("/new", commands, popupOpen = false))
    }

    @Test
    fun `comando DESABILITADO nunca é executado pela submissão (A4)`() {
        val disabled = featureCommands(
            threadId = null, // FORK/COMPACT/DIFF/REVIEW/INIT exigem thread
            thinking = false,
            disabled = emptyMap(),
        )
        assertNull(resolveSlashSubmission("/fork", disabled, true))
        assertEquals(FeatureCommandId.NEW, resolveSlashSubmission("/new", disabled, true)?.id)
    }

    @Test
    fun `turno ocupado bloqueia o comando review pela submissão também`() {
        val busy = featureCommands(threadId = "t1", thinking = true, disabled = emptyMap())
        assertNull(resolveSlashSubmission("/review", busy, true))
    }
}
