package app.opencodex.customize

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.opencodex.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Thin lifecycle owner around [CustomizeRepository].
 *
 * The screen can either consume this ViewModel or build the repository directly
 * (`AppContainer.codex` + `RootfsInstaller.rootfs`). See
 * `docs/customize/INTEGRATION.md` for the exact contract.
 *
 * Scope note: this file lives under `customize/` on purpose — the app's DI is
 * manual, so this factory takes the container just like the other feature
 * factories and requires no change to `AppContainer`/`MainActivity`.
 */
class CustomizeViewModel(container: AppContainer) : ViewModel() {
    private val repo = CustomizeRepository(
        codex = container.codex,
        rootfsDir = container.installer.rootfs,
    )

    val skills: StateFlow<List<SkillSummary>> = repo.skills
    val skillsSource: StateFlow<CustomizeSource> = repo.skillsSource
    val skillErrors: StateFlow<List<SkillLoadError>> = repo.skillErrors
    val plugins: StateFlow<List<PluginSummary>> = repo.plugins
    val installed: StateFlow<List<PluginSummary>> = repo.installed
    val marketplaceErrors: StateFlow<List<SkillLoadError>> = repo.marketplaceErrors
    val searchResults: StateFlow<List<PluginSearchHit>> = repo.searchResults
    val searchCursor: StateFlow<String?> = repo.searchCursor
    val hooks: StateFlow<List<HookSummary>> = repo.hooks
    val busy: StateFlow<Boolean> = repo.busy
    val searching: StateFlow<Boolean> = repo.searching
    val installing: StateFlow<String?> = repo.installing
    val error: StateFlow<CustomizeResult.Failure?> = repo.error
    val lastInstall: StateFlow<PluginInstallResult?> = repo.lastInstall
    val capabilities: StateFlow<CustomizeCapabilities> = repo.capabilities

    /** Snapshot of the last observed remote-catalog flag (Compose-friendly). */
    private val _remotePlugins = MutableStateFlow(false)
    val remotePlugins: StateFlow<Boolean> = _remotePlugins.asStateFlow()

    /** Optional one-shot message for a snackbar (technical detail stripped by the UI). */
    private val _toast = MutableStateFlow<CustomizeToast?>(null)
    val toast: StateFlow<CustomizeToast?> = _toast.asStateFlow()

    fun dismissToast() {
        _toast.value = null
    }

    fun clearError() = repo.clearError()

    fun load(force: Boolean = false) = viewModelScope.launch {
        when (val result = repo.refresh(force)) {
            is CustomizeResult.Success -> _remotePlugins.value = repo.hasRemotePlugins
            is CustomizeResult.Failure -> _toast.value = CustomizeToast.OperationFailed(result)
        }
    }

    fun search(term: String) = viewModelScope.launch {
        when (val result = repo.searchPlugins(term)) {
            is CustomizeResult.Success -> Unit
            is CustomizeResult.Failure -> _toast.value = CustomizeToast.OperationFailed(result)
        }
    }

    fun loadMoreSearch() = viewModelScope.launch { repo.loadMoreSearchResults() }

    fun clearSearch() = repo.clearSearch()

    fun install(plugin: PluginSummary) = viewModelScope.launch {
        when (val result = repo.install(plugin)) {
            is CustomizeResult.Success -> {
                _remotePlugins.value = repo.hasRemotePlugins
                _toast.value = CustomizeToast.Installed(plugin)
            }
            is CustomizeResult.Failure -> _toast.value = CustomizeToast.OperationFailed(result)
        }
    }

    fun uninstall(plugin: PluginSummary) = viewModelScope.launch {
        when (val result = repo.uninstall(plugin)) {
            is CustomizeResult.Success -> _toast.value = CustomizeToast.Uninstalled(plugin)
            is CustomizeResult.Failure -> _toast.value = CustomizeToast.OperationFailed(result)
        }
    }

    fun setSkillEnabled(skill: SkillSummary, enabled: Boolean) = viewModelScope.launch {
        when (val result = repo.setSkillEnabled(skill, enabled)) {
            is CustomizeResult.Success -> Unit
            is CustomizeResult.Failure -> _toast.value = CustomizeToast.OperationFailed(result)
        }
    }

    fun filteredSkills(query: String): List<SkillSummary> = repo.filteredSkills(query)

    fun filteredPlugins(query: String): List<PluginSummary> = repo.filteredPlugins(query)

    fun filteredHooks(query: String): List<HookSummary> = repo.filteredHooks(query)

    override fun onCleared() {
        repo.close()
        super.onCleared()
    }
}

/**
 * UI-facing event. The screen maps each variant to localized `oc_cz_*` strings —
 * never raw server text (that is [CustomizeResult.Failure.detail], technical).
 */
sealed interface CustomizeToast {
    data class Installed(val plugin: PluginSummary) : CustomizeToast
    data class Uninstalled(val plugin: PluginSummary) : CustomizeToast
    data class OperationFailed(val failure: CustomizeResult.Failure) : CustomizeToast
}

/** Manual DI, same shape as `FeatureViewModelFactory`/`VirtualEnvViewModelFactory`. */
class CustomizeViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = CustomizeViewModel(container) as T
}