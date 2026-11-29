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
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap

/**
 * JSON-RPC client for `codex app-server` over the proot process' stdio.
 * The protocol has no "jsonrpc" field and is newline-delimited (JSONL).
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

    suspend fun connect(): Result<Unit> {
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
                put("capabilities", buildJsonObject { put("experimentalApi", false) })
            },
        )
        if (init.isFailure) return Result.failure(init.exceptionOrNull() ?: Exception("initialize falhou"))
        notify("initialized", buildJsonObject {})
        connected.value = true
        return Result.success(Unit)
    }

    suspend fun newThread(cwd: String): Result<String> {
        val result = call("thread/start", buildJsonObject { put("cwd", cwd) })
        return result.mapCatching { element ->
            val obj = element as? JsonObject ?: throw IllegalStateException("resposta inválida de thread/start")
            val id = (obj["thread"] as? JsonObject)?.string("id")
                ?: obj.string("id")
                ?: throw IllegalStateException("thread.id ausente")
            threadId = id
            id
        }
    }

    suspend fun startTurn(text: String): Result<Unit> {
        val id = threadId ?: return Result.failure(IllegalStateException("Nenhuma thread ativa"))
        val result = call(
            "turn/start",
            buildJsonObject {
                put("threadId", id)
                put(
                    "input",
                    buildJsonArray {
                        add(buildJsonObject { put("type", "text"); put("text", text) })
                    },
                )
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
            withTimeout(60_000) { Result.success(deferred.await()) }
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
            // Unknown server request: respond with an empty result instead of hanging it.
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

            "item/started", "item/completed" -> runCatching {
                val item = json.decodeFromJsonElement(ItemParams.serializer(), params as JsonObject).item
                if (item != null) {
                    if (method == "item/completed") events.tryEmit(UiEvent.ItemCompleted(item))
                }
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
                val message = turn?.get("error") as? JsonObject
                events.tryEmit(UiEvent.TurnCompleted(status, message?.string("message")))
                turnId = null
            }

            "error" -> runCatching {
                val obj = params as JsonObject
                val error = obj["error"] as? JsonObject
                error?.string("message")?.let { events.tryEmit(UiEvent.Error(it)) }
            }
        }
    }

    private fun JsonObject.string(key: String): String? = this[key]?.toString()?.trim('"')
}
