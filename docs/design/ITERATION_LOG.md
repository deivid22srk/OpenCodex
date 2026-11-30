# ITERATION_LOG.md — Log de iterações

| Rodada | Nota do Crítico | Principais mudanças | CI (run) | Relatório |
|---|---|---|---|---|
| 0 (setup) | — | Auditoria, pesquisa e design system documentados; branch criada; CI validado por `workflow_dispatch` | `46309037714` success | — |
| 1 | **7.4 / 10 — REPROVADO** | Redesign completo: i18n pt/en (260 chaves), tema M3 claro/escuro, biblioteca de componentes acessíveis, 11 telas, host com transições/z-order/snackbar, estados, motion, perf; bugs #1-#13/#17-#20/#23 corrigidos. Pendências apontadas: throttle de Markdown não implementado (claim falso #14), contraste escuro do `textFaint` (3.72:1), erro+retry em Home/painel, i18n das camadas features/codex/runtime, previews faltantes (6 telas), imePadding no sheet, drift de docs (AppScaffold/OcSwitch), cores de autor hardcoded, max-width só na Welcome | `46322829577` success | `reviews/round-01.md` |
| 2 | _em andamento_ | Correções do relatório da rodada 1 (P1: throttle real, contraste AA escuro, erro+retry; P2: i18n de runtime/features, previews; P3: imePadding no sheet, tokens de autor, max-width, docs) | _pendente_ | _pendente_ |
