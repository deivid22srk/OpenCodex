package app.opencodex.virtualenv.executor

import app.opencodex.virtualenv.control.AppProcessController
import app.opencodex.virtualenv.model.StagedApp
import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvException
import app.opencodex.virtualenv.session.InstallRequest

/**
 * Default, non-root executor: the target app is a real installed app, observed
 * with Accessibility/MediaProjection/logcat. Staging only prepares metadata and
 * copied artifacts; running requires the package to be installed on the device.
 */
class InstrumentedExecutor(private val processes: AppProcessController) : AppExecutor {
    override val mode: String = "instrumented"

    override suspend fun canRun(packageName: String): Boolean = processes.isInstalled(packageName)

    override suspend fun prepare(request: InstallRequest, staged: StagedApp): StagedApp = staged

    override suspend fun launch(
        packageName: String,
        activity: String?,
        extras: Map<String, String>,
    ): AppExecutor.LaunchOutcome {
        val staged = StagedApp(
            packageName = packageName,
            appDir = "",
        )
        val result = processes.launch(staged, activity, extras)
        return AppExecutor.LaunchOutcome(result.launched, result.via, result.note)
    }

    override suspend fun stop(packageName: String): AppExecutor.StopOutcome {
        val (stopped, pids) = processes.stop(packageName)
        return AppExecutor.StopOutcome(
            stopped = stopped,
            killedPids = pids,
            note = "killBackgroundProcesses only affects background processes; the foreground app must be moved away first",
        )
    }
}

/**
 * Documented placeholder for the hook-based "virtual" mode. Kept as a real type
 * so `AppExecutor` has a second implementation to prove the seam, but every
 * method reports UNSUPPORTED. Implementing it requires stub activities,
 * AMS/PMS proxies and native I/O redirection (see docs/virtualenv/ARCHITECTURE.md).
 */
class VirtualExecutor : AppExecutor {
    override val mode: String = "virtual"

    override suspend fun canRun(packageName: String): Boolean = false

    override suspend fun prepare(request: InstallRequest, staged: StagedApp): StagedApp = staged

    override suspend fun launch(
        packageName: String,
        activity: String?,
        extras: Map<String, String>,
    ): AppExecutor.LaunchOutcome = throw unsupported()

    override suspend fun stop(packageName: String): AppExecutor.StopOutcome = throw unsupported()

    private fun unsupported() = VirtualEnvException(
        VirtualEnvErrorCode.UNSUPPORTED,
        "virtual (hook) execution mode is not implemented in this build",
        hint = "use instrumented mode; see docs/virtualenv/ARCHITECTURE.md for the upgrade path",
    )
}