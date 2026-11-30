package app.opencodex.features

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.opencodex.AppContainer
import app.opencodex.R
import app.opencodex.runtime.RuntimeConfig
import app.opencodex.features.RiskWarningId
import app.opencodex.ui.uiErrorFor
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

sealed interface FeatureAction {
    data class OpenThread(val id: String) : FeatureAction
}

/** State + actions for the optional Codex parity features. No terminal, no secrets. */
class FeatureViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = FeatureRepository(container.codex, container.app)
    private val codex = container.codex

    /** Contexto da app para resolver recursos na ORIGEM (P2-1, estratégia b). */
    private fun app() = container.app

    val disabled: StateFlow<Map<String, String>> = repo.disabled

    private val _models = MutableStateFlow<List<ModelOption>>(emptyList())
    val models: StateFlow<List<ModelOption>> = _models

    private val _model = MutableStateFlow<String?>(null)
    val model: StateFlow<String?> = _model

    private val _effort = MutableStateFlow<String?>(null)
    val effort: StateFlow<String?> = _effort

    private val _approval = MutableStateFlow("on-request")
    val approval: StateFlow<String> = _approval

    private val _sandbox = MutableStateFlow("danger-full-access")
    val sandbox: StateFlow<String> = _sandbox

    private val _threads = MutableStateFlow<List<ThreadOption>>(emptyList())
    val threads: StateFlow<List<ThreadOption>> = _threads

    /**
     * P1-3 (rodada 1, problema 3): sinal de FALHA de carga POR ABA — não-nulo =
     * falha (valor = detalhe técnico, pode ser vazio); null = ok. Cada aba do
     * painel mostra ErrorState compacto + retry quando o campo correspondente
     * está setado e os dados estão vazios (nunca substitui vazio real por erro).
     * Mínimo necessário: o repositório só agrupa tudo em `disabled` (que
     * também cobre método não-suportado, permanente), sem distinguir falha de
     * carga por aba.
     */
    private val _modelsError = MutableStateFlow<String?>(null)
    val modelsError: StateFlow<String?> = _modelsError
    private val _threadsError = MutableStateFlow<String?>(null)
    val threadsError: StateFlow<String?> = _threadsError
    private val _filesError = MutableStateFlow<String?>(null)
    val filesError: StateFlow<String?> = _filesError
    private val _statusError = MutableStateFlow<String?>(null)
    val statusError: StateFlow<String?> = _statusError

    private val _matches = MutableStateFlow<List<FileMatch>>(emptyList())
    val matches: StateFlow<List<FileMatch>> = _matches

    private val _diffs = MutableStateFlow<List<DiffEntry>>(emptyList())
    val diffs: StateFlow<List<DiffEntry>> = _diffs

    private val _usage = MutableStateFlow<UsageView?>(null)
    val usage: StateFlow<UsageView?> = _usage

    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status

    private val _message = MutableStateFlow("")
    val message: StateFlow<String> = _message

    private val _pendingMention = MutableStateFlow<String?>(null)
    val pendingMention: StateFlow<String?> = _pendingMention

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    val actions = MutableSharedFlow<FeatureAction>(extraBufferCapacity = 16)

    private var saved = ConfigState()

    init {
        viewModelScope.launch {
            container.codex.events.collect { event ->
                if (event is app.opencodex.codex.UiEvent.Error && event.message.isNotBlank()) {
                    _message.value = event.message
                }
            }
        }
    }

    override fun onCleared() {
        repo.close()
        super.onCleared()
    }

    fun activeTurnId(): String? = codex.turnId

    /** Unit-returning wrappers so Compose callbacks can reference them directly. */
    fun refreshAsync() { refresh() }
    fun refreshThreadsAsync() { viewModelScope.launch { refreshThreads() } }
    fun refreshLimitsAsync() { viewModelScope.launch { refreshLimits() } }

    fun refresh() = viewModelScope.launch {
        if (_busy.value) return@launch
        _busy.value = true
        if (!ensureConnected()) {
            _busy.value = false
            return@launch
        }
        coroutineScope {
            joinAll(
                async { refreshModels() },
                async { refreshConfig() },
                async { refreshThreads() },
                async { refreshLimits() },
            )
        }
        refreshStatus()
        _busy.value = false
    }

    private suspend fun ensureConnected(): Boolean {
        if (codex.connected.value) return true
        val result = codex.connect()
        if (result.isFailure) {
            // P2-1: origem localizada (estratégia b) — o VM tem acesso a
            // Context via AppContainer.app; a exceção segue como detalhe técnico.
            _message.value = container.app.getString(
                R.string.oc_toast_environment_not_started,
                result.exceptionOrNull()?.message.orEmpty(),
            )
        }
        return result.isSuccess
    }

    private suspend fun refreshModels() {
        repo.call(
            FeatureProtocol.MODEL_LIST,
            FeatureProtocol.modelListParams(),
            app().getString(R.string.oc_feature_unavailable, FeatureProtocol.MODEL_LIST),
            ::parseModels,
        ).onSuccess { list ->
            _modelsError.value = null
            _models.value = list
            val current = _model.value
            if (current == null || list.none { it.id == current }) {
                _model.value = list.firstOrNull { it.isDefault }?.id ?: list.firstOrNull()?.id
                _effort.value = list.firstOrNull { it.id == _model.value }?.defaultEffort
            } else {
                _effort.value = list.firstOrNull { it.id == current }?.let { m ->
                    _effort.value?.takeIf { it in m.efforts } ?: m.defaultEffort
                }
            }
        }.onFailure { _modelsError.value = uiErrorFor(app(), it) }
    }

    private suspend fun refreshConfig() {
        repo.call(
            FeatureProtocol.CONFIG_READ,
            FeatureProtocol.configReadParams(RuntimeConfig.WORKSPACE),
            app().getString(R.string.oc_feature_unavailable, FeatureProtocol.CONFIG_READ),
            ::parseConfig,
        ).onSuccess { state ->
            saved = state
            state.model?.let { _model.value = it }
            state.effort?.let { _effort.value = it }
            state.approvalPolicy?.takeIf { it in FeatureProtocol.APPROVAL_POLICIES }?.let { _approval.value = it }
            state.sandboxMode?.takeIf { it in FeatureProtocol.SANDBOX_MODES }?.let { _sandbox.value = it }
        }
    }

    suspend fun refreshThreads() {
        if (!ensureConnected()) {
            _threadsError.value = container.app.getString(R.string.oc_error_env_not_ready)
            return
        }
        repo.call(
            "thread/list",
            buildJsonObject {
                put("limit", 50)
                put("sortKey", "updated_at")
                put("sortDirection", "desc")
            },
            app().getString(R.string.oc_feature_unavailable, "thread/list"),
            ::parseThreads,
        ).onSuccess {
            _threadsError.value = null
            _threads.value = it
        }.onFailure { _threadsError.value = uiErrorFor(app(), it) }
    }

    suspend fun refreshLimits() {
        if (!ensureConnected()) {
            _statusError.value = container.app.getString(R.string.oc_error_env_not_ready)
            return
        }
        repo.call(
            FeatureProtocol.RATE_LIMITS_READ,
            null,
            app().getString(R.string.oc_feature_limits_requires_login),
            ::parseRateLimits,
        ).onSuccess {
            _statusError.value = null
            _usage.value = it
        }.onFailure { _statusError.value = uiErrorFor(app(), it) }
    }

    private fun refreshStatus() {
        val app = app()
        val warning = FeatureProtocol.riskWarning(_approval.value, _sandbox.value)
        _status.value = buildString {
            append(
                app.getString(
                    R.string.oc_status_model_line,
                    _model.value ?: app.getString(R.string.oc_status_model_server_default),
                    _effort.value ?: app.getString(R.string.oc_status_effort_default),
                ),
            )
            append('\n')
            append(app.getString(R.string.oc_status_approval_line, _approval.value, _sandbox.value))
            append('\n')
            usage.value?.let {
                val line = it.windowMinutes?.let { mins ->
                    app.getString(R.string.oc_status_usage_window, it.usedPercent, mins.toInt())
                } ?: app.getString(R.string.oc_status_usage_line, it.usedPercent)
                append(line)
                append('\n')
            } ?: append(
                app.getString(
                    R.string.oc_status_usage_unavailable,
                    repo.reason(FeatureProtocol.RATE_LIMITS_READ) ?: app.getString(R.string.oc_status_no_data),
                ) + "\n",
            )
            // Sem glyph "⚠" (regra do design system: nunca emoji como ícone);
            // a severidade é comunicada pela caixa âmbar de Warning() no painel.
            // P2-1: RiskWarningId → recurso localizado; o sandbox segue como
            // argumento técnico de formato.
            warning?.let { id ->
                append(
                    when (id) {
                        RiskWarningId.APPROVALS_OFF_FULL_ACCESS ->
                            app.getString(R.string.oc_risk_approvals_off_full_access)

                        RiskWarningId.APPROVALS_OFF ->
                            app.getString(R.string.oc_risk_approvals_off)

                        RiskWarningId.SANDBOX_INEFFECTIVE ->
                            app.getString(R.string.oc_risk_sandbox_ineffective, _sandbox.value.orEmpty())
                    },
                )
                append('\n')
            }
        }
    }

    fun selectModel(id: String) {
        val option = _models.value.firstOrNull { it.id == id } ?: return
        _model.value = id
        val effortStillValid = _effort.value?.let { it in option.efforts } ?: false
        if (!effortStillValid) _effort.value = option.defaultEffort
        persistConfig()
        refreshStatus()
    }

    fun selectEffort(value: String) {
        val model = _models.value.firstOrNull { it.id == _model.value }
        if (model != null && model.efforts.isNotEmpty() && value !in model.efforts) return
        _effort.value = value
        persistConfig()
        refreshStatus()
    }

    fun setApproval(value: String) {
        if (value !in FeatureProtocol.APPROVAL_POLICIES) return
        _approval.value = value
        persistConfig()
        refreshStatus()
    }

    fun setSandbox(value: String) {
        if (value !in FeatureProtocol.SANDBOX_MODES) return
        _sandbox.value = value
        persistConfig()
        refreshStatus()
    }

    private fun persistConfig() = viewModelScope.launch {
        if (!ensureConnected()) return@launch
        val before = saved
        val edits = listOf(
            "model" to JsonPrimitive(_model.value.orEmpty()),
            "model_reasoning_effort" to JsonPrimitive(_effort.value.orEmpty()),
            "approval_policy" to JsonPrimitive(_approval.value),
            "sandbox_mode" to JsonPrimitive(_sandbox.value),
        )
        val result = runCatching { FeatureProtocol.configBatchWriteParams(edits) }
            .getOrElse {
                _message.value = app().getString(R.string.oc_feature_config_invalid, it.message.orEmpty())
                return@launch
            }
        repo.ack(FeatureProtocol.CONFIG_BATCH_WRITE, result).onSuccess {
            saved = ConfigState(
                _model.value, _effort.value, _approval.value, _sandbox.value,
            )
            _message.value = app().getString(R.string.oc_feature_prefs_saved)
        }.onFailure { error ->
            saved = before
            before.model?.let { _model.value = it }
            before.effort?.let { _effort.value = it }
            before.approvalPolicy?.let { _approval.value = it }
            before.sandboxMode?.let { _sandbox.value = it }
            _message.value = app().getString(R.string.oc_feature_save_failed, error.message.orEmpty())
        }
        refreshStatus()
    }

    fun runCommand(id: FeatureCommandId, threadId: String?) = viewModelScope.launch {
        when (id) {
            FeatureCommandId.NEW -> {
                if (!ensureConnected()) return@launch
                val params = FeatureProtocol.threadStartParams(
                    cwd = RuntimeConfig.WORKSPACE,
                    model = _model.value,
                    approvalPolicy = _approval.value,
                    sandbox = _sandbox.value,
                )
                repo.call(FeatureProtocol.THREAD_START, params, app().getString(R.string.oc_feature_unavailable, FeatureProtocol.THREAD_START), ::parseThreadId)
                    .onSuccess { actions.tryEmit(FeatureAction.OpenThread(it)) }
                    .onFailure { _message.value = app().getString(R.string.oc_feature_new_failed, it.message.orEmpty()) }
            }

            FeatureCommandId.RESUME -> {
                refreshThreads()
                _message.value = app().getString(R.string.oc_feature_pick_thread)
            }

            FeatureCommandId.FORK -> {
                if (threadId == null) return@launch
                repo.call(
                    FeatureProtocol.THREAD_FORK,
                    FeatureProtocol.threadForkParams(threadId),
                    app().getString(R.string.oc_feature_unavailable, FeatureProtocol.THREAD_FORK),
                    ::parseThreadId,
                ).onSuccess { actions.tryEmit(FeatureAction.OpenThread(it)) }
                    .onFailure { _message.value = app().getString(R.string.oc_feature_fork_failed, it.message.orEmpty()) }
            }

            FeatureCommandId.COMPACT -> {
                if (threadId == null) return@launch
                repo.ack(
                    FeatureProtocol.THREAD_COMPACT_START,
                    FeatureProtocol.threadIdParams(FeatureProtocol.THREAD_COMPACT_START, threadId),
                ).onSuccess { _message.value = app().getString(R.string.oc_feature_compact_started) }
                    .onFailure { _message.value = app().getString(R.string.oc_feature_compact_failed, it.message.orEmpty()) }
            }

            FeatureCommandId.DIFF -> {
                if (threadId == null) return@launch
                loadDiffs(threadId)
            }

            FeatureCommandId.REVIEW -> {
                if (threadId == null) return@launch
                repo.call(
                    FeatureProtocol.REVIEW_START,
                    FeatureProtocol.reviewParams(threadId),
                    app().getString(R.string.oc_feature_unavailable, FeatureProtocol.REVIEW_START),
                    { if (it is kotlinx.serialization.json.JsonObject) it else null },
                ).onSuccess { _message.value = app().getString(R.string.oc_feature_review_started) }
                    .onFailure { _message.value = app().getString(R.string.oc_feature_review_failed, it.message.orEmpty()) }
            }

            FeatureCommandId.INIT -> {
                val content = """
                    # AGENTS.md
                    
                    Instruções do projeto (criada pelo OpenCodex / Codex app-server).
                    - Descreva aqui comandos de build e teste.
                    - Descreva convenções de código e arquivos que não devem ser editados.
                """.trimIndent() + "\n"
                val params = runCatching {
                    FeatureProtocol.writeAgentsParams(RuntimeConfig.WORKSPACE, content)
                }.getOrElse {
                    _message.value = app().getString(R.string.oc_feature_path_invalid, it.message.orEmpty())
                    return@launch
                }
                repo.ack(FeatureProtocol.FS_WRITE_FILE, params)
                    .onSuccess { _message.value = app().getString(R.string.oc_feature_agents_created) }
                    .onFailure { _message.value = "AGENTS.md: ${it.message}" }
            }

            FeatureCommandId.STATUS -> {
                refreshLimits()
                refreshStatus()
                _message.value = _status.value
            }
        }
    }

    suspend fun loadDiffs(threadId: String) {
        repo.call(
            FeatureProtocol.THREAD_TURNS_LIST,
            FeatureProtocol.threadIdParams(FeatureProtocol.THREAD_TURNS_LIST, threadId),
            app().getString(R.string.oc_feature_diffs_not_ready),
            ::parseDiffs,
        ).onSuccess {
            _diffs.value = it
            _message.value = if (it.isEmpty()) {
                app().getString(R.string.oc_feature_diffs_empty)
            } else {
                // Contagem por plural do locale (reaproveita oc_changes_file_count).
                app().resources.getQuantityString(R.plurals.oc_changes_file_count, it.size, it.size)
            }
        }.onFailure { _message.value = "Diffs: ${it.message}" }
    }

    /** Returns true when a steer request was actually sent. */
    fun steer(threadId: String?, text: String): Boolean {
        val turn = activeTurnId()
        if (threadId.isNullOrBlank() || turn.isNullOrBlank() || text.isBlank()) {
            _message.value = app().getString(R.string.oc_feature_steer_needs_turn)
            return false
        }
        val params = runCatching { FeatureProtocol.turnSteerParams(threadId, turn, text) }
            .getOrElse {
                _message.value = app().getString(R.string.oc_feature_steer_invalid, it.message.orEmpty())
                return false
            }
        viewModelScope.launch {
            repo.ack(FeatureProtocol.TURN_STEER, params)
                .onSuccess { _message.value = app().getString(R.string.oc_feature_steer_sent) }
                .onFailure { _message.value = "Steer: ${it.message}" }
        }
        return true
    }

    fun searchFiles(query: String) {
        if (query.isBlank()) {
            _matches.value = emptyList()
            _filesError.value = null
            return
        }
        val params = runCatching { FeatureProtocol.fuzzySearchParams(query, RuntimeConfig.WORKSPACE) }
            .getOrElse {
                _message.value = app().getString(R.string.oc_feature_search_invalid, it.message.orEmpty())
                _filesError.value = uiErrorFor(app(), it)
                return
            }
        viewModelScope.launch {
            repo.call(
                FeatureProtocol.FUZZY_FILE_SEARCH,
                params,
                app().getString(R.string.oc_feature_unavailable, FeatureProtocol.FUZZY_FILE_SEARCH),
                ::parseFuzzy,
            ).onSuccess {
                _filesError.value = null
                _matches.value = it.take(12)
            }.onFailure { _filesError.value = uiErrorFor(app(), it) }
        }
    }

    fun pickFile(path: String) {
        _pendingMention.value = path
        _matches.value = emptyList()
    }

    fun consumeMention() {
        _pendingMention.value = null
    }

    fun clearSearch() {
        _matches.value = emptyList()
        _filesError.value = null
    }

    fun renameThread(id: String, name: String) = viewModelScope.launch {
        val params = runCatching { FeatureProtocol.threadNameParams(id, name) }
            .getOrElse { _message.value = app().getString(R.string.oc_feature_name_invalid, it.message.orEmpty()); return@launch }
        repo.ack(FeatureProtocol.THREAD_NAME_SET, params)
            .onSuccess { _message.value = app().getString(R.string.oc_feature_renamed); refreshThreads() }
            .onFailure { _message.value = app().getString(R.string.oc_feature_rename_failed, it.message.orEmpty()) }
    }

    fun archiveThread(id: String) = viewModelScope.launch {
        repo.ack(
            FeatureProtocol.THREAD_ARCHIVE,
            FeatureProtocol.threadIdParams(FeatureProtocol.THREAD_ARCHIVE, id),
        ).onSuccess { _message.value = app().getString(R.string.oc_feature_archived); refreshThreads() }
            .onFailure { _message.value = app().getString(R.string.oc_feature_archive_failed, it.message.orEmpty()) }
    }

    fun deleteThread(id: String) = viewModelScope.launch {
        repo.ack(
            FeatureProtocol.THREAD_DELETE,
            FeatureProtocol.threadIdParams(FeatureProtocol.THREAD_DELETE, id),
        ).onSuccess { _message.value = app().getString(R.string.oc_feature_deleted); refreshThreads() }
            .onFailure { _message.value = app().getString(R.string.oc_feature_delete_failed, it.message.orEmpty()) }
    }

    fun clearMessage() {
        _message.value = ""
    }
}

class FeatureViewModelFactory(private val container: AppContainer) :
    androidx.lifecycle.ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
        FeatureViewModel(container) as T
}
