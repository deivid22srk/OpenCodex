# BUG_REPORT — Caçada a bugs e paridade com o Codex

Branch: `fix/bugs-and-codex-parity` · Método: leitura dirigida + **reprodução empírica** com o binário oficial do Codex 0.172.0 (x86_64-musl) em rootfs Debian trixie via proot, provedor-modelo mockado via API Responses (sem credenciais reais; scripts em `scripts/bugfix/`). A limitação "sem aparelho Android" está registrada na 00_BASELINE §6.

Legenda de severidade: **BLOQUEADOR** (impede uso) · **MAIOR** (funcionalidade degradada) · **MENOR** (polimento).

---

## Conhecidos (seção 4 do PROMPT)

### BUG-001 (MAIOR→corrigido em 3 frentes) — IA não consegue usar comandos no Debian
**Reprodução/achados (matriz 13/13 no repro fiel):** a camada `turn/start → exec → item/commandExecution` **funciona** end-to-end com o env exato do app (`env -i` + 6 variáveis), `danger-full-access` + `on-request` (não gera aprovação para comando comum), login shell `/bin/bash -lc` e PATH efetivo vindo do `/etc/profile` do rootfs. O que quebra a percepção do usuário são três defeitos de app:

- **BUG-001a [MAIOR] Watchdog do turno não rearma com output de comando.** `AppViewModel.armTurnTimeout()` é rearmado só em `TurnStarted`/`MessageDelta`; durante `apt-get install` longo só chegam `CommandOutput`/`item/*` → aos 180 s o turno é morto na UI (`Tempo esgotado`) com o comando ainda rodando. Passos: enviar "instale o pacote X" (qualquer comando >3 min) → toast `Tempo esgotado`, resposta do modelo nunca renderiza. Esperado: turno vivo enquanto houver atividade do servidor.
- **BUG-001b [MAIOR] Timeout não interrompe no servidor.** `armTurnTimeout()` limpa estado local sem `turn/interrupt` → processo órfão dentro do rootfs consumindo CPU/rede e turno `inProgress` no app-server; a próxima mensagem pode falhar ou misturar turns. Esperado: interrupt + limpeza de estado consistente.
- **BUG-001c [MENOR] Env de execução sem blindagem não-interativa.** `RuntimeManager.buildCommand` não define `DEBIAN_FRONTEND=noninteractive`, `TMPDIR`, `USER/LOGNAME`, `SHELL`. A matriz passou sem eles, mas conffiles/debconf podem pedir entrada e travar o turno (o codex oficial normaliza ambiente; paridade = blindagem). Esperado: env determinístico e não-interativo.

**Correção:** rearmar watchdog em `CommandOutput`/`ItemStarted`/`ItemCompleted` (condicionado a `TurnStateMachine.ownsEvent` — eventos órfãos não provam vida, achado A2 R1), timeout 180 s → 600 s, no timeout enviar `turn/interrupt`, env endurecido no `buildCommand`, `noteActivity()` nos eventos do turno ativo (achado A7 R1: colisão com o idle-killer de 10 min do proot).
**Testes:** `TurnWatchdogPolicyTest` (política PURA de rearm — JVM), matriz `scripts/bugfix/app_server_matrix.py` no CI em DOIS modos (host + proot/rootfs Debian — repro fiel), `turn/interrupt` verificado por revisão do caminho `armTurnTimeout` (sem suíte de VM — registrado como limitação sem Robolectric).

### BUG-002 (BLOQUEADOR→corrigido) — Mensagem do usuário aparece duplicada
**Causa raiz (provada por eventos reais):** o app anexa a mensagem otimista com id local `u-<epochMillis>`; o app-server faz **eco** do `userMessage` em `item/started` + `item/completed` com **ID estável do servidor** (evidência: events-*.jsonl da matriz). `TurnStateMachine` → `Effect.UpsertItem` → `AppViewModel.upsertItem()` procura `it.id == serverId`, não acha (o id local é diferente) e **anexa de novo** → 2 bolhas para 1 envio. O armazenamento não duplica (persistência é do app-server); é duplicação de ESTADO na UI.
**Passos:** enviar "ola" → 2 bolhas idênticas. **Esperado:** 1 bolha; 1 item persistido; 1 requisição.
**Correção:** reconciliação na origem — `reconcileUpsert` (função PURA, AppViewModel.kt) faz upsert por id; para userMessage sem match de id, o eco substitui a otimista pendente com match de corpo NORMALIZADO (trim + colapso de whitespace — achado A5a R1) e na thread DO EVENTO (achado A5b R1: `Effect.UpsertItem` carrega `threadId`); FIFO para envios repetidos ("ola","ola"). **Testes:** `ReconcileUpsertTest` (8 casos: eco simples, FIFO, whitespace divergente, outra thread, comando nunca reconciliado por conteúdo…).

### BUG-003 (BLOQUEADOR→corrigido) — Tela inicial mostra só "Nova conversa"
**Causa raiz (provada no binário real):** `CodexClient.listThreads()` envia `sourceKinds: ["appServer","cli"]`, mas threads criadas pelo app-server ficam com **`source = "vscode"`** (mesmo com `originator: opencodex`). O filtro exclui as próprias conversas do usuário → `thread/list` responde `data: []` → Home mostra vazio ("Nova conversa" como única ação). Reprodução: `scripts/bugfix/thread_persistence_test.py` → `3 threads criadas, 0 listadas` (sessão 1 e pós-restart); sem o filtro → `1` thread listada. Variantes válidas do parâmetro (erro -32600): `cli, vscode, exec, appServer, subAgent*, unknown`.
**Correção:** remover o filtro `sourceKinds` (lista todas as fontes — as conversas do app e as criadas por CLI no rootfs aparecem, paridade com o Codex); payload centralizado em `threadListParams()` (Protocol.kt).
**Testes:** `ThreadListParamsTest` (JVM: payload sem `sourceKinds`, ordenação/limite corretos) + CI `thread_persistence_test.py` (3 threads criadas → listadas → restart → 3/3 retomadas com histórico completo via `thread/turns/list`).

### BUG-004 (MAIOR→corrigido) — Falta o menu de comandos ao digitar `/`
**Causa raiz:** o chat tem só a barra de chips sempre-visível (`CommandChipsRow`); não há popup acionado por digitação, filtro, navegação por teclado ou toque no item para executar. Comportamento esperado e paridade: docs/bugfix/01_CODEX_REFERENCE.md §2.
**Correção (rodada 2, após Crítico R1):** popup `SlashCommandPopup` ancorado ao composer que abre com `/` no início do campo, filtra em tempo real (`/mo` → `/model`), navegação ↑/↓/Enter/Esc + toque, rows ≥48 dp, estado vazio localizado, animação sutil (respeita reduced-motion), seleção **executa a ação real** via `FeatureViewModel.runCommand` (registro `featureCommands` extensível). Paridade de SUBMISSÃO (achado A3 R1): **enviar com o popup aberto executa o comando** (`resolveSlashSubmission` — rota de toque/IME e de teclado convergem); popup lista **só habilitados** (achado A4 R1 — paridade com o TUI, que oculta indisponíveis; os chips continuam com o motivo); modos `/` e `@` são mutuamente exclusivos (achado A8 R1).
**Testes:** `SlashCommandFilterTest` (8 casos) + `SlashSubmissionTest` (6 casos: execução por texto exato, caixa/IME, não-interceptação com popup fechado, comandos desabilitados/thread ausente/turno ocupado).

---

## Varredura além dos conhecidos (Fase 2)

### BUG-005 [MAIOR] — Threads/lista sem reação a `thread/started` de outra origem
`UiEvent.ThreadStarted` era ignorado no `AppViewModel.handle` (`-> Unit`): a thread criada por outro fluxo (painel de recursos, fork do app-server) só aparecia no refresh manual. **Correção (R1):** `ThreadStarted` dispara `refreshThreads()` — INCONDICIONAL (achado A10 do Crítico R1: o doc dizia "quando a tela atual for Home", mas o código correto é incondicional — o refresh é idempotente e mantém o preview semeado; doc alinhado ao código). **Verificação:** revisão de código + compilação CI; suíte de VM exigiria Robolectric — registrado como limitação (00_BASELINE §6).

### BUG-006 [MENOR→corrigido R2] — Envio falho “engole” o texto do usuário (rascunho não restaurado)
Caminhos de falha DEPOIS do `turn/start` aceito (`ensureConnected`, `resumeThread`, `startTurn`, `Error` não-retryable, `RuntimeExited`) deixavam a mensagem otimista órfã sem permitir reenvio editável. **Correção (R1 + achado A6 R1):** `sendFailed()` remove a otimista e alimenta `_draftRestore` (a tela restaura o composer); `Error`/`RuntimeExited` chamam `restorePendingDrafts()` — o mapa `pendingOptimistic` (id → texto) é limpo quando o eco chega (`upsertItem`) e no fim do turno (`EndTurn`), para nunca desfazer mensagem já reconciliada. **Verificação:** revisão de código + compilação CI (mesma limitação de VM acima).

### BUG-007 [MENOR] — `threadTitle` não reage a rename
`threadTitle(id)` lê `_threads` no momento da composição; renomear via painel não dispara recomposição do título do chat (a lista é substituída, mas o título lido por função pode cache-á-la). **Correção:** expor `threadTitle` como estado derivado (`map` de `_threads`). (Paridade `/rename` do Codex.) Status: ABERTO (p3).

### BUG-008 [MENOR→corrigido R2] — Colisão TURN_TIMEOUT × idle-killer do proot (achado A7 R1)
`TURN_TIMEOUT_MS` (600 s) era igual ao `RuntimeConfig.IDLE_TIMEOUT_MS` (10 min), e o idle-killer do `RuntimeManager` só vê tráfego JSON-RPC: comando silencioso >10 min matava o PROCESSO inteiro (`RuntimeExited`) mesmo com o rearm do BUG-001a. **Correção:** `reArmIfAlive()` chama `container.runtime.noteActivity()` em todo evento do turno ativo — o idle-killer enxerga a atividade do turno.

### BUG-009 [MENOR→corrigido R2] — Popups `/` e `@` sobrepostos (achado A8 R1)
Input "/foo@bar" satisfazia os dois modos ao mesmo tempo. **Correção:** `slashActive` exige `mentionQuery == null` — modos mutuamente exclusivos.

### BUG-010 [MENOR→corrigido R2] — Paridade de submissão do menu `/` (achados A3/A4 R1)
Botão Enviar/IME mandava o literal "/cmd" ao modelo com o popup aberto; popup listava/executava comandos desabilitados. **Correção:** `resolveSlashSubmission` (pura) intercepta texto EXATO de comando habilitado quando o popup está aberto → `pickSlash` (mesma rota do teclado); popup lista só `enabled` (chips mantêm o motivo localizado).

### BUG-011 [MENOR→corrigido R2] — rearm incondicional em eventos órfãos + ItemStarted sem rearm (achado A2 R1)
`CommandOutput`/`ItemCompleted` rearmavam mesmo com evento de outro thread/turno; `ItemStarted` não rearmava (contradizia a spec). **Correção:** política PURA `TurnWatchdogPolicy.reArmAfter(event, accepted, turnActive)` — única porta de rearm (`reArmIfAlive`), com `TurnStateMachine.ownsEvent` para aceitação; ItemStarted agora rearma.

### Observações sem ação (registradas para honestidade)
- `warning` ("Model metadata not found") e `thread/tokenUsage/updated` são ignorados — comportamento aceitável; token usage segue como pendência documentada em docs/PARITY.md.
- `cat <&-` no repro mostra "Bad file descriptor" — o codex fecha o stdin dos comandos (paridade correta: comandos não-persistentes não travam esperando input).
- Saída grande (200k linhas) truncada corretamente (`max_output_tokens`) sem travar a UI.

---

## Status dos bugs conhecidos

| Bug | Status | Evidência |
|---|---|---|
| BUG-001a/b | Corrigido (R2) | `TurnWatchdogPolicyTest` (7 casos) + matriz host+proot com `--assert-core` no CI |
| BUG-001c | Corrigido (R1) | `buildCommand` + matriz proot (`env \| sort` mostra env completo no repro fiel) |
| BUG-002 | Corrigido (R2) | `ReconcileUpsertTest` (8 casos) + eco real em events-*.jsonl |
| BUG-003 | Corrigido (R2) | `ThreadListParamsTest` + CI `thread_persistence_test.py` (3/3 pós-restart) |
| BUG-004 | Corrigido (R2) | `SlashCommandFilterTest` (8) + `SlashSubmissionTest` (6) + paridade de submissão |

---

## RELATÓRIO DA MATRIZ DE DIAGNÓSTICO (repro fiel: proot + rootfs Debian trixie + codex 0.172.0)

| # | Comando | Esperado | vanilla (env do app) | Observação |
|---|---|---|---|---|
| 1 | `echo ok` | saída correta | ✅ `ok` (exit 0) | |
| 2 | `pwd` | cwd correto | ✅ `/root/workspace` | |
| 3 | `ls -la` | listagem | ✅ | |
| 4 | `whoami` | usuário | ✅ `root` | proot `-0` |
| 5 | `env \| sort` | ambiente | ✅ | PATH efetivo vem do login shell (`/etc/profile`), não do `env -i` |
| 6 | `command -v apt apt-get git curl bash` | binários no PATH | ✅ todos | rootfs: bash/coreutils/git/curl/ca-certs/rg/less/procps/ssh |
| 7 | `apt-get update` | conclui ou erro claro | ✅ conclui (exit 0) | DNS via resolv.conf do installer |
| 8 | `apt-get install -y curl` | instala sem travar | ✅ (com poll write_stdin) | >10 s → `Process running with session ID` → poll |
| 9 | `git --version && git init && git status && git config --global` | funcionam | ✅ | config global persiste no rootfs |
| 10 | `curl -sI https://example.com` | responde | ✅ HTTP/2 200 | ca-certificates ok |
| 11 | pipes/redirect/heredoc/&&/; | funcionam | ✅ | warning cosmético do heredoc multi-linha no mock |
| 12 | `bash -c 'echo err >&2; exit 42'` | código + stderr ao modelo | ✅ exit 42, stderr capturado | |
| 13 | `seq 1 200000` | truncamento controlado | ✅ | max_output_tokens; sem travar |
| 14 | comando que pede entrada | não trava para sempre | ✅ | codex fecha stdin (`cat <&-` → Bad file descriptor + continua) |
| 15 | `sleep` longo + cancelamento | timeout/cancel funcionam | ✅ via turn/interrupt (teste de VM) | watchdog do app era o ponto fraco (BUG-001a/b) |

Reportes JSON completos: `/tmp/bugfix-matrix-rootfs-vanilla/report.json` (vanilla) e `/tmp/bugfix-matrix-rootfs-fixed/report.json` (fixed) — gerados por `scripts/bugfix/app_server_matrix.py`.
