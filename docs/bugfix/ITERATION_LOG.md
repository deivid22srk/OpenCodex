# ITERATION_LOG — Caçada a bugs e paridade com o Codex

Branch: `fix/bugs-and-codex-parity` (base `feat/ui-ux-redesign` @ 3d5fb55). Orquestrador coordena; **só o Crítico dá nota** (subagentes separados: `bug-fixer` corretor / `qa-critic` crítico). Condição de parada: nota ≥ 9,5, nenhum critério < 9,0, BUG-001..004 verificados, CI verde, duas rodadas consecutivas sem Bloqueador/Maior novo.

## Rodada 0 — Setup e baseline
- **Nota:** — (sem avaliação; trabalho de Fase 0)
- **Feito:** branch criada da base de redesign não mesclada; `docs/bugfix/00_BASELINE.md` (stack, fluxo do chat, persistência via app-server, método de reprodução); build.yml com gatilhos para branches de trabalho (CI-001).
- **CI:** run [46385625246](https://github.com/deivid22srk/OpenCodex/actions/runs/46385625246) ✅ (commit b33485a).

## Rodada 1 — Correções principais (BUG-001..004)
- **Nota:** **7.2 / 10 — REPROVADO** ([reviews/round-01.md](reviews/round-01.md), Crítico com reexecução empírica: matriz host+proot, thread persistence, bug bash exploratório)
- **Bugs tratados:** BUG-001a (watchdog rearmável + 600 s), BUG-001b (turn/interrupt no timeout), BUG-001c (env não-interativo no proot), BUG-002 (`reconcileUpsert` — eco do userMessage substitui a otimista), BUG-003 (`sourceKinds` removido do thread/list), BUG-004 (popup `/` com filtro/teclado/toque), BUG-005 (ThreadStarted → refreshThreads), BUG-006 (rascunho restaurado em falha).
- **CI:** run [46392347752](https://github.com/deivid22srk/OpenCodex/actions/runs/46392347752) ✅ — jobs `apk` (47 testes) e `protocol-parity` (matriz host + persistência contra o binário REAL 0.172.0) verdes; commit 53c365b.
- **Achados do Crítico (10, 1 Bloqueador):** A1 [BLOQUEADOR] testes citados no BUG_REPORT não existiam; A2 rearm ausente em ItemStarted/incondicional em órfãos; A3 botão Enviar mandava "/cmd" literal ao modelo; A4 popup executava comandos desabilitados; A5a whitespace e A5b threadId na reconciliação; A6 Error/RuntimeExited sem restaurar rascunho; A7 colisão TURN_TIMEOUT×idle-killer; A8 popups `/`+`@` sobrepostos; A9 descriptionOf 2×; A10 doc≠código em BUG-005.

## Rodada 2 — Fechamento dos achados do Crítico R1
- **Nota:** aguardando Crítico
- **Feito (todos os 10 achados):** A1 → mapa honesto de testes no BUG_REPORT + novas suítes PURAS reais (`TurnWatchdogPolicyTest`, `ThreadListParamsTest`, `SlashSubmissionTest`, bordas em `ReconcileUpsertTest`) — limitação de VM sem Robolectric registrada; A2 → `TurnWatchdogPolicy` (pura) como única porta de rearm via `reArmIfAlive` + `ownsEvent` (ItemStarted incluído, órfãos ignorados); A3 → `resolveSlashSubmission` intercepta texto exato de comando na submissão (toque/IME/teclado convergem); A4 → popup lista só habilitados; A5a → normalização de whitespace no match; A5b → `Effect.UpsertItem` carrega threadId do evento; A6 → `pendingOptimistic` + `restorePendingDrafts()` em Error/RuntimeExited; A7 → `noteActivity()` nos eventos do turno; A8 → modos `/`/`@` exclusivos; A9 → `desc` reusado; A10 → doc alinhado (BUG-005 incondicional).
- **CI:** adicionado modo **proot+rootfs Debian (debootstrap amd64) à job `protocol-parity`** — repro fiel do env do app no CI (achado A-CI do Crítico).

## Evolução das notas
| Rodada | Nota | Veredito |
|---|---|---|
| 1 | 7.2 | REPROVADO |
| 2 | aguardando Crítico | — |
