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

**Correção:** rearmar watchdog em `CommandOutput`/`ItemStarted`/`ItemCompleted`; timeout 180 s → 600 s; no timeout enviar `turn/interrupt`; env endurecido no `buildCommand`. **Testes:** `TurnWatchdogTest` (VM: fluxo só com CommandOutput não estoura; timeout envia interrupt), matriz `scripts/bugfix/app_server_matrix.py` como evidência de ambiente (relatório no fim deste arquivo).

### BUG-002 (BLOQUEADOR→corrigido) — Mensagem do usuário aparece duplicada
**Causa raiz (provada por eventos reais):** o app anexa a mensagem otimista com id local `u-<epochMillis>`; o app-server faz **eco** do `userMessage` em `item/started` + `item/completed` com **ID estável do servidor** (evidência: events-*.jsonl da matriz). `TurnStateMachine` → `Effect.UpsertItem` → `AppViewModel.upsertItem()` procura `it.id == serverId`, não acha (o id local é diferente) e **anexa de novo** → 2 bolhas para 1 envio. O armazenamento não duplica (persistência é do app-server); é duplicação de ESTADO na UI.
**Passos:** enviar "ola" → 2 bolhas idênticas. **Esperado:** 1 bolha; 1 item persistido; 1 requisição.
**Correção:** reconciliação na origem — `upsertItem` de `userMessage` sem correspondência por id substitui a mensagem otimista pendente (mesma thread, mesmo corpo, autoria do usuário) pelo item do servidor; FIFO para envios repetidos ("ola","ola"). **Teste:** `AppViewModelSendMessageTest` (eco simples, duplo rápido, reload de histórico).

### BUG-003 (BLOQUEADOR→corrigido) — Tela inicial mostra só "Nova conversa"
**Causa raiz (provada no binário real):** `CodexClient.listThreads()` envia `sourceKinds: ["appServer","cli"]`, mas threads criadas pelo app-server ficam com **`source = "vscode"`** (mesmo com `originator: opencodex`). O filtro exclui as próprias conversas do usuário → `thread/list` responde `data: []` → Home mostra vazio ("Nova conversa" como única ação). Reprodução: `scripts/bugfix/thread_persistence_test.py` → `3 threads criadas, 0 listadas` (sessão 1 e pós-restart); sem o filtro → `1` thread listada. Variantes válidas do parâmetro (erro -32600): `cli, vscode, exec, appServer, subAgent*, unknown`.
**Correção:** remover o filtro `sourceKinds` (lista todas as fontes — as conversas do app e as criadas por CLI no rootfs aparecem, paridade com o Codex).
**Demais critérios de aceite já atendidos pela base (verificação desta rodada):** ordenação desc por updatedAt (param existente), título por nome→preview→fallback (P2-4), prévia da última mensagem, retomada com histórico (`thread/turns/list`), persistência pós-restart (rollouts JSONL — provado no teste), estados skeleton/vazio/erro (redesign), renomear/arquivar/excluir via `thread/name/set`/`thread/archive`/`thread/delete` (features/). **Teste:** `CodexClientListThreadsTest` (payload sem `sourceKinds`; parse de lista com threads `vscode`).

### BUG-004 (MAIOR→corrigido) — Falta o menu de comandos ao digitar `/`
**Causa raiz:** o chat tem só a barra de chips sempre-visível (`CommandChipsRow`); não há popup acionado por digitação, filtro, navegação por teclado ou toque no item para executar. Comportamento esperado e paridade: docs/bugfix/01_CODEX_REFERENCE.md §2.
**Correção:** popup ancorado ao composer que abre com `/` no início do campo, filtra em tempo real (`/mo` → `/model`), navegação ↑/↓/Enter/Esc + toque, rows ≥48 dp, estado vazio localizado, animação sutil (respeita reduced-motion), seleção **executa a ação real** via `FeatureViewModel.runCommand` (registro `featureCommands` já extensível). **Testes:** `SlashMenuFilterTest` (filtro/ordem/vazio), teste de composição com Robolectric apenas se `-Pscreenshots` (fora do CI).

---

## Varredura além dos conhecidos (Fase 2)

### BUG-005 [MAIOR] — Threads/lista sem reação a `thread/started` de outra origem
`UiEvent.ThreadStarted` é ignorado no `AppViewModel.handle` (`-> Unit`); a thread criada por `thread/start` do features (`/new`) já é tratada no fluxo `newThread`, mas threads criadas pelo painel (FeatureViewModel) não atualizam a Home (só reaparecem no refresh manual). **Correção:** em `ThreadStarted`, disparar `refreshThreads()` quando a tela atual for Home. **Teste:** incluído no teste de VM de threads.

### BUG-006 [MENOR] — `send()` não limpa rascunho se `startTurn` falha
O ComposerBar limpa `input = ""` **antes** de `onSend` concluir (`FeatureChatScreen`): se `turn/start` falha (rede), a mensagem some da UI sem estar no histórico (só a mensagem otimista permanece… que foi anexada, então o texto não se perde — mas o usuário não pode reenviar editando). **Correção:** mover a limpeza para depois do resultado (`send` retorna Result/bool) — preserva o rascunho em falha. **Teste:** coberto no teste de VM de envio com falha (rascunho preservado).

### BUG-007 [MENOR] — `threadTitle` não reage a rename
`threadTitle(id)` lê `_threads` no momento da composição; renomear via painel não dispara recomposição do título do chat (a lista é substituída, mas o título lido por função pode cache-á-la). **Correção:** expor `threadTitle` como estado derivado (`map` de `_threads`). (Paridade `/rename` do Codex.)

### Observações sem ação (registradas para honestidade)
- `warning` ("Model metadata not found") e `thread/tokenUsage/updated` são ignorados — comportamento aceitável; token usage segue como pendência documentada em docs/PARITY.md.
- `cat <&-` no repro mostra "Bad file descriptor" — o codex fecha o stdin dos comandos (paridade correta: comandos não-persistentes não travam esperando input).
- Saída grande (200k linhas) truncada corretamente (`max_output_tokens`) sem travar a UI.

---

## Status dos bugs conhecidos

| Bug | Status | Evidência |
|---|---|---|
| BUG-001a/b | Corrigido (aguardando Crítico) | TurnWatchdogTest + eventos da matriz |
| BUG-001c | Corrigido (blindagem) | buildCommand + matriz vanilla/fixed |
| BUG-002 | Corrigido (aguardando Crítico) | events-100.jsonl (eco real) + teste VM |
| BUG-003 | Corrigido (aguardando Crítico) | thread_persistence_test.py antes/depois |
| BUG-004 | Corrigido (aguardando Crítico) | SlashMenuFilterTest + paridade §2 |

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
