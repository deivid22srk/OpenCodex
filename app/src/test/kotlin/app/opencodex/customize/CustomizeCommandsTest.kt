package app.opencodex.customize

import app.opencodex.features.CustomizeCommands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Consistency between the feature registry and the protocol constants. */
class CustomizeCommandsTest {
    @Test
    fun `search is the only experimental method in this scope`() {
        assertEquals(listOf("plugin/search"), CustomizeCommands.EXPERIMENTAL)
        assertTrue(CustomizeCommands.isExperimental("plugin/search"))
        assertFalse(CustomizeCommands.isExperimental("plugin/list"))
    }

    @Test
    fun `stable registry matches the protocol constants`() {
        val expected = setOf(
            app.opencodex.codex.CustomizeProtocol.SKILLS_LIST,
            app.opencodex.codex.CustomizeProtocol.SKILLS_EXTRA_ROOTS_SET,
            app.opencodex.codex.CustomizeProtocol.SKILLS_CONFIG_WRITE,
            app.opencodex.codex.CustomizeProtocol.HOOKS_LIST,
            app.opencodex.codex.CustomizeProtocol.PLUGIN_LIST,
            app.opencodex.codex.CustomizeProtocol.PLUGIN_INSTALLED,
            app.opencodex.codex.CustomizeProtocol.PLUGIN_READ,
            app.opencodex.codex.CustomizeProtocol.PLUGIN_INSTALL,
            app.opencodex.codex.CustomizeProtocol.PLUGIN_UNINSTALL,
            app.opencodex.codex.CustomizeProtocol.PLUGIN_SKILL_READ,
        )
        assertEquals(expected, CustomizeCommands.STABLE.toSet())
    }

    @Test
    fun `all equals stable plus experimental without duplicates`() {
        assertEquals(CustomizeCommands.ALL.size, CustomizeCommands.ALL.toSet().size)
        assertEquals(
            CustomizeCommands.STABLE.size + CustomizeCommands.EXPERIMENTAL.size,
            CustomizeCommands.ALL.size,
        )
    }
}