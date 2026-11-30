# Rodada 04 — Relatório do Crítico

**Nota final:** 8.8 / 10   **Veredito:** APROVADO COM RESSALVAS (limiar de APROVAÇÃO limpa ≥9.5 continua bloqueado)
**Data:** revisão da rodada 4 (`feat/ui-ux-redesign` @ `b9df1b8`)
**Build/CI:** run **46360386806** — **VERIFICADO VIA API PELA PRIMEIRA VEZ** (`api.github.com/repos/deivid22srk/OpenCodex/actions/runs/46360386806` → `status: completed, conclusion: success`, `head_sha b9df1b89…` = commit da R4, branch `feat/ui-ux-redesign`). A limitação de rate-limit das R2/R3 foi contornada com o remote correto. Equivalente local re-executado por mim: `./gradlew lintRelease testReleaseUnitTest assembleRelease --no-daemon -q` **SEM flags → exit 0**; `:app:testDebugUnitTest -Pscreenshots -Dscreenshot.capture=true` → **70 testes, 0 falhas, 0 pulados** (incl. ScreenshotsTest 28 + SemanticsA11yTest 7).
**Método:** 6 PNGs abertos (VLM + crops com zoom) — `home_dark`, `home_light_tablet`, `home_dark_font13`, `panel_tabs_dark`, `changes_dark`, `chat_visual_dark` — mais **medição de pixels em Python** (PIL/numpy) para cada claim objetiva: alinhamento de colunas do tablet, borda/fill do card inativo do painel, wrap do subtítulo em 1.3×, gradiente do fade nas bordas de diff e chips, indicador "+N linhas ocultas" com chevron. Greps dirigidos. Reprodutibilidade provada: **re-renderizei os 28 PNGs localmente e `git status` ficou limpo** (byte-identical aos commitados) — os PNGs do repo são exatamente os que o código atual produz. 4 claims do VLM foram refutadas por pixel antes de virar problema (ver §5).

---

## 1. Fechamento dos 7 problemas da rodada 3 (verificação obrigatória)

| # | Problema R3 | Severidade | Status | Evidência |
|---|---|---|---|---|
| 1 | Tablet: colunas desalinhadas (header 720dp × cards 520dp) | MENOR | **FECHADO ✅** | `HomeScreen.kt:291-297` remove o cap (`// R3 problema 1: UM só raio de largura`); **medido por pixel em `home_light_tablet.png`**: card branco (surface) ocupa **x 158–2047 = 1889px = 719,6dp**, centrado (era 421–1785 = 520dp na R3); header na MESMA coluna de 720dp (conteúdo interno 217–1956 = coluna 158–2047 + padding xl 24dp simétrico). Residual: card soma padding `xs` interno → avatar a 229px vs ícone do header a 217px (**4dp** de diferença, imperceptível — observação 6) |
| 2 | Card de modelo INATIVO invisível (`surface` sobre `surfaceSheet`) | MENOR | **FECHADO ✅** | `FeaturePanelScreen.kt:199/206` — inativo com `surfaceSheetControl` + `border(OCSize.divider, c.stroke)`. **Medido por pixel em `panel_tabs_dark.png`**: card inativo = retângulo com **borda #D9D7E2** (linhas verticais x 53–55 e 1022–1024; horizontais y 422–424 e 588–590 ≈ 1dp) e **fill #E9E9EE (98,3% da área interna)** sobre sheet branco; card ativo = borda roxa #6D4BD8 + fill #EBEAFD, **mesma geometria** (x 53–1024). Ambos os cards agora são legíveis como cards. Claim do VLM ("inativo sem borda") **refutada por pixel** |
| 3 | Screenshots com chrome EN + comentário falso | MENOR | **FECHADO ✅** | `ScreenshotsTest.kt:106` `@Config(qualifiers = "pt-rBR-" + Pixel6)` — `pt-rBR` NO INÍCIO da cadeia (o parser do Robolectric é o port do AAPT e exige a ordem Android; comentário :90-94 agora explica isso — drift de comentário corrigido). Tablet: `pt-rBR-w840dp-h1200dp-420dpi` (:387). **Evidência dupla**: VLM leu chrome pt nos PNGs ("padrão", "ativo", "recarregar", "Uso: 42% na janela de 300 min") e `SemanticsA11yTest.homeA11yLabels` assevera `"Conversas"`, `"3 conversas do Codex"`, `"Nova conversa"` sobre a MESMA árvore que gera o PNG |
| 4 | DS §2.1 não 1:1 com Color.kt (resíduo do MAIOR R2) | MENOR | **FECHADO ✅** | `02_DESIGN_SYSTEM.md:31` agora cita `#8E8C9A` explícito; `:32` lista os 4 pares de autor (`authorUser #A78BFA · authorAgent #24232C · onAuthorUser #14131A · onAuthorAgent #F4F4F5` / claros `#6D4BD8 · #EDECF3 · #FFFFFF · #18171E`). **Checagem mecânica pedida desde a R2 existe**: `scripts/check_tokens_doc.py` (lê §2.1 ↔ `Color.kt`, resolve refs `OC.*`, ignora menções "era #…") → **OK — 34 tokens escuros, 34 claros, 50 hexes distintos** (rodei: exit 0). Ritual documentado como manual (fora do CI — aceitável, o CI não lê docs) |
| 5 | fontScale 1.3: subtítulo quebra e comprime o header | MENOR | **FECHADO ✅** | `HomeScreen.kt:150-182` — opção B da R3 executada com craft: `maxLines = 2` + `lineHeight = 16.sp` (wrap deliberado, nunca espremido) + sem `heightIn` fixa. **Medido por pixel em `home_dark_font13.png`**: subtítulo em 2 linhas com espaçamento entre linhas de **55px = 16sp × 1.3 × 2.625** (exato — a linha de altura declarada é a renderizada); **gap subtítulo→1ª row preservado: 87px (1.0×) vs 84px (1.3×) = 33dp vs 32dp** — o ritmo que a R3 reclamou está restaurado |
| 6 | Diff com scroll horizontal sem affordance (corte seco) | MENOR | **FECHADO ✅** | (a) `FadeEdge.kt` novo — `drawWithContent` com gradiente da cor de fundo REAL do viewport, **reativo** (some ao rolar até a borda; conteúdo que cabe nunca recebe fade); aplicado no diff unificado (`Cards.kt:365`), path (`:332`), command/output (`:248/271`) e no painel (`FeaturePanelScreen.kt:248`). **Medido em `changes_dark.png`**: pixels claros por coluna caem 105→53→8→**0** nos últimos ~40px antes da borda do viewport (gradiente real, não corte). (b) `Cards.kt:295/304/371-399` — colapso a 14 linhas (`DIFF_COLLAPSED_LINES`) + indicador **"+4 linhas ocultas" clicável** (patch fake = 18 linhas → hidden = 4 ✓ plural "other") com **chevron**: texto roxo #A78BFA medido em y 2071–2094 e **glifo "V" do KeyboardArrowDown em x 352–370** (a primeira procura minha errou a janela — o chevron existe), alvo ≥48dp, `Role.Button` |
| 7 | Chips de comando cortam na borda sem fade | MENOR | **FECHADO ✅** | `FeatureChatScreen.kt:278/305` (pills e chips) — **medido em `chat_visual_dark.png`**: cor média do chip nas colunas finais escurece monotonicamente 36→17,5 (→bg #0A0910) nos últimos ~30px, sem pixels "cortados a seco" na borda; VLM confirmou "DEGRADÊ… sem nenhuma linha de corte". O 5º chip da font13 agora morre num degradê, não num corte |

**Regra da R3 cumprida:** todos os 7 MENOR fechados; os 4 que exigiam re-render têm os PNGs novos commitados **e re-renderizados byte-identical por mim** — não há PNG órfão no diretório `docs/design/screenshots/` (28 PNGs = 26 da R3 + `panel_models_error_dark` + `approval_sheet_light`, fechando as sugestões P2-a/b da R3).

---

## 2. NOVO — SemanticsA11yTest: evidência de a11y mecanizada (julgamento honesto)

O teste é REAL — 7 casos que renderizam Home/Settings/Chat/Setup e percorrem a árvore de semântica; eu li cada assert e ele falharia diante de violação real do que cobre:

- **`assertTouchTargets`** — coleta nós com `OnClick`, calcula `48.dp.toPx()` com a density REAL do compose rule e lista violações no log. Rodou sobre as 3 superfícies.
- **`assertAccessibleNames`** — Text/ContentDescription/onClickLabel no próprio nó, com fallback de descendente na árvore unmerged (compatível com o FAB M3, cujo Text não mergeia).
- **`setupPhaseStateDescription`** — assevera `hasStateDescription("Etapa 1 de 6")` EXATO + os 6 passos com `StateDescription`; o wiring está em `SetupScreen.kt:198-206` (`oc_setup_step_state` para cada fase, `heightIn(min=touch)`).
- **Locale como assert** — "Conversas"/"3 conversas do Codex"/"Nova conversa" amarram o locale dos PNGs à semântica (fecha a ressalva do R3-P3 por dois caminhos independentes).

**MAS dois bugs de fidelidade rebaixam o valor do arquivo** (problemas 2–3 abaixo): o assert de nomes de descendentes está **geometricamente mais fraco do que documenta**, e a regra de alvo de toque passa alvos ≥48dp em **apenas uma** dimensão. São ajustes de uma linha cada; enquanto não forem corrigidos, os claims "sem botões mudos" e "alvos ≥48dp" do cabeçalho do teste estão À FRENTE do que o código verifica.

---

## 3. Verificações mecânicas (todas re-executadas nesta revisão)

| Verificação | Resultado |
|---|---|
| `520.dp` fora de HomeScreen | ✅ sumiu (resta apenas `WelcomeScreen.kt:68` — `maxHeight < 520.dp`, contexto de composição, não largura de coluna) |
| `oc_diff_hidden_lines` plural pt+en | ✅ `values/strings.xml:269` e `values-en/strings.xml:269` com `one/many/other`; usado em `Cards.kt:387` |
| `FadeEdge.kt` existe e é usado ≥2× | ✅ 1 componente + **9 usages** (Cards ×5, FeatureChat ×2, FeaturePanel ×1, doc) — todas com cor de token (`c.bg`/`c.surface`/cardBackground), zero literal |
| Cards inativos com `stroke` | ✅ `FeaturePanelScreen.kt:206/334/688` (card, row, e card clicável §2.1) — confirmado em pixel |
| `testDebugUnitTest -Pscreenshots -Dscreenshot.capture=true` | ✅ 70/70, 0 falhas (SemanticsA11yTest 7, ScreenshotsTest 28) |
| `lintRelease testReleaseUnitTest assembleRelease` SEM flags | ✅ exit 0 (CI-safe: source set screenshots não compila sem flag) |
| `check_tokens_doc.py` | ✅ OK (34 escuros, 34 claros, 50 hexes) |
| Paridade pt/en (python) | ✅ **336 = 336**, zero órfã, zero divergência de placeholders/quantities (era 335; +1 plural) |
| `OC.` fora de theme/Blob | ✅ zero (só `Color.kt` e `Blob.kt`) |
| TODO/FIXME/STOPSHIP | ✅ zero (matches do grep eram "TODOS os" em comentários pt) |
| CI run 46360386806 | ✅ success @ b9df1b8 (via API, 1ª vez verificável) |
| Reprodutibilidade dos PNGs | ✅ re-render local → `git status` limpo (byte-identical) |

---

## 4. Notas por critério (com teto explícito onde aplicável)

| # | Critério | Peso | R3 | R4 | Evidência R4 + teto |
|---|---|---|---|---|---|
| 1 | Hierarquia visual/layout | 15% | 8.5 | **8.5** | Os 2 defeitos que a evidência da R3 revelou estão fechados **com medição** (colunas 720dp idênticas; cards do painel na escala §2.1). Nenhum defeito NOVO de hierarquia nos 6 PNGs abertos. Mantém 8.5 (não 9.0) porque o "ritmo vertical irregular no setup/painel" anotado na R3 não foi tratado nem re-verificado nesta rodada |
| 2 | Consistência/Design System | 15% | 8.5 | **9.0** | §2.1 1:1 com **checagem mecânica** (script OK, 68 tokens, 50 hexes); `FadeEdge` como componente único reutilizado 9× com cores de token; roles padronizados (`Role.Button/RadioButton/Switch` em 12 sites greppados); zero `OC.` fora de theme/Blob. Evidência explícita suficiente para ≥9.0 |
| 3 | Usabilidade/fluxos | 15% | 9.0 | **9.0** | Affordance do diff (indicador clicável + expansão) resolve a queixa "corte seco lê-se como truncamento"; erro de aba do painel ganhou PNG dedicado. **TETO 9.0 (anti-inflação): fluxo real/IME/TalkBack não apuráveis sem device**. A expansão do diff ser unidirecional é o novo MENOR 4 |
| 4 | Tipografia/cor/contraste | 10% | 9.5 | **9.5** | Nenhum token mudou; texto novo ("+N linhas ocultas") = `c.purple` sobre `c.surface` (roxo é ≥5.39:1 nas superfícies escuras, medido na R3); degradês de fade são affordance, não texto informativo. Mantém o 9.0+ que já tinha evidência dupla (tokens + pixels) |
| 5 | Acessibilidade | 10% | 9.0 | **9.0** | **Evidência NOVA**: SemanticsA11yTest 7/7 (bounds, nomes, stateDescription "Etapa N de M" wired nos 6 passos, locale amarrado por assert); roles em todos os clicáveis. **TETO 9.0 mantido (parcial ≤9.0): TalkBack real/IME real não apuráveis sem device** — e os 2 bugs de fidelidade do teste (MENOR 2–3) impedem de creditar o 9.5 mesmo sem teto |
| 6 | Estados/feedback | 10% | 9.0 | **9.0** | `panel_models_error_dark.png` fecha o PNG dedicado do erro de aba pedido na R3 (existe, commitado, regenerado byte-identical — não reaberto nesta revisão, budget de 6 PNGs); diff colapsado/expandido; approval_sheet_light para paridade de tema. Empty/search da Home segue code-only |
| 7 | Motion/microinterações | 5% | 8.0 | **7.5** | **REGRESSÃO DE DISCIPLINA**: 4 PNGs de motion (`chat_motion_cursor_{t0,t150,reduced_*}`) commitados em `app/docs/design/screenshots/` **SEM o teste que os gera** — `ScreenshotsTest.kt:102` referencia `[MotionFramesTest]` que **não existe no repo** (grep total). Evidência não-reproduzível não recebe crédito (MAIOR 1). O produto não regrediu (mainClock congela animações; FadeEdge é affordance estática) — mas evidência órfã custa nota. **TETO 8.5 permanece: fluidez/jank só em device** |
| 8 | Responsividade | 5% | 7.5 | **8.5** | O problema que a R3 encontrou (520×720) está **medido-cerrado** (719,6dp exatos, centrado); fontScale 1.3 re-verificado por pixel (2 linhas, ritmo 32dp preservado); tablet pt-rBR re-renderizado. Coluna dupla ≥840dp segue backlog documentado — não justifica 9.0 |
| 9 | Performance/fluidez | 5% | 8.5 | **8.5** | `FadeEdge` = `drawWithContent` + leitura reativa de `ScrollState` (invalidação em draw phase — barato); 70/70 verde; sem medição nova em device. **TETO 8.5 (sem jank/cold start real) — mantido honestamente** |
| 10 | Polimento nível-empresa | 10% | 8.5 | **8.5** | Craft alto: comentários do FadeEdge ensinam o padrão de uso (antes do scroll, cor do fundo local); pt-rBR com a explicação do parser AAPT; checagem mecânica de tokens. **MAS** os 4 PNGs órfãos + referência KDoc quebrada + 2 bugs de fidelidade no teste novo = dívida de polimento nova — impede 9.0 |

**Média ponderada: 8.8 / 10 → APROVADO COM RESSALVAS.**
Bloqueio de APROVAÇÃO limpa: nota < 9.5 e critérios 1, 3, 5, 6, 7, 8, 9, 10 < 9.5; nota < 9.0 → o bloqueio dura até os problemas 1–5 fecharem e/ou a evidência de device chegar. Notas ≥9.0 usadas APENAS onde há evidência explícita (2: script+grep; 3/5/6 dentro dos tetos declarados).

---

## 5. Ceticismo aplicado (claims do VLM refutadas por pixel antes de virar problema)

1. **"Card inativo do painel sem borda/contorno"** — detecção de linhas de stroke achou o retângulo completo (#D9D7E2, 1dp) com fill #E9E9EE 98,3% interno. O VLM perde bordas de 1dp em zoom baixo.
2. **"CodexClient.k cortado antes do +2 −1"** — repetição do claim que a R3 JÁ refutou em zoom (nome completo `.kt`, sem colisão); além disso o path agora tem fade intencional (`Cards.kt:332`) — se um dia transbordar, o degradê É a affordance pedida.
3. **"Diff com corte seco / borda dura"** (crop do `changes_dark`) — o perfil agregado de pixels claros por coluna (105→53→8→0) é um gradiente; o que o VLM chamou de "corte" era a BORDA DO CARD (surface→bg), não truncamento de conteúdo.
4. **"Painel termina truncado no header do 2º diff"** — é o fim do viewport de uma tela rolável (comportamento normal de screenshot estático).

Relatei só o que sobreviveu: os 2 bugs de fidelidade do SemanticsA11yTest (lidos no código, não dependem de VLM) e os PNGs órfãos de motion (grep total).

---

## 6. Problemas (priorizados — correção exigida na rodada 5)

1. **MAIOR — Evidência órfã de motion: 4 PNGs commitados sem gerador; KDoc referencia teste inexistente.**
   `app/docs/design/screenshots/chat_motion_cursor_{t0,t150,reduced_t0,reduced_t150}.png` entram no commit `b9df1b8`, mas **não existe nenhum código no repo que os produza** — `ScreenshotsTest.kt:102` referencia `[MotionFramesTest]` e esse arquivo não existe (grep total no repo). Isso viola a regra da R3 (instrução 6: "todos os PNGs regenerados e commitados **junto com o código que os originou**") e torna a evidência não-auditável: nada prova que os frames vieram de `mainClock.advanceTimeBy` nem que o reduced-motion é respeitado.
   **Correção exigida:** (a) commitar o `MotionFramesTest` real (mesmo padrão do ScreenshotsTest: `mainClock.autoAdvance=false`, frames t0/t150, variante com `LocalAccessibilityManager`/density — e gerar os PNGs EM `docs/design/screenshots/`, não em `app/docs`); **ou** (b) remover os 4 PNGs e a referência KDoc. Enquanto isso: o `app/docs/design/screenshots/` inteiro é um diretório fora do padrão do projeto (`docs/design/screenshots/` é o caminho canônico) — revisar se deve existir.

2. **MENOR (P1 da R5 — one-liner) — `SemanticsA11yTest.kt:300-309`: expressão booleana descartada torna o assert "sem botões mudos" apenas geométrico.**
   No lambda de `namedDescendant`, o predicado `Text/ContentDescription … == true || … == true` é seguido por `val ob = …` — em Kotlin isso é um **statement cujo valor é descartado** (compilador emite "expression is unused"); o lambda retorna SOMENTE o teste de contenção de bounds. Resultado: qualquer nó de semântica dentro dos bounds "nomeia" o clicável, mesmo sem Text/CD — o teste passaria para um clicável mudo que contenha um descendente com semântica vazia.
   **Correção exigida:** combinar as duas condições numa única expressão: `val named = (hasText || hasCd) && contained` e retornar `named`. Rodar o teste de novo — se algum nó cair, é violação real a corrigir no produto.

3. **MENOR (P1 da R5 — one-liner) — `SemanticsA11yTest.kt:227`: regra de alvo de toque mais fraca que a documentada.**
   `!zeroArea && bounds.height < minPx && bounds.width < minPx` só marca violação se **AMBAS** as dimensões < 48dp — um alvo 200×30dp passa, mas a "regra Material" citada no KDoc (:58-59, :193) é 48×48dp.
   **Correção exigida:** trocar `&&` por `||` (mantendo o carve-out de área zero), rodar, e corrigir no produto o que violar (as rows já usam `heightIn(min=OCSize.touch)` — expectativa: zero violações).

4. **MENOR — Expansão do diff é unidirecional (sem recolher).**
   `Cards.kt:382` — `clickable { expanded = true }`: o indicador "+N linhas ocultas" expande o diff completo, mas não há como voltar ao estado colapsado (o `remember(diff.patch)` só reseta ao trocar de patch). Em telas com vários diffs longos, a lista vira um paredão de código.
   **Correção exigida:** `expanded = !expanded` + ícone condicional `KeyboardArrowDown`/`KeyboardArrowUp` + `contentDescription` condicional (já existe o padrão em `Cards.kt:231` para o card de modelo). Re-renderizar `changes_dark` (visual não muda colapsado — opcional).

5. **MENOR — Cobertura do SemanticsA11yTest parcial: 3 superfícies de 8.**
   Home/Settings/Chat-visual têm `assertTouchTargets`+`assertAccessibleNames`; Setup só o teste de `stateDescription` (sem targets/names); Panel, Providers, Approval, Changes, Files, Login e Welcome não têm cobertura nenhuma — e são as telas com os clicáveis mais heterogêneos (radio-cards, rows de árvore, ações do sheet).
   **Correção exigida:** os conteúdos fake de todas essas telas já existem no ScreenshotsTest — extrair os asserts para uma função parametrizada e aplicá-los às 8 superfícies. Custo baixo, valor alto: fecha a lacuna antes que um regresso de a11y entre por uma tela que ninguém testa.

6. **MENOR (observação) — Tablet: 4dp de offset interno entre âncoras do header e do 1º card.**
   Header usa `padding(horizontal = xl)`; `ThreadRow` card soma `xs` extra (`HomeScreen.kt:363-364`) → ícone do header a 217px vs avatar do card a 229px (2,625×). Imperceptível (avatar 40dp vs ícone 34dp), mas se um dia o Olho pegar, a correção é usar o MESMO raio de padding interno nos dois. Não bloqueia.

7. **MENOR (observação/backlog — pré-existente, aceito desde a R1) — Jargão e affordance de texto no painel.**
   "Status (config/read + account + limites)", esforços "low/medium/high"; ações "atualizar"/"recarregar" parecem texto solto; chip "Unified/Lado a lado" alterna estado só trocando o rótulo (sem marcação de selecionado). VLM reacendeu; nada disso é regressão da R4. Registrar no backlog §3 do DS para uma passada de copy/affordance em R6+.

---

## 7. O que está bom (curto)

- **Todas as 7 pendências da R3 fechadas com evidência nova**, e o tipo de correção continua "com gosto de design": o wrap do subtítulo virou decisão tipográfica documentada (lineHeight próprio) em vez de um `maxLines=1` mecânico; o indicador de linhas ocultas diz QUANTAS faltam em vez de um fade genérico.
- **`FadeEdge.kt` é o melhor artefato da rodada**: componente único, reativo (o fade desaparece quando não há conteúdo além — conteúdo que cabe nunca recebe degradê), cor sempre de token, doc-comment que ensina o padrão de uso. 9 usages sem um literal de cor.
- **Reprodutibilidade provada pela primeira vez**: re-renderizei os 28 PNGs e o working tree ficou limpo — os PNGs commitados SÃO os que o código produz. Isso transforma "screenshot" em artefato auditável.
- **SemanticsA11yTest é o caminho certo** para a5: o que era leitura de código ("alvos ≥48dp", "etapa N de M") virou assert sobre a árvore de semântica, com falha listando os nós violadores. Os 2 bugs são de calibração, não de conceito.
- **`check_tokens_doc.py`** fecha um MAIOR arrastado desde a R2 com verificação mecânica real (resolve refs `OC.*`, ignora menções históricas, exige os hexes na LINHA do token).
- **CI verificável pela API** (R2/R3 não conseguiram): run success no commit exato da rodada — a cadeia de evidência externa finalmente fecha.

## 8. Instruções para a rodada 5 (alvo: APROVAÇÃO ≥9.5)

1. **P1 — fechar os problemas 1–5** (1 é o único MAIOR; 2–4 são one-liners). Para o MAIOR: commitar o `MotionFramesTest` que gera os 4 frames em `docs/design/screenshots/` (ou deletar os PNGs órfãos) — sem isso, o critério 7 fica rebaixado e a disciplina de evidência fica manchada.
2. **P1 — re-rodar o SemanticsA11yTest com as regras endurecidas (2–3) e publicar o log** (`A11Y-TARGET`/`A11Y-LABEL`) no relatório — os prints são a evidência de que as regras novas passaram.
3. **P2 — cobertura a11y nas 8 superfícies** (problema 5) + `assertTouchTargets` no Setup.
4. **P2 — evidência de device (mantenedor; desbloqueia os tetos de 3/5/7/9)**: TalkBack na Home + fluxo de aprovação; IME sobre o painel; jank no streaming (systrace/FrameTime); fontScale 2.0. Publicar como assets + números.
5. **P3 — backlog visual**: coluna dupla ≥840dp na Home (documentado); passada de copy/affordance do painel (problema 7); estados empty/busca da Home em PNG.
6. **Roteiro de regressão da R5**: build sem flag verde; paridade 336=336; zero `OC.`/TODO; `check_tokens_doc.py` OK; TODOS os PNGs regenerados byte-identical ou commitados com o diff que os justifica (a regra agora vale inclusive para `app/docs/`); qualquer token novo com contraste recalculado.
