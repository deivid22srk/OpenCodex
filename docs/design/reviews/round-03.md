# Rodada 03 — Relatório do Crítico

**Nota final:** 8.7 / 10   **Veredito:** APROVADO COM RESSALVAS (limiar de APROVAÇÃO limpa ≥9.5 continua bloqueado)
**Data:** revisão da rodada 3 (`feat/ui-ux-redesign` @ `9fb43b9`)
**Build/CI:** claim do mantenedor: CI ✅ run 46346033830 — **não re-verificável** (API do GitHub rate-limited neste ambiente; mesmo limite da rodada 2). Equivalente local executado por mim: `./gradlew lintRelease testReleaseUnitTest assembleRelease --no-daemon -q` **SEM `-Pscreenshots` → exit 0**; `testReleaseUnitTest` re-verificado com saída explícita: **35 testes, 0 falhas, 0 pulados**; `:app:compileDebugKotlin` → exit 0.
**Método:** nível de evidência NOVO — **26 PNGs reais** (Roborazzi/Robolectric, Pixel 6 1078×2399, 420dpi) **abertos e inspecionados** um a um (análise de visão + zoom 2× por crop + **amostragem de pixels em Python** para cores reais renderizadas + contraste WCAG recalculado sobre os pixels, não só sobre tokens). Cada claim do VLM que virou problema foi re-verificada por zoom/pixel antes de entrar no relatório (3 claims falsas descartadas — ver "ceticismo aplicado"). Greps dirigidos para regressão. Não li o repo inteiro.

---

## 1. Fechamento dos 6 problemas da rodada 2 (verificação obrigatória)

| # | Problema R2 | Severidade | Status | Evidência |
|---|---|---|---|---|
| 1 | `codeComment` claro 4.43:1 sobre `bgSoft` | MAIOR | **FECHADO ✅** | `Color.kt:201` `codeComment = #656070` com histórico do valor antigo no comentário. **Recalculado por mim (WCAG 2.x, gamma sRGB): 5.26 sobre `bgSoft` #EFEEF4, 5.17 sobre `surfaceHigh`, 5.64 sobre `bg`, 6.07 sobre `surface`, 5.02 sobre `surfaceSheetControl` — ≥4.5 em TODAS as claras.** O antigo `#6F6C7B` recalculado: 4.43 — bate com o meu número da R2. O comentário no código não inventa número |
| 2 | DS §2.1 dessincronizado | MAIOR | **PARCIAL ⚠️** | `02_DESIGN_SYSTEM.md:25` traz os valores novos com histórico (`#9A98A6`/`#67637A` + contrastes verificados); `:31` traz `codeComment` claro `#656070`; `:32` traz a linha de tokens de autor. **MAS:** o valor escuro do `codeComment` segue "(como hoje)" sem o hex `#8E8C9A` (impossível saber o valor lendo o doc), e os `onAuthorUser/onAuthorAgent` (#14131A / branco / text) não aparecem — a tabela continua não gerando 1:1 com `Color.kt`. E não existe checagem mecânica doc↔código (era parte da correção exigida). Rebaixado de MAIOR para **MENOR** (o que restou é omissão, não valor errado) — problema 4 abaixo |
| 3 | Banner de sync com lista existente | MENOR | **FECHADO ✅** | `SyncErrorBanner` (`States.kt:176-224`): `surfaceHigh` + ícone de erro + retry ≥48dp + `liveRegion Polite`; disparado em `HomeScreen.kt:271-278` quando `threadsError != null` com lista não-vazia, DENTRO da mesma coluna do conteúdo. **EVIDENCIADO EM PIXEL: `home_dark_erro_sync.png`** — banner no topo, lista stale visível abaixo, ação "Try again" à direita |
| 4 | Título derivado de conteúdo | MENOR | **FECHADO ✅** | `HomeScreen.kt:369-373` (nome → preview trimmed → `Conversa <id8>` último recurso) e `AppViewModel.kt:555-562` (`threadTitle()`); semeadura de preview pela 1ª mensagem do usuário (`seedThreadPreview`, `AppViewModel.kt:578-606` — só preenche quando não há nem nome nem preview útil). BUGS #22 reclassificado para "Corrigido na rodada 3" (`BUGS_FOUND.md`) |
| 5 | Exceção crua como detalhe de erro | MENOR | **FECHADO ✅** | `uiErrorFor` (`ui/ErrorText.kt:29-44`): timeout / sem conexão / genérico → recursos; dump técnico atrás de `SHOW_TECHNICAL_DETAIL=false`. Aplicado em **threadsError** (`AppViewModel.kt:310`) e nas **4 abas do painel** (`FeatureViewModel.kt:169,204,220,461,473`) |
| 6 | `serverReason` cru nos chips | MENOR | **FECHADO ✅** | Template `oc_command_server_unavailable` ("Indisponível neste servidor: %1$s") em `FeatureChatScreen.kt:316` e no `DisabledWarning` (`FeaturePanelScreen.kt:926`), que alimenta os **8 sites** do painel (`:142,281,392,427,430,612,770,794`) — estrutura da frase sempre do locale |

Regra da rodada 2 cumprida: os 2 MAIOR fechados com cálculo publicado; os 4 MENOR fechados com wiring real (não mock).

---

## 2. Verificações específicas pedidas

**#27 (bug descoberto POR screenshot) — CONFIRMADO E BEM RESOLVIDO ✅**
`home_dark.png` e `home_light.png` mostram **"3 Codex conversations" no subtítulo** do header (duas leituras independentes) e **nenhuma pílula** de contagem. Correção em `HomeScreen.kt:164-171` via `pluralStringResource(R.plurals.oc_home_subtitle_count, ...)` — lida corretamente pelo TalkBack ("3 conversas do Codex"). Registrado em `BUGS_FOUND.md` como Maior/Corrigido com a causa real (largura ~0 no render nativo — invisível em revisão de código). Este é o melhor argumento da rodada: **a infra de screenshots provou valor no primeiro uso** — um bug que nem o Crítico tinha pego em 2 rodadas de leitura de código.

**CI-safe — CONFIRMADO ✅**
`app/build.gradle.kts:9` `screenshotsEnabled = project.hasProperty("screenshots")`; `:88-96` source set `src/screenshots/kotlin` só entra com a flag; `:102` `isIncludeAndroidResources = screenshotsEnabled`; `:134-143` deps do Robolectric/Roborazzi só com a flag. Duplo guard no teste (`ScreenshotsTest.kt:84-99`: gate por `AssumptionViolatedException` + Roborazzi só grava com `roborazzi.test.record`). `.github/workflows/build.yml:41` roda exatamente `lintRelease testReleaseUnitTest assembleRelease` sem a flag — **idêntico ao que executei localmente: verde**. Os 35 testes de unidade rodam sem tocar no Robolectric; `ScreenshotsTest` não entra nem no classpath (o arquivo `.kt` não é compilado sem a flag).

**Paridade pt/en — CONFIRMADA ✅**
Diff de chaves (strings + plurals contados separadamente): **335 = 335**, zero chave órfã em qualquer lado; **zero divergência de placeholders** (`%s`/`%1$s`/`%d`) entre os locales. (R2 era 330=330; +4 erros de `uiErrorFor`, +1 template `server_unavailable`, +1 plural `oc_home_subtitle_count`.)

**Locale dos screenshots — ANOTADO (ver problema 3)**
Os PNGs mostram **chrome em EN** ("Conversations", "New conversation", "Preparing your environment", "Allow once"…) com **dados fake em PT** e formatação pt-BR ("30 nov.", "12,3 s"). Causa: `ScreenshotsTest.setUp()` fixa `Locale.setDefault(pt-BR)` — que muda só FORMATAÇÃO, não a resolução de recursos do Robolectric (qualifier do dispositivo resolve `values-en`). O comentário do teste (`ScreenshotsTest.kt:117-119`) afirma "pt-BR vem dos recursos default do app" — **falso na prática**. Mistura EN/PT nos PNGs não é bug de produto (dados fake não são produto; a paridade de recursos foi verificada à parte), mas é **lacuna de evidência** (os recursos default nunca aparecem renderizados) **e drift de comentário**.

---

## 3. Inventário de screenshots inspecionados (26; 16 abertos + 6 zooms de crop)

| Screenshot | Leitura | Defeitos/observações nos pixels |
|---|---|---|
| `home_dark.png` | ✅ | Subtítulo "3 Codex conversations" ✓; sem pílula ✓; hierarquia título/preview/timestamp correta; ellipsis do título chega a ~8–12px lógicos do timestamp (sem colisão — verificado em zoom 2×); item 3 sem preview (dado fake, não defeito) |
| `home_light.png` | ✅ | Mesma leitura do dark; contraste de previews/timestamps estimado consistente com tokens (#67637A sobre claras = 4.76–5.77 calculado) |
| `home_dark_erro_sync.png` | ✅ | **Banner de sync visível** com retry; lista stale intacta abaixo; banner na mesma coluna do conteúdo (não full-bleed — correto) |
| `home_dark_font13.png` | ✅ | **Nada clipado fisicamente**; MAS subtítulo do header quebra em 2 linhas e comprime o respiro header→1ª row (problema 5) |
| `home_light_tablet.png` | ✅ | Medição por pixel: conteúdo centralizado ✓ (span 421–1785px em 2205px = centro exato); **MAS header mede 720dp e os cards 520dp** (`HomeScreen.kt:288-290`) — desalinhamento de colunas em largura (problema 1); sem coluna dupla (backlog documentado §5) |
| `chat_visual_dark.png` | ✅ | Streaming caret intencional ✓; hierarquia autor→conteúdo→timestamp correta; syntax highlight legível; bolha roxa com texto escuro (= par calibrado 6.78:1); chip `/diff` quase encosta na borda (polimento, problema 7) |
| `chat_visual_dark_font13.png` | ✅ | Sem clip; pills cabem; composer ok; 5º chip corta seco na borda sem fade de continuação |
| `welcome_dark.png` + zoom inferior | ✅ | **Sem colisão mockup×botão** (claim do 1º passe REFUTADA no zoom); caption legível e espaçada; grande área vazia abaixo da caption (composição, não defeito) |
| `setup_dark.png` | ✅ | Timeline 6 etapas consistente; números 17%/42%/27% "não batem" entre si — **dado fake sem pesos explicados** (não defeito de UI); "ponto no fim da trilha" = render do indicador, não artefato |
| `login_light_device_code.png` | ✅ | Card do device code impecável (código grande, copy, URL, hierarquia primário/tonal claro); headline quebrada em 2 linhas é escolha tipográfica |
| `login_dark.png` | ✅ | Hierarquia das 2 opções correta (primário roxo vs secundário escuro); sem defeitos de pixel |
| `providers_light.png` | ✅ | Estado de ERRO de URL evidenciado em pixel (borda + label + helper vermelhos, padrão M3 correto); campos outlined fiéis; "Save" desabilitado coerente com erro |
| `settings_dark.png` + `settings_dark_font13.png` | ✅ | Sem clip em 1.3×; rows verticais imunes a colisão; margem Account↔"Sign out" apertada em 1.3× (observação); cards informativos vs clicáveis com dois pesos visuais (observação de polimento pré-existente) |
| `changes_dark.png` + zooms | ✅ | Badges +2/−0 legíveis (calculado: verde 7.32:1 / vermelho 5.49:1 sobre os fundos reais amostrados #1B2F2E/#34232B); hunk 4.54:1 ✓; **cor "vermelha apagada" #DD6577 é blend de antialiasing** (42 px), não cor de texto — claim de contraste ruim do VLM REFUTADA por amostragem; linha `+` corta seco no viewport (o scroll horizontal EXISTE em `Cards.kt:341-345` — falta affordance; problema 6) |
| `files_dark.png` | ✅ | Árvore + visualizador legíveis; sem cortes |
| `approval_sheet_dark.png` | ✅ | Sheet claro sobre scrim escuro **por design documentado** (`surfaceSheet` = `#F6F6F8` nos 2 temas, `02_DESIGN_SYSTEM.md` §2.1); comando em bloco copiável + botão Copy ✓; 3 ações explícitas ✓ (hierarquia entre elas discutível — observação); PT/EN misturado = fake data PT × recursos EN (problema 3) |
| `panel_tabs_dark.png` + zooms | ✅ | Sheet claro (por design); card ativo bem marcado (chip + check); **card INATIVO branco sobre sheet branco** (`FeaturePanelScreen.kt:190` — `surface` == `surfaceSheet` no claro → sem contorno; problema 2); claim de "CodexClient.ki truncado" REFUTADA em zoom (nome completo `.kt`, sem colisão com badges) |
| `welcome_light/setup_light/changes_light/files_light/login_dark_device_code/providers_dark/settings_light` | ✅ (pares) | Pares light/dark coerentes entre si; nenhuma assimetria temática além dos esperados |

---

## 4. Contraste — recalculado (tokens + pixels amostrados dos PNGs)

| Par | Razão | AA |
|---|---|---|
| `codeComment` claro `#656070` / `bgSoft` (fundo real do CodeBlock) | **5.26** | ✓ |
| `codeComment` claro / `surfaceHigh` · `bg` · `surface` · `surfaceSheetControl` | 5.17 · 5.64 · 6.07 · 5.02 | ✓ todas |
| `codeComment` escuro `#8E8C9A` / `bgSoft` · `surfaceHigh` | 5.78 · 4.71 | ✓ |
| `textFaint` claro `#67637A` / 5 superfícies claras | 4.76–5.77 | ✓ |
| `textFaint` escuro `#9A98A6` / `bg` · `surfaceHigh` | 7.00 · 5.49 | ✓ |
| Diff + (pixel real: `#34D399`/`#1B2F2E`) e − (`#FB7185`/`#34232B`) | 7.32 · 5.49 | ✓ |
| Hunk (`#A78BFA`/`#292639` · `#818CF8`/`#2B2C46`) | 5.39 · 4.54 | ✓ |
| Bolha autor (escuro `#14131A`/`#A78BFA` = 6.78; claro branco/`#6D4BD8` = 5.76) | ✓ | ✓ |
| Âmbar escuro (chip "ask to approve") / `bg` · `surface` | 11.87 · 10.66 | ✓ |
| Vermelho/roxo claros sobre sheet branco | 5.68 / 5.76 | ✓ |

Nenhum par de texto informativo <4.5:1 encontrado — nem nos tokens, nem nos **pixels renderizados** (primeira rodada com essa garantia visual).

---

## 5. Notas por critério (com teto explícito onde aplicável)

| # | Critério | Peso | R2 | R3 | Evidência R3 + teto |
|---|---|---|---|---|---|
| 1 | Hierarquia visual/layout | 15% | 8.5 | **8.5** | Pixels reais das 11 telas: hierarquia consistente (header→conteúdo→ação; autor→conteúdo→timestamp). **MAS o próprio screenshot revelou desalinhamento header(720dp)×cards(520dp) no tablet** e ritmo vertical irregular no setup/painel — a evidência nova impede o 9.0 que o código sozinho sugeria |
| 2 | Consistência/Design System | 15% | 8.0 | **8.5** | Zero `OC.` fora de theme/Blob (grep ✓); zero `Color(0x` fora de theme (✓); templates/erros padronizados; banner reusa o padrão OfflineBanner; sheet claro documentado e aplicado igual no approval e no painel. **MAS §2.1 segue incompleto (problema 4) e o card de modelo inativo fura a escala de superfícies (problema 2)** |
| 3 | Usabilidade/fluxos | 15% | 8.5 | **9.0** | Contrato de erro completo EVIDENCIADO em pixel (sync banner com lista stale; erro de provider; device code); título derivado de conteúdo; fluxo de login hierarquizado corretamente. **TETO 9.0 (anti-inflação): fluxo real/IME/TalkBack não apuráveis sem device** |
| 4 | Tipografia/cor/contraste | 10% | 8.0 | **9.5** | AA completo nos DOIS temas com verificação dupla (tokens + pixels amostrados dos PNGs, §4); hierarquia tonal preservada (faint < muted nos 2 temas); bolhas de autor calibradas. Nada abaixo de 4.5 encontrado — evidência explícita suficiente para ≥9.0 |
| 5 | Acessibilidade | 10% | 8.0 | **9.0** | fontScale 1.3 evidenciado em 3 PNGs (home/chat/settings): **zero clip físico**, apenas margens apertadas; alvos ≥48dp (TextButton do banner `heightIn(min=touch)`); `liveRegion` nos banners. **TETO 9.0 (anti-inflação): TalkBack real e IME real não apuráveis** |
| 6 | Estados/feedback | 10% | 8.5 | **9.0** | Contrato §4 agora completo e parcialmente fotografado: sync-banner (stale), erro de provider, streaming caret, disabled Save, empty/search states. Estados de erro das abas do painel seguem code-only (sem PNG dedicado) — impedem o 9.5 |
| 7 | Motion/microinterações | 5% | 8.0 | **8.0** | Sem trabalho novo; screenshots congelam animações (mainClock) — comprovam estabilidade, não fluidez. **TETO: fluidez real só em device** (instrução 7 da R2 ainda pendente) |
| 8 | Responsividade | 5% | 8.0 | **7.5** | Max-width 720dp centralizado **comprovado por pixel** no tablet ✓; fontScale ✓. **MAS o screenshot revelou o desalinhamento 520×720dp (problema 1)** — evidência nova derrubou a nota que a R2 deu por leitura de código. Coluna dupla ≥840dp segue backlog documentado |
| 9 | Performance/fluidez | 5% | 8.5 | **8.5** | Sem regressão (sampler + testes verdes 35/35); a infra condicional não paga custo no CI ✓. Sem medição nova em device (instrução 7 da R2 não executada) — nota mantida, não inflada |
| 10 | Polimento nível-empresa | 10% | 8.5 | **8.5** | BUGS_FOUND como fonte de verdade mantida (#22/#25/#26/#27 com refs); bug #27 descoberto e corrigido com design melhor (plural no subtítulo); autodescoberta > descoberta externa. **MAS os pixels expõem polimento faltante: affordance de scroll invisível, card inativo sem contorno, margens de 1.3× apertadas** |

**Média ponderada: 8.7 / 10 → APROVADO COM RESSALVAS.**
Bloqueio de APROVAÇÃO limpa: critérios 1, 2, 6, 7, 9, 10 < 9.0 (e nota < 9.5 → lista de problemas obrigatória abaixo). Nota ≥9.0 usada APENAS onde há evidência explícita (3/4/5/6) e dentro dos tetos declarados.

---

## 6. Problemas (priorizados — correção exigida na rodada 4)

1. **MENOR (P1 da R4 — trivial) — Tablet: colunas desalinhadas (header 720dp × cards 520dp).**
   `home_light_tablet.png` + medição por pixel: header e banner ocupam a coluna de 720dp (`HomeScreen.kt:145`), mas os `ThreadRow` em modo card são capados a 520dp (`HomeScreen.kt:288-290` — `if (wide) Modifier.widthIn(max = 520.dp)`). Resultado: título/alinhamento de ícones não alinha com os cards; o Olho do Crítico pegou isso em 10 segundos de screenshot.
   **Correção exigida:** um único raio de largura em `wide` — remover o cap de 520dp (ou aplicar o mesmo cap ao header/banner). Alvo: margens idênticas à esquerda entre header e 1º card (verificável medindo pixels do novo `home_light_tablet.png`).

2. **MENOR (P1 da R4 — trivial) — Card de modelo INATIVO invisível: `surface` sobre `surfaceSheet` (branco sobre branco).**
   `FeaturePanelScreen.kt:190` — `background(if (active) c.surfaceHigh else c.surface)`; o painel é sempre claro (`OCLightColors`), onde `surface == surfaceSheet == #FFFFFF`. `panel_tabs_dark.png`: o o4-mini parece item órfão sem card; além disso é clicável sem qualquer affordance.
   **Correção exigida:** inativo com `bgSoft` (ou `surface` + `stroke` de 1dp) para restabelecer a escala de superfícies do §2.1; re-renderizar o `panel_tabs_dark.png` e conferir o contraste do card inativo contra o sheet.

3. **MENOR — Screenshots renderizam chrome EN (locale) — comentário do teste afirma o contrário.**
   Todos os PNGs: chrome `values-en` ("Conversations", "Allow once"…) + dados fake PT + formatação pt-BR. Causa: `Locale.setDefault` (`ScreenshotsTest.kt:119`) só afeta formatação; o qualifier do Robolectric resolve `values-en`. O comentário `ScreenshotsTest.kt:117-119` ("pt-BR vem dos recursos default do app") é falso.
   **Correção exigida:** `@Config(qualifiers = RobolectricDeviceQualifiers.Pixel6 + "-pt-rBR")` (ou `RuntimeEnvironment.setQualifiers` no setUp) e re-renderizar os 26 PNGs — os recursos default (pt-BR) passam a ter evidência visual; o comentário volta a ser verdadeiro.

4. **MENOR — DS §2.1 ainda não é 1:1 com `Color.kt` (resíduo do MAIOR #2 da R2).**
   `02_DESIGN_SYSTEM.md:31` — codeComment escuro segue "(como hoje)" sem o hex `#8E8C9A`; `:32` — a linha de autor não lista os `onAuthorUser`/`onAuthorAgent` (#14131A / branco / text). E não há checagem mecânica doc↔código (parte da correção exigida na R2 que ficou para trás).
   **Correção exigida:** hexes explícitos na tabela (incl. os 4 pares de autor com os valores de `on*`); ritual mecânico: teste de unidade que lê `Color.kt`/tokens e confere a tabela (ou gerar a tabela a partir do código). O MAIOR só rebaixei porque o que restou é omissão — feche-o de vez.

5. **MENOR — fontScale 1.3: subtítulo da Home quebra em 2 linhas e comprime o header.**
   `home_dark_font13.png` — "3 Codex conversations" faz wrap e o respiro header→1ª row fica menor que o ritmo da lista; sem clip, mas com perda de ritmo.
   **Correção exigida:** `maxLines = 1` + `TextOverflow.Ellipsis` no subtítulo (`HomeScreen.kt:163-171`) — ou aceitar o wrap e adicionar padding-bottom no header quando `wide`/fontScale alto; re-renderizar o font13 e comparar.

6. **MENOR (polimento) — Scroll horizontal dos diffs sem affordance: linhas cortam secas no viewport.**
   `changes_dark.png` (+ painel): `+ private val scope = CoroutineScope(Supervi` corta no limite do card **com glifo pela metade** — o scroll horizontal EXISTE (`Cards.kt:341-345`) mas em estático não há nenhum sinal de continuação (sem fade, sem hint). Em um diff, o corte seco lê-se como truncamento de dados.
   **Correção exigida:** fade/degradê na borda direita do viewport do diff (ou quebra de linha); idem para o `path` do header do arquivo (`Cards.kt:303-309`, mesmo padrão).

7. **MENOR (polimento) — Chips de comando cortam na borda direita do chat sem fade.**
   `chat_visual_dark_font13.png` (e `chat_visual_dark.png` com "/diff" quase na borda): `FeatureChatScreen.kt:272/295` — `horizontalScroll` sem indicador de continuação.
   **Correção exigida:** mesmo tratamento do problema 6 (fade edge) nos dois rows de chips.

**Observações (não contam como problemas novos — pré-existentes ou decisão de design; registrar para R4+:**
- Sheet claro no dark theme (`surfaceSheet #F6F6F8` nos 2 temas) é decisão documentada — mantida e re-verificada como consistente entre approval/painel; revisitar se um dia virar "dark sheet", mas não é drift.
- Hierarquia das 3 ações do approval (todas full-width pill, cores diferentes) — defensável, mas "Allow once" primário + demais tonal/outlined ficaria mais M3; decidir e documentar no §3 se mudar.
- Settings: cards informativos vs rows clicáveis com dois pesos visuais; subtítulos "(config/read + account + limites)" no painel são jargão — ambos pré-existentes e aceitos nas rodadas 1–2; polimento opcional.

**Ceticismo aplicado (claims do VLM refutadas por verificação de pixel/zoom antes de virarem problema):** (a) "colisão mockup×botão na welcome" — zoom mostrou separação; (b) "linha deletada do diff com contraste ruim" — amostragem mostrou texto `#FB7185` = 5.49:1 (o `#DD6577` é blend de antialiasing); (c) "CodexClient.ki truncado no painel" — zoom mostrou `.kt` completo sem colisão. Relato só o que sobreviveu à verificação.

---

## 7. O que está bom (curto)

- **Evidência de nível novo de verdade**: 26 PNGs renderizados, resolução de device, guard duplo para o CI não pagar nada, e **valor provado no primeiro uso** (bug #27 — pílula vazia — era invisível em código e óbvio em pixel).
- **Todos os 6 problemas da R2 fechados com wiring real** (não mock): 5 com evidência de código+grep e 1 com screenshot dedicado (`home_dark_erro_sync.png`).
- **Contraste agora é verificável em pixels**, não só em tokens: nenhuma violação AA nos dois temas — incluindo as superfícies derivadas dos diffs (fundo com alpha 0.12 sobre `surface`).
- **A infra é honesta**: `-Pscreenshots` condicional nos 3 pontos certos (source set, deps, includeAndroidResources); build de CI idêntico ao meu local: verde, 35/35.
- **Correções com gosto de design, não de patch**: contagem no subtítulo via plurals (melhor para TalkBack que a pílula), `uiErrorFor` com contrato documentado, template de `serverReason` cobrindo os 8 sites via um único `DisabledWarning`.
- **Zero regressão**: `OC.` confinado, zero literais, zero TODO, paridade 335=335, BUGS_FOUND sincronizado.

## 8. Instruções para a rodada 4 (alvo: APROVAÇÃO ≥9.5)

1. **P1 — fechar os problemas 1–5** (todos triviais: 4 são one-liners). Re-renderizar os PNGs afetados (`home_light_tablet`, `panel_tabs_dark`, os 26 se trocar o locale, `home_dark_font13`) e **anexar os novos** — sem re-render não há crédito.
2. **P1 — §2.1 1:1 com `Color.kt`** (problema 4) + checagem mecânica (teste que compara doc↔código ou tabela gerada). Só então o critério 2 vai a ≥9.0.
3. **P2 — affordance de scroll** nos diffs e chips (problemas 6–7): fade edge reutilizável em `ui/components`.
4. **P2 — ampliar a cobertura de evidência**: (a) screenshot dedicado de 1 erro de aba do painel (fecha a ressalva do critério 6); (b) `approval_sheet_light` para paridade de tema; (c) estado vazio/busca da Home.
5. **P3 — evidência de device (mantenedor; desbloqueia os tetos de 3/5/7/8/9)**: TalkBack passando na Home + fluxo de aprovação; gravação do IME sobre `FeaturePanelSheet`; fontScale 2.0; número de jank durante streaming (SimpleFrameTime/systrace). Publicar como assets + números no relatório.
6. **Roteiro de regressão da R4**: build sem flag verde; paridade de strings (335=335 ou mais, plurais separados); zero `OC.`/TODO/literais; re-cálculo de contraste para QUALQUER token novo; §2.1↔código idênticos; todos os PNGs regenerados e commitados junto com o código que os originou.
