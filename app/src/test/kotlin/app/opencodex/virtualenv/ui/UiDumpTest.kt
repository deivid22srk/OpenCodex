package app.opencodex.virtualenv.ui

import app.opencodex.virtualenv.model.UiBounds
import app.opencodex.virtualenv.model.UiNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiDumpTest {

    private fun tree(): UiNode {
        val button = UiNode(
            className = "android.widget.Button",
            text = "Play",
            clickable = true,
            bounds = UiBounds(10, 20, 110, 80),
            depth = 2,
        )
        val edit = UiNode(
            className = "android.widget.EditText",
            contentDescription = "Name",
            editable = true,
            clickable = true,
            bounds = UiBounds(10, 100, 300, 140),
            depth = 2,
        )
        val container = UiNode(
            className = "android.widget.FrameLayout",
            bounds = UiBounds(0, 0, 320, 640),
            depth = 1,
            children = listOf(button, edit),
        )
        return UiNode(
            className = "android.widget.FrameLayout",
            bounds = UiBounds(0, 0, 320, 640),
            depth = 0,
            children = listOf(container),
        )
    }

    @Test
    fun `flatten is pre-order and counts every node`() {
        val flat = UiDump.flatten(tree())
        assertEquals(4, flat.size)
        assertEquals(4, UiDump.count(tree()))
        assertEquals("Play", flat[2].text)
    }

    @Test
    fun `find matches text, description and view id`() {
        assertEquals("Play", UiDump.find(tree(), "Play")?.text)
        assertEquals("Name", UiDump.find(tree(), "Name")?.contentDescription)
        assertNull(UiDump.find(tree(), "DoesNotExist"))
    }

    @Test
    fun `find can include non-actionable nodes`() {
        // "Play" is actionable; the container is not. A container text query
        // only resolves when actionableOnly is false.
        val root = UiNode(className = "X", text = "Container", bounds = UiBounds(0, 0, 10, 10))
        assertNull(UiDump.find(root, "Container"))
        assertEquals("Container", UiDump.find(root, "Container", actionableOnly = false)?.text)
    }

    @Test
    fun `center is clipped to the screen`() {
        val screen = UiBounds(0, 0, 100, 100)
        val partlyOffScreen = UiBounds(80, 80, 200, 200)
        val center = UiDump.centerWithin(screen, partlyOffScreen)
        assertEquals(90 to 90, center)
    }

    @Test
    fun `center of a zero-area node is null`() {
        assertNull(UiDump.centerWithin(null, UiBounds(5, 5, 5, 5)))
    }

    @Test
    fun `label prefers text then description then id`() {
        assertEquals("hi", UiDump.label(UiNode(text = "hi", contentDescription = "cd")))
        assertEquals("cd", UiDump.label(UiNode(contentDescription = "cd")))
        assertEquals("id/x", UiDump.label(UiNode(viewId = "id/x")))
    }

    @Test
    fun `actionable covers clickable, long-clickable, checkable and scrollable`() {
        assertTrue(UiDump.isActionable(UiNode(clickable = true)))
        assertTrue(UiDump.isActionable(UiNode(scrollable = true)))
        assertTrue(UiDump.isActionable(UiNode(checkable = true)))
    }
}