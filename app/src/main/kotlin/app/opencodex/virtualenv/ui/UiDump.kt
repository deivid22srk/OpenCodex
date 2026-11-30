package app.opencodex.virtualenv.ui

import app.opencodex.virtualenv.model.UiBounds
import app.opencodex.virtualenv.model.UiNode

/**
 * Pure helpers for the accessibility hierarchy: flattening for the AI and
 * locating a node to target. No `android.*` dependency, so they are testable.
 */
object UiDump {

    /** Pre-order flatten. Useful for compact dumps and for selecting a target. */
    fun flatten(root: UiNode): List<UiNode> {
        val out = ArrayList<UiNode>()
        fun visit(node: UiNode) {
            out.add(node)
            node.children.forEach(::visit)
        }
        visit(root)
        return out
    }

    /** Total node count of the tree. */
    fun count(root: UiNode): Int = flatten(root).size

    /**
     * A short, human/AI readable label for a node, preferring visible text.
     * Returns null when the node carries no identifying strings.
     */
    fun label(node: UiNode): String? = node.text?.takeIf { it.isNotBlank() }
        ?: node.contentDescription?.takeIf { it.isNotBlank() }
        ?: node.viewId?.takeIf { it.isNotBlank() }

    /** True when the node is a plausible tap target. */
    fun isActionable(node: UiNode): Boolean =
        node.clickable || node.longClickable || node.checkable || node.scrollable

    /**
     * Finds the best node matching [query]:
     * 1. exact text, 2. exact content-description, 3. view id suffix,
     * 4. case-insensitive contains on text/content-description.
     * Only actionable nodes are returned when [actionableOnly] is true.
     */
    fun find(root: UiNode, query: String, actionableOnly: Boolean = true): UiNode? {
        if (query.isBlank()) return null
        val nodes = flatten(root).filter { !actionableOnly || isActionable(it) }
        val needle = query.trim()

        nodes.firstOrNull { it.text.equals(needle, ignoreCase = true) }?.let { return it }
        nodes.firstOrNull { it.contentDescription.equals(needle, ignoreCase = true) }?.let { return it }
        nodes.firstOrNull { it.viewId?.endsWith(":id/$needle") == true || it.viewId == needle }?.let { return it }
        nodes.firstOrNull { it.text?.contains(needle, ignoreCase = true) == true }?.let { return it }
        nodes.firstOrNull { it.contentDescription?.contains(needle, ignoreCase = true) == true }?.let { return it }
        return null
    }

    /** Bounding box of the whole screen, derived from the root node. */
    fun screenBounds(root: UiNode): UiBounds? = root.bounds

    /**
     * Clip a rectangle to the screen and return its centre — used to convert a
     * target node into the coordinates of a tap. Returns null for empty rects.
     */
    fun centerWithin(screen: UiBounds?, target: UiBounds): Pair<Int, Int>? {
        if (target.width == 0 || target.height == 0) return null
        val clipped = if (screen == null) {
            target
        } else {
            UiBounds(
                left = target.left.coerceIn(screen.left, screen.right),
                top = target.top.coerceIn(screen.top, screen.bottom),
                right = target.right.coerceIn(screen.left, screen.right),
                bottom = target.bottom.coerceIn(screen.top, screen.bottom),
            )
        }
        if (clipped.width == 0 || clipped.height == 0) return null
        return clipped.centerX to clipped.centerY
    }
}
