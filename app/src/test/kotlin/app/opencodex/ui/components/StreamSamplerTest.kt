package app.opencodex.ui.components

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P1-1 (rodada 1, problema 1 / BUG #14): amostragem do corpo em streaming.
 * Garante (1) coalescimento — no máximo ~1 atualização por janela mesmo com
 * deltas mais frequentes — e (2) convergência — o sink sempre vê o texto
 * final exato quando o streaming termina.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StreamSamplerTest {

    /** Deltas rápidos (< janela) são coalescidos: não vira re-parse por delta. */
    @Test
    fun `rapid deltas are coalesced into at most one update per window`() = runTest {
        var source = ""
        var streaming = true
        val shown = mutableListOf<String>()
        val job = launch {
            sampleStreamedText(
                intervalMs = 120,
                isStreaming = { streaming },
                latest = { source },
                sink = { shown += it },
            )
        }
        runCurrent()
        assertEquals("nada é emitido antes da 1ª janela", 0, shown.size)

        // 12 deltas de 10ms = 120ms = UMA janela: no máximo ~1 amostra.
        // (Throttle quebrado = re-parse por delta = 12 amostras.)
        repeat(12) { source += "x"; advanceTimeBy(10); runCurrent() }
        assertTrue("coalesceu em ${shown.size} atualizações (esperado <= 2)", shown.size <= 2)
        assertTrue(shown.isNotEmpty())

        streaming = false
        advanceTimeBy(120)
        runCurrent()
        job.cancel()
        assertEquals("estado final exato no sink", source, shown.last())
    }

    /** Deltas espaçados são amostrados ~1×/janela; flush final garante convergência. */
    @Test
    fun `steady deltas sample once per window and converge to final text`() = runTest {
        var source = "v1"
        var streaming = true
        val shown = mutableListOf<String>()
        val job = launch {
            sampleStreamedText(
                intervalMs = 120,
                isStreaming = { streaming },
                latest = { source },
                sink = { shown += it },
            )
        }
        advanceTimeBy(120); runCurrent()
        assertEquals(1, shown.size)
        assertEquals("v1", shown[0])

        source = "v2"
        advanceTimeBy(10); runCurrent()
        assertEquals("fora da janela: nada novo", 1, shown.size)

        advanceTimeBy(110); runCurrent()
        assertEquals("uma amostra por janela", 2, shown.size)
        assertEquals("v2", shown[1])

        streaming = false
        advanceTimeBy(120); runCurrent() // delay pendente encerra o loop + flush final
        job.cancel()
        // O sink pode receber o valor estável repetido (não invalida recomposição
        // — política de igualdade estrutural); o que importa: convergiu para o
        // texto final exato e não houve amostra por delta.
        assertEquals("v2", shown.last())
        assertTrue("no máximo 1 amostra por janela (4 janelas)", shown.size <= 4)
        assertEquals("v1", shown.first())
    }
}
