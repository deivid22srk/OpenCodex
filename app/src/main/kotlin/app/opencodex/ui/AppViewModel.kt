package app.opencodex.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.opencodex.AppContainer
import app.opencodex.R
import app.opencodex.codex.ApprovalTitleKind
import app.opencodex.codex.DeviceLogin
import app.opencodex.codex.ItemInfo
import app.opencodex.codex.ThreadSummary
import app.opencodex.codex.TurnStateMachine
import app.opencodex.codex.TurnWatchdogPolicy
import app.opencodex.codex.UiEvent
import app.opencodex.data.ApprovalChoice
import app.opencodex.data.ApprovalRequest
import app.opencodex.data.ChatMessage
import app.opencodex.data.CommandInfo
import app.opencodex.data.CommandStatus
import app.opencodex.data.DiffInfo
import app.opencodex.data.MessageKind
import app.opencodex.data.TurnActivity
import app.opencodex.data.ProviderConfig
import app.opencodex.data.SecureStore
import app.opencodex.github.GitHubFlowError
import app.opencodex.github.GitHubFlowState
import app.opencodex.runtime.InstallProgress
import app.opencodex.runtime.RuntimeConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface Screen {
    data object Welcome : Screen
    data object Setup : Screen
    data object Login : Screen
    data object Home : Screen
    data class Agent(val threadId: String) : Screen
    data object Changes : Screen
    data object Files : Screen
    data object Settings : Screen
    data object Providers : Screen
    data object VirtualEnv : Screen
    data object GitHub : Screen
    data object Customize : Screen
    data object Integrations : Screen
}

class AppViewModel(private val container: AppContainer) : ViewModel() {
    private val appContext: Context = container.app
    private val prefs = container.prefs
    private val turnMachine = TurnStateMachine()
    private var turnTimeout: Job? = null
    /** Command output deltas that arrived before their item was completed. */
    private val commandOutputs = mutableMapOf<String, StringBuilder>()

    /**
     * Achado A6 do Crítico (R1): mensagens otimistas PENDENTES (id → texto).
     * Permite desfazê-las e restaurar o rascunho quando o transporte falha sem
     * eco (Error não-retryable, RuntimeExited). O eco do userMessage remove a
     * pendência correspondente (upsertItem, FIFO por corpo).
     */
    private val pendingOptimistic = mutableMapOf<String, String>()

    private val _screen = MutableStateFlow(initialScreen())
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    private val _install = MutableStateFlow<InstallProgress?>(null)
    val install: StateFlow<InstallProgress?> = _install.asStateFlow()

    private val _installError = MutableStateFlow<String?>(null)
    val installError: StateFlow<String?> = _installError.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _threads = MutableStateFlow<List<ThreadSummary>>(emptyList())
    val threads: StateFlow<List<ThreadSummary>> = _threads.asStateFlow()

    /**
     * P1-3 (rodada 1, problema 3): sinal de FALHA da carga de conversas —
     * não-nulo = falha (valor = detalhe técnico, pode ser vazio); null = ok.
     * A Home usa isso para mostrar ErrorState + "Tentar novamente" em vez do
     * EmptyState enganoso. Setado no catch/caminhos de falha de [refreshThreads].
     */
    private val _threadsError = MutableStateFlow<String?>(null)
    val threadsError: StateFlow<String?> = _threadsError.asStateFlow()

    private val _files = MutableStateFlow<List<String>>(emptyList())
    val files: StateFlow<List<String>> = _files.asStateFlow()

    private val _deviceLogin = MutableStateFlow<DeviceLogin?>(null)
    val deviceLogin: StateFlow<DeviceLogin?> = _deviceLogin.asStateFlow()

    private val _account = MutableStateFlow("")
    val account: StateFlow<String> = _account.asStateFlow()

    private val _approval = MutableStateFlow<ApprovalRequest?>(null)
    val approval: StateFlow<ApprovalRequest?> = _approval.asStateFlow()

    private val _thinking = MutableStateFlow(false)
    val thinking: StateFlow<Boolean> = _thinking.asStateFlow()

    /**
     * O que o agente está fazendo agora (rótulo + início). Alimenta o indicador
     * "Working (12s)" do chat — igual ao Codex Desktop. Null = ocioso.
     */
    private val _activity = MutableStateFlow<TurnActivity?>(null)
    val activity: StateFlow<TurnActivity?> = _activity.asStateFlow()

    /** Início do turno corrente, para o resumo "Trabalhou por …". */
    private var turnStartedAtMs: Long = 0L
    private var turnSawWork: Boolean = false

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** Busy DEDICADO do setup/download: não conflita com [busy] (Login/Settings). BUG #1. */
    private val _installBusy = MutableStateFlow(false)
    val installBusy: StateFlow<Boolean> = _installBusy.asStateFlow()

    /**
     * Provedor em cache (estado do VM): evita ler Keystore a cada recomposição.
     * Carregado uma vez no init (Dispatchers.IO) e atualizado em
     * saveProvider/clearProvider/logout. BUG #11.
     */
    private val _provider = MutableStateFlow<ProviderConfig?>(null)
    val provider: StateFlow<ProviderConfig?> = _provider.asStateFlow()

    /**
     * Diffs derivado de [messages] — nunca chamado na composição (BUG #11/#17
     * de perf). Usa a MESMA extração de [diffs()].
     */
    val diffs: StateFlow<List<DiffInfo>> = _messages
        .map { messages -> extractDiffs(messages) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    /**
     * BUG-006: rascunho a restaurar — quando o envio falha (rede/ambiente), a
     * mensagem otimista é removida e o texto volta ao composer. Non-nulo =
     * restaurar; a tela consome e chama [clearDraftRestore].
     */
    private val _draftRestore = MutableStateFlow<String?>(null)
    val draftRestore: StateFlow<String?> = _draftRestore.asStateFlow()

    fun clearDraftRestore() {
        _draftRestore.value = null
    }

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    // ---------- GitHub (conta + device flow) ----------

    /** Login do GitHub conectado (nome apenas; o token nunca entra no estado). */
    private val _githubAccount = MutableStateFlow<String?>(null)
    val githubAccount: StateFlow<String?> = _githubAccount.asStateFlow()

    /** Progresso do device flow / PAT; a tela resolve o erro para `oc_github_error_*`. */
    private val _githubDeviceFlow = MutableStateFlow<GitHubFlowState>(GitHubFlowState.Idle)
    val githubDeviceFlow: StateFlow<GitHubFlowState> = _githubDeviceFlow.asStateFlow()

    private val _githubBusy = MutableStateFlow(false)
    val githubBusy: StateFlow<Boolean> = _githubBusy.asStateFlow()

    private var githubJob: Job? = null

    private var activeThread: String? = null
    private var pendingLoginId: String? = null

    init {
        viewModelScope.launch {
            container.codex.events.collect { event -> handle(event) }
        }
        viewModelScope.launch {
            container.runtime.logs.collect { line -> _logs.value = (_logs.value + line).takeLast(120) }
        }
        viewModelScope.launch {
            _provider.value = withContext(Dispatchers.IO) { currentProvider() }
        }
        viewModelScope.launch {
            _githubAccount.value = withContext(Dispatchers.IO) {
                prefs.githubLogin.takeIf { it.isNotBlank() }
            }
        }
        refreshFiles()
    }

    private fun initialScreen(): Screen = when {
        !prefs.setupDone -> Screen.Welcome
        !prefs.loggedIn -> Screen.Login
        else -> Screen.Home
    }

    fun navigate(screen: Screen) {
        _screen.value = screen
        if (screen == Screen.Home) refreshThreads()
        if (screen == Screen.Files) refreshFiles()
    }

    fun beginSetup() {
        _installError.value = null
        // Reseta o progresso anterior (fases/cronômetro do setup reiniciam).
        _install.value = null
        _screen.value = Screen.Setup
        _installBusy.value = true
        container.keepAlive()
        viewModelScope.launch {
            runCatching {
                container.installer.install { progress -> _install.value = progress }
            }.onSuccess {
                prefs.setupDone = true
                _screen.value = Screen.Login
                _installBusy.value = false
            }.onFailure { error ->
                _installError.value = appContext.getString(
                    R.string.oc_setup_error_suffix,
                    error.message ?: appContext.getString(R.string.oc_setup_error_unknown),
                )
                _installBusy.value = false
            }
        }
    }

    fun retrySetup() = beginSetup()

    /**
     * Reinstala o binário companheiro `codex-code-mode-host` (execução de
     * comandos: apt/git/...) sem refazer o setup inteiro. Usado em
     * Configurações > "Reinstalar ambiente". Não reinicia o app-server; a
     * próxima execução de comando já encontra o host.
     */
    fun repairEnvironment() {
        if (_installBusy.value) return
        _installBusy.value = true
        viewModelScope.launch {
            runCatching { container.installer.codeModeHostOnStartup() }
                .onSuccess {
                    _toast.value = appContext.getString(R.string.oc_settings_repair_env_ok)
                }
                .onFailure { error ->
                    _toast.value = appContext.getString(
                        R.string.oc_setup_error_suffix,
                        error.message ?: appContext.getString(R.string.oc_setup_error_unknown),
                    )
                }
            _installBusy.value = false
        }
    }

    // ---------- Real authentication via app-server ----------

    fun loginWithApiKey(key: String) {
        if (key.isBlank()) return
        _busy.value = true
        viewModelScope.launch {
            val connected = container.codex.connect()
            if (connected.isFailure) {
                _toast.value = appContext.getString(
                    R.string.oc_toast_environment,
                    connected.exceptionOrNull()?.message.orEmpty(),
                )
                _busy.value = false
                return@launch
            }
            val result = container.codex.loginWithApiKey(key)
            _busy.value = false
            if (result.isFailure) {
                _toast.value = appContext.getString(
                    R.string.oc_toast_login_failed,
                    result.exceptionOrNull()?.message.orEmpty(),
                )
                return@launch
            }
            container.secure.put(SecureStore.OPENAI_KEY, key.trim())
            completeLogin()
        }
    }

    fun loginWithChatgpt() {
        _busy.value = true
        viewModelScope.launch {
            val connected = container.codex.connect()
            if (connected.isFailure) {
                _toast.value = appContext.getString(
                    R.string.oc_toast_environment,
                    connected.exceptionOrNull()?.message.orEmpty(),
                )
                _busy.value = false
                return@launch
            }
            val result = container.codex.startChatgptLogin()
            _busy.value = false
            result.onSuccess {
                pendingLoginId = it.loginId
                _deviceLogin.value = it
            }.onFailure {
                _toast.value = appContext.getString(
                    R.string.oc_toast_login_start_failed,
                    it.message.orEmpty(),
                )
            }
        }
    }

    fun cancelDeviceLogin() {
        pendingLoginId?.let { id ->
            viewModelScope.launch { container.codex.cancelLogin(id) }
        }
        pendingLoginId = null
        _deviceLogin.value = null
    }

    /** Logs out in app-server, clears local credentials and returns to Login. */
    fun logout() {
        _busy.value = true
        viewModelScope.launch {
            if (container.codex.connected.value) {
                runCatching { container.codex.logout() }
            }
            container.secure.remove(SecureStore.OPENAI_KEY)
            prefs.loggedIn = false
            pendingLoginId = null
            _deviceLogin.value = null
            _account.value = ""
            applyTurnEffects(turnMachine.selectThread(null))
            _messages.value = emptyList()
            commandOutputs.clear()
            _threads.value = emptyList()
            _threadsError.value = null
            _approval.value = null
            _thinking.value = false
            reloadProvider()
            _busy.value = false
            _screen.value = Screen.Login
            _toast.value = appContext.getString(R.string.oc_toast_logged_out)
        }
    }

    private suspend fun completeLogin() {
        prefs.loggedIn = true
        container.codex.account().onSuccess { state -> _account.value = state.display }
        refreshThreads()
        _screen.value = Screen.Home
        _toast.value = appContext.getString(R.string.oc_toast_connected)
    }

    // ---------- Real threads, files and turns ----------

    private suspend fun ensureConnected(): Boolean {
        if (container.codex.connected.value && container.runtime.isRunning) return true
        val result = container.codex.connect()
        if (result.isFailure) {
            _toast.value = appContext.getString(
                R.string.oc_toast_environment_not_started,
                result.exceptionOrNull()?.message.orEmpty(),
            )
        }
        return result.isSuccess
    }

    fun refreshThreads() {
        viewModelScope.launch {
            if (!ensureConnected()) {
                // Falha de carga: a Home NÃO pode mostrar "sem conversas" (vazio
                // real) quando a conexão é que falhou — sinaliza erro (P1-3).
                _threadsError.value = appContext.getString(R.string.oc_error_env_not_ready)
                return@launch
            }
            container.codex.listThreads()
                .onSuccess {
                    _threads.value = it
                    _threadsError.value = null
                }
                .onFailure {
                    // P2-5 (rodada 3): exceção → recurso localizado (uiErrorFor);
                    // sem dump técnico na UI — o bruto fica atrás de
                    // SHOW_TECHNICAL_DETAIL (ErrorText.kt), desligado por padrão.
                    _threadsError.value = uiErrorFor(appContext, it)
                    _toast.value = appContext.getString(
                        R.string.oc_toast_list_threads_failed,
                        it.message.orEmpty(),
                    )
                }
        }
    }

    fun codexInfo(): String = if (prefs.codexVersion == "local-import") {
        appContext.getString(R.string.oc_settings_codex_imported)
    } else {
        appContext.getString(R.string.oc_settings_codex_official, RuntimeConfig.CODEX_VERSION)
    }

    fun currentProvider(): ProviderConfig? = prefs.providerId.takeIf { it.isNotBlank() }?.let {
        ProviderConfig(
            id = it,
            name = prefs.providerName,
            baseUrl = prefs.providerBaseUrl,
            model = prefs.providerModel,
            apiKey = container.secure.get(SecureStore.PROVIDER_KEY).orEmpty(),
            requiresOpenAiAuth = prefs.providerOpenAiAuth,
        )
    }

    fun saveProvider(config: ProviderConfig) {
        prefs.providerId = config.id.trim()
        prefs.providerName = config.name.trim()
        prefs.providerBaseUrl = config.baseUrl.trim().trimEnd('/')
        prefs.providerModel = config.model.trim()
        prefs.providerOpenAiAuth = config.requiresOpenAiAuth
        container.secure.put(SecureStore.PROVIDER_KEY, config.apiKey.trim())
        viewModelScope.launch { reloadProvider() }
        restartRuntime(appContext.getString(R.string.oc_toast_provider_enabled, config.name.trim()))
    }

    fun clearProvider() {
        prefs.clearProvider()
        container.secure.remove(SecureStore.PROVIDER_KEY)
        viewModelScope.launch { reloadProvider() }
        restartRuntime(appContext.getString(R.string.oc_toast_provider_removed))
    }

    // ---------- GitHub login / logout / account ----------

    /**
     * Valida um Personal Access Token e, em sucesso, persiste no Keystore e
     * instala os helpers do rootfs. Nenhum token é logado.
     */
    fun githubLogin(token: String) {
        if (token.isBlank() || _githubBusy.value) return
        _githubBusy.value = true
        _githubDeviceFlow.value = GitHubFlowState.Idle
        githubJob?.cancel()
        githubJob = viewModelScope.launch {
            val result = container.github.loginWithToken(token)
            result.onSuccess { account ->
                withContext(Dispatchers.IO) {
                    container.github.installRuntimeHelpers(container.installer.rootfs)
                }
                _githubAccount.value = account.login
                _githubDeviceFlow.value = GitHubFlowState.Success(account)
                _toast.value = appContext.getString(R.string.oc_github_login_ok, account.display)
                restartRuntimeForGitHub()
            }.onFailure { error ->
                _githubDeviceFlow.value = GitHubFlowState.Failed(
                    githubErrorOf(error),
                    error.message,
                )
                _toast.value = appContext.getString(
                    R.string.oc_github_login_failed,
                    appContext.getString(githubErrorString(githubErrorOf(error))),
                )
            }
            _githubBusy.value = false
        }
    }

    /**
     * Inicia o device flow oficial do GitHub. Sem `client_id` configurado, a
     * tela deve oferecer o caminho PAT ([githubLogin]).
     */
    fun githubLoginWithDeviceFlow() {
        if (_githubBusy.value) return
        _githubBusy.value = true
        _githubDeviceFlow.value = GitHubFlowState.Idle
        githubJob?.cancel()
        githubJob = viewModelScope.launch {
            val result = container.github.loginWithDeviceFlow { state ->
                _githubDeviceFlow.value = state
            }
            result.onSuccess { account ->
                withContext(Dispatchers.IO) {
                    container.github.installRuntimeHelpers(container.installer.rootfs)
                }
                _githubAccount.value = account.login
                _toast.value = appContext.getString(R.string.oc_github_login_ok, account.display)
                restartRuntimeForGitHub()
            }.onFailure { error ->
                if (error is kotlinx.coroutines.CancellationException) {
                    _githubDeviceFlow.value = GitHubFlowState.Idle
                } else {
                    val kind = githubErrorOf(error)
                    _githubDeviceFlow.value = GitHubFlowState.Failed(kind, error.message)
                    _toast.value = appContext.getString(
                        R.string.oc_github_login_failed,
                        appContext.getString(githubErrorString(kind)),
                    )
                }
            }
            _githubBusy.value = false
        }
    }

    fun cancelGitHubDeviceFlow() {
        githubJob?.cancel()
        githubJob = null
        _githubBusy.value = false
        _githubDeviceFlow.value = GitHubFlowState.Idle
    }

    /** Desconecta: limpa o token do Keystore e o estado do `gh` no rootfs. */
    fun githubLogout() {
        if (_githubBusy.value) return
        _githubBusy.value = true
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                container.github.logout(container.installer.rootfs)
            }
            _githubAccount.value = null
            _githubDeviceFlow.value = GitHubFlowState.Idle
            _githubBusy.value = false
            _toast.value = appContext.getString(R.string.oc_github_logout_ok)
            restartRuntimeForGitHub()
        }
    }

    /** Revalida o token atual e atualiza o login exibido (falha = estado deslogado). */
    fun refreshGitHub() {
        if (_githubBusy.value || container.github.token() == null) return
        viewModelScope.launch {
            container.github.refreshStatus()
                .onSuccess { account ->
                    _githubAccount.value = account.login
                    prefs.githubLogin = account.login
                    prefs.githubScopes = account.scopes.joinToString(",")
                }
                .onFailure { _githubAccount.value = null }
        }
    }

    /** App-server é reiniciado para nascer com o ambiente GitHub injetado. */
    private fun restartRuntimeForGitHub() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                container.runtime.stop()
                container.codex.reset()
            }
            // Reabre o app-server já com GITHUB_TOKEN/GH_TOKEN (e restaura o
            // turno visual) para que o próximo comando do agente use o token.
            if (prefs.loggedIn) ensureConnected()
        }
    }

    /** Nome do login conectado, sem tocar no Keystore na composição. */
    fun githubLoginName(): String? = _githubAccount.value

    private fun githubErrorOf(error: Throwable): GitHubFlowError = when (error) {
        is app.opencodex.github.GitHubException -> error.error
        is app.opencodex.github.GitHubOAuthException ->
            app.opencodex.github.GitHubPollingPolicy.classify(error.error)
        is java.net.UnknownHostException, is java.net.ConnectException, is java.io.IOException ->
            GitHubFlowError.NETWORK
        else -> GitHubFlowError.UNKNOWN
    }

    private fun githubErrorString(error: GitHubFlowError): Int = when (error) {
        GitHubFlowError.MISSING_CLIENT_ID -> R.string.oc_github_error_missing_client_id
        GitHubFlowError.DEVICE_FLOW_DISABLED -> R.string.oc_github_error_device_flow_disabled
        GitHubFlowError.ACCESS_DENIED -> R.string.oc_github_error_access_denied
        GitHubFlowError.EXPIRED_TOKEN -> R.string.oc_github_error_expired_token
        GitHubFlowError.INVALID_CLIENT -> R.string.oc_github_error_invalid_client
        GitHubFlowError.INVALID_DEVICE_CODE -> R.string.oc_github_error_invalid_device_code
        GitHubFlowError.UNSUPPORTED_GRANT -> R.string.oc_github_error_unsupported_grant
        GitHubFlowError.RATE_LIMITED -> R.string.oc_github_error_rate_limited
        GitHubFlowError.UNAUTHORIZED -> R.string.oc_github_error_unauthorized
        GitHubFlowError.FORBIDDEN -> R.string.oc_github_error_forbidden
        GitHubFlowError.NOT_FOUND -> R.string.oc_github_error_not_found
        GitHubFlowError.VALIDATION -> R.string.oc_github_error_validation
        GitHubFlowError.NETWORK -> R.string.oc_github_error_network
        GitHubFlowError.SERVER -> R.string.oc_github_error_server
        GitHubFlowError.INVALID_TOKEN -> R.string.oc_github_error_invalid_token
        GitHubFlowError.UNKNOWN -> R.string.oc_github_error_unknown
    }

    /** Re-lê o provedor persistido e publica no estado do VM (Keystore em IO). */
    private suspend fun reloadProvider() {
        _provider.value = withContext(Dispatchers.IO) { currentProvider() }
    }

    private fun restartRuntime(message: String) {
        _busy.value = true
        viewModelScope.launch {
            container.runtime.stop()
            container.codex.reset()
            releaseTurn()
            runCatching { container.installer.applyProvider(currentProvider()) }
            _busy.value = false
            _toast.value = message
        }
    }

    fun importCodex(uri: Uri) {
        _busy.value = true
        viewModelScope.launch {
            runCatching { container.installer.installCodexFromUri(uri) }
                .onSuccess {
                    container.codex.reset()
                    prefs.codexVersion = "local-import"
                    _busy.value = false
                    if (container.installer.isInstalled()) {
                        prefs.setupDone = true
                        _screen.value = Screen.Login
                        _toast.value = appContext.getString(R.string.oc_toast_codex_imported_ready)
                    } else {
                        _toast.value = appContext.getString(R.string.oc_toast_codex_imported_partial)
                    }
                }
                .onFailure {
                    _busy.value = false
                    _toast.value = appContext.getString(
                        R.string.oc_toast_import_failed,
                        it.message.orEmpty(),
                    )
                }
        }
    }

    fun readFile(path: String): String? {
        val file = File(container.installer.rootfs, "root/workspace/$path")
        if (!file.isFile || !file.canonicalPath.startsWith(
                File(container.installer.rootfs, "root/workspace").canonicalPath,
            )
        ) return null
        return runCatching { if (file.length() <= 200_000L) file.readText() else null }.getOrNull()
    }

    /** Versão async para telas: I/O fora da main thread (BUG #12). */
    suspend fun readFileAsync(name: String): String? = withContext(Dispatchers.IO) { readFile(name) }

    fun refreshFiles() {
        viewModelScope.launch {
            _files.value = withContext(Dispatchers.IO) { workspaceFiles() }
        }
    }

    private fun workspaceFiles(): List<String> {
        val root = File(container.installer.rootfs, "root/workspace")
        return if (root.exists()) {
            runCatching {
                root.walkTopDown()
                    .maxDepth(4)
                    .filter { it.isFile }
                    .map { it.relativeTo(root).path }
                    .take(200)
                    .toList()
            }.getOrDefault(emptyList())
        } else emptyList()
    }

    fun openThread(id: String) {
        activeThread = id
        _messages.value = emptyList()
        commandOutputs.clear()
        pendingOptimistic.clear()
        applyTurnEffects(turnMachine.selectThread(id))
        _screen.value = Screen.Agent(id)
        viewModelScope.launch {
            if (!ensureConnected()) return@launch
            container.codex.resumeThread(id)
            container.codex.loadItems(id)
                .onSuccess { items -> _messages.value = items.mapNotNull { item -> item.toMessage(id) } }
                .onFailure {
                    _toast.value = appContext.getString(
                        R.string.oc_toast_load_thread_failed,
                        it.message.orEmpty(),
                    )
                }
        }
    }

    fun newThread() {
        _busy.value = true
        viewModelScope.launch {
            if (!ensureConnected()) { _busy.value = false; return@launch }
            val result = container.codex.newThread(RuntimeConfig.WORKSPACE)
            _busy.value = false
            result.onSuccess { id ->
                activeThread = id
                _messages.value = emptyList()
                commandOutputs.clear()
                pendingOptimistic.clear()
                applyTurnEffects(turnMachine.selectThread(id))
                _screen.value = Screen.Agent(id)
            }.onFailure {
                _toast.value = appContext.getString(
                    R.string.oc_toast_new_thread_failed,
                    it.message.orEmpty(),
                )
            }
        }
    }

    fun send(text: String) {
        if (text.isBlank()) return
        val thread = activeThread ?: return
        // Never leave an approval blocking the composer: deny+cancel it first.
        if (_approval.value != null) stopTurn()
        val optimisticId = "u-${System.currentTimeMillis()}"
        append(
            ChatMessage(
                id = optimisticId,
                threadId = thread,
                author = appContext.getString(R.string.oc_author_you),
                body = text.trim(),
                fromUser = true,
            ),
        )
        pendingOptimistic[optimisticId] = text.trim()
        container.runtime.noteActivity()
        // P2-4 (rodada 3): a 1ª mensagem do usuário semeia o preview local do
        // resumo — Home e título do chat mostram CONTEÚDO imediatamente, sem
        // esperar o próximo thread/list (que sobrescreve com o valor oficial).
        seedThreadPreview(thread, text)
        _thinking.value = true
        turnStartedAtMs = System.currentTimeMillis()
        turnSawWork = false
        _activity.value = TurnActivity(
            label = appContext.getString(R.string.oc_activity_thinking),
            startedAtMs = turnStartedAtMs,
        )
        viewModelScope.launch {
            if (!ensureConnected()) {
                _thinking.value = false
                sendFailed(optimisticId, text)
                return@launch
            }
            if (container.codex.threadId != thread) {
                val resumed = container.codex.resumeThread(thread)
                if (resumed.isFailure) {
                    _thinking.value = false
                    sendFailed(optimisticId, text)
                    _toast.value = appContext.getString(
                        R.string.oc_toast_resume_failed,
                        resumed.exceptionOrNull()?.message.orEmpty(),
                    )
                    return@launch
                }
            }
            val sent = container.codex.startTurn(text.trim())
            if (sent.isFailure) {
                _thinking.value = false
                sendFailed(optimisticId, text)
                _toast.value = appContext.getString(
                    R.string.oc_toast_send_failed,
                    sent.exceptionOrNull()?.message.orEmpty(),
                )
            } else {
                // Some servers reply before `turn/started`; arm the watchdog
                // so a missing notification can never leave "pensando" stuck.
                turnMachine.arm(thread)
                armTurnTimeout()
            }
        }
    }

    /**
     * BUG-006 + achado A6 do Crítico (R1): falha de envio nunca engole o
     * texto — remove a mensagem otimista órfã e devolve o rascunho ao composer
     * (o usuário edita e reenvia; nada desaparece e nada aparece como enviado).
     */
    private fun sendFailed(optimisticId: String, text: String) {
        removeMessage(optimisticId)
        pendingOptimistic.remove(optimisticId)
        _draftRestore.value = text
    }

    /**
     * Achado A6 (R1): erro não-retryable ou morte do processo DEPOIS do
     * `turn/start` aceito — o eco do userMessage nunca vai chegar. Desfaz as
     * otimistas pendentes e devolve o rascunho (a mensagem que “sumiu”).
     */
    private fun restorePendingDrafts() {
        if (pendingOptimistic.isEmpty()) return
        val text = pendingOptimistic.values.lastOrNull() ?: return
        pendingOptimistic.keys.forEach { removeMessage(it) }
        pendingOptimistic.clear()
        _draftRestore.value = text
    }

    private fun removeMessage(id: String) {
        _messages.value = _messages.value.filterNot { it.id == id }
    }

    fun resolveApproval(choice: ApprovalChoice) {
        val request = _approval.value ?: return
        val id = request.id.toLongOrNull() ?: 0L
        _approval.value = null
        turnMachine.onApprovalResolved()
        viewModelScope.launch {
            when (choice) {
                ApprovalChoice.DENY -> container.codex.answerApproval(id, "decline")
                ApprovalChoice.ALWAYS -> container.codex.answerApproval(id, "accept", forSession = true)
                ApprovalChoice.ONCE -> container.codex.answerApproval(id, "accept")
            }
        }
    }

    fun stopTurn() {
        val pendingApproval = turnMachine.onApprovalResolved()
        releaseTurn()
        viewModelScope.launch {
            if (pendingApproval != null) container.codex.cancelApproval(pendingApproval)
            container.codex.interrupt()
        }
    }

    private fun releaseTurn() {
        turnTimeout?.cancel()
        turnTimeout = null
        val snapshot = turnMachine.snapshot()
        applyTurnEffects(
            turnMachine.onTurnCompleted("interrupted", null, snapshot.turnId, snapshot.threadId),
        )
        _approval.value = null
        _thinking.value = false
    }

    fun clearToast() { _toast.value = null }

    fun threadTitle(id: String): String =
        _threads.value.firstOrNull { it.id == id }?.let { summary ->
            // P2-4 (rodada 3): título derivado de CONTEÚDO — nome, depois
            // preview trimmed; só cai no id técnico quando não há nada.
            summary.name?.takeIf { it.isNotBlank() }
                ?: summary.preview?.trim()?.takeIf { it.isNotBlank() }?.take(48)
        }
            ?: appContext.getString(R.string.oc_thread_fallback_title, id.take(8))

    fun diffs(): List<DiffInfo> = extractDiffs(_messages.value)

    // ---------- Render state helpers ----------

    private fun append(message: ChatMessage) {
        _messages.value = _messages.value + message
    }

    /**
     * P2-4 (rodada 3): primeira mensagem do usuário → preview local do
     * [ThreadSummary]. Se a conversa ainda não veio no thread/list (recém
     * criada), um resumo provisório é inserido no topo — o próximo
     * refreshThreads substitui a lista inteira pelo valor do app-server.
     * Só preenche quando NÃO há nem nome nem preview útil.
     */
    private fun seedThreadPreview(threadId: String, text: String) {
        val preview = text.trim().take(48)
        if (preview.isEmpty()) return
        val current = _threads.value.firstOrNull { it.id == threadId }
        if (current == null) {
            // Conversa recém-criada ainda não listada: resumo provisório no
            // topo (o próximo refreshThreads substitui a lista inteira).
            val now = System.currentTimeMillis() / 1000
            _threads.value = listOf(
                ThreadSummary(
                    id = threadId,
                    name = null,
                    preview = preview,
                    createdAt = now,
                    updatedAt = now,
                ),
            ) + _threads.value
            return
        }
        // Só preenche quando NÃO há nem nome nem preview útil (branco/espaços).
        val hasTitle = !current.name.isNullOrBlank()
        val hasPreview = !current.preview.isNullOrBlank()
        if (hasTitle || hasPreview) return
        _threads.value = _threads.value.map {
            if (it.id == threadId) current.copy(preview = preview) else it
        }
    }

    private fun updateMessage(id: String, transform: (ChatMessage) -> ChatMessage) {
        _messages.value = _messages.value.map { if (it.id == id) transform(it) else it }
    }

    private fun upsertItem(item: ItemInfo, eventThreadId: String? = null) {
        // Achado A5b (R1): a mensagem nasce na thread DO EVENTO (não em
        // `activeThread`) — trocar de thread no meio do turno não cria bolha
        // fantasma nem deixa otimista órfã.
        val thread = eventThreadId ?: activeThread ?: "local"
        val base = item.toMessage(thread) ?: return
        updateActivityFor(base)
        val rendered = if (base.kind == MessageKind.COMMAND) {
            val output = commandOutputs.remove(item.id)?.toString()
            if (output.isNullOrEmpty()) base else {
                base.copy(command = base.command?.copy(output = output))
            }
        } else base
        // O eco do userMessage chegou: limpa a pendência correspondente (FIFO
        // por corpo) — `restorePendingDrafts` nunca desfaz mensagem já
        // reconciliada pelo servidor.
        if (rendered.fromUser && rendered.kind == MessageKind.TEXT) {
            pendingOptimistic.entries
                .firstOrNull { it.value.trim() == rendered.body.trim() }
                ?.let { pendingOptimistic.remove(it.key) }
        }
        _messages.value = reconcileUpsert(_messages.value, rendered)
    }

    private fun armTurnTimeout() {
        turnTimeout?.cancel()
        turnTimeout = viewModelScope.launch {
            delay(TURN_TIMEOUT_MS)
            if (turnMachine.snapshot().active) {
                // BUG-001b: um timeout DEVE interromper o turno no servidor —
                // sem isso o exec continua órfão no rootfs (CPU/rede) e o
                // app-server fica com o turno inProgress para sempre.
                viewModelScope.launch { runCatching { container.codex.interrupt() } }
                applyTurnEffects(turnMachine.onTimeout())
                _approval.value = null
                _thinking.value = false
                _toast.value = appContext.getString(R.string.oc_toast_turn_timeout)
            }
        }
    }

    /**
     * Achado A2 (R1): única porta de rearm do watchdog — decide via
     * [TurnWatchdogPolicy] (pura, testada) e também prova vida ao runtime
     * (achado A7: o idle-killer do proot só via tráfego; eventos do turno
     * ativo precisam atualizar `lastActivity` ou `sleep` silencioso >10 min
     * matava o processo inteiro).
     */
    private fun reArmIfAlive(event: UiEvent, accepted: Boolean) {
        container.runtime.noteActivity()
        if (TurnWatchdogPolicy.reArmAfter(event, accepted, turnMachine.snapshot().active)) {
            armTurnTimeout()
        }
    }

    private fun applyTurnEffects(effects: List<TurnStateMachine.Effect>) {
        effects.forEach { effect ->
            when (effect) {
                is TurnStateMachine.Effect.BeginStream -> append(
                    ChatMessage(
                        id = "a-${effect.itemId}",
                        threadId = activeThread ?: "local",
                        author = appContext.getString(R.string.oc_author_codex),
                        body = effect.delta,
                        fromUser = false,
                        streaming = true,
                    ),
                )

                is TurnStateMachine.Effect.AppendStream ->
                    updateMessage("a-${effect.itemId}") { it.copy(body = it.body + effect.delta) }

                is TurnStateMachine.Effect.FinishStream ->
                    updateMessage("a-${effect.itemId}") {
                        it.copy(body = effect.finalText, streaming = false)
                    }

                is TurnStateMachine.Effect.DropStream ->
                    updateMessage("a-${effect.itemId}") { it.copy(streaming = false) }

                is TurnStateMachine.Effect.UpsertItem -> upsertItem(effect.item, effect.threadId)

                is TurnStateMachine.Effect.EndTurn -> {
                    turnTimeout?.cancel()
                    turnTimeout = null
                    _thinking.value = false
                    _activity.value = null
                    finishTurnSummary()
                    // pendingOptimistic NÃO é limpo aqui: restorePendingDrafts()
                    // (Error/RuntimeExited) precisa das pendências DEPOIS que o
                    // transporte fechou; cada entrada é consumida pelo eco
                    // (upsertItem) ou pela própria restauração.
                }
            }
        }
    }

    /**
     * Indicador "Working": traduz o item que acabou de chegar/atualizar em um
     * rótulo curto (igual ao cabeçalho vivo do Codex Desktop). Só vale para o
     * turno em andamento da thread ativa.
     */
    private fun updateActivityFor(message: ChatMessage) {
        if (!_thinking.value) return
        val label = when {
            message.kind == MessageKind.COMMAND -> {
                val running = message.command?.status == CommandStatus.RUNNING
                if (running) {
                    appContext.getString(R.string.oc_activity_running_cmd)
                } else {
                    appContext.getString(R.string.oc_activity_command)
                }
            }
            message.kind == MessageKind.DIFF -> appContext.getString(R.string.oc_activity_editing)
            else -> return
        }
        turnSawWork = true
        val started = turnStartedAtMs.takeIf { it > 0 } ?: System.currentTimeMillis()
        _activity.value = TurnActivity(
            label = label,
            detail = message.command?.command ?: message.diff?.path,
            startedAtMs = started,
        )
    }

    /**
     * Fecha o turno anexando "Trabalhou por …" à última mensagem textual do
     * agente (resumo do Codex Desktop). Usa o formato localizado de duração.
     */
    private fun finishTurnSummary() {
        if (!turnSawWork || turnStartedAtMs <= 0) return
        val elapsed = (System.currentTimeMillis() - turnStartedAtMs).coerceAtLeast(0)
        turnStartedAtMs = 0L
        turnSawWork = false
        if (elapsed < 1_000) return
        val summary = appContext.getString(R.string.oc_turn_worked_for, formatElapsed(elapsed))
        val target = _messages.value.lastOrNull { !it.fromUser && it.kind == MessageKind.TEXT }
            ?: _messages.value.lastOrNull { !it.fromUser }
            ?: return
        updateMessage(target.id) { it.copy(turnSummary = summary) }
    }

    private fun formatElapsed(ms: Long): String = when {
        ms < 60_000 -> appContext.getString(
            R.string.oc_duration_s,
            String.format(java.util.Locale.getDefault(), "%.1f", ms / 1_000f),
        )
        else -> {
            val min = ms / 60_000
            val sec = (ms % 60_000) / 1_000
            if (sec == 0L) {
                appContext.getString(R.string.oc_duration_min, min)
            } else {
                appContext.getString(R.string.oc_duration_min_s, min, sec)
            }
        }
    }

    private fun app.opencodex.codex.ItemInfo.toMessage(thread: String): ChatMessage? = when (type) {
        "userMessage" -> ChatMessage(
            id, thread, appContext.getString(R.string.oc_author_you), effectiveText, true,
        )
        "agentMessage" -> ChatMessage(
            id, thread, appContext.getString(R.string.oc_author_codex), effectiveText, false,
        )
        "commandExecution" -> ChatMessage(
            id, thread, appContext.getString(R.string.oc_author_codex), "", false,
            kind = MessageKind.COMMAND,
            command = CommandInfo(
                command = effectiveCommand.orEmpty(),
                output = effectiveOutput.orEmpty(),
                status = when (effectiveStatus) {
                    "failed", "declined" -> CommandStatus.FAILED
                    "completed" -> CommandStatus.DONE
                    else -> CommandStatus.RUNNING
                },
                durationMs = effectiveDurationMs,
            ),
        )
        "fileChange" -> {
            val change = effectiveChanges.firstOrNull()
            ChatMessage(
                id, thread, appContext.getString(R.string.oc_author_codex), "", false,
                kind = MessageKind.DIFF,
                diff = DiffInfo(
                    path = change?.path.orEmpty(),
                    patch = change?.diff.orEmpty(),
                    added = change?.diff?.lineSequence()?.count { it.startsWith("+") && !it.startsWith("+++") } ?: 0,
                    removed = change?.diff?.lineSequence()?.count { it.startsWith("-") && !it.startsWith("---") } ?: 0,
                ),
            )
        }
        else -> null
    }

    // ---------- Client events ----------

    private suspend fun handle(event: UiEvent) {
        when (event) {
            is UiEvent.TurnStarted -> {
                applyTurnEffects(turnMachine.onTurnStarted(event.id, event.threadId))
                _thinking.value = true
                reArmIfAlive(event, turnMachine.ownsEvent(event.threadId, null))
            }

            is UiEvent.MessageDelta -> {
                val effects = turnMachine.onDelta(event.itemId, event.delta, event.threadId, event.turnId)
                applyTurnEffects(effects)
                if (effects.isNotEmpty()) {
                    _thinking.value = false
                    reArmIfAlive(event, true)
                }
            }

            is UiEvent.ItemStarted -> {
                applyTurnEffects(turnMachine.onItemStarted(event.item.id, event.threadId, event.turnId))
                // Achado A2 (R1): item que INICIA também prova vida (ex.: build
                // silencioso que ainda não emitiu output).
                reArmIfAlive(event, turnMachine.ownsEvent(event.threadId, event.turnId))
            }

            is UiEvent.ItemCompleted -> {
                applyTurnEffects(turnMachine.onItemCompleted(event.item, event.threadId, event.turnId))
                reArmIfAlive(event, turnMachine.ownsEvent(event.threadId, event.turnId))
            }

            is UiEvent.CommandOutput -> {
                // Achado A2 (R1): outputDelta de OUTRO thread/turno (órfão) não
                // atualiza a lista nem rearma o watchdog do turno atual.
                if (turnMachine.ownsEvent(event.threadId, event.turnId)) {
                    val buffer = commandOutputs.getOrPut(event.itemId) { StringBuilder() }
                    buffer.append(event.chunk)
                    updateMessage(event.itemId) { message ->
                        if (message.command != null) {
                            message.copy(command = message.command.copy(output = buffer.toString()))
                        } else message
                    }
                    reArmIfAlive(event, true)
                }
            }

            is UiEvent.TurnCompleted -> {
                applyTurnEffects(
                    turnMachine.onTurnCompleted(event.status, event.message, event.turnId, event.threadId),
                )
                turnTimeout?.cancel()
                turnTimeout = null
                _thinking.value = false
                if (event.status == "failed" && !event.message.isNullOrBlank()) {
                    _toast.value = appContext.getString(R.string.oc_toast_turn_failed, event.message)
                }
            }

            is UiEvent.Approval -> {
                turnMachine.onApprovalRequested(event.requestId)
                reArmIfAlive(event, true)
                // P2-1: o codex layer emite IDENTIFICADOR estável — o título e o
                // motivo-padrão são resolvidos AQUI (UI/VM) por recursos; o
                // motivo do servidor, quando existe, segue como detalhe técnico.
                _approval.value = ApprovalRequest(
                    id = event.requestId.toString(),
                    title = appContext.getString(
                        when (event.titleKind) {
                            ApprovalTitleKind.COMMAND -> R.string.oc_approval_title_command
                            ApprovalTitleKind.FILE_CHANGE -> R.string.oc_approval_title_file_change
                        },
                    ),
                    command = event.command,
                    reason = event.reason
                        ?: appContext.getString(R.string.oc_approval_reason_default),
                    kind = event.kind,
                )
            }

            is UiEvent.LoginCompleted -> {
                if (event.loginId != null && pendingLoginId != null && event.loginId != pendingLoginId) return
                pendingLoginId = null
                _deviceLogin.value = null
                _busy.value = false
                if (event.success) {
                    completeLogin()
                } else {
                    _toast.value = appContext.getString(
                        R.string.oc_toast_login_result,
                        event.error ?: appContext.getString(R.string.oc_login_failed_generic),
                    )
                }
            }

            is UiEvent.AccountUpdated -> {
                _account.value = listOfNotNull(event.authMode, event.planType).joinToString(" · ")
                refreshThreads()
            }

            is UiEvent.RuntimeExited -> {
                applyTurnEffects(turnMachine.onTransportClosed())
                turnTimeout?.cancel()
                turnTimeout = null
                _approval.value = null
                _thinking.value = false
                _busy.value = false
                restorePendingDrafts()
                _toast.value = appContext.getString(R.string.oc_toast_runtime_exited, event.code)
            }

            is UiEvent.Error -> {
                _thinking.value = false
                _toast.value = event.message
                restorePendingDrafts()
            }

            is UiEvent.ThreadStarted -> {
                // BUG-005: thread criada por outro fluxo (painel de recursos,
                // fork do app-server) deve aparecer na lista sem refresh manual.
                refreshThreads()
            }
        }
    }

    companion object {
        /**
         * BUG-001a: 3 min era curto para turnos de execução real (instalações,
         * builds) mesmo rearmado — 10 min com rearmo por atividade cobre
         * comandos longos sem prender a UI num turno morto.
         */
        private const val TURN_TIMEOUT_MS = 600_000L
    }
}

/**
 * Extração pura de diffs compartilhada por [AppViewModel.diffs] (estado)
 * e [AppViewModel.diffs] (função, mantida por compat).
 */
fun extractDiffs(messages: List<ChatMessage>): List<DiffInfo> = messages.mapNotNull { it.diff }

/**
 * BUG-002: reconciliação PURA do upsert de um item do app-server com a lista
 * atual de mensagens. O app-server faz ECO do userMessage (item/started +
 * item/completed com ID estável do servidor); a mensagem otimista de
 * `send()` tem id local `u-*` — sem reconciliação viravam 2 bolhas. Regra:
 * upsert por id; para userMessage sem match de id, o eco SUBSTITUI a otimista
 * pendente de mesmo corpo (FIFO cobre "ola","ola" em sequência). Dedupe na
 * ORIGEM (estado), nunca na renderização. Unit-testável sem Android.
 */
fun reconcileUpsert(messages: List<ChatMessage>, rendered: ChatMessage): List<ChatMessage> {
    val index = messages.indexOfFirst { it.id == rendered.id }
    if (index >= 0) {
        return messages.mapIndexed { i, message -> if (i == index) rendered else message }
    }
    if (rendered.fromUser && rendered.kind == MessageKind.TEXT) {
        val pending = messages.indexOfFirst { optimistic ->
            optimistic.id.startsWith("u-") &&
                optimistic.threadId == rendered.threadId &&
                optimistic.fromUser &&
                // Achado A5a (R1): normaliza whitespace antes do match por
                // corpo — o eco do servidor pode preservar espaços finais que
                // `send()` trimou ("ola mundo " ≠ "ola mundo" virava 2 bolhas).
                normalizeForMatch(optimistic.body) == normalizeForMatch(rendered.body)
        }
        if (pending >= 0) {
            return messages.mapIndexed { i, message -> if (i == pending) rendered else message }
        }
    }
    return messages + rendered
}

/** Match por corpo tolerante: trim + colapso de whitespace interno. */
private fun normalizeForMatch(body: String): String =
    body.trim().replace(Regex("\\s+"), " ")

class AppViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T = AppViewModel(container) as T
}
