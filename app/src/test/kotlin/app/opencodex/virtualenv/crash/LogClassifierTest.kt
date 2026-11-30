package app.opencodex.virtualenv.crash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic logcat -> diagnosis category. Pure heuristics, no device needed. */
class LogClassifierTest {

    private fun timestamps(vararg messages: String): List<String> =
        messages.mapIndexed { i, msg ->
            "06-14 16:20:${(10 + i).toString().padStart(2, '0')}.123  1234  1234 I Tag: $msg"
        }

    @Test
    fun `fatal exception classifies as crash with evidence`() {
        val report = LogClassifier.classify(
            listOf(
                "06-14 16:20:10.123  1234  1234 E AndroidRuntime: FATAL EXCEPTION: main",
                "06-14 16:20:10.124  1234  1234 E AndroidRuntime: java.lang.NullPointerException",
            ),
        )
        assertEquals("crash", report.primary)
        assertTrue(report.categories.contains("crash"))
        val finding = report.findings.first { it.category == "crash" }
        assertEquals("critical", finding.severity)
        assertTrue(finding.evidence.any { it.contains("FATAL EXCEPTION") })
        assertTrue(report.suggestions.isNotEmpty())
    }

    @Test
    fun `anr takes precedence over lower-severity findings`() {
        val report = LogClassifier.classify(
            listOf(
                "06-14 16:20:10.123  1234  1234 E ActivityManager: ANR in com.example.game",
                "06-14 16:20:10.124  1234  1234 W Network: ConnectException: Connection refused",
            ),
        )
        assertEquals("anr", report.primary)
        assertTrue(report.categories.contains("anr"))
        assertTrue(report.categories.contains("network_failure"))
    }

    @Test
    fun `permission denial classifies as permission failure`() {
        val report = LogClassifier.classify(
            listOf("06-14 16:20:10.123  1234  1234 E AndroidRuntime: java.lang.SecurityException: Permission Denial"),
        )
        assertEquals("permission_failure", report.primary)
    }

    @Test
    fun `out of memory maps to memory leak category`() {
        val report = LogClassifier.classify(
            listOf("06-14 16:20:10.123  1234  1234 E art: java.lang.OutOfMemoryError: Failed to allocate a 32MB allocation"),
        )
        assertEquals("memory_leak", report.primary)
    }

    @Test
    fun `clean logs yield unknown with a helpful suggestion`() {
        val report = LogClassifier.classify(timestamps("just a normal line", "another normal line"))
        assertEquals("unknown", report.primary)
        assertTrue(report.categories.isEmpty())
        assertTrue(report.suggestions.single().contains("No known failure signature"))
        assertEquals(2, report.analyzedLines)
    }

    @Test
    fun `black screen only fires when no crash is present`() {
        val withoutCrash = LogClassifier.classifyBlackScreen(
            screenAllBlack = true,
            focusedPackage = "com.example.game",
            targetPackage = "com.example.game",
            hasCrash = false,
        )
        assertEquals("black_screen", withoutCrash?.category)

        val withCrash = LogClassifier.classifyBlackScreen(
            screenAllBlack = true,
            focusedPackage = "com.example.game",
            targetPackage = "com.example.game",
            hasCrash = true,
        )
        assertEquals(null, withCrash)

        val notBlack = LogClassifier.classifyBlackScreen(
            screenAllBlack = false,
            focusedPackage = null,
            targetPackage = null,
            hasCrash = false,
        )
        assertEquals(null, notBlack)
    }

    @Test
    fun `black screen reports focus mismatch`() {
        val finding = LogClassifier.classifyBlackScreen(
            screenAllBlack = true,
            focusedPackage = "com.other.app",
            targetPackage = "com.example.game",
            hasCrash = false,
        )
        assertTrue(finding!!.summary.contains("com.other.app"))
        assertTrue(finding.evidence.any { it.contains("focusedPackage=com.other.app") })
    }
}