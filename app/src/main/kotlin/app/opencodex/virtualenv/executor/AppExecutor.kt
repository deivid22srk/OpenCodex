package app.opencodex.virtualenv.executor

import app.opencodex.virtualenv.model.InstallStrategy
import app.opencodex.virtualenv.model.StagedApp
import app.opencodex.virtualenv.session.InstallRequest

/**
 * Execution-mode seam. Two implementations are envisioned:
 *
 *  - [InstrumentedExecutor] (implemented): the target app is a real installed
 *    app, driven by Accessibility + MediaProjection + logcat. No root, no hooks.
 *
 *  - `VirtualExecutor` (documented upgrade, NOT implemented): stub activities,
 *    AMS/PMS proxies and app-data redirection in the style of VirtualApp/BlackBox
 *    inside a `:vm` process. This file only fixes the contract so the rest of
 *    the sandbox (tools, VM, UI) does not need to change when it lands.
 *
 * The interface deliberately overlaps the session's manage surface so a virtual
 * executor can fully own install/launch/stop for a package.
 */
interface AppExecutor {

    /** Stable id reported in tool envelopes (`instrumented` / `virtual`). */
    val mode: String

    /** True when this executor can actually run [packageName] right now. */
    suspend fun canRun(packageName: String): Boolean

    /**
     * Installs/stages an app for this executor.
     * - Instrumented: stages into private storage (metadata only; the real
     *   install is done by the user/`pm`).
     * - Virtual: copies APK/splits/OBB into the sandbox AND registers a stub
     *   process binding (not implemented).
     */
    suspend fun prepare(request: InstallRequest, staged: StagedApp): StagedApp

    /** Launches the app; returns the channel used. */
    suspend fun launch(packageName: String, activity: String?, extras: Map<String, String>): LaunchOutcome

    /** Stops the app and any virtual subprocess. */
    suspend fun stop(packageName: String): StopOutcome

    data class LaunchOutcome(val launched: Boolean, val via: String, val note: String? = null)
    data class StopOutcome(val stopped: Boolean, val killedPids: List<Int> = emptyList(), val note: String? = null)
}

/** Convenience factory for the install strategy default used by stage-only flows. */
internal fun defaultStageStrategy(): String = InstallStrategy.REPLACE