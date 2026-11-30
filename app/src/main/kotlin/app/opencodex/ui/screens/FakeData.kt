package app.opencodex.ui.screens

import app.opencodex.codex.DeviceLogin
import app.opencodex.data.ApprovalRequest
import app.opencodex.data.ChatMessage
import app.opencodex.data.CommandInfo
import app.opencodex.data.CommandStatus
import app.opencodex.data.DiffInfo
import app.opencodex.data.MessageKind
import app.opencodex.data.ProviderConfig
import app.opencodex.features.DiffEntry
import app.opencodex.features.ModelOption
import app.opencodex.features.ThreadOption
import app.opencodex.features.UsageView
import app.opencodex.runtime.InstallProgress
import app.opencodex.runtime.SetupPhase
import app.opencodex.codex.ThreadSummary

/**
 * Fakes compartilhados entre os `@Preview` das telas e os testes de screenshot
 * (Roborazzi/Robolectric). Dados pt-BR derivados dos previews originais —
 * nenhum dado de usuário ou segredo.
 */

/** Home: 3 conversas (nome, sem nome, sem preview) cobrindo os fallbacks de título. */
internal val fakeThreads = listOf(
    ThreadSummary(
        id = "thread-1",
        name = "Refatorar cliente HTTP",
        preview = "Comecei pela camada de rede: extraí o retry para uma classe própria.",
        updatedAt = 1_733_000_000,
    ),
    ThreadSummary(
        id = "thread-2",
        name = null,
        preview = "Corrigir os testes do JsonLineParser após a mudança de schema.",
        updatedAt = 1_733_060_000,
    ),
    ThreadSummary(
        id = "thread-3",
        name = "Migrar build para K2",
        preview = null,
        updatedAt = 1_733_100_000,
    ),
)

/** Home: refresh falhou com a lista JÁ carregada (banner de sync no topo). */
internal const val fakeThreadsSyncError = "Sem conexão com o servidor."

/** Login: fluxo ChatGPT device-code. */
internal val fakeDeviceLogin = DeviceLogin(
    loginId = "login_42",
    url = "https://auth.openai.com/device",
    code = "WXK4-TR9Q",
)

/** Setup: 1ª fase (rootfs) em curso, ~42% do total (reflete o preview). */
internal val fakeSetupProgress = InstallProgress(
    phase = SetupPhase.ROOTFS,
    fraction = 0.42f,
    detail = "123 / 456 MB",
)

/** Provider: formulário preenchido (caminho feliz). */
internal val fakeProviderFilled = ProviderConfig(
    id = "meu-gateway",
    name = "Meu gateway",
    baseUrl = "https://gateway.local/v1",
    model = "gpt-5-codex",
    apiKey = "sk-local-000",
    requiresOpenAiAuth = false,
)

/** Provider: base URL sem esquema → erro de validação inline (preview Dark). */
internal val fakeProviderInvalidUrl = ProviderConfig(
    id = "meu-gateway",
    name = "Meu gateway",
    baseUrl = "gateway.local/v1",
    model = "gpt-5-codex",
    apiKey = "",
    requiresOpenAiAuth = true,
)

/** Settings: valores exibidos no preview Light. */
internal const val fakeSettingsAccount = "user@example.com · chatgpt"
internal const val fakeSettingsProvider = "Meu gateway · gpt-5-codex"
internal const val fakeSettingsCodex = "v0.42.0 · oficial"
internal val fakeSettingsLogs = listOf(
    "runtime: iniciado",
    "codex: conectado (127.0.0.1:1455)",
    "thread/list: 12 conversas",
)

/** Changes: 2 diffs fake (+2/−1 no total). */
internal val fakeDiffs = listOf(
    DiffInfo(
        path = "app/src/main/kotlin/app/opencodex/codex/CodexClient.kt",
        patch = "@@ -12,6 +12,8 @@\n class CodexClient(\n     private val runtime: RuntimeManager,\n ) {\n+    private val scope = CoroutineScope(SupervisorJob())\n+\n     suspend fun connect(): Result<Unit> {\n         return runtime.start()\n     }",
        added = 2,
        removed = 0,
    ),
    DiffInfo(
        path = "app/src/main/res/values/strings.xml",
        // R4 (problema 6): patch com > 14 linhas para EVIDENCIAR o indicador
        // "+N linhas ocultas" do DiffCard nos screenshots (diffs curtos
        // permanecem intactos).
        patch = "@@ -300,14 +300,17 @@\n-    <string name=\"oc_old_key\">valor antigo</string>\n-    <string name=\"oc_legacy_flag\">1</string>\n-    <string name=\"oc_removed_hint\">dica removida</string>\n+    <string name=\"oc_diff_unified\">Unificado</string>\n+    <string name=\"oc_diff_side_by_side\">Lado a lado</string>\n+    <string name=\"oc_diff_hidden_lines\">Linhas ocultas</string>\n     <string name=\"oc_other\">outro</string>\n     <string name=\"oc_next\">próximo</string>\n     <string name=\"oc_panel_title\">Recursos</string>\n     <string name=\"oc_panel_models_header\">Modelos</string>\n     <string name=\"oc_panel_threads_header\">Conversas</string>\n     <string name=\"oc_panel_files_header\">Arquivos</string>\n     <string name=\"oc_panel_status_header\">Status</string>\n+    <string name=\"oc_panel_security_header\">Segurança</string>\n+    <string name=\"oc_panel_loading\">Carregando…</string>\n+    <string name=\"oc_panel_empty_models\">Nenhum modelo</string>\n+    <string name=\"oc_panel_empty_threads\">Nenhuma conversa</string>",
        added = 7,
        removed = 3,
    ),
)

/** Files: leitor read-only (lista com caminhos aninhados). */
internal val fakeFiles = listOf(
    "README.md",
    "build.gradle.kts",
    "src/main/kotlin/app/opencodex/MainActivity.kt",
    "src/main/kotlin/app/opencodex/codex/CodexClient.kt",
    "src/main/res/values/strings.xml",
)

internal const val fakeFileContent = """fun main() {
    // Exemplo renderizado no CodeBlock do leitor.
    println("Olá, Codex!")
}"""

/** Chat: usuário + comando concluído + resposta do agente (markdown curto, streaming). */
internal val fakeChatMessages = listOf(
    ChatMessage(
        id = "u1",
        threadId = "thread-1",
        author = "Você",
        body = "Rode os testes do módulo core e me diga o que falhou.",
        fromUser = true,
    ),
    ChatMessage(
        id = "c1",
        threadId = "thread-1",
        author = "Codex",
        body = "",
        fromUser = false,
        kind = MessageKind.COMMAND,
        command = CommandInfo(
            command = "gradle :core:test",
            output = "BUILD SUCCESSFUL · 42 tests",
            status = CommandStatus.DONE,
            durationMs = 12_340,
        ),
    ),
    ChatMessage(
        id = "c2",
        threadId = "thread-1",
        author = "Codex",
        body = "## Resultado\n\nTodos os **42 testes** passaram:\n\n- `JsonLineParserTest` ok\n- `ProtocolTest` ok\n\n```kotlin\nfun main() { println(\"ok\") }\n```",
        fromUser = false,
        streaming = true,
    ),
)

/** ApprovalSheet: request fake de execução de comando. */
internal val fakeApprovalRequest = ApprovalRequest(
    id = "42",
    title = "Execução de comando",
    command = "cargo test --all",
    reason = "O comando não está na lista de permissões da sessão.",
)

/** Painel (aba Conversas): 3 threads fake. */
internal val fakePanelThreads = listOf(
    ThreadOption("thr_1", "Refatorar cliente HTTP", "Extraí o retry para uma classe própria."),
    ThreadOption("thr_2", null, "Corrigir os testes do parser de linhas JSON."),
    ThreadOption("thr_3", "Migrar build para K2", null),
)

/** Painel (aba Status): uso de rate limit a 42%. */
internal val fakePanelUsage = UsageView(usedPercent = 42, windowMinutes = 300, resetsAt = null)

/** Painel (aba Status): 2 diffs fake. */
internal val fakePanelDiffs = listOf(
    DiffEntry(
        path = "app/src/main/kotlin/app/opencodex/codex/CodexClient.kt",
        patch = "@@ -1,6 +1,8 @@\n package app.opencodex.codex\n \n+import app.opencodex.R\n import kotlinx.serialization.json.Json\n-import kotlinx.serialization.json.JsonElement\n+import kotlinx.serialization.json.JsonObject",
    ),
    DiffEntry(
        path = "app/src/main/res/values/strings.xml",
        // R4 (problema 6): > 14 linhas para evidenciar o indicador
        // "+N linhas ocultas" do DiffCard no screenshot do painel.
        patch = "@@ -318,4 +318,15 @@\n <resources>\n-    <string name=\"old\">x</string>\n+    <string name=\"new\">y</string>\n+    <string name=\"extra\">z</string>\n+    <string name=\"oc_diff_unified\">Unificado</string>\n+    <string name=\"oc_diff_side_by_side\">Lado a lado</string>\n     <string name=\"oc_next\">próximo</string>\n     <string name=\"oc_panel_title\">Recursos</string>\n     <string name=\"oc_panel_models_header\">Modelos</string>\n     <string name=\"oc_panel_threads_header\">Conversas</string>\n     <string name=\"oc_panel_files_header\">Arquivos</string>\n     <string name=\"oc_panel_status_header\">Status</string>\n+    <string name=\"oc_panel_security_header\">Segurança</string>\n+    <string name=\"oc_panel_loading\">Carregando…</string>\n+    <string name=\"oc_panel_empty_models\">Nenhum modelo</string>\n </resources>",
    ),
)

/** Painel (aba Modelos): modelo padrão com efforts + alternativo. */
internal val fakeModelOptions = listOf(
    ModelOption(
        id = "gpt-5-codex",
        displayName = "GPT-5 Codex",
        efforts = listOf("low", "medium", "high"),
        defaultEffort = "medium",
        isDefault = true,
    ),
    ModelOption(
        id = "o4-mini",
        displayName = "o4-mini",
        efforts = emptyList(),
        defaultEffort = null,
        isDefault = false,
    ),
)
