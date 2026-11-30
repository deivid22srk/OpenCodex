package app.opencodex.virtualenv.crash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogcatParserTest {

    private val sample =
        "06-14 16:20:31.123  1234  5678 I ActivityManager: system ready"

    @Test
    fun `parses threadtime fields`() {
        val line = LogcatParser.parse(sample)
        assertEquals("16:20:31.123", line.timestamp)
        assertEquals(1234, line.pid)
        assertEquals(5678, line.tid)
        assertEquals('I', line.level)
        assertEquals("ActivityManager", line.tag)
        assertEquals("system ready", line.message)
    }

    @Test
    fun `banner lines are preserved but unparsed`() {
        val line = LogcatParser.parse("--------- beginning of main")
        assertEquals("--------- beginning of main", line.raw)
        assertEquals(null, line.pid)
    }

    @Test
    fun `tag with spaces is trimmed`() {
        val line = LogcatParser.parse("06-14 16:20:31.123  1234  5678 W Some  Tag : hello")
        assertEquals("Some  Tag", line.tag)
        assertEquals("hello", line.message)
    }

    @Test
    fun `severity filter is ordered`() {
        val lines = listOf(
            LogcatParser.parse("06-14 16:20:31.123  1  1 V T: v"),
            LogcatParser.parse("06-14 16:20:31.123  1  1 D T: d"),
            LogcatParser.parse("06-14 16:20:31.123  1  1 I T: i"),
            LogcatParser.parse("06-14 16:20:31.123  1  1 W T: w"),
            LogcatParser.parse("06-14 16:20:31.123  1  1 E T: e"),
            LogcatParser.parse("06-14 16:20:31.123  1  1 F T: f"),
        )
        assertEquals(6, LogcatParser.atLeast(lines, 'V').size)
        assertEquals(2, LogcatParser.atLeast(lines, 'E').size)
        assertEquals(listOf("F"), LogcatParser.atLeast(lines, 'F').map { it.level.toString() })
    }

    @Test
    fun `pid filter keeps only the requested process`() {
        val lines = LogcatParser.parseAll(
            """
            06-14 16:20:31.123  10  10 I T: a
            06-14 16:20:31.123  20  20 I T: b
            """.trimIndent(),
        )
        assertEquals(listOf("a"), LogcatParser.byPid(lines, 10).map { it.message })
        assertEquals(2, LogcatParser.byPid(lines, null).size)
    }

    @Test
    fun `level labels are human readable`() {
        assertEquals("error", LogcatParser.levelLabel('E'))
        assertEquals("unknown", LogcatParser.levelLabel(null))
        assertTrue(LogcatParser.parse("06-14 16:20:31.123  1  1 F T: boom").isCrashLike)
    }
}