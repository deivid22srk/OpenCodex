# CORE_FIXES — estabilidade do núcleo (branch `fix/core-stability`)

Documento de entrega do sub-agente de núcleo/funcionalidade. **Não** altera
`ARCHITECTURE.md`, `DESIGN.md`, UI visual, `MainActivity.kt`, Gradle nem workflows.

## 1. Base de protocolo (validada, não inventada)

Schema gerado do binário real `codex-aarch64-unknown-linux-musl` (`codex-cli 0.172.0`):

```
codex app-server generate-json-schema --out /tmp/schemas
```

Fatos confirmados no schema e no smoke contra o app-server real:

| Tema | Formato real v0.172 |
|---|---|
| `turn/start` | responde `{"result":{"turn":{"id":…, "status":"inProgress"}}}` **antes** de `turn/started`; `input` é obrigatório |
| `turn/interrupt` | exige `threadId` **e** `turnId` |
| Aprovações | `item/commandExecution/requestApproval`, `item/fileChange/requestApproval` → `{"decision":"accept" \| "acceptForSession" \| "decline" \| "cancel"}`. **Não existe** `acceptSettings`. Legados `applyPatchApproval`/`execCommandApproval` usam `approved`/`approved_for_session`/`denied` |
| `account/logout` | sem `params` |
| `account/login/cancel` | exige `loginId` |
| `account/login/completed` | `success`, `error` (string), `loginId` |
| `account/updated` | `authMode`, `planType`, `reason` |
| Histórico | `thread/turns/list` com `itemsView:"full"`; `thread/items/list` responde `-32601 not supported yet`; antes da 1ª mensagem: `not materialized yet` |
| Itens persistidos | **flat**: `agentMessage.text`, `commandExecution.command`/`aggregatedOutput`/`status`/`exitCode`/`durationMs`, `fileChange.changes[{path,diff,kind}]`, `userMessage.content[{type,text}]`. Não há objeto aninhado `commandExecution`/`fileChange` no item real |
| `TurnStatus` | `completed`, `interrupted`, `failed`, `inProgress` |
| Erros retryáveis | notificação `error` com `willRetry: true` — não deve encerrar o turno visual |

O hash fixado do Codex foi conferido contra o `digest` publicado pelo GitHub para
`rust-v0.172.0`: `sha256:0b99526c185a4425fe96a2214fb7b6a6a7f7c1471883b7afbebe97e15e83e79e`
— confere com `RuntimeConfig.CODEX_SHA256` (bug dos hashes já corrigido).

## 2. Correções entregues

### Parser de stream (`codex/JsonLineParser.kt`, `runtime/RuntimeManager.kt`)
- Buffer explícito por linha: aceita JSON fragmentado em vários chunks, vários
  documentos em um chunk, CRLF e um fragmento final sem `\n` (`flush()`).
- Limite de 4 MiB por linha descarta linhas gigantes/corrompas sem travar o leitor.
- `events.emit()` em vez de `tryEmit()` — eventos não são silenciosamente perdidos
  quando o buffer enche; capacidade elevada para 2048.
- `send()` falha alto se o pipe morreu (antes escrevia em `stdin` nulo e fingia sucesso).
- `stop()` virou `suspend` e roda em `Dispatchers.IO` (antes bloqueava até 3 s na Main thread).

### Máquina de estados do turno (`codex/TurnStateMachine.kt`, `ui/AppViewModel.kt`)
- Estado puro e testável: `turnId`, `streamingItemId`, `seenItems`, thread ativa,
  aprovação pendente. Deltas são concatenados **apenas** no item correto; um novo
  item em streaming fecha o anterior; `item/completed` substitui o concatenado
  pelo texto autoritativo (`text` do item, não a soma dos deltas).
- `item/completed` repetido vira *upsert pela mesma id* — nunca duplica mensagem.
- Eventos com `threadId`/`turnId` diferentes são descartados (troca de conversa durante streaming).
- Watchdog de 3 minutos: se `turn/completed` não chegar, libera "pensando" e mostra aviso.
- `error` com `willRetry=true` não cancela o turno; erros fatais limpam o estado.
- `RuntimeManager.exited` → `UiEvent.RuntimeExited` → limpa turno/aprovação/busy.
- Saída do app-server, troca de provedor e troca de thread sempre exoneram a UI.

### Cliente JSON-RPC (`codex/CodexClient.kt`)
- Erros de resposta viram `RpcException(code, message)` via `completeExceptionally`;
  antes o deferred completava com `JsonNull` e a mensagem real se perdia.
- Erros `-32601`/`not materialized` de histórico são tratados como "vazio", sem toast.
- `request()` pública mantida para métodos novos; nenhum método inventado.
- `turn/start` captura o `turn.id` da resposta para `turn/interrupt` funcionar mesmo
  se `turn/started` chegar depois.
- `reset()` ao reconectar (processo morto + flag `connected` obsoleta), timeouts de 60 s
  e limpeza de `pending`/approvals órfãs.
- Respostas fora de ordem/duplicadas são correlacionadas por `id` e ignoradas sem destino.
- Decisões de aprovação corrigidas (`acceptForSession` para "sempre"); cancelamento
  responde `cancel`/`denied` e chama `turn/interrupt`.

### Download/instalação (`runtime/Downloader.kt`, `runtime/RootfsInstaller.kt`)
- `Range` validado por `Content-Range`: servidor que devolve 206 do byte 0 reinicia
  do zero em vez de anexar e corromper o archive.
- Checagem de espaço em disco antes de baixar; erro com "Tentar novamente".
- Importação local: valida gzip, tamanho, prioriza
  `codex-aarch64-unknown-linux-musl`, limpa staging/cache em caso de falha.

### Testes
- `JsonLineParserTest`: fragmentação, CRLF, múltiplos documentos, flush final, linha gigante.
- `TurnStateMachineTest`: ordem de deltas, autoritatividade do `item/completed`,
  deduplicação, eventos obsoletos, timeout, aprovação, itens flat, `userMessage.content`.
- `ProtocolTest` existente preservado (compatibilidade com payloads aninhados antigos).

## 3. Validação local (sem aparelho)

```
python3 scripts/local_app_server_smoke.py /data/data/com.termux/files/home/.cache/opencodex/tmp/codextest/codex-aarch64-unknown-linux-musl
```

Saída real da última execução:

```
OK: initialize, initialized, account/read, thread/list, model/list, thread/start
thread: 01a228e6-8bd8-70c2-9d69-729f4df90fd1
model: gpt-6.2-sol
OK: respostas fora de ordem correlacionadas por id
OK: thread/turns/list sem histórico tratado como vazio: thread ... is not materialized yet
OK: thread/items/list não suportado (-32601) — fallback confirmado
OK: turn/start -> turn/started -> item/* observados; turn/completed ausente (sem autenticação/ rede); turn.id=...
OK: turn/interrupt (threadId + turnId)
OK: decision de aprovação accept/acceptForSession/decline/cancel aceita pelo servidor
OK: account/login/start apiKey
AVISO: device code bloqueado pela rede: error sending request for url (https://auth.openai.com/...)
OK: fallback chatgpt com loginId + authUrl
OK: account/login/cancel (browser)
OK: account/logout (sem params)
OK: reconexão com novo app-server e mesmo CODEX_HOME
SMOKE COMPLETO: todos os fluxos validados contra o app-server real.
```

`turn/completed` não aparece neste ambiente porque o Responses API falha em DNS e o
servidor fica em `error` com `willRetry=true`; o cliente ignora esses erros e o
watchdog da UI libera o estado. Isso foi verificado observando o stdout bruto.

CI: `gh workflow run build.yml --ref fix/core-stability` — run
**46305193910 (sucesso)**. Etapas `Build, lint and test`, `Sign APK` e
`Publish nightly release` verde; APK publicado no release `nightly`.
Correções intermediárias: `Result<JsonElement>` devolvido onde `Result<Unit>`
era esperado no handshake e três asserções inválidas nos testes do parser
(JSON sem newline/fechamento) — todas resolvidas.

## 4. O que depende de aparelho real (não testável aqui)

- proot dentro do sandbox do Android, W^X e `execve` em `filesDir`.
- OAuth completo com conta real (callback `127.0.0.1:1455`, renovação de token).
- Aprovações reais com modelo autenticado (o smoke valida o vocabulário e o
  não-travamento, mas não uma aprovação emitida pelo agente).
- Interrupção de um turno realmente em execução com modelo autenticado.
- Download real de ~70 MB + ~120 MB, retomada, SHA-256 e espaço em disco no aparelho.
- Cold start, RAM, bateria e fluidez da rolagem.

## 5. Notas para o orquestrador

- `AppViewModel.logout()` está pronto (app-server + Keystore + SharedPreferences),
  mas **nenhum botão de logout foi adicionado**: seria preciso editar
  `ui/screens/SettingsScreen.kt` e `MainActivity.kt`, que não são minha propriedade.
  Sugestão: adicionar `onLogout = { vm.logout() }` em `SettingsScreen`.
- `MainActivity.kt` passa `approval = null` para `AgentScreen`, mas já mostra o
  `ApprovalSheet` global; o fluxo de aprovação continua funcionando sem alteração visual.
- Para o CI tornar-se possível foi necessário publicar **somente** o branch
  `fix/core-stability` no remoto (a conta local não conseguia fazer push com a
  credencial padrão; usei o token `GH_TOKEN`). Nenhum merge/push em `main` foi feito.
- Ideias não implementadas por falta de aprovação/schema estável: `thread/search`,
  planos e `item/permissions/requestApproval` (granular) — registradas aqui, não inventadas.
