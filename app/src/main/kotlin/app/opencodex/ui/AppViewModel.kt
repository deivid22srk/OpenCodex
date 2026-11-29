package app.opencodex.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.opencodex.AppContainer
import app.opencodex.codex.DeviceLogin
import app.opencodex.codex.ThreadSummary
import app.opencodex.codex.UiEvent
import app.opencodex.data.ApprovalChoice
import app.opencodex.data.ApprovalRequest
import app.opencodex.data.ChatMessage
import app.opencodex.data.CommandInfo
import app.opencodex.data.CommandStatus
import app.opencodex.data.DiffInfo
import app.opencodex.data.MessageKind
import app.opencodex.data.ProviderConfig
import app.opencodex.data.SecureStore
import app.opencodex.runtime.InstallProgress
import app.opencodex.runtime.RuntimeConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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
}

class AppViewModel(private val container: AppContainer) : ViewModel() {
    private val prefs = container.prefs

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

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private var activeThread: String? = null
    private var streamingItemId: String? = null
    private var pendingLoginId: String? = null

    init {
        viewModelScope.launch {
            container.codex.events.collect { event -> handle(event) }
        }
        viewModelScope.launch {
            container.runtime.logs.collect { line -> _logs.value = (_logs.value + line).takeLast(120) }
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
        _screen.value = Screen.Setup
        container.keepAlive()
        viewModelScope.launch {
            runCatching {
                container.installer.install { progress -> _install.value = progress }
            }.onSuccess {
                prefs.setupDone = true
                _screen.value = Screen.Login
            }.onFailure { error ->
                _installError.value = error.message ?: "Falha desconhecida na instalação"
            }
        }
    }

    fun retrySetup() = beginSetup()

    // ---------- Real authentication via app-server ----------

    fun loginWithApiKey(key: String) {
        if (key.isBlank()) return
        _busy.value = true
        viewModelScope.launch {
            val connected = container.codex.connect()
            if (connected.isFailure) {
                _toast.value = "Ambiente: ${connected.exceptionOrNull()?.message}"
                _busy.value = false
                return@launch
            }
            val result = container.codex.loginWithApiKey(key)
            _busy.value = false
            if (result.isFailure) {
                _toast.value = "Login falhou: ${result.exceptionOrNull()?.message}"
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
                _toast.value = "Ambiente: ${connected.exceptionOrNull()?.message}"
                _busy.value = false
                return@launch
            }
            val result = container.codex.startChatgptLogin()
            _busy.value = false
            result.onSuccess {
                pendingLoginId = it.loginId
                _deviceLogin.value = it
            }.onFailure {
                _toast.value = "Não foi possível iniciar o login: ${it.message}"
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

    private suspend fun completeLogin() {
        prefs.loggedIn = true
        container.codex.account().onSuccess { state -> _account.value = state.display }
        refreshThreads()
        _screen.value = Screen.Home
        _toast.value = "Conectado ao Codex."
    }

    // ---------- Real threads, files and turns ----------

    private suspend fun ensureConnected(): Boolean {
        if (container.codex.connected.value) return true
        val result = container.codex.connect()
        if (result.isFailure) {
            _toast.value = "Ambiente não iniciado: ${result.exceptionOrNull()?.message}"
        }
        return result.isSuccess
    }

    fun refreshThreads() {
        viewModelScope.launch {
            if (!ensureConnected()) return@launch
            container.codex.listThreads()
                .onSuccess { _threads.value = it }
                .onFailure { _toast.value = "Não foi possível listar conversas: ${it.message}" }
        }
    }

    fun codexInfo(): String = if (prefs.codexVersion == "local-import") {
        "importado do dispositivo"
    } else {
        "v${RuntimeConfig.CODEX_VERSION} · oficial"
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
        restartRuntime("Provedor ${config.name} ativado.")
    }

    fun clearProvider() {
        prefs.clearProvider()
        container.secure.remove(SecureStore.PROVIDER_KEY)
        restartRuntime("Provedor removido. Usando OpenAI.")
    }

    private fun restartRuntime(message: String) {
        _busy.value = true
        viewModelScope.launch {
            container.runtime.stop()
            container.codex.reset()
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
                        _toast.value = "Codex importado. Ambiente pronto."
                    } else {
                        _toast.value = "Codex importado. Conclua o download do Debian/proot com “Tentar novamente”."
                    }
                }
                .onFailure {
                    _busy.value = false
                    _toast.value = "Falha ao importar: ${it.message}"
                }
        }
    }

    fun readFile(path: String): String? {
        val file = File(container.installer.rootfs, "root/workspace/$path")
        if (!file.isFile || !file.canonicalPath.startsWith(
                File(container.installer.rootfs, "root/workspace").canonicalPath,
            )
        ) return null
        return runCatching { if (file.length() <= 200_000) file.readText() else null }.getOrNull()
    }

    fun refreshFiles() {
        val root = File(container.installer.rootfs, "root/workspace")
        _files.value = if (root.exists()) {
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
        _screen.value = Screen.Agent(id)
        viewModelScope.launch {
            if (!ensureConnected()) return@launch
            container.codex.resumeThread(id)
            container.codex.loadItems(id)
                .onSuccess { items -> _messages.value = items.mapNotNull { item -> item.toMessage(id) } }
                .onFailure { _toast.value = "Não foi possível carregar a conversa: ${it.message}" }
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
                _screen.value = Screen.Agent(id)
            }.onFailure { _toast.value = "Não foi possível criar a conversa: ${it.message}" }
        }
    }

    fun send(text: String) {
        if (text.isBlank()) return
        val thread = activeThread ?: return
        append(
            ChatMessage(
                id = "u-${System.currentTimeMillis()}",
                threadId = thread,
                author = "You",
                authorColor = 0xFFA78BFA.toLong(),
                body = text.trim(),
                fromUser = true,
            ),
        )
        _thinking.value = true
        viewModelScope.launch {
            if (container.codex.threadId == null) {
                container.codex.resumeThread(thread)
            }
            val sent = container.codex.startTurn(text.trim())
            if (sent.isFailure) {
                _thinking.value = false
                _toast.value = "Falha ao enviar: ${sent.exceptionOrNull()?.message}"
            }
        }
    }

    fun resolveApproval(choice: ApprovalChoice) {
        val request = _approval.value ?: return
        viewModelScope.launch {
            val decision = if (choice == ApprovalChoice.DENY) "decline" else "accept"
            container.codex.answerApproval(request.id.toLongOrNull() ?: 0L, decision, choice == ApprovalChoice.ALWAYS)
            _approval.value = null
        }
    }

    fun stopTurn() {
        _thinking.value = false
        viewModelScope.launch { container.codex.interrupt() }
    }

    fun clearToast() { _toast.value = null }

    fun threadTitle(id: String): String =
        _threads.value.firstOrNull { it.id == id }?.let { it.name ?: it.preview }?.take(48)?.ifBlank { null }
            ?: "Conversa ${id.take(8)}"

    fun diffs(): List<DiffInfo> = _messages.value.mapNotNull { it.diff }

    private fun append(message: ChatMessage) {
        _messages.value = _messages.value + message
    }

    private fun app.opencodex.codex.ItemInfo.toMessage(thread: String): ChatMessage? = when (type) {
        "userMessage" -> ChatMessage(id, thread, "You", 0xFFA78BFA.toLong(), text.orEmpty(), true)
        "agentMessage" -> ChatMessage(id, thread, "Codex", 0xFFA78BFA.toLong(), text.orEmpty(), false)
        "commandExecution" -> ChatMessage(
            id, thread, "Codex", 0xFFA78BFA.toLong(), "", false,
            kind = MessageKind.COMMAND,
            command = CommandInfo(
                command = commandExecution?.command.orEmpty(),
                output = commandExecution?.output.orEmpty(),
                status = when (commandExecution?.status) {
                    "failed", "declined" -> CommandStatus.FAILED
                    "completed" -> CommandStatus.DONE
                    else -> CommandStatus.RUNNING
                },
                durationMs = commandExecution?.durationMs ?: 0,
            ),
        )
        "fileChange" -> {
            val change = fileChange?.changes?.firstOrNull()
            ChatMessage(
                id, thread, "Codex", 0xFFA78BFA.toLong(), "", false,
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

    private suspend fun handle(event: UiEvent) {
        when (event) {
            is UiEvent.MessageDelta -> {
                _thinking.value = false
                val current = _messages.value
                val last = current.lastOrNull()
                if (streamingItemId == event.itemId && last != null && !last.fromUser && last.streaming) {
                    _messages.value = current.dropLast(1) + last.copy(body = last.body + event.delta)
                } else {
                    streamingItemId = event.itemId
                    val thread = activeThread ?: "local"
                    append(
                        ChatMessage(
                            id = "a-${event.itemId}", threadId = thread, author = "Codex",
                            authorColor = 0xFFA78BFA.toLong(), body = event.delta,
                            fromUser = false, streaming = true,
                        ),
                    )
                }
            }

            is UiEvent.ItemCompleted -> {
                val thread = activeThread ?: "local"
                when (event.item.type) {
                    "agentMessage" -> {
                        val text = event.item.text
                        if (!text.isNullOrEmpty()) {
                            val current = _messages.value
                            val last = current.lastOrNull()
                            if (streamingItemId == event.item.id && last?.streaming == true) {
                                _messages.value = current.dropLast(1) + last.copy(body = text, streaming = false)
                            } else {
                                append(
                                    ChatMessage(
                                        event.item.id, thread, "Codex", 0xFFA78BFA.toLong(),
                                        text, false,
                                    ),
                                )
                            }
                        }
                        streamingItemId = null
                    }
                    "commandExecution", "fileChange" ->
                        event.item.toMessage(thread)?.let { append(it) }
                }
            }

            is UiEvent.Approval -> _approval.value = ApprovalRequest(
                id = event.requestId.toString(),
                title = event.title,
                command = event.command,
                reason = event.reason,
                kind = event.kind,
            )

            is UiEvent.LoginCompleted -> {
                pendingLoginId = null
                _deviceLogin.value = null
                _busy.value = false
                if (event.success) {
                    completeLogin()
                } else {
                    _toast.value = "Login: ${event.error ?: "falhou"}"
                }
            }

            is UiEvent.AccountUpdated -> _account.value =
                listOfNotNull(event.authMode, event.planType).joinToString(" · ")

            is UiEvent.TurnCompleted -> _thinking.value = false
            is UiEvent.Error -> {
                _thinking.value = false
                _toast.value = event.message
            }

            is UiEvent.ThreadStarted -> Unit
            is UiEvent.TurnStarted -> _thinking.value = true
            is UiEvent.CommandOutput -> Unit
            is UiEvent.ItemStarted -> Unit
        }
    }
}

class AppViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T = AppViewModel(container) as T
}
