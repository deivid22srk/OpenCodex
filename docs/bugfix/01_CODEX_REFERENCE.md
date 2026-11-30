# 01_CODEX_REFERENCE — O que o Codex oficial (0.172.0) faz e o que adotamos

Fontes usadas (todas acessadas nesta caçada):

1. **Código-fonte da tag `rust-v0.172.0`** (a MESMA versão fixada em `RuntimeConfig.CODEX_VERSION`): clonada em `/tmp/codex-ref` — `tui/src/slash_command.rs`, `tui/src/bottom_pane/command_popup.rs`, `core/src/shell.rs`, `core/src/tools/handlers/shell_spec.rs`, `core/src/tools/handlers/unified_exec*.rs`, `codex-api/src/common.rs`/`sse/responses.rs`.
2. **Documentação oficial do app-server**: <https://developers.openai.com/codex/app-server.md> (referência de métodos; em divergência, vence o schema da 0.172 — regra já registrada em docs/PARITY.md).
3. **Evidência empírica com o binário real** `codex-x86_64-unknown-linux-musl` 0.172.0 dentro de rootfs Debian trixie via proot (reprodução fiel do ambiente do app; ver `scripts/bugfix/` e BUG_REPORT.md).

## 1. Execução de comandos (BUG-001)

**Como o Codex faz:**

- Tool de execução `exec_command` (unified-exec): parâmetros `cmd`, `workdir`, `tty`, `yield_time_ms` (default **10000 ms**), `max_output_tokens` (default 10000 tokens). Comandos rodam via **`/bin/bash -lc '<cmd>'`** (shell detectado; login shell por padrão — `core/src/shell.rs` `derive_exec_args`).
- **Sessões assíncronas**: se o comando não termina dentro de `yield_time_ms`, a saída volta com `Process running with session ID <N>` e o modelo polla com **`write_stdin {"session_id": N, "chars": "", "yield_time_ms": …}`** até `Process exited with code N` (confirmado empíricamente — `apt-get install` >10 s).
- **Ambiente normalizado injetado pelo próprio codex** nos comandos (visto na matriz): `CODEX_CI=1`, `CODEX_VERSION`, `CODEX_THREAD_ID`, `CODEX_TOOL_CALL_ID`, `GIT_PAGER=cat`, `GH_PAGER=cat`, `PAGER=cat`, `NO_COLOR=1`, `COLORTERM=`, `LC_ALL=C.UTF-8`, `LC_CTYPE=C.UTF-8`, `SHLVL`, `_`. Ou seja: o codex **não depende** do PATH/herança do host para sanidade de output.
- O PATH efetivo dos comandos é o do **login shell** (`/etc/profile` do rootfs), NÃO o do `env -i` do proot — o PATH curto do `RuntimeManager` não afeta os comandos (prova na matriz: `PATH=/usr/local/sbin:…:/sbin` aparece dentro do comando mesmo com env vanilla).
- Aprovações: com `sandbox_mode = "danger-full-access"`, `on-request` **não gera** `requestApproval` para comandos comuns (nada a isolar); aprovações só aparecem com sandbox restritivo.

**Diferenças/achados no OpenCodex:** a camada exec funciona no repro fiel (matriz 13/13 em rootfs Debian+proot com o env exato do app). Os pontos onde o app REAL quebra a percepção de "IA não consegue executar":

1. **Watchdog de turno não rearma com output de comando** — `AppViewModel.armTurnTimeout()` só é rearmado em `TurnStarted`/`MessageDelta`; durante um comando longo só chegam `CommandOutput`/`item/*`, então aos 180 s o turno é morto na UI ("Tempo esgotado") enquanto o exec continua órfão no servidor.
2. **Sem `turn/interrupt` no timeout** — o app só limpa estado local; o comando continua rodando e a resposta do modelo se perde.
3. **Env sem `DEBIAN_FRONTEND=noninteractive`/`TMPDIR`/`USER`** — apt/dpkg podem abrir prompt em cenários de conffile; ferramentas sem TMPDIR degradam. Não é a causa da falha (matriz passou), mas é blindagem barata e alinhada ao comportamento não-interativo do codex (`env -i` do app mantém os comandos determinísticos).

**Adotado:** rearmar watchdog em `CommandOutput`/`ItemStarted`/`ItemCompleted`, timeout 180 s → 10 min, `turn/interrupt` no timeout, env endurecido no `buildCommand`. **Ignorado:** emular `exec_command`/`write_stdin` no app (o modelo cuida disso; a UI já mostra `item/commandExecution/outputDelta`).

## 2. Menu `/` (BUG-004)

**Como o Codex faz (`tui/src/slash_command.rs` + `bottom_pane/command_popup.rs`):**

- Registro declarativo: enum `SlashCommand` (ordem de enum = ordem de exibição — "mais usados primeiro"), cada item com descrição curta e handler; aliases (`quit`→`exit`, `btw`→`side`) ocultos na lista.
- Popup abre quando o texto começa com `/`; **filtro por prefixo/substring em tempo real** conforme o usuário digita (`/mo` mostra `/model`); estado vazio quando nada casa; `MAX_POPUP_ROWS` limita as linhas com scroll.
- Navegação por teclado (↑/↓, Enter/Tab seleciona, Esc fecha) e seleção por clique/toque; ao selecionar, o texto `/cmd` é **substituído/limpo e a ação real executa** — os comandos do Codex não inserem texto, executam operações.
- A lista de comandos da 0.172 (na ordem do enum): `model, presets, daybreak, ide, permissions, keymap, vim, setup-default-sandbox, experimental, approve, memories, skills, import, hooks, review, rename, new, archive, delete, resume, fork, worktree, app, init, compact, config, recap, plan, voice, goal, agents, side, btw, copy, export, raw, tui, diff, mention, status, daemon, rc, warnings, cd, pwd, usage, debug-config, title, statusline, theme, pets, mcp, apps, plugins, logout, quit, exit, feedback, rollout, ps, stop, clear, test-approval, subagents, debug-m-drop, debug-m-update`.

**Paridade escolhida para o OpenCodex (decisão registrada):** manter o registro existente de `FeatureCommandId` (`/new /resume /fork /compact /diff /review /init /status` — já operações reais do app-server) e adicionar ao popup o subconjunto que o app já suporta via `thread/name/set` etc. **Não** copiar comandos sem backend (`/voice /worktree /plugins /pets …`). Popup digitado `/` com filtro, ↑/↓/Enter/Esc + toque, ≥48 dp, animação sutil, a11y (leitor de tela anuncia lista/posição).

## 3. Histórico/conversas (BUG-002/003)

**Como o Codex faz:**

- Persistência: rollouts JSONL em `CODEX_HOME/sessions/<ano>/<mês>/<dia>/rollout-*.jsonl` (visto no `thread/start` response: campo `path`).
- `thread/list` aceita **`sourceKinds`** com variantes fechadas: `cli | vscode | exec | appServer | subAgent | subAgentReview | subAgentCompact | subAgentThreadSpawn | subAgentOther | unknown` (erro -32600 confirma a lista empírica). **Threads criadas pelo app-server (como o OpenCodex) ficam com `source = "vscode"`** — mesmo com `originator = "opencodex"`.
- Eco de mensagem do usuário: o app-server emite `item/started` + `item/completed` de tipo `userMessage` com **ID estável do servidor** para o input de cada turno (confirmado na matriz). Clientes precisam reconciliar o item otimista local com esse eco (o TUI desenha a partir dos itens do servidor, então não duplica).
- Nada de `thread/diff` — diffs vêm de `thread/turns/list (itemsView=full)` (já adotado no app).

**Adotado:** remover o filtro `sourceKinds` do `listThreads()` (lista todas as fontes — paridade com "conversas salvas" do Codex) **ou** incluir `vscode`; dedupe de userMessage por conteúdo+autoria no estado (substitui o otimista `u-*` pelo item do servidor), nunca na renderização.

## 4. Regras de reaproveitamento

- **Zero código do Codex copiado** para o OpenCodex — re-implementação de comportamento observado + protocolo público; o clone fica em `/tmp`, fora do repositório (nada dele entrou em commit).
- Licença do openai/codex (Apache-2.0) citada apenas como referência documental; trechos de código não foram colados.
