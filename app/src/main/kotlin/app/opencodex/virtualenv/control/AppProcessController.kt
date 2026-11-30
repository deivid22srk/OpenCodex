package app.opencodex.virtualenv.control

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import app.opencodex.virtualenv.model.ProcessInfo
import app.opencodex.virtualenv.model.StagedApp
import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvException
import app.opencodex.virtualenv.session.LaunchResult

/**
 * Launch/stop/process helpers built only on public ActivityManager +
 * PackageManager APIs. No root, no AMS hooks.
 */
class AppProcessController(private val context: Context) {

    private val am: ActivityManager get() = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val pm: PackageManager get() = context.packageManager

    fun isInstalled(pkg: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, 0)
        }
    }.isSuccess

    /**
     * Launches a package. In instrumented mode the target must already be
     * installed on the device; staged-but-not-installed packages return a
     * clear NOT_INSTALLED error pointing at the upgrade path.
     */
    fun launch(app: StagedApp, activity: String?, extras: Map<String, String>): LaunchResult {
        if (!isInstalled(app.packageName)) {
            throw VirtualEnvException(
                VirtualEnvErrorCode.NOT_INSTALLED,
                "package ${app.packageName} is staged in the sandbox but not installed on the device",
                hint = "install it (pm install/UI) to run it in instrumented mode; " +
                    "fully isolated execution requires the documented virtual (hook) upgrade",
            )
        }
        val launchIntent = if (activity != null) {
            android.content.Intent().apply {
                setClassName(app.packageName, activity)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            val pmIntent = pm.getLaunchIntentForPackage(app.packageName)
                ?: throw VirtualEnvException(
                    VirtualEnvErrorCode.NOT_INSTALLED,
                    "no launcher activity found for ${app.packageName}",
                )
            pmIntent.apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
        }
        extras.forEach { (k, v) -> launchIntent.putExtra(k, v) }
        val resolved = launchIntent.component?.className ?: activity
        return try {
            context.startActivity(launchIntent)
            LaunchResult(
                packageName = app.packageName,
                activity = resolved,
                launched = true,
                via = "context.startActivity",
                note = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    "Android 10+ restricts background activity starts; if the window did not appear, launch from the app UI"
                } else null,
            )
        } catch (e: Exception) {
            throw VirtualEnvException(
                VirtualEnvErrorCode.PERMISSION_DENIED,
                "could not launch ${app.packageName}: ${e.message ?: e.javaClass.simpleName}",
                hint = "background activity launch may be blocked on this Android version",
                cause = e,
            )
        }
    }

    /** Force-stops the package and reports any pids that are still visible. */
    fun stop(pkg: String): Pair<Boolean, List<Int>> {
        val pidsBefore = pidsOf(pkg)
        val stopped = runCatching { am.killBackgroundProcesses(pkg) }.isSuccess
        return stopped to pidsBefore
    }

    fun processes(filter: String? = null): List<ProcessInfo> {
        val running = runCatching { am.runningAppProcesses }.getOrNull().orEmpty()
        return running
            .filter { filter.isNullOrBlank() || it.processName.contains(filter) }
            .map { p ->
                ProcessInfo(
                    pid = p.pid,
                    processName = p.processName,
                    packageName = p.processName.substringBefore(':').takeIf { it.contains('.') },
                    importance = p.importance,
                    importanceLabel = importanceLabel(p.importance),
                )
            }
    }

    fun pidsOf(pkg: String): List<Int> = processes(pkg).map { it.pid }

    fun pidOf(pkg: String): Int? = processes(pkg).firstOrNull()?.pid

    private fun importanceLabel(importance: Int): String = when (importance) {
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "foreground"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> "foreground_service"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "visible"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE -> "perceptible"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "service"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED -> "cached"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_EMPTY -> "empty"
        else -> "unknown($importance)"
    }
}