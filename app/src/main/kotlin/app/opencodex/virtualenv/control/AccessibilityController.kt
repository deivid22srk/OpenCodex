package app.opencodex.virtualenv.control

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import app.opencodex.virtualenv.model.FocusedActivity
import app.opencodex.virtualenv.model.UiBounds
import app.opencodex.virtualenv.model.UiNode
import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvException
import java.util.concurrent.atomic.AtomicReference

/**
 * Android controller that owns the connection to [SandboxAccessibilityService].
 *
 * All control primitives funnel here: gestures (tap/swipe), text injection, key
 * events and UI hierarchy dumps. It is a process-wide singleton because an
 * AccessibilityService instance is unique; the service registers/unregisters
 * itself on connect/disconnect.
 *
 * Honest limits (documented in docs/virtualenv/ARCHITECTURE.md):
 *  - Injected gestures/keys originate from the accessibility framework, so they
 *    are attributed to a dedicated virtual input source, not physical touch.
 *  - `dispatchGesture` requires API 24+ (we target 26+, fine).
 *  - No real network/path interception; this is not a hooking sandbox.
 */
object AccessibilityController {
    private val service = AtomicReference<SandboxAccessibilityService?>(null)
    private val focused = AtomicReference<FocusedActivity?>(null)

    fun onServiceConnected(svc: SandboxAccessibilityService) {
        service.set(svc)
    }

    fun onServiceDisconnected() {
        service.set(null)
        focused.set(null)
    }

    fun isReady(): Boolean = service.get() != null

    fun observeFocus(packageName: String, className: String, title: String?) {
        focused.set(
            FocusedActivity(
                packageName = packageName,
                activityName = className.ifBlank { null },
                observedAtMs = System.currentTimeMillis(),
                title = title,
            ),
        )
    }

    /** Most recent focused activity observed via TYPE_WINDOW_STATE_CHANGED. */
    fun currentFocus(): FocusedActivity? = focused.get()

    /** Kept for hosts that need the raw node tree (e.g. future screen integration). */
    fun accessibilityService(): AccessibilityService? = service.get()

    fun rootInActiveWindow(): AccessibilityNodeInfo? = service.get()?.rootInActiveWindow

    /** Confirms the foreground package equals [expected] before injecting input. */
    fun requireForeground(expected: String?) {
        val svc = service.get() ?: throw noService()
        if (expected.isNullOrBlank()) return
        val current = focused.get()?.packageName
        if (current != null && current != expected) {
            throw VirtualEnvException(
                VirtualEnvErrorCode.SERVICE_UNAVAILABLE,
                "foreground package is '$current', expected '$expected'",
                hint = "call vm_launch and wait for the window to settle, or inspect vm_activities",
            )
        }
    }

    // ---------- Control ----------

    fun tap(x: Int, y: Int) {
        val svc = service.get() ?: throw noService()
        require(x >= 0 && y >= 0) { "tap coordinates must be non-negative" }
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 40))
            .build()
        dispatch(svc, gesture, "tap ($x,$y)")
    }

    fun swipe(fromX: Int, fromY: Int, toX: Int, toY: Int, durationMs: Long) {
        val svc = service.get() ?: throw noService()
        val path = Path().apply {
            moveTo(fromX.toFloat(), fromY.toFloat())
            lineTo(toX.toFloat(), toY.toFloat())
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs.coerceIn(50, 5_000)))
            .build()
        dispatch(svc, gesture, "swipe ($fromX,$fromY)->($toX,$toY)")
    }

    fun key(keyCode: Int): Boolean {
        val svc = service.get() ?: throw noService()
        val action = globalActionFor(keyCode)
        if (action == 0) return dispatchKeyViaShellFallback(keyCode, Bundle())
        return svc.performGlobalAction(action)
    }

    /** Types into the focused editable node using ACTION_SET_TEXT (fast, exact). */
    fun type(text: String): Boolean {
        val svc = service.get() ?: throw noService()
        val root = svc.rootInActiveWindow ?: return false
        val target = findEditable(root) ?: return false
        val bundle = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, bundle)
    }

    // ---------- Observe ----------

    /**
     * Builds a [UiNode] tree from the active window. [maxDepth]/[maxNodes] keep
     * the payload bounded; [truncated] is reported by the caller via nodeCount.
     */
    fun dumpHierarchy(root: AccessibilityNodeInfo?, maxDepth: Int, maxNodes: Int): UiNode {
        if (root == null) {
            return UiNode(className = "root", depth = 0)
        }
        var budget = maxNodes
        fun convert(node: AccessibilityNodeInfo, depth: Int): UiNode? {
            if (budget-- <= 0) return null
            val rect = Rect().also { node.getBoundsInScreen(it) }
            val children = if (depth >= maxDepth) emptyList() else {
                (0 until node.childCount).mapNotNull { i ->
                    node.getChild(i)?.let { convert(it, depth + 1) }
                }
            }
            return UiNode(
                className = node.className?.toString(),
                packageName = node.packageName?.toString(),
                text = node.text?.toString(),
                contentDescription = node.contentDescription?.toString(),
                viewId = node.viewIdResourceName,
                bounds = UiBounds(rect.left, rect.top, rect.right, rect.bottom),
                clickable = node.isClickable,
                longClickable = node.isLongClickable,
                focusable = node.isFocusable,
                focused = node.isFocused,
                enabled = node.isEnabled,
                selected = node.isSelected,
                checkable = node.isCheckable,
                checked = node.isChecked,
                scrollable = node.isScrollable,
                editable = node.isEditable,
                depth = depth,
                children = children,
            )
        }
        return convert(root, 0) ?: UiNode(className = "root", depth = 0)
    }

    // ---------- Internals ----------

    private fun findEditable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (root.isEditable && root.isEnabled) return root
        for (i in 0 until root.childCount) {
            val child = root.getChild(i) ?: continue
            findEditable(child)?.let { return it }
        }
        // Fall back to the currently focused input node.
        root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let { if (it.isEditable) return it }
        return null
    }

    private fun dispatch(
        svc: SandboxAccessibilityService,
        gesture: GestureDescription,
        label: String,
    ) {
        val accepted = svc.dispatchGesture(gesture, null, null)
        if (!accepted) {
            throw VirtualEnvException(
                VirtualEnvErrorCode.UNSUPPORTED,
                "gesture '$label' was rejected by the system",
                hint = "ensure the accessibility service is enabled and the screen is on/unlocked",
            )
        }
    }

    private fun globalActionFor(keyCode: Int): Int = when (keyCode) {
        android.view.KeyEvent.KEYCODE_BACK -> AccessibilityService.GLOBAL_ACTION_BACK
        android.view.KeyEvent.KEYCODE_HOME -> AccessibilityService.GLOBAL_ACTION_HOME
        android.view.KeyEvent.KEYCODE_APP_SWITCH -> AccessibilityService.GLOBAL_ACTION_RECENTS
        android.view.KeyEvent.KEYCODE_NOTIFICATION -> AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
        else -> 0
    }

    /**
     * Non-global keys (ENTER/TAB/DPAD...) cannot be dispatched by an
     * AccessibilityService directly. This hook is where a UiAutomation
     * (shell) fallback would inject them; absent that capability we report
     * UNSUPPORTED rather than silently doing nothing.
     */
    private fun dispatchKeyViaShellFallback(keyCode: Int, bundle: Bundle): Boolean {
        throw VirtualEnvException(
            VirtualEnvErrorCode.UNSUPPORTED,
            "keycode $keyCode is not a global action; only BACK/HOME/RECENTS/NOTIFICATIONS are injectable",
            hint = "use vm_tap/vm_type, or a UiAutomation-backed key injector for ENTER/TAB/DPAD",
        )
    }

    private fun noService() = VirtualEnvException(
        VirtualEnvErrorCode.SERVICE_UNAVAILABLE,
        "accessibility service is not connected",
        hint = "enable OpenCodex sandbox accessibility in system settings (Settings > Accessibility)",
        requiresUserAction = true,
    )

    /** True when API level supports gesture dispatch (sanity for docs/tests). */
    fun gesturesSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
}

/**
 * The accessibility service that powers control/observation. Declared in the
 * manifest with `res/xml/sandbox_accessibility_service.xml`.
 */
class SandboxAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityController.onServiceConnected(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED,
            -> {
                val pkg = event.packageName?.toString().orEmpty()
                if (pkg.isBlank()) return
                AccessibilityController.observeFocus(
                    packageName = pkg,
                    className = event.className?.toString().orEmpty(),
                    title = event.text?.joinToString(" ")?.takeIf { it.isNotBlank() },
                )
            }
        }
    }

    override fun onInterrupt() {
        AccessibilityController.onServiceDisconnected()
    }

    override fun onDestroy() {
        AccessibilityController.onServiceDisconnected()
        super.onDestroy()
    }
}