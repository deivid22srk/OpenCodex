package app.opencodex.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.opencodex.AppContainer
import app.opencodex.codex.UiEvent
import app.opencodex.data.ApprovalChoice
import app.opencodex.data.ApprovalRequest
import app.opencodex.data.ChatMessage
import app.opencodex.data.CommandInfo
import app.opencodex.data.CommandStatus
import app.opencodex.data.MessageKind
import app.opencodex.data.Seed
import app.opencodex.runtime.InstallProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Welcome : Screen
    data object Setup : Screen
    data object Login : Screen
    data object Home : Screen
    data class Agent(val threadId: String) : Screen
    data object Changes : Screen
    data object Files : Screen
    data object Settings : Screen
}

class AppViewModel(private val container: AppContainer) : ViewModel() {
    private val prefs = container.prefs

    private val _screen = MutableStateFlow(initialScreen())
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    private val _install = MutableStateFlow<InstallProgress?>(null)
    val install: StateFlow<InstallProgress?> = _install.asStateFlow()

    private val _installError = MutableStateFlow<String?>(null)
    val installError: StateFlow<String?> = _installError.asStateFlow()

    private val _messages = MutableStateFlow(Seed.messages("campaign"))
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _approval = MutableStateFlow<ApprovalRequest?>(null)
    val approval: StateFlow<ApprovalRequest?> = _approval.asStateFlow()

    private val _thinking = MutableStateFlow(false)
    val thinking: StateFlow<Boolean> = _thinking.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private var activeThread = "campaign"
    private var streamingItemId: String? = null

    init {
        viewModelScope.launch {
            container.codex.events.collect { event -> handle(event) }
        }
        viewModelScope.launch {
            container.runtime.logs.collect { line ->
                _logs.value = (_logs.value + line).takeLast(120)
            }
        }
    }

    private fun initialScreen(): Screen = when {
        !prefs.setupDone -> Screen.Welcome
        !prefs.loggedIn -> Screen.Login
        else -> Screen.Home
    }

    fun navigate(screen: Screen) {
        _screen.value = screen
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

    fun loginWithApiKey(key: String) {
        if (key.isNotBlank()) container.secure.put(app.opencodex.data.SecureStore.OPENAI_KEY, key.trim())
        prefs.authMode = "api_key"
        finishLogin()
    }

    fun loginWithChatgpt() {
        prefs.authMode = "chatgpt"
        finishLogin()
    }

    private fun finishLogin() {
        prefs.loggedIn = true
        _screen.value = Screen.Home
        _toast.value = "Conectado. Abrindo seus agentes…"
    }

    fun openThread(id: String) {
        activeThread = id
        _messages.value = Seed.messages(id)
        _screen.value = Screen.Agent(id)
    }

    fun send(text: String) {
        if (text.isBlank()) return
        append(
            ChatMessage(
                id = "u-${System.currentTimeMillis()}",
                threadId = activeThread,
                author = "You",
                authorColor = 0xFFA78BFA.toLong(),
                body = text.trim(),
                fromUser = true,
            ),
        )
        _thinking.value = true

        viewModelScope.launch {
            if (!container.codex.connected.value) {
                val connected = container.codex.connect()
                if (connected.isFailure) {
                    _thinking.value = false
                    _toast.value = "Ambiente não iniciado: ${connected.exceptionOrNull()?.message ?: "erro"}"
                    return@launch
                }
                container.codex.newThread("/root/workspace").onFailure {
                    _toast.value = "Não foi possível criar a thread: ${it.message}"
                }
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
            val decision = when (choice) {
                ApprovalChoice.DENY -> "decline"
                else -> "accept"
            }
            container.codex.answerApproval(request.id.toLongOrNull() ?: 0L, decision, choice == ApprovalChoice.ALWAYS)
            _approval.value = null
        }
    }

    fun stopTurn() {
        _thinking.value = false
        viewModelScope.launch { container.codex.interrupt() }
    }

    fun clearToast() {
        _toast.value = null
    }

    private fun append(message: ChatMessage) {
        _messages.value = _messages.value + message
    }

    private suspend fun handle(event: UiEvent) {
        when (event) {
            is UiEvent.MessageDelta -> {
                _thinking.value = false
                val current = _messages.value
                val last = current.lastOrNull()
                if (streamingItemId == event.itemId && last != null && !last.fromUser) {
                    _messages.value = current.dropLast(1) + last.copy(body = last.body + event.delta, streaming = true)
                } else {
                    streamingItemId = event.itemId
                    append(
                        ChatMessage(
                            id = "a-${event.itemId}",
                            threadId = activeThread,
                            author = "Codex",
                            authorColor = 0xFFA78BFA.toLong(),
                            body = event.delta,
                            fromUser = false,
                            streaming = true,
                        ),
                    )
                }
            }

            is UiEvent.ItemCompleted -> {
                if (event.item.type == "commandExecution") {
                    val command = event.item.commandExecution
                    append(
                        ChatMessage(
                            id = "cmd-${event.item.id}",
                            threadId = activeThread,
                            author = "Codex",
                            authorColor = 0xFFA78BFA.toLong(),
                            body = "",
                            fromUser = false,
                            kind = MessageKind.COMMAND,
                            command = CommandInfo(
                                command = command?.command ?: "",
                                output = command?.output ?: "",
                                status = if (command?.status == "failed") CommandStatus.FAILED else CommandStatus.DONE,
                                durationMs = command?.durationMs ?: 0,
                            ),
                        ),
                    )
                }
                streamingItemId = null
            }

            is UiEvent.Approval -> {
                _approval.value = ApprovalRequest(
                    id = event.requestId.toString(),
                    title = event.title,
                    command = event.command,
                    reason = event.reason,
                    kind = event.kind,
                )
            }

            is UiEvent.TurnCompleted -> _thinking.value = false
            is UiEvent.Error -> {
                _thinking.value = false
                _toast.value = event.message
            }

            is UiEvent.ThreadStarted -> Unit
            is UiEvent.TurnStarted -> _thinking.value = true
            is UiEvent.CommandOutput -> Unit
        }
    }
}

class AppViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T = AppViewModel(container) as T
}
