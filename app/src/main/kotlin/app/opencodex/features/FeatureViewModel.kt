package app.opencodex.features

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.opencodex.AppContainer
import app.opencodex.runtime.RuntimeConfig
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
    private val repo = FeatureRepository(container.codex)
    private val codex = container.codex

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
            _message.value = "Ambiente não iniciado: ${result.exceptionOrNull()?.message}"
        }
        return result.isSuccess
    }

    private suspend fun refreshModels() {
        repo.call(
            FeatureProtocol.MODEL_LIST,
            FeatureProtocol.modelListParams(),
            "model/list não disponível nesta versão.",
            ::parseModels,
        ).onSuccess { list ->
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
        }
    }

    private suspend fun refreshConfig() {
        repo.call(
            FeatureProtocol.CONFIG_READ,
            FeatureProtocol.configReadParams(RuntimeConfig.WORKSPACE),
            "config/read não disponível nesta versão.",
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
        if (!ensureConnected()) return
        repo.call(
            "thread/list",
            buildJsonObject {
                put("limit", 50)
                put("sortKey", "updated_at")
                put("sortDirection", "desc")
            },
            "thread/list não disponível nesta versão.",
            ::parseThreads,
        ).onSuccess { _threads.value = it }
    }

    suspend fun refreshLimits() {
        if (!ensureConnected()) return
        repo.call(
            FeatureProtocol.RATE_LIMITS_READ,
            null,
            "Requer login ChatGPT — limites não são expostos para chave de API.",
            ::parseRateLimits,
        ).onSuccess { _usage.value = it }
    }

    private fun refreshStatus() {
        val warning = FeatureProtocol.riskWarning(_approval.value, _sandbox.value)
        _status.value = buildString {
            append("Modelo: ${_model.value ?: "padrão do servidor"}")
            append(" · esforço: ${_effort.value ?: "padrão"}\n")
            append("Aprovação: ${_approval.value} · sandbox: ${_sandbox.value}\n")
            usage.value?.let {
                append("Uso: ${it.usedPercent}% na janela")
                it.windowMinutes?.let { mins -> append(" de ${mins} min") }
                append("\n")
            } ?: append("Uso: indisponível (${repo.reason(FeatureProtocol.RATE_LIMITS_READ) ?: "sem dados"})\n")
            // Sem glyph "⚠" (regra do design system: nunca emoji como ícone);
            // a severidade é comunicada pela caixa âmbar de Warning() no painel.
            warning?.let { append("$it\n") }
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
                _message.value = "Configuração inválida: ${it.message}"
                return@launch
            }
        repo.ack(FeatureProtocol.CONFIG_BATCH_WRITE, result).onSuccess {
            saved = ConfigState(
                _model.value, _effort.value, _approval.value, _sandbox.value,
            )
            _message.value = "Preferências salvas no config.toml via config/batchWrite."
        }.onFailure { error ->
            saved = before
            before.model?.let { _model.value = it }
            before.effort?.let { _effort.value = it }
            before.approvalPolicy?.let { _approval.value = it }
            before.sandboxMode?.let { _sandbox.value = it }
            _message.value = "Não foi possível salvar: ${error.message}"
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
                repo.call(FeatureProtocol.THREAD_START, params, "thread/start não disponível.", ::parseThreadId)
                    .onSuccess { actions.tryEmit(FeatureAction.OpenThread(it)) }
                    .onFailure { _message.value = "Nova conversa: ${it.message}" }
            }

            FeatureCommandId.RESUME -> {
                refreshThreads()
                _message.value = "Escolha uma conversa na aba Conversas."
            }

            FeatureCommandId.FORK -> {
                if (threadId == null) return@launch
                repo.call(
                    FeatureProtocol.THREAD_FORK,
                    FeatureProtocol.threadForkParams(threadId),
                    "thread/fork não disponível nesta versão.",
                    ::parseThreadId,
                ).onSuccess { actions.tryEmit(FeatureAction.OpenThread(it)) }
                    .onFailure { _message.value = "Bifurcar: ${it.message}" }
            }

            FeatureCommandId.COMPACT -> {
                if (threadId == null) return@launch
                repo.ack(
                    FeatureProtocol.THREAD_COMPACT_START,
                    FeatureProtocol.threadIdParams(FeatureProtocol.THREAD_COMPACT_START, threadId),
                ).onSuccess { _message.value = "Compactação iniciada; acompanhe os itens do turno." }
                    .onFailure { _message.value = "Compactar: ${it.message}" }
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
                    "review/start não disponível nesta versão.",
                    { if (it is kotlinx.serialization.json.JsonObject) it else null },
                ).onSuccess { _message.value = "Revisão iniciada nesta conversa." }
                    .onFailure { _message.value = "Revisão: ${it.message}" }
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
                    _message.value = "Caminho inválido: ${it.message}"
                    return@launch
                }
                repo.ack(FeatureProtocol.FS_WRITE_FILE, params)
                    .onSuccess { _message.value = "AGENTS.md criado no workspace via fs/writeFile." }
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
            "Histórico ainda não materializado (envie a primeira mensagem).",
            ::parseDiffs,
        ).onSuccess {
            _diffs.value = it
            _message.value = if (it.isEmpty()) "Nenhum diff registrado nesta conversa." else "${it.size} arquivo(s) alterado(s)."
        }.onFailure { _message.value = "Diffs: ${it.message}" }
    }

    /** Returns true when a steer request was actually sent. */
    fun steer(threadId: String?, text: String): Boolean {
        val turn = activeTurnId()
        if (threadId.isNullOrBlank() || turn.isNullOrBlank() || text.isBlank()) {
            _message.value = "Steer requer um turno ativo. Envie a mensagem como nova rodada."
            return false
        }
        val params = runCatching { FeatureProtocol.turnSteerParams(threadId, turn, text) }
            .getOrElse {
                _message.value = "Steer inválido: ${it.message}"
                return false
            }
        viewModelScope.launch {
            repo.ack(FeatureProtocol.TURN_STEER, params)
                .onSuccess { _message.value = "Mensagem injetada no turno ativo." }
                .onFailure { _message.value = "Steer: ${it.message}" }
        }
        return true
    }

    fun searchFiles(query: String) {
        if (query.isBlank()) {
            _matches.value = emptyList()
            return
        }
        val params = runCatching { FeatureProtocol.fuzzySearchParams(query, RuntimeConfig.WORKSPACE) }
            .getOrElse { _message.value = "Busca inválida: ${it.message}"; return }
        viewModelScope.launch {
            repo.call(
                FeatureProtocol.FUZZY_FILE_SEARCH,
                params,
                "fuzzyFileSearch não disponível nesta versão.",
                ::parseFuzzy,
            ).onSuccess { _matches.value = it.take(12) }
                .onFailure { _message.value = "Busca: ${it.message}" }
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
    }

    fun renameThread(id: String, name: String) = viewModelScope.launch {
        val params = runCatching { FeatureProtocol.threadNameParams(id, name) }
            .getOrElse { _message.value = "Nome inválido: ${it.message}"; return@launch }
        repo.ack(FeatureProtocol.THREAD_NAME_SET, params)
            .onSuccess { _message.value = "Conversa renomeada."; refreshThreads() }
            .onFailure { _message.value = "Renomear: ${it.message}" }
    }

    fun archiveThread(id: String) = viewModelScope.launch {
        repo.ack(
            FeatureProtocol.THREAD_ARCHIVE,
            FeatureProtocol.threadIdParams(FeatureProtocol.THREAD_ARCHIVE, id),
        ).onSuccess { _message.value = "Conversa arquivada."; refreshThreads() }
            .onFailure { _message.value = "Arquivar: ${it.message}" }
    }

    fun deleteThread(id: String) = viewModelScope.launch {
        repo.ack(
            FeatureProtocol.THREAD_DELETE,
            FeatureProtocol.threadIdParams(FeatureProtocol.THREAD_DELETE, id),
        ).onSuccess { _message.value = "Conversa apagada."; refreshThreads() }
            .onFailure { _message.value = "Apagar: ${it.message}" }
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
