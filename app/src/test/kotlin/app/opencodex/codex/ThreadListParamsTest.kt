package app.opencodex.codex

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Regressão do BUG-003 (docs/bugfix/BUG_REPORT.md) — payload EXATO de
 * `thread/list` exigido pelo Crítico R1 (achado A1: suíte citada que não
 * existia). O bug REAL foi provado com o binário oficial: threads do
 * app-server ficam com `source = "vscode"` e o filtro `sourceKinds`
 * ["appServer","cli"] excluía as conversas do próprio usuário.
 */
class ThreadListParamsTest {

    @Test
    fun `payload não contém sourceKinds (todas as fontes retornam)`() {
        val params = threadListParams().jsonObject
        assertFalse(
            "sourceKinds exclui as threads do próprio app (source=vscode)",
            params.containsKey("sourceKinds"),
        )
    }

    @Test
    fun `payload mantém ordenação e limite`() {
        val params = threadListParams().jsonObject
        assertEquals(50, (params["limit"] as JsonPrimitive).content.toLongOrNull())
        assertEquals("updated_at", (params["sortKey"] as JsonPrimitive).content)
        assertEquals("desc", (params["sortDirection"] as JsonPrimitive).content)
    }
}
