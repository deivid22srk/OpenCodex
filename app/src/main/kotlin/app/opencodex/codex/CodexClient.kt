package app.opencodex.codex

import app.opencodex.runtime.RuntimeManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap

/**
 * JSON-RPC client for `codex app-server` over the proot process' stdio.
 * Implements real login, threads, history, streaming and approvals.
 */
class CodexClient(private val runtime: RuntimeManager) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = false
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()
    private val pending = ConcurrentHashMap<Long, CompletableDeferred<JsonElement>>()
    private var nextId = 1L

    val connected = MutableStateFlow(false)
    val events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 512)
    var threadId: String? = null
        private set
    var turnId: String? = null
        private set

    init {
        scope.launch {
            runtime.events.collect { line -> handleLine(line) }
        }
    }

    /** Drops connection state so the client can reconnect after a config change. */
    fun reset() {
        connected.value = false
        threadId = null
        turnId = null
        pending.values.forEach { runCatching { it.cancel() } }
        pending.clear()
        nextId = 1L
    }

    suspend fun connect(): Result<Unit> {
        if (connected.value) return Result.success(Unit)
        val started = runtime.start()
        if (started.isFailure) return started

        val init = call(
            "initialize",
            buildJsonObject {
                put(
                    "clientInfo",
                    buildJsonObject {
                        put("name", "opencodex")
                        put("title", "OpenCodex")
                        put("version", "0.1.0")
                    },
                )
            },
        )
        if (init.isFailure) return Result.failure(init.exceptionOrNull() ?: Exception("initialize falhou"))
        notify("initialized", buildJsonObject {})
        connected.value = true
        return Result.success(Unit)
    }

    // ---------- Authentication (real app-server methods) ----------

    suspend fun loginWithApiKey(key: String): Result<Unit> {
        val result = call(
            "account/login/start",
            buildJsonObject { put("type", "apiKey"); put("apiKey", key.trim()) },
        )
        return result.map { Unit }
    }

    suspend fun startChatgptLogin(): Result<DeviceLogin> {
        // Device code is preferred on mobile (no localhost callback), but some
        // networks / Android CA stores block auth.openai.com. Fall back to the
        // browser flow, whose callback is hosted by app-server on localhost.
        val device = call(
            "account/login/start",
            buildJsonObject { put("type", "chatgptDeviceCode") },
        )
        if (device.isSuccess) {
            return device.mapCatching { element ->
                val info: LoginStartResult = json.decodeFromJsonElement(element)
                DeviceLogin(
                    loginId = info.loginId ?: throw IllegalStateException("loginId ausente"),
                    url = info.verificationUrl ?: "https://auth.openai.com/codex/device",
                    code = info.userCode,
                )
            }
        }
        val browser = call(
            "account/login/start",
            buildJsonObject {
                put("type", "chatgpt")
                put("useHostedLoginSuccessPage", true)
                put("appBrand", "chatgpt")
            },
        )
        return browser.mapCatching { element ->
            val info: LoginStartResult = json.decodeFromJsonElement(element)
            DeviceLogin(
                loginId = info.loginId ?: throw IllegalStateException("loginId ausente"),
                url = info.authUrl ?: throw IllegalStateException("authUrl ausente"),
                code = null,
            )
        }
    }

    suspend fun cancelLogin(loginId: String) {
        runCatching {
            call("account/login/cancel", buildJsonObject { put("loginId", loginId) })
        }
    }

    suspend fun account(): Result<AccountState> {
        val result = call("account/read", buildJsonObject { put("refreshToken", false) })
        return result.mapCatching { element ->
            val envelope = element as? JsonObject ?: throw IllegalStateException("account/read inválido")
            val nested = envelope["account"] as? JsonObject
            val state = if (nested != null) json.decodeFromJsonElement<AccountState>(nested) else AccountState()
            state.copy(
                requiresOpenaiAuth = envelope["requiresOpenaiAuth"]?.toString()?.toBooleanStrictOrNull() ?: true,
            )
        }
    }

    // ---------- Threads and history ----------

    suspend fun listThreads(): Result<List<ThreadSummary>> {
        val result = call(
            "thread/list",
            buildJsonObject {
                put("limit", 50)
                put("sortKey", "updated_at")
                put("sortDirection", "desc")
                put(
                    "sourceKinds",
                    buildJsonArray {
                        add(JsonPrimitive("appServer"))
                        add(JsonPrimitive("cli"))
                    },
                )
            },
        )
        return result.mapCatching { json.decodeFromJsonElement<ThreadListResult>(it).data }
    }

    suspend fun newThread(cwd: String): Result<String> {
        val result = call(
            "thread/start",
            buildJsonObject { put("cwd", cwd); put("serviceName", "opencodex") },
        )
        return result.mapCatching { element ->
            val obj = element as? JsonObject ?: throw IllegalStateException("resposta inválida de thread/start")
            val id = (obj["thread"] as? JsonObject)?.string("id")
                ?: throw IllegalStateException("thread.id ausente")
            threadId = id
            id
        }
    }

    suspend fun resumeThread(id: String): Result<Unit> {
        val result = call(
            "thread/resume",
            buildJsonObject { put("threadId", id); put("excludeTurns", true) },
        )
        return result.mapCatching {
            threadId = id
            Unit
        }
    }

    suspend fun loadItems(threadId: String): Result<List<ItemInfo>> {
        // `thread/items/list` is not implemented in several app-server versions.
        // `thread/turns/list` with itemsView=full is the supported history API.
        val turns = call(
            "thread/turns/list",
            buildJsonObject {
                put("threadId", threadId)
                put("limit", 100)
                put("sortDirection", "asc")
                put("itemsView", "full")
            },
        )
        if (turns.isSuccess) {
            val obj = turns.getOrThrow() as? JsonObject ?: return Result.success(emptyList())
            val data = obj["data"] as? JsonArray ?: return Result.success(emptyList())
            val items = mutableListOf<ItemInfo>()
            data.forEach { turn ->
                val itemsArray = (turn as? JsonObject)?.get("items") as? JsonArray ?: return@forEach
                itemsArray.forEach { entry ->
                    val candidate = (entry as? JsonObject)?.get("item") as? JsonObject
                        ?: entry as? JsonObject
                        ?: return@forEach
                    runCatching { json.decodeFromJsonElement(ItemInfo.serializer(), candidate) }
                        .getOrNull()?.let { items += it }
                }
            }
            return Result.success(items)
        }
        // Older/newer servers may expose the paginated item API instead.
        val fallback = call(
            "thread/items/list",
            buildJsonObject { put("threadId", threadId); put("limit", 200); put("sortDirection", "asc") },
        )
        return fallback.mapCatching { element ->
            json.decodeFromJsonElement<ItemsListResult>(element).data.mapNotNull { it.item }
        }
    }

    suspend fun startTurn(text: String): Result<Unit> {
        val id = threadId ?: return Result.failure(IllegalStateException("Nenhuma thread ativa"))
        val result = call(
            "turn/start",
            buildJsonObject {
                put("threadId", id)
                put("input", buildJsonArray { add(buildJsonObject { put("type", "text"); put("text", text) }) })
            },
        )
        return result.map { Unit }
    }

    suspend fun interrupt() {
        val t = threadId ?: return
        val turn = turnId ?: return
        runCatching {
            call("turn/interrupt", buildJsonObject { put("threadId", t); put("turnId", turn) })
        }
    }

    suspend fun answerApproval(requestId: Long, decision: String, forSession: Boolean = false) {
        val result = buildJsonObject {
            put("decision", decision)
            if (forSession && decision == "accept") {
                put("acceptSettings", buildJsonObject { put("forSession", true) })
            }
        }
        sendJson(buildJsonObject { put("id", requestId); put("result", result) })
    }

    // ---------- Transport ----------

    /** Public JSON-RPC escape hatch for optional features (see features/). */
    suspend fun request(method: String, params: JsonElement? = null): Result<JsonElement> = call(method, params)

    private suspend fun call(method: String, params: JsonElement? = null): Result<JsonElement> {
        val id = nextId++
        val deferred = CompletableDeferred<JsonElement>()
        pending[id] = deferred
        val request = buildJsonObject {
            put("id", id)
            put("method", method)
            if (params != null) put("params", params)
        }
        return try {
            sendJson(request)
            withTimeout(90_000) { Result.success(deferred.await()) }
        } catch (e: Exception) {
            pending.remove(id)
            Result.failure(e)
        }
    }

    private suspend fun notify(method: String, params: JsonElement? = null) {
        sendJson(
            buildJsonObject {
                put("method", method)
                if (params != null) put("params", params)
            },
        )
    }

    private suspend fun sendJson(message: JsonObject) = writeLock.withLock {
        runtime.send(json.encodeToString(JsonObject.serializer(), message))
    }

    private suspend fun handleLine(line: String) {
        val message = runCatching { json.decodeFromString<RpcMessage>(line) }.getOrNull() ?: return
        val id = message.id
        val method = message.method

        when {
            id != null && method != null -> handleServerRequest(id, method, message.params)
            id != null && (message.result != null || message.error != null) -> {
                pending.remove(id)?.complete(if (message.error != null) JsonNull else message.result ?: JsonNull)
                message.error?.let { events.tryEmit(UiEvent.Error(it.message)) }
            }
            method != null -> handleNotification(method, message.params)
        }
    }

    private suspend fun handleServerRequest(id: Long, method: String, params: JsonElement?) {
        if (!method.contains("requestApproval")) {
            sendJson(buildJsonObject { put("id", id); put("result", buildJsonObject {}) })
            return
        }
        val obj = params as? JsonObject
        val nested = obj?.get("params") as? JsonObject
        val parsed = runCatching {
            json.decodeFromJsonElement(ApprovalParams.serializer(), nested ?: obj ?: buildJsonObject {})
        }.getOrDefault(ApprovalParams())
        val command = parsed.command
            ?: parsed.item?.commandExecution?.command
            ?: parsed.item?.text
            ?: "alteração de arquivos"
        events.emit(
            UiEvent.Approval(
                requestId = id,
                title = if (method.contains("fileChange")) "Review changes" else "Run a command",
                command = command,
                reason = parsed.reason ?: "O agente precisa de permissão para continuar.",
                kind = method,
            ),
        )
    }

    private suspend fun handleNotification(method: String, params: JsonElement?) {
        when (method) {
            "thread/started" -> runCatching {
                json.decodeFromJsonElement(ThreadParams.serializer(), params as JsonObject)
                    .thread?.id?.let { threadId = it; events.tryEmit(UiEvent.ThreadStarted(it)) }
            }

            "turn/started" -> runCatching {
                json.decodeFromJsonElement(TurnParams.serializer(), params as JsonObject)
                    .turn?.id?.let { turnId = it; events.tryEmit(UiEvent.TurnStarted(it)) }
            }

            "item/started" -> runCatching {
                json.decodeFromJsonElement(ItemParams.serializer(), params as JsonObject)
                    .item?.let { events.tryEmit(UiEvent.ItemStarted(it)) }
            }

            "item/completed" -> runCatching {
                json.decodeFromJsonElement(ItemParams.serializer(), params as JsonObject)
                    .item?.let { events.tryEmit(UiEvent.ItemCompleted(it)) }
            }

            "item/agentMessage/delta" -> runCatching {
                val p = json.decodeFromJsonElement(ItemParams.serializer(), params as JsonObject)
                if (p.delta != null) events.tryEmit(UiEvent.MessageDelta(p.itemId ?: "", p.delta))
            }

            "item/commandExecution/outputDelta", "item/fileChange/outputDelta" -> runCatching {
                val obj = params as JsonObject
                val delta = obj.string("delta") ?: obj.string("output") ?: return@runCatching
                events.tryEmit(UiEvent.CommandOutput(obj.string("itemId") ?: "", delta))
            }

            "turn/completed" -> runCatching {
                val obj = params as JsonObject
                val turn = obj["turn"] as? JsonObject
                val status = turn?.string("status") ?: "completed"
                val message = (turn?.get("error") as? JsonObject)?.string("message")
                events.tryEmit(UiEvent.TurnCompleted(status, message))
                turnId = null
            }

            "account/login/completed" -> runCatching {
                val obj = params as JsonObject
                val success = obj["success"]?.toString()?.toBooleanStrictOrNull() ?: false
                val error = (obj["error"] as? JsonObject)?.string("message")
                    ?: obj.string("error")?.takeIf { it != "null" }
                events.tryEmit(UiEvent.LoginCompleted(success, error))
            }

            "account/updated" -> runCatching {
                val obj = params as JsonObject
                events.tryEmit(UiEvent.AccountUpdated(obj.string("authMode"), obj.string("planType")))
            }

            "error" -> runCatching {
                val obj = params as JsonObject
                (obj["error"] as? JsonObject)?.string("message")?.let { events.tryEmit(UiEvent.Error(it)) }
            }
        }
    }

    private fun JsonObject.string(key: String): String? = this[key]?.toString()?.trim('"')
}
