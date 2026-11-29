package app.opencodex.codex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonLineParserTest {
    @Test
    fun `fragmented json line is reassembled`() {
        val parser = JsonLineParser()
        val json = """{"method":"item/agentMessage/delta","params":{"itemId":"i1","delta":"Olá"}}"""
        val parts = listOf(json.substring(0, 7), json.substring(7, 40), json.substring(40))
        val lines = parts.flatMap { parser.feed(it) } + parser.flush()
        assertEquals("lines=$lines", listOf(json), lines)
    }

    @Test
    fun `multiple documents in one chunk and CRLF are split correctly`() {
        val parser = JsonLineParser()
        val lines = parser.feed("{\"id\":1}\r\n{\"id\":2}\r\n{\"id\":3}")
        assertEquals("lines=$lines", listOf("{\"id\":1}", "{\"id\":2}"), lines)
        val last = parser.flush()
        assertEquals("last=$last", listOf("{\"id\":3}"), last)
    }

    @Test
    fun `trailing fragment without newline is not lost on flush`() {
        val parser = JsonLineParser()
        val first = parser.feed("{\"id\":1}\n{\"id\":2}")
        val last = parser.flush()
        assertEquals("first=$first", listOf("{\"id\":1}"), first)
        assertEquals("last=$last", listOf("{\"id\":2}"), last)
    }

    @Test
    fun `oversized line is dropped without stalling the parser`() {
        val parser = JsonLineParser(maxLineLength = 16)
        val lines = parser.feed("x".repeat(64) + "\n{\"id\":9}\n").filter { it.isNotEmpty() }
        assertEquals("lines=$lines", listOf("{\"id\":9}"), lines)
        assertEquals(1, parser.discardedLines)
    }

    @Test
    fun `blank lines are kept for the caller to filter`() {
        val parser = JsonLineParser()
        assertEquals(listOf("", "{\"id\":1}", ""), parser.feed("\n{\"id\":1}\n\n"))
    }
}
