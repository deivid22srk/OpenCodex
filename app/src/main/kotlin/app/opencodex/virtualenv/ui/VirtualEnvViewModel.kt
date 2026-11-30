package app.opencodex.virtualenv.ui

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.opencodex.virtualenv.control.AccessibilityController
import app.opencodex.virtualenv.control.CaptureConsentActivity
import app.opencodex.virtualenv.control.CaptureService
import app.opencodex.virtualenv.control.CaptureController
import app.opencodex.virtualenv.model.ExecutionMode
import app.opencodex.virtualenv.model.StagedApp
import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvException
import app.opencodex.virtualenv.session.AndroidVirtualEnvSession
import app.opencodex.virtualenv.session.InstallRequest
import app.opencodex.virtualenv.tools.VirtualEnvTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Public state/actions surface for the sandbox screen (built by the main agent).
 *
 * It creates the [AndroidVirtualEnvSession] lazily over `filesDir/sandbox`,
 * exposes the tool registry for the AI, and tracks readiness (accessibility +
 * capture) so the UI can request the missing permissions with clear messaging.
 */
class VirtualEnvViewModel(container: app.opencodex.AppContainer) : ViewModel() {

    private val app: Context = container.app

    private val session: AndroidVirtualEnvSession by lazy {
        AndroidVirtualEnvSession(app, File(app.filesDir, "sandbox"))
    }

    /** The tool registry to plug into the AI agent: `dispatch(name, argsJson)`. */
    fun tools(): VirtualEnvTools = session.tools()

    /** Execution mode surfaced to the UI. Fixed to instrumented in this build. */
    val mode: String = ExecutionMode.INSTRUMENTED

    // ---------- State ----------

    private val _apps = MutableStateFlow<List<StagedApp>>(emptyList())
    val apps: StateFlow<List<StagedApp>> = _apps.asStateFlow()

    private val _accessibilityReady = MutableStateFlow(false)
    val accessibilityReady: StateFlow<Boolean> = _accessibilityReady.asStateFlow()

    private val _captureReady = MutableStateFlow(false)
    val captureReady: StateFlow<Boolean> = _captureReady.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _lastToolOutput = MutableStateFlow<String?>(null)
    val lastToolOutput: StateFlow<String?> = _lastToolOutput.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        refreshReadiness()
        refreshApps()
    }

    // ---------- Session access ----------

    /** Direct session access for the screen if it needs richer operations. */
    fun session(): AndroidVirtualEnvSession = session

    // ---------- Readiness ----------

    fun refreshReadiness() {
        _accessibilityReady.value = AccessibilityController.isReady()
        _captureReady.value = CaptureController.isReady()
    }

    /** Intent that opens the system accessibility settings for this service. */
    fun accessibilitySettingsIntent(): Intent =
        Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Intent that triggers the MediaProjection consent dialog. */
    fun createCaptureConsentIntent(): Intent = CaptureConsentActivity.intent(app)

    /** Stops the capture service, revoking the current session. */
    fun stopCapture() {
        app.stopService(Intent(app, CaptureService::class.java))
        _captureReady.value = false
    }

    // ---------- Manage ----------

    fun refreshApps() = viewModelScope.launch {
        runCatching { session.list(null) }
            .onSuccess { _apps.value = it }
            .onFailure { _error.value = it.message }
    }

    fun install(baseSource: String, splits: List<String> = emptyList(), obb: List<String> = emptyList()) =
        viewModelScope.launch {
            _busy.value = true
            runCatching {
                session.install(
                    InstallRequest(
                        baseSource = baseSource,
                        splitSources = splits,
                        obbSources = obb,
                    ),
                )
            }.onSuccess {
                refreshApps()
            }.onFailure { e -> _error.value = friendly(e) }
            _busy.value = false
        }

    fun launch(pkg: String) = viewModelScope.launch {
        runCatching { session.launch(pkg, null, null) }
            .onFailure { e -> _error.value = friendly(e) }
    }

    fun stop(pkg: String) = viewModelScope.launch {
        runCatching { session.stop(pkg) }.onFailure { e -> _error.value = friendly(e) }
    }

    fun uninstall(pkg: String) = viewModelScope.launch {
        runCatching { session.uninstall(pkg) }
            .onSuccess { refreshApps() }
            .onFailure { e -> _error.value = friendly(e) }
    }

    fun clearData(pkg: String) = viewModelScope.launch {
        runCatching { session.clearData(pkg) }.onFailure { e -> _error.value = friendly(e) }
    }

    // ---------- Control helpers (nice for buttons) ----------

    fun tap(x: Int, y: Int) = viewModelScope.launch {
        runCatching { session.tap(x, y) }.onFailure { e -> _error.value = friendly(e) }
    }

    fun type(text: String) = viewModelScope.launch {
        runCatching { session.type(text) }.onFailure { e -> _error.value = friendly(e) }
    }

    // ---------- Observe ----------

    fun screenshot() = viewModelScope.launch {
        _busy.value = true
        runCatching { session.screenshot(720) }
            .onFailure { e -> _error.value = friendly(e) }
        _busy.value = false
    }

    // ---------- Diagnose ----------

    fun diagnose(pkg: String?) = viewModelScope.launch {
        _busy.value = true
        runCatching { session.diagnose(pkg, 500, includeScreenshotCheck = true) }
            .onFailure { e -> _error.value = friendly(e) }
        _busy.value = false
    }

    // ---------- Raw tool dispatch (for an in-app console if desired) ----------

    fun dispatchTool(name: String, argsJson: String?) = viewModelScope.launch {
        val out = withContext(Dispatchers.Default) { tools().dispatch(name, argsJson) }
        _lastToolOutput.value = out
    }

    fun clearError() {
        _error.value = null
    }

    private fun friendly(e: Throwable): String = when (e) {
        is VirtualEnvException -> e.message.orEmpty()
        else -> e.message ?: e.javaClass.simpleName
    }

    companion object {
        /** Stable identifier so the screen can branch on this without magic strings. */
        const val TOOL_PREFIX = "vm_"

        fun unavailableHint(e: Throwable): String =
            if ((e as? VirtualEnvException)?.code == VirtualEnvErrorCode.SERVICE_UNAVAILABLE) {
                "Enable the sandbox accessibility service in system settings."
            } else {
                e.message.orEmpty()
            }
    }
}

class VirtualEnvViewModelFactory(private val container: app.opencodex.AppContainer) :
    ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        VirtualEnvViewModel(container) as T
}