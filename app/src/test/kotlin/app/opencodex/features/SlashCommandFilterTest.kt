package app.opencodex.features

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regressão do BUG-004 (docs/bugfix/BUG_REPORT.md): filtro do menu `/`
 * digitado — paridade com o `command_popup` do Codex TUI (busca por prefixo
 * primeiro, depois por substring; query vazia = lista completa).
 */
class SlashCommandFilterTest {

    private val commands = featureCommands(
        threadId = "t1",
        thinking = false,
        disabled = emptyMap(),
    )

    @Test
    fun `query vazia devolve a lista completa na ordem do registro`() {
        assertEquals(
            listOf("/new", "/resume", "/fork", "/compact", "/diff", "/review", "/init", "/status"),
            filterSlashCommands(commands, "").map { it.id.label },
        )
        assertEquals(
            listOf("/new", "/resume", "/fork", "/compact", "/diff", "/review", "/init", "/status"),
            filterSlashCommands(commands, "/").map { it.id.label },
        )
    }

    @Test
    fun `prefixo filtra em tempo real`() {
        assertEquals(
            listOf("/resume", "/review"),
            filterSlashCommands(commands, "/re").map { it.id.label },
        )
        assertEquals(
            listOf("/fork"),
            filterSlashCommands(commands, "fo").map { it.id.label },
        )
    }

    @Test
    fun `prefixo tem prioridade sobre substring`() {
        val result = filterSlashCommands(commands, "iew")
        assertEquals(listOf("/review"), result.map { it.id.label })
    }

    @Test
    fun `busca é insensível à caixa`() {
        assertEquals(
            listOf("/new"),
            filterSlashCommands(commands, "/NEW").map { it.id.label },
        )
    }

    @Test
    fun `nada correspondente devolve lista vazia (estado vazio no popup)`() {
        assertTrue(filterSlashCommands(commands, "zzz").isEmpty())
    }

    @Test
    fun `todos os comandos do registro têm label de wire exclusivo`() {
        val labels = commands.map { it.id.label }
        assertEquals(labels.size, labels.toSet().size)
        assertTrue(labels.all { it.startsWith("/") })
    }
}
