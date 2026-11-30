# Rodada 01 — Relatório do Crítico

**Nota final:** 7.4 / 10   **Veredito:** REPROVADO
**Data:** revisão da rodada 1 (`feat/ui-ux-redesign` @ `12604b8`/`7ee50f4`)
**Build/CI:** ✅ (run 46322829577) · `:app:compileDebugKotlin` local → exit 0
**Método/limitação honesta:** sem emulador neste ambiente. Toda evidência visual aqui é **raciocínio sobre código + @Preview no código**; nada foi renderizado/apurado em tela. Contagens feitas com `rg -n` direcionado, não leitura integral.

---

| # | Critério | Peso | Nota | Evidência |
|---|---|---|---|---|
| 1 | Hierarquia visual/layout | 15% | 8.0 | Grid 4/8pt (`OCSpace`), superfícies em camadas (`bg→surface→surfaceHigh→sheet`), `EmptyState` com blob (`Common.kt:306`), header/subtítulo consistentes; só 2 previews de Welcome validam proporção — resto é raciocínio de código |
| 2 | Consistência/Design System | 15% | 7.5 | `OC.` confinado a `ui/theme/` + `Blob.kt` (whitelist, 10 ocorrências) ✅; **MAS** doc §3 promete `AppScaffold`/`OcSwitch` que **não existem** (0 usos de `Scaffold` no app) e há ~10 literais de cor fora de `ui/theme/` (`AppViewModel.kt:457,582,613,616,619,635`; `Cards.kt:74`; `Common.kt:161`) |
| 3 | Usabilidade/fluxos (NN/g) | 15% | 7.5 | `BackHandler` ×7 (`MainActivity:302`, `FeatureChat:134`, `Files:74`, `Provider:117` c/ descarte sujo, `Home:106`, `Settings:90`, `Changes:34`); z-order correto (`MainActivity:261-300`); fechar aprovação ≠ negar + `PendingApprovalBanner` (`MainActivity:255-257`, `Cards.kt:427`); **MAS** falha de rede na Home vira `EmptyState` enganoso (sem estado de erro/retry) |
| 4 | Tipografia/cor/contraste | 10% | 7.0 | Escala única `OCType` em sp com `Typography` M3 mapeado (`Type.kt`); **MAS** `textFaint` escuro `#6B6A75` sobre `#0A0910` = **3.72:1** (cálculo WCAG) usado em 41 pontos com `labelSmall` 11sp → falha AA 1.4.3 e viola a regra própria do DS §2.1 ("faint ≥3:1 só em ≥18sp bold") |
| 5 | Acessibilidade | 10% | 7.0 | Alvos 48dp reais (`OCSize.touch/chipMinHeight/sendButton = 48`, `Tokens.kt:40-49`; `ComposerBar.kt:146`); `liveRegion=Polite` no snackbar (`OcSnackbar.kt:33`); `stateDescription` nos steps (`SetupScreen.kt:43`); haptics; reduce-motion (`MainActivity:117,166-167`); **MAS** textFaint AA-fail (41 usos), 6 telas sem `@Preview`, TalkBack/fontScale não apuráveis sem device |
| 6 | Estados/feedback | 10% | 7.5 | `SkeletonList/Bar` usados em Home ×3, Files ×3, Panel ×2 (não mortos ✅); `ErrorState` Setup:264; `OfflineBanner` ×4 (host, chat, login, setup); `EmptyState` ×4; `ConfirmDialog` em logout/delete; **MAS** zero estado de erro com retry em Home e abas do painel (doc §4 promete) |
| 7 | Motion/microinterações | 5% | 8.0 | `OCMotion` 150/250/350 com `emphasized` (Tokens.kt:63-69); `AnimatedContent` fade+slide 8dp com `snap()` sob reduce-motion (`MainActivity:163-177`); `messageEnter`; não verificado visualmente (sem emulador) |
| 8 | Responsividade/tamanho/orientação/teclado | 5% | 6.5 | `OCWindow` (600/840dp) usado **só** na Welcome (`WelcomeScreen.kt:67`); nenhuma adaptação medium/expanded nas outras 10 telas (listas/composer esticam full-width em tablet); `imePadding` ×3 (chat:142, provider:142, login:139) mas `FeaturePanelSheet` não tem — risco de input coberto |
| 9 | Performance/fluidez | 5% | 7.0 | `collectAsStateWithLifecycle` no host; provider cacheado em VM (`AppViewModel:129`, bug #11 ✅); IO fora da main (`AppViewModel:384-388`); debounce 250ms (`FeatureChatScreen:118-125`, bug #13 ✅); diffs derivado (`AppViewModel:108`); **MAS** `Markdown.kt:186` `remember(source)` re-parseia **a cada delta** — o "re-parse throttled" do bug #14 **não existe no código** (`rg thrott` = 0) |
| 10 | Polimento nível-empresa | 10% | 7.5 | i18n 260=260 chaves idênticas pt/en com traduções reais (spot-check ok); tema XML `values`/`values-night`/`values-v31`/`values-night-v31` + splash + `<monochrome>` ✅; compile + CI verdes; 25 `@Preview`; BUGS_FOUND verificável (7/8 claims conferidos); **MAS** dívida i18n visível ao usuário, doc-código dessincronizados, 6 telas sem preview |

**Média ponderada: 7.4 / 10 → REPROVADO** para padrão de app de grande empresa na rodada 1 (anti-inflação: nenhum critério ≥ 9.0; a maior nota parte de evidência não-visual).

---

## Problemas (priorizados)

1. **MAIOR — Claim de perf falso no BUGS_FOUND #14 ("re-parse throttled").**
   `docs/design/BUGS_FOUND.md:20` afirma "Mitigado na rodada 1 (re-parse throttled)"; `Markdown.kt:186` faz `remember(source) { MarkdownParser.parse(source) }` — re-parse completo a cada delta de streaming, e `rg thrott` no código = 0 resultados. O registro de bugs é a fonte de verdade do projeto; um "corrigido" inexistente contamina a confiança em toda a documentação.
   **Correção exigida:** implementar throttle real (amostragem do texto em render no `AppViewModel`/delta pipeline, janela 100–150ms, ou parse incremental por bloco) **ou** reescrever #14 como "não mitigado — risco O(n²) em turnos longos" com plano.

2. **MAIOR — Contraste AA falho no tema escuro: `textFaint` 3.72:1 em texto 11–12sp (41 usos).**
   `Color.kt:25` (`OC.TextFaint = #6B6A75`) sobre `OC.Bg #0A0910` → ratio ≈ 3.72:1 < 4.5:1 exigido para texto normal. Usado 41× em `labelSmall`(11sp)/`labelMedium`(12sp): timestamps da lista (`HomeScreen.kt:325`), labels de settings (`SettingsScreen.kt:228`), mensagem "sem menções" (`FeatureChatScreen.kt:329`), metadados do painel etc. `codeComment` escuro (`#7C7A87` sobre `surface #18171E` ≈ 4.3:1, `Color.kt:114`) também fica ligeiramente abaixo. O próprio doc §2.1 diz que faint ≥3:1 vale só para texto ≥18sp bold — a regra está sendo violada pelo próprio sistema.
   **Correção exigida:** clarear `textFaint` do escuro para ≥4.5:1 (≈ `#8A8894`+; validar 4.5:1 sobre `surface` E `surfaceHigh`) ou migrar usos informativos (não-decorativos) para `textMuted`; subir `codeComment` ≥4.5:1; adicionar checagem de contraste à rubrica de rodada.

3. **MAIOR — Home e painel sem estado de erro com retry (contrato do DS §4 não cumprido).**
   `HomeScreen.kt` não tem nenhum tratamento de erro (rg `error|retry` = 0 fora de preview); `FeaturePanelScreen.kt` idem. Se `refreshThreads`/`refreshAsync` falha, o usuário vê skeleton→`EmptyState` "sem conversas" — mentira de UI que parece bug de dado. `02_DESIGN_SYSTEM.md` §4 promete "banner de erro de sync + retry" na Home e banner de erro no painel (o `featureMessage` cobre apenas ações de comando, não falha de carga).
   **Correção exigida:** estado `Error` (carregado/erro) nas listas da Home e nas abas Models/Threads/Files do painel com `ErrorState` + "Tentar novamente"; diferenciar "vazio real" de "falha de rede".

4. **MAIOR — i18n PT visível para usuário em locale EN, além do escopo do bug #24.**
   Registrado (#24) mas o impacto é de 1ª linha: `FeatureChatScreen.kt:292` renderiza `command.id.label` (`FeatureCommands.kt:62,66` "Compactar histórico", "Revisar alterações") nos chips do chat; `:298-299` mostra `reason` PT de `FeatureViewModel.kt:126,176,346...`; fallback do motivo da **aprovação** (tela de segurança!) em PT (`CodexClient.kt:446` "O agente precisa de permissão para continuar."); erros de setup em PT no `ErrorState` (`RootfsInstaller.kt:113`, `Downloader.kt:55`, `RuntimeManager.kt:57-122`) — #24 cobre só `features/`, não `codex/` nem `runtime/`.
   **Correção exigida:** camada UI resolve strings via `@StringRes`/chave de erro (VM nunca emite texto de UI); mapear labels/reasons/erros para recursos; ampliar #24 para `codex/` + `runtime/`; ajustar testes que assertam substring PT.

5. **MENOR — Doc drift: `AppScaffold` e `OcSwitch` não existem; nenhuma tela usa Scaffold.**
   `02_DESIGN_SYSTEM.md` §3 lista `AppScaffold` ("TODAS as telas usam; sem Box raiz manual") e `OcSwitch`; o código não tem nenhum dos dois (`rg "AppScaffold|OcSwitch"` = 0; `rg "Scaffold\("` = 0) — telas usam `AppBackground`+Box. Além disso §5.1 diz "ApprovalSheet por último, depois FeaturePanelSheet" com ordem ambígua; a real (correta) é telas → painel → aprovação → snackbar.
   **Correção exigida:** implementar os componentes ou marcar como backlog com status honesto no doc; corrigir a frase de z-order.

6. **MENOR — Literais de cor fora de `ui/theme/` violando o princípio #1 do DS.**
   `AppViewModel.kt:457,582,613,616,619,635` (`authorColor = 0xFFA78BFA` fixo), `Cards.kt:74` (`Color(0xFF14131A)/White`), `Common.kt:161` (`Color(0xFFFFFFFF)`). Constantes de preview (`*_PREVIEW_*_BG`) são aceitáveis.
   **Correção exigida:** token `OCColors.authorUser/authorAgent` (permite variar contraste por tema) e revisão dos dois pontos restantes.

7. **MENOR — 6 telas/fluxos sem `@Preview` light+dark (evidência visual incompleta).**
   Previews: Welcome ×2, Chat ×2, Home ×2, Settings ×2, Setup ×2 + componentes. Faltam: **Provider, FeaturePanel (com o sheet), Files, Changes, Login, host/overlays** (approval banner, snackbar). `00_AUDIT.md` §10 promete preview light/dark por tela.
   **Correção exigida:** adicionar os pares faltantes na rodada 2; incluir preview do host com `PendingApprovalBanner` + `OcSnackbar` visíveis.

8. **MENOR — Responsividade de verdade só na Welcome.**
   `OCWindow.compactMax/mediumMax/expandedMin` (`Tokens.kt:79-84`) é usado apenas em `WelcomeScreen.kt:67`. As outras 10 telas não têm `boxWithConstraints`/max-width: em tablet/paisagem, listas de conversas, rows de settings e o composer esticam a largura toda (linhas >720dp são ilegíveis e não-idiomáticas para M3).
   **Correção exigida:** `Modifier.widthIn(max = 720.dp)` centrado (ou coluna dupla ≥840dp na Home) nas telas de lista/chat; registrar decisão no doc §5.

9. **MENOR — `FeaturePanelSheet` sem `imePadding`: risco de input coberto pelo teclado.**
   `FeaturePanelScreen.kt:396,477` (renomear conversa) e campos de texto vivem dentro de `ModalBottomSheet` (`FeaturePanelSheet.kt:72`) sem `imePadding()`. Não verificável sem emulador (anotado como risco), mas `ModalBottomSheet` não aplica insets de IME ao conteúdo por padrão — em telas pequenas o campo pode ficar atrás do teclado.
   **Correção exigida:** aplicar `imePadding()` no conteúdo do sheet (e confirmar em device pelo mantenedor).

**Spot-checks do BUGS_FOUND (8 conferidos):** #1 `installBusy` ✅ (`AppViewModel:93-94,151-165`); #2 fechar≠negar ✅ (`Cards.kt:427` + banner `MainActivity:255`); #3 z-order ✅ (`MainActivity:261-300`); #11 provider cache ✅ (`AppViewModel:101-102,129`); #13 debounce ✅ (`FeatureChatScreen:116-125`); #17 send 48dp ✅ (`Tokens.kt:49`+`ComposerBar.kt:146`); #18/#19 BackHandler/rememberSaveable ✅ (7/~30 usos); **#14 ✗ NÃO comprovado** (problema 1).

---

## O que está bom (curto)

- **Segurança do agente redesenhada corretamente**: z-order telas→painel→aprovação→snackbar, swipe-to-dismiss deixa pendente + banner de reabertura, 3 ações explícitas ≥48dp — o fluxo mais crítico do app está sólido.
- **Fundações de sistema reais**: tokens (`OCSize/Space/Radius/Motion`), biblioteca de componentes, um único caminho de tema (`OCColors.current`), `OC.` confinado.
- **Execução disciplinada**: 260=260 chaves i18n com paridade exata, BackHandler/rememberSaveable sistemáticos, estados carregando/vazio/offline nos lugares certos, reduce-motion, compile+CI verdes.
- **Processo**: BUGS_FOUND é majoritariamente verificável no código (7/8) — raro e valioso; a única exceção é o #14 (problema 1).

## Instruções para a próxima rodada (checklist priorizado)

1. **P1 Corrigir ou reverter o claim #14** — throttle real no re-parse do markdown (ou doc honesto + plano). Sem isso, nenhuma nota de perf/polimento sobe.
2. **P1 Contraste escuro ≥4.5:1** — `textFaint` (41 usos), `codeComment`; regra mecânica: nenhum texto informativo < 4.5:1; validar com cálculo sobre `bg`, `surface`, `surfaceHigh`.
3. **P1 Estado de erro+retry na Home e nas 3 abas do painel** — distinguir vazio × falha de rede; contract do DS §4.
4. **P2 i18n total do que o usuário vê** — `command.id.label`, `reason` (chat + ApprovalSheet), erros de `runtime/`/`codex/`; ampliar BUGS #24; testes deixam de assertar PT.
5. **P2 Previews faltantes** (Provider, Panel, Files, Changes, Login, overlays do host) — pares light/dark.
6. **P3 `imePadding()` no FeaturePanelSheet** + confirmar em device.
7. **P3 `AppScaffold`/`OcSwitch`**: implementar ou reclassificar no doc; sincronizar doc §3/§5 com o código.
8. **P3 Responsividade**: max-width 720dp nas telas de lista/chat (ou coluna dupla ≥840dp na Home).
9. **P3 Tokens de autor** (`authorUser/authorAgent`) removendo os 6 literais do `AppViewModel`.
10. Rodada 2 só redá nota se os P1 estiverem fechados **com evidência** (código + cálculo de contraste + previews compilando); manter a régua anti-inflação.
