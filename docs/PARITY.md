# PARITY — funcionalidades do Codex no OpenCodex

Data: 29/11/2026. Binário validado: `codex-cli 0.172.0` (release `rust-v0.172.0`), o mesmo fixado em `RuntimeConfig.CODEX_VERSION`.

## 0. Fontes e regra de ouro

Nenhum método ou campo foi inventado. Antes de cada implementação:

1. Documentação oficial: <https://developers.openai.com/codex/app-server.md> (inclui `initialize`, threads, turns, `model/list`, `review/start`, `turn/steer`, `config/*`, `fuzzyFileSearch`, `account/rateLimits/read`, notificações).
2. Schema gerado pelo binário real:
   `codex-aarch64-unknown-linux-musl app-server generate-json-schema --out <dir>` → `ClientRequest.json` (métodos), `v2/*Params.json`/`*Response.json` (campos), `ServerNotification.json`.
3. Help do binário: `codex app-server --help` (transportes `stdio://`, `unix://`, `ws://`, `--listen`, `--enable`, `--print-startup-config`).
4. Smoke com o binário real: `python3 scripts/local_app_server_smoke.py <binário>`.
5. Sondagem adicional (fora do repositório) com todos os métodos usados por esta feature, para detectar `-32601`/`-32600` na versão fixada.

**Toda chamada nova passa por `CodexClient.request(method, params)`** (método público existente). `codex/**`, `runtime/**` e `AppViewModel` não foram alterados. Nenhum comando de terminal é disfarçado de funcionalidade: os itens do menu são operações do app-server com params validados.

> A documentação publicada descreve uma API mais nova que a 0.172 (ex.: `thread/status/changed`, `environment/info`, `process/*`, `collaborationMode/list` não aparecem no schema da versão fixada). Quando há divergência, **o schema gerado pela 0.172 vence** e a função é desativada com explicação na UI.

## 1. Matriz de paridade

Legenda de viabilidade mobile: 🟢 viável hoje · 🟡 viável com ressalva · 🔴 inviável/risco alto nesta versão.

| Funcionalidade | Existe no Codex | Existe no app | Viabilidade mobile | Prioridade | Método do protocolo usado | Fonte (URL/schema) |
|---|---|---|---|---|---|---|
| Login (API key / ChatGPT device / browser) | Sim | Sim (já) | 🟢 | — | `account/login/start`, `account/read`, `account/login/completed` | app-server.md §Auth; `LoginAccountParams.json` |
| Threads e histórico reais | Sim | Sim (já) | 🟢 | — | `thread/list`, `thread/resume`, `thread/turns/list`, `turn/start` | app-server.md §Threads; `ThreadTurnsListParams.json` |
| **Escolha de modelo e esforço** | Sim (`model/list`, override por turno) | **Sim (nesta branch)** | 🟢 | ALTA | `model/list`, `thread/start` (`model`), `turn/start` (`model`,`effort`), `config/batchWrite` (`model`,`model_reasoning_effort`) | app-server.md §Models; `ModelListParams/Response.json`, `ThreadStartParams.json`, `TurnStartParams.json`, `ConfigBatchWriteParams.json` |
| **Aprovação e sandbox com aviso de risco** | Sim | **Sim (nesta branch)** | 🟡 (sandbox do Codex não funciona sob proot) | ALTA | `config/read`, `config/batchWrite` (`approval_policy`, `sandbox_mode`) | `ConfigReadResponse.json` (`Config`, `SandboxMode`, `AskForApproval`), `ConfigBatchWriteParams.json` |
| **Menu `/new /resume /fork /compact /diff /review /init /status`** | Comandos equivalentes no app-server | **Sim (nesta branch)** | 🟢/🟡 | ALTA | `thread/start`, `thread/list`+`thread/resume`, `thread/fork`, `thread/compact/start`, `thread/turns/list`, `review/start`, `fs/writeFile`, `config/read`+`account/rateLimits/read` | app-server.md §Threads/Review; `ThreadForkParams.json`, `ThreadCompactStartParams.json`, `ReviewStartParams.json`, `FsWriteFileParams.json` |
| **Menção `@` com busca fuzzy no workspace real** | Sim (`fuzzyFileSearch`) | **Sim (nesta branch)** | 🟢 | MÉDIA | `fuzzyFileSearch` (`query`, `roots=["/root/workspace"]`) | `FuzzyFileSearchParams.json`, `FuzzyFileSearchResponse.json` |
| **Steer em turno ativo** | Sim | **Sim (nesta branch)** | 🟢 | MÉDIA | `turn/steer` (`threadId`, `expectedTurnId`, `input`) | app-server.md §Steer; `TurnSteerParams.json` |
| **Renomear / arquivar / apagar / bifurcar conversa** | Sim | **Sim (nesta branch)** | 🟢 | MÉDIA | `thread/name/set`, `thread/archive`, `thread/delete`, `thread/fork` | app-server.md §Threads; `ThreadSetNameParams.json`, `ThreadArchiveParams.json`, `ThreadDeleteParams.json` |
| **Uso / rate limits** | Sim | **Parcial (nesta branch)** | 🟡 (limites só com ChatGPT; token usage é notificação não repassada pelo cliente atual) | MÉDIA | `account/rateLimits/read`, `config/read`; `thread/tokenUsage/updated` (não exposto) | app-server.md §Auth/Rate limits; `GetAccountRateLimitsResponse.json`, `ThreadTokenUsageUpdatedNotification.json` |
| **Notificações de fim de turno / aprovação** | Sim (notificações + server requests) | **Sim (nesta branch)** | 🟢 | MÉDIA | `turn/completed`, `item/*/requestApproval` → `UiEvent` → `NotificationManager` | app-server.md §Notifications/Approvals; `Protocol.kt` (existente) |
| Imagens (anexar/localImage) | Sim | Não | 🟡 (precisa picker + compressão + permissões) | BAIXA | `turn/start` (`input` com `image`/`localImage`) | `TurnStartParams.json` (`UserInput`) |
| MCP (servidores, ferramentas, OAuth) | Sim | Não | 🔴 (config + OAuth + URIs; fora do escopo mobile v1) | BAIXA | `mcpServerStatus/list`, `mcpServer/tool/call`, `mcpServer/oauth/login`, `config/mcpServer/reload` | app-server.md §MCP; `ListMcpServerStatusParams.json` |
| Git (status/commit/branch) | Não há método dedicado; `review/start` cobre revisão | Não (além de diffs salvos) | 🟡 | BAIXA | `review/start` (já usado por `/review`) | app-server.md §Review; `ReviewStartParams.json` |
| Web search | Sim, como ferramenta do modelo / config | Não | 🟡 | BAIXA | `config/value/write` (`tools.web_search`), sem método próprio | `ConfigReadResponse.json` (`WebSearchToolConfig`) |
| Exportar conversa | Não há método oficial | Não | 🟡 | BAIXA | `thread/turns/list` + renderização local (sem endpoint de export) | `ThreadTurnsListResponse.json` |
| Plugins, apps, skills, marketplace | Sim (alguns "under development") | Não | 🔴 (API instável; OpenAI recomenda não usar `plugin/*` em produção) | BAIXA | `plugin/*`, `app/list`, `skills/list` | app-server.md §Plugins/Apps/Skills |
| Background terminals / `command/exec` / `process/*` | Sim (parte experimental) | Não (e não deve virar terminal visível) | 🔴 | BAIXA | `command/exec`, `process/spawn` (experimental) | app-server.md §Processes; `CommandExecParams.json` |

## 2. O que foi implementado nesta branch

### 2.1 Modelo e esforço — ALTA

- `FeatureProtocol.modelListParams()` → `model/list` com `limit` e `includeHidden: false`.
- `thread/start` usa o campo `model` validado; **`effort` NÃO existe em `thread/start` na 0.172**, então o esforço é enviado em `turn/start` (`effort`) e persistido em `config.toml` com `config/batchWrite` (`model_reasoning_effort`). Esta correção é documentada porque o enunciado citava "thread/start com model/effort".
- Parsing tolerante de `supportedReasoningEfforts[].reasoningEffort` e `defaultReasoningEffort` — a UI nunca inventa valores (a 0.172 anuncia `low/medium/high/xhigh/max/ultra` para `gpt-6.2-sol`).

### 2.2 Aprovação e sandbox — ALTA

- `config/read` carrega `approval_policy` e `sandbox_mode` reais; `config/batchWrite` grava de forma atômica apenas as chaves da whitelist (`model`, `model_reasoning_effort`, `approval_policy`, `sandbox_mode`), com `mergeStrategy: "upsert"`.
- `untrusted` aparece no schema, mas a documentação e o histórico do projeto dizem que não é suportado; a UI só oferece `on-request` e `never`.
- Aviso explícito: `danger-full-access` é o único modo viável sob proot; `workspace-write`/`read-only` **não criam isolamento real** no Android; `never` desliga a única barreira humana. Nenhum segredo é gravado por aqui.

### 2.3 Menu de comandos — ALTA

Barra horizontal no input do chat, com desativação explicada quando o método não existe:

| Item | Equivalente app-server | Observação |
|---|---|---|
| `/new` | `thread/start` | Usa modelo/aprovação/sandbox escolhidos. |
| `/resume` | `thread/list` + `thread/resume` | Abre o seletor de conversas; `vm.openThread()` faz o resume e carrega o histórico. |
| `/fork` | `thread/fork` (`excludeTurns: true`) | Nova thread; histórico carregado com `thread/turns/list`. |
| `/compact` | `thread/compact/start` | Retorna `{}`; progresso chega por `item/*`. |
| `/diff` | `thread/turns/list` (`itemsView=full`) | Não existe `thread/diff`; a 0.172 também não implementa `thread/items/list` e o histórico só é materializado após a 1ª mensagem. |
| `/review` | `review/start` (`target: uncommittedChanges`) | Desativado enquanto há turno ativo (o review inicia um turno). |
| `/init` | `fs/writeFile` gravando `AGENTS.md` | Equivalente funcional do `/init` do CLI, usando API de arquivos do app-server — não é comando de terminal. |
| `/status` | `config/read` + `account/read`/`account/rateLimits/read` | Mostra modelo, esforço, política, sandbox e uso quando disponível. |

### 2.4 Média

- `@` → `fuzzyFileSearch` com `roots=["/root/workspace"]`, resultados clicáveis inseridos no input.
- Steer → `turn/steer` com `expectedTurnId = CodexClient.turnId`; sem turno ativo a UI explica e usa o envio normal.
- Gestão de conversas → `thread/name/set`, `thread/archive`, `thread/delete`, `thread/fork` (delete com confirmação na UI).
- Indicador de uso → `account/rateLimits/read` (`rateLimits.primary.usedPercent`); quando a conta é API key, o método responde com erro e a UI mostra "Requer login ChatGPT". `thread/tokenUsage/updated` existe no schema, mas o `CodexClient` atual não repassa essa notificação — não foi alterado (fronteira de propriedade), então fica como pendência honesta.
- Notificações Android → `FeatureNotificationController` converte `UiEvent.TurnCompleted` e `UiEvent.Approval` em notificações; o texto não inclui comandos, caminhos, tokens ou chaves.

### 2.5 Degradação elegante

`FeatureRepository.call()` valida toda resposta. Como o `CodexClient` transforma erros JSON-RPC em `JsonNull` com `Result.success`, o repositório detecta o resultado vazio, registra o motivo por método e a UI desabilita o botão com a explicação. Exemplos reais observados na 0.172:

- `thread/items/list` → `-32601 not supported yet` (por isso `/diff` usa `thread/turns/list`).
- `thread/turns/list` antes da primeira mensagem → `-32600 not materialized yet`.
- `account/rateLimits/read` com API key → `-32600 codex account authentication required`.

## 3. Arquivos alterados

- `docs/PARITY.md` (novo).
- `app/src/main/kotlin/app/opencodex/features/FeatureProtocol.kt` (novo).
- `app/src/main/kotlin/app/opencodex/features/FeatureModels.kt` (novo).
- `app/src/main/kotlin/app/opencodex/features/FeatureRepository.kt` (novo).
- `app/src/main/kotlin/app/opencodex/features/FeatureCommands.kt` (novo).
- `app/src/main/kotlin/app/opencodex/features/FeatureViewModel.kt` (novo).
- `app/src/main/kotlin/app/opencodex/features/FeatureNotifications.kt` (novo).
- `app/src/main/kotlin/app/opencodex/ui/screens/FeatureChatScreen.kt` (novo).
- `app/src/main/kotlin/app/opencodex/ui/screens/FeaturePanelScreen.kt` (novo).
- `app/src/main/kotlin/app/opencodex/MainActivity.kt` (apenas wiring: VM de features, notificações, painel e troca da tela do agente pela versão com barra de comandos).
- `app/src/test/kotlin/app/opencodex/features/FeatureProtocolTest.kt` e `FeatureModelsTest.kt` (novos).

## 4. Validação

### 4.1 Smoke obrigatório (binário real)

```
python3 scripts/local_app_server_smoke.py <cache>/codex-aarch64-unknown-linux-musl
OK: initialize, initialized, account/read, thread/list, model/list, thread/start
```

### 4.2 Sondagem dos métodos desta feature (binário real, 0.172)

| Método | Resultado |
|---|---|
| `model/list`, `config/read`, `config/value/write`, `config/batchWrite` | OK |
| `fuzzyFileSearch`, `fs/readDirectory`, `fs/writeFile` | OK |
| `thread/start` (com `model`, `approvalPolicy`, `sandbox`), `thread/read`, `thread/name/set`, `thread/fork`, `thread/compact/start`, `thread/archive`, `thread/delete` | OK |
| `review/start` (`uncommittedChanges`) | OK (inicia turno de review) |
| `turn/start` (com `model` + `effort`) e `turn/steer` (`expectedTurnId` correto) | OK |
| `account/rateLimits/read` | erro `-32600`: exige conta ChatGPT |
| `thread/items/list` | erro `-32601`: não suportado na 0.172 |
| `thread/turns/list` antes da 1ª mensagem | erro `-32600`: não materializado |

### 4.3 CI

Branch publicada apenas para execução do CI (sem merge em `main`):

- Commit final: `063c09b` (`feat/codex-parity`).
- `gh workflow run build.yml --ref feat/codex-parity` → run **46304671456** ✅ (2m33s).
- Etapas: `lintRelease`, `testReleaseUnitTest` (inclui os 14 testes novos de `features/`), `assembleRelease`, assinatura e upload do APK — todas verdes. O aviso de keystore ausente é o fallback conhecido do workflow (debug key).
- Runs anteriores falharam por erros de compilação Kotlin (`awaitAll` com tipos heterogêneos, falta de `import put`, `command.label` em vez de `command.id.label`); corrigidos nos commits `705f7f9` e `063c09b`.

## 5. Pendências honestas

1. **Token usage em tempo real**: `thread/tokenUsage/updated` é uma notificação; o cliente atual não a expõe e mexer em `codex/**` está fora da propriedade deste sub-agente. O indicador usa `account/rateLimits/read`.
2. **Imagens**: `turn/start` aceita `image`/`localImage`, mas falta picker, downsizing e tratamento de permissões; não implementado para manter o APK simples.
3. **MCP**: há métodos reais, porém exigem config de servidores, OAuth e gerenciamento de estado de conexão por thread — risco alto de instabilidade em mobile.
4. **Git completo**: não há método de commit/status no app-server; `/review` cobre revisão de `uncommittedChanges`.
5. **Web search / plugins / apps / skills**: existem, mas são configuração/ferramentas do modelo ou APIs marcadas como "under development" na documentação oficial.
6. **Exportar conversa**: não há endpoint oficial; exigiria renderer próprio a partir de `thread/turns/list`.
7. **`initialized`**: é notificação (sem `id`); enviá-lo como request com `id` gera `-32600`. O cliente já envia isso corretamente.
8. **Validação em aparelho**: sem dispositivo neste ambiente; notificações e fluxo de steer/aprovação com conta real precisam de teste manual.

## 6. Apêndice — sugestões (não editados)

Para `docs/ARCHITECTURE.md`: registrar que preferências de modelo/aprovação/sandbox são persistidas pelo próprio app-server via `config/batchWrite` (não por `Prefs`), e que `/diff`, `/init` e `/status` são implementados com `thread/turns/list`, `fs/writeFile` e `config/read` respectivamente.

Para `docs/DESIGN.md`: a barra de comandos usa `SmallPill`/`SurfaceHigh` existentes; nenhum token novo foi introduzido.

## 7. Nota de segurança — chave do provedor no env dos comandos (R1, Crítico)

A chave do provedor customizado é passada ao `codex app-server` por variável de
ambiente (`ProviderConfig.ENV_KEY`, `RuntimeManager.buildCommand`) — design do
próprio Codex (`env_key` no config.toml). Consequência registrada: comandos que
o modelo executa dentro do rootfs herdam o env do app-server e, portanto, o
modelo PODE ler essa chave com `env`/`printenv`. O sandbox de verdade é o
sandbox de apps do Android (D8); a aprovação na UI é a barreira por ação. Não é
regressão desta caçada — é superfície herdada do design do Codex — mas fica
documentada: nunca definir `env_key` com credenciais que não precisam estar lá,
e revisar `config/read` antes de trocar de provedor.
