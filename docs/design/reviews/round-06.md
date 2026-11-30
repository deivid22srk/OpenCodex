# Rodada 06 — Relatório do Crítico

**Nota final:** 8.8 / 10   **Veredito:** APROVADO COM RESSALVAS (nota <9.0 bloqueia APROVAÇÃO limpa ≥9.5)
**Data:** revisão da rodada 6 (`feat/ui-ux-redesign` @ `a56dbb5`)
**Build/CI:** run **46375762348** — **success @ a56dbb5** (verificado por mim via página HTML do Actions: `favicon-success.svg` no cabeçalho + sha `a56dbb5` no título/corpo; API REST rate-limited neste sandbox, mesmo método da R5). Equivalente local RE-EXECUTADO por mim, sem flags: `./gradlew lintRelease testReleaseUnitTest assembleRelease --no-daemon -q` → **exit 0**.
**Método:** greps dirigidos + leitura da regra de alvos do `SemanticsA11yTest` + **RODEI os testes duas vezes (uma delas com o carve-out DESLIGADO — experimento adversarial, §3)** + **2 PNGs abertos (VLM + medição de pixels em Python)** + auditoria de luminância nos 28 PNGs. Reprodutibilidade provada de novo: re-renderizei os 28 PNGs + rodei os testes de semântica e `git status` ficou **limpo** (byte-identical).

---

## 1. Fechamento dos problemas da rodada 5 (verificação obrigatória)

| # | Problema R5 | Severidade | Status | Evidência |
|---|---|---|---|---|
| 1 | Setup fora da cobertura de alvos/nomes do SemanticsA11yTest | MENOR | **FECHADO ✅** | `SemanticsA11yTest.kt:393-398` — novo `setupA11y()` com `renderAndCollect { SetupScreen(progress = fakeSetupProgress, error = "…", …) }` + `assertTouchTargets("Setup", …)` + `assertAccessibleNames("Setup", …)` (o conteúdo usa o estado de ERRO — cobre os 2 clicáveis reais da tela: retry do `ErrorState` + botão de importar). Minha execução: `A11Y-TARGET [Setup]: 2 nós clicáveis verificados (min 126px) — OK` + `A11Y-LABEL [Setup]: 2 nós clicáveis, sem botões mudos — OK`. XML da MINHA run: `tests="14" failures="0"` (13 da R5 + 1) |
| 2 | `ComposerBar.kt` — CD fixo em TextField é anti-pattern de a11y | MENOR | **FECHADO ✅** | `ComposerBar.kt:93-99` — CD agora **condicional**: `if (value.isEmpty() && placeholder.isNotBlank()) Modifier.semantics { contentDescription = placeholder } else Modifier`. Com texto digitado, quem nomeia é o `EditableText` (aceito como nome acessível pela regra do teste — ver problema 3 do fechamento R4/R5 e §2). O trade-off está documentado no comentário (:87-92: "CD fixo em TextField é anti-pattern") |
| 3 | Carve-out `clippedByViewport` cria zona de falso-negativo permanente | MENOR | **FECHADO COM RESÍDUO ⚠️** | A métrica agora é **`touchBoundsInRoot`** (`:322` para o alvo, `:317` para os scrollables, `:340` na impressão de violação) — área de toque REAL, que inclui a expansão mínima de 48dp do M3, exatamente como sugeri. O carve-out **não foi deletado**: foi enstaticado em 3 sinais simultâneos (`:335`: `smallDim` **sobre touch bounds** + `touchesViewportEdge` + centro visual do nó dentro do touch bounds de um scrollable `:332-334`), documentado em :309-334. **Experimento adversarial (§3) provou que o carve-out NÃO é morto**: com ele desligado, `chatA11yTargets` falha em 1 chip real (67×126px na borda direita do LazyRow de comandos). Residual: 1 nó em 10 superfícies depende da isenção; a opção (b) da R5 (padding de toque intrínseco nos chips + DELETAR) segue como o fechamento limpo da R7 — ver problema 2 |
| 4 | Drift documental no `ITERATION_LOG.md` | MENOR | **NÃO FECHADO ❌** | `ITERATION_LOG.md:10` — a linha da R5 continua com `Nota = _pendente_`, `CI = _pendente_`, `Relatório = _pendente_` e a **atribuição errada persiste** ("28 PNGs (novos: approval_sheet_light, panel_models_error_dark)" — esses dois entraram na **R4**, confirmado por `git log`; o único PNG da R5 é `home_light_tablet`). A linha da R4 continua **desalinhada** (8 células numa tabela de 5 colunas — a edição da R6 anexou CI/relatório ao FIM da linha em vez de reconstruí-la com 6 células). O resumo da rodada afirmou "ITERATION_LOG colunas preenchidas" — **claim não cumprido**; ver problema 1 |
| 5 | Nomenclatura `panel_*_dark` (sheet visualmente claro) | MENOR | **FECHADO ✅** | `02_DESIGN_SYSTEM.md:69` — regra documentada na tabela de componentes: "**O painel renderiza SEMPRE a paleta clara** (`OCLightColors` injetado — padrão 'sheet sobre qualquer tema', como o ApprovalSheet); por isso os PNGs `panel_*_dark` mostram superfície clara — intencional, não bug". A opção "sem renomear + linha no DS" era a que a R5 autorizou |
| 6 | Backlog (pré-existente, não bloqueia) | — | **REGISTRADO** | Coluna dupla ≥840dp; passada de copy/affordance do painel ("model/list", "atualizar" como texto solto); empty/busca da Home em PNG; ritmo vertical setup/painel (R3) sem PNG dedicado. Nada tratado nesta rodada — não regressou |

**Balanço: 4/5 fechados com evidência própria; 1 não fechado (ITERATION_LOG) — e foi o único cuja correção foi AFIRMADA no resumo da rodada.** Isso vale mais que o item em si: a disciplina de "claim = diff" precisa valer também para docs.

---

## 2. Verificações mecânicas (todas re-executadas nesta revisão)

| Verificação | Resultado |
|---|---|
| `lintRelease testReleaseUnitTest assembleRelease` SEM flags | ✅ exit 0 (re-executado nesta revisão) |
| `:app:testDebugUnitTest -Pscreenshots -Dscreenshot.capture=true` | ✅ ScreenshotsTest **28/0/0** + SemanticsA11yTest **14/0/0** (`tests="14" failures="0" skipped="0"` — XML da MINHA execução) |
| Log A11Y publicado (minha execução) | ✅ 20 linhas `A11Y-TARGET/A11Y-LABEL` — 10 superfícies, ver abaixo |
| Regra de alvo = área de toque real | ✅ `SemanticsA11yTest.kt:322` (`node.touchBoundsInRoot`) — não é o bounds visual; inclui expansão mínima M3 + `heightIn` dos tokens |
| Isenção de scroll precisa (3 sinais) | ✅ `:335` `smallDim && touchesViewportEdge && insideScrollable`; centro VISUAL (`node.boundsInRoot.center`) contido no touch bounds do scrollable (`:332-334`); documentada `:309-334` e exercitada por 1 nó real (§3) |
| `EditableText` conta como nome acessível | ✅ `:476-477` (nó próprio) e `:490-491` (descendente) — `SemanticsProperties.EditableText?.isNotBlank()` |
| Setup na cobertura (alvos + nomes) | ✅ `setupA11y` `:393-398`; 2 clicáveis verificados na minha run |
| ComposerBar CD condicional | ✅ `ComposerBar.kt:94` `value.isEmpty() && placeholder.isNotBlank()` |
| `check_tokens_doc.py` | ✅ OK (34 escuros, 34 claros, 50 hexes; §2.1 1:1 com Color.kt) |
| Paridade pt/en | ✅ **333 = 333 strings** (+4 plurais em ambos = 337 recursos, igual à R5); zero órfã |
| `OC.` fora de theme/Blob | ✅ zero (`rg -l 'OC\.' --glob '!theme/**' --glob '!Blob.kt'` → vazio) |
| TODO/FIXME/STOPSHIP | ✅ zero (matches são "TODOS os" em comentários pt) |
| PNGs órfãos de motion / `app/docs` | ✅ vazio; regra "evidência de animação entra junto com o teste" intacta no KDoc (`ScreenshotsTest.kt:99-104`) |
| CI run 46375762348 | ✅ success @ a56dbb5 (via HTML; API rate-limited) |
| Reprodutibilidade dos PNGs | ✅ re-render local → `git status` limpo (byte-identical) |

**Log A11Y-TARGET / A11Y-LABEL (execução do Crítico, min 126px = 48dp × 2.625):**

```
A11Y-TARGET [Home]: 8 nós clicáveis verificados (min 126px) — OK          A11Y-LABEL [Home]: 8 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Settings]: 6 nós clicáveis verificados (min 126px) — OK      A11Y-LABEL [Settings]: 6 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Chat (seção visual)]: 12 nós clicáveis verificados — OK      A11Y-LABEL [Chat (seção visual)]: 12 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Provider (form)]: 10 nós clicáveis verificados — OK          A11Y-LABEL [Provider (form)]: 10 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [ApprovalSheet]: 5 nós clicáveis verificados — OK             A11Y-LABEL [ApprovalSheet]: 5 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Changes]: 4 nós clicáveis verificados — OK                   A11Y-LABEL [Changes]: 4 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Files]: 6 nós clicáveis verificados — OK                     A11Y-LABEL [Files]: 6 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Login (device-code)]: 4 nós clicáveis verificados — OK       A11Y-LABEL [Login (device-code)]: 4 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Welcome (compacto)]: 1 nós clicáveis verificados — OK        A11Y-LABEL [Welcome (compacto)]: 1 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Setup]: 2 nós clicáveis verificados (min 126px) — OK         A11Y-LABEL [Setup]: 2 nós clicáveis, sem botões mudos — OK
```

**Total: 58 nós clicáveis × 2 regras × 10 superfícies, 0 violações.**

---

## 3. PNGs abertos + experimento adversarial (o novo tipo de evidência desta revisão)

1. **`home_dark.png`** (VLM + pixel) — header "Conversas / 3 conversas do Codex" pt-BR, 3 cards, FAB "+ Nova conversa". Os 5 claims do VLM foram todos **refutados** (§5) — inclusive o novo ("ícones do header deslocados"), medido por pixel: centros ícone 116,0px × título 117,5px → **−1,5px ≈ −0,57dp**, imperceptível.
2. **`panel_models_error_dark.png`** (VLM) — `ErrorStateCompact` correto: "Falha ao carregar os modelos", "Tentar novamente" roxo, ícone vermelho, chrome pt-BR; mean 253,8 = claro POR DESIGN (documentado no DS na R6). Os 4 claims do VLM são o **backlog já registrado** (jargão "model/list", "atualizar" como texto solto) ou padrão legítimo — nada novo de pixel.
3. **Auditoria de luminância nos 28 PNGs** — todos os `*_dark` entre mean 14,3–34,8 exceto os 3 sheets claros por design (`approval_sheet_dark` 188,2, `panel_models_error_dark` 253,8, `panel_tabs_dark` 243,2). Consistente com R5 e agora DOCUMENTADO no DS (problema 5 fechado).
4. **EXPERIMENTO ADVERSARIAL — carve-out de scroll NÃO é teatro:** desliguei `clippedByScroll` (1 linha) e re-rodrei o `SemanticsA11yTest`: **`chatA11yTargets` FALHOU** — nó 887, chip de comando na borda direita do `CommandChipsRow`: `OnClick 67x126px (min 126px)` — touch bounds de ~25,5dp de largura, recortado pelo viewport horizontal. Ou seja: a isenção é exercitada por EXATAMENTE 1 nó real em 10 superfícies (58 clicáveis). A regra dura de 48dp continua encontrando casos reais — e agora se sabe precisamente QUAL nó depende dela. Patch revertido; `git status` limpo (árvore restaurada byte-identical).

---

## 4. Notas por critério (com teto explícito onde aplicável)

| # | Critério | Peso | R4 | R5 | R6 | Evidência R6 + teto |
|---|---|---|---|---|---|---|
| 1 | Hierarquia visual/layout | 15% | 8.5 | 8.5 | **8.5** | Zero mudança de layout. Novo claim do VLM (ícones do header) refutado por pixel (−0,57dp). O "ritmo vertical setup/painel" da R3 segue sem re-verificação com PNG dedicado — pendência que segura 9.0 |
| 2 | Consistência/Design System | 15% | 9.0 | 9.0 | **9.0** | Script de tokens OK; paridade 333+4=337 ambos; zero `OC.`/TODO; regra do sheet-claro agora no DS. Impede 9.5: o MESMO drift do ITERATION_LOG (problema 1) que a R5 apontou e a R6 afirmou fechar — segue aberto, agora com agravante de claim falso |
| 3 | Usabilidade/fluxos | 15% | 9.0 | 9.0 | **9.0** | Sem fluxo novo. **TETO 9.0 (anti-inflação): fluxo real/IME/TalkBack não apuráveis sem device** |
| 4 | Tipografia/cor/contraste | 10% | 9.5 | 9.5 | **9.5** | Zero mudança de tokens; `check_tokens_doc.py` OK; claim de contraste do VLM ("timestamp no limite") refutado pelos tokens medidos (`textMuted` escuro `#555263` 6.26–7.57:1, documentado em Color.kt desde a R2) |
| 5 | Acessibilidade | 10% | 9.0 | 9.0 | **9.0** | A mecânica é a mais fiel do projeto: `touchBoundsInRoot` (área que o TalkBack realmente explora), Setup na cobertura (10 superfícies, 58×2 regras), `EditableText` como nome, CD condicional. Carve-out provado vivo e cirúrgico (1 nó). **TETO 9.0 mantido (parcial ≤9.0): TalkBack/IME reais não apuráveis sem device** |
| 6 | Estados/feedback | 10% | 9.0 | 9.0 | **9.0** | `panel_models_error_dark` re-verificado por VLM (estado de erro íntegro); approval em paridade. Empty/busca da Home segue code-only (backlog) |
| 7 | Motion/microinterações | 5% | 7.5 | 8.0 | **8.0** | Sem trabalho novo; regra de evidência intacta (`ScreenshotsTest.kt:99-104`); zero PNGs órfãos. **TETO 8.5: fluidez/jank só em device** — mantido em 8.0 por falta de trabalho novo |
| 8 | Responsividade | 5% | 8.5 | 8.5 | **8.5** | Zero regressão (PNG tablet byte-identical). Coluna dupla ≥840dp segue backlog |
| 9 | Performance/fluidez | 5% | 8.5 | 8.5 | **8.5** | Builds verdes nos dois modos; re-render dos 28 PNGs em ~11s. **TETO 8.5 (sem jank/cold start real)** |
| 10 | Polimento nível-empresa | 10% | 8.5 | 8.5 | **8.5** | Craft real nos comentários (ComposerBar :87-92 explica o porquê do CD condicional; SemanticsA11yTest :309-334 explica os 3 sinais da isenção). Impede 9.0: claim falso de fechamento + drift do ITERATION_LOG (problema 1) e KDoc da regra de nomes que não cita `EditableText` (problema 3) |

**Média ponderada: 8.825 ≈ 8.8 / 10 → APROVADO COM RESSALVAS.**
Bloqueio de APROVAÇÃO limpa (≥9.5): nota <9.0 enquanto o problema 1 não fechar e a evidência de device não chegar. Os tetos honestos seguem aplicados (3 e 5 ≤9.0; 7 e 9 ≤8.5 sem device).

---

## 5. Ceticismo aplicado (claims do VLM refutados antes de virar problema)

1. **"Título do card 2 truncado ('após a muda')"** — mesmo claim da R5, mesma refutação: título DERIVADO do preview (`FakeData.kt:26-44`, thread 2 com `name = null`); ellipsis de 1 linha é padrão intencional de thread list.
2. **"Card 3 sem preview quebra o ritmo"** — `FakeData.kt:39-43`: thread 3 com `preview = null` (o fake declara cobrir "nome, sem nome, sem preview"). O componente renderiza o que recebe.
3. **"Timestamp/preview no limite de contraste"** — tokens medidos desde a R2: `textMuted` escuro `#555263` = 6.26–7.57:1, `textFaint` escuro `#67637A` (documentado em Color.kt:164-171). Claim subjetivo refutado por número.
4. **"Ícones do header deslocados para cima"** (NOVO) — medição de pixel: centro do grupo de ícones y=116,0 × centro do bloco título+subtítulo y=117,5 → **−0,57dp**. Refutado (anti-aliasing).
5. **Painel: "model/list" como jargão, "atualizar" minúsculo, "redundante com Tentar novamente"** — itens do backlog de copy/affordance já registrado desde a R5 (e "atualizar" é a ação de nível de TAB, "Tentar novamente" é do ErrorState — escopos diferentes). Nada novo; não rebaixa nota.
6. Sobreviveu de verdade: **o experimento adversarial** — a única "descoberta" desta revisão foi PROVAR que a isenção de scroll é usada por 1 nó real (não teatro), o que não é defeito do produto, é a fronteira conhecida da regra.

---

## 6. Problemas (priorizados — correção exigida na rodada 7)

1. **MENOR (com agravante de integridade) — `ITERATION_LOG.md:9-10`: o fechamento AFIRMADO não aconteceu.**
   A linha da R5 segue com `Nota/CI/Relatório = _pendente_` e a atribuição errada dos PNGs novos ("approval_sheet_light, panel_models_error_dark" — entraram na R4, `b9df1b8`); a linha da R4 segue com 8 células numa tabela de 5 colunas (a edição da R6 anexou `46360386806`/`reviews/round-04.md` ao FIM da linha, mantendo-a desalinhada).
   **Correção:** (a) reconstruir a linha 4 com exatamente 5 células (Rodada/Nota/Mudanças/CI/Relatório — mover o texto duplicado para a célula de Mudanças); (b) preencher a linha 5: `**8.8 / 10 — APROVADO COM RESSALVAS**`, run `46371757710` success, `reviews/round-05.md`; (c) corrigir a atribuição: na R5 o único PNG tocado foi `home_light_tablet.png`; (d) preencher a linha 6 ao merge com ESTE relatório (`8.8 / APROVADO COM RESSALVAS / run 46375762348 / reviews/round-06.md`).
2. **MENOR — Carve-out `clippedByScroll` (`SemanticsA11yTest.kt:318-336`) sobrevive com 1 dependente real.**
   O experimento (§3) provou que o chip de comando cortado na borda direita (67×126px) é o ÚNICO nó de 58 que depende da isenção. A zona de falso-negativo agora exige 3 sinais sobre touch bounds (raro), mas a R5 já havia apontado o fechamento limpo: dar ao chip padding de toque intrínseco ≥48dp e DELETAR o carve-out.
   **Correção (R7):** garantir alvo de toque intrínseco nos chips (`CommandChipsRow`: `heightIn(min = OCSize.touch)` já existe? — medir; se o touch bounds efetivo continuar <48dp na largura por recorte, a alternativa é `contentPadding` no LazyRow + `Modifier.minimumInteractiveComponentSize()` no chip) e rodar o teste COM o carve-out desligado antes de deletá-lo. Se optar por manter a isenção, documentar o nó dependente no KDoc (como hoje) — aceito, mas é a dívida que gera a pergunta todo round.
3. **NIT — KDoc de `assertAccessibleNames` (`SemanticsA11yTest.kt:455-460`) não menciona `EditableText`.**
   O código aceita `EditableText` como nome acessível (:476-477, :490-491) — correção importante da R6 — mas o KDoc da regra ainda diz "Text, ContentDescription ou onClickLabel".
   **Correção:** 1 linha no KDoc ("ou `EditableText` não-vazio — campos de texto nomeiam-se pelo conteúdo digitado, R6").

**Pendências do mantenedor (não são problemas do código — declaradas explicitamente, conforme a regra da rubrica):** além dos 3 itens acima, RESTAM APENAS itens que exigem device/mantenedor: (a) TalkBack real em Home + fluxo de aprovação (vídeo/assets); (b) IME sobre o painel e sobre o ComposerBar (o CD condicional e o EditableText merecem verificação no TalkBack real); (c) jank no streaming (FrameTime/systrace) e fontScale 2.0; (d) CI publicando o log `A11Y-TARGET/A11Y-LABEL` como artefato; (e) backlog pré-registrado: coluna dupla ≥840dp, passada de copy/affordance do painel, empty/busca da Home em PNG, ritmo vertical setup/painel com PNG dedicado (`setup_dark_font13`).

---

## 7. O que está bom (curto)

- **`touchBoundsInRoot` é a métrica certa** — é a área que o TalkBack explora de verdade; a R6 adotou a sugestão da R5 e a documentou (3 sinais + motivo + caso real).
- **O experimento adversarial desta revisão confirma que a regra não é teatro**: com a isenção desligada, 1 nó REAL falha — o teste tem dentes.
- **Setup finalmente na cobertura** com o estado de erro renderizado (os 2 clicáveis que existem) — 10 superfícies, 58×2 regras, 0 violações na minha execução.
- **`EditableText` como nome acessível + CD condicional** — a dupla corrige o anti-pattern da R5 do jeito certo: quando vazio, o placeholder nomeia; quando preenchido, o conteúdo nomeia.
- **Regra do sheet-claro documentada no DS** — o próximo revisor não vai refazer o meu erro de pixel da R5.
- **Reprodutibilidade segue perfeita**: 28 PNGs re-renderizados byte-identical, `git status` limpo, inclusive após o experimento revertido.

## 8. Estado de aprovação (o que falta para ≥9.5)

**(a) Atingível no sandbox (leva 8.8 → ~9.1–9.2; teto dos critérios 3/5/7/9 permanece):**
1. Fechar o problema 1 (ITERATION_LOG 1:1, incluindo a reconstrução da linha 4) → habilita 2 e 10 a 9.0–9.5.
2. Fechar o problema 2 (chips com alvo intrínseco + carve-out deletado, provado pelo teste desligado) e o 3 (KDoc).
3. Re-verificar o ritmo vertical setup/painel com PNG dedicado (`setup_dark_font13`) → habilita 1 a 9.0.
4. Empty/busca da Home em PNG → habilita 6 a 9.5.
5. Coluna dupla ≥840dp na Home → habilita 8 a 9.0.

**Máximo realista no sandbox: ~9.2 — a APROVAÇÃO limpa (≥9.5) NÃO é atingível sem device** (os tetos 3/5 ≤9.0 e 7/9 ≤8.5 somam −0.30 na média mesmo com todo o resto em 9.5).

**(b) Exigente de device/mantenedor (desbloqueia os tetos → ≥9.5 possível):**
6. TalkBack real (Home + aprovação + ComposerBar com texto digitado — valida o CD condicional e o EditableText); IME sobre o painel; jank no streaming (FrameTime/systrace); fontScale 2.0 — publicar números + assets.
7. CI publicando o log `A11Y-TARGET/A11Y-LABEL` como artefato (hoje existe só no XML local e neste relatório).
8. Mesmo com device, ≥9.5 exige notas 9.5+ em ~7 critérios e 9.0+ nos demais — ou seja: além dos itens 6–7, TODOS os itens (a) precisam estar fechados e os 3 problemas desta rodada zerados. A trajetória honesta do branch é 8.8 → ~9.2–9.3 com device; 9.5 é o teto de excelência, não a meta da próxima rodada.

**Roteiro de regressão da R7** (igual à R5/R6): build sem flag verde; paridade pt/en igual; zero `OC.`/TODO; `check_tokens_doc.py` OK; todos os PNGs byte-identical ou commitados com o diff que os justifica; qualquer token novo com contraste recalculado; log A11Y re-publicado no relatório da rodada; e, novo desta rodada: **experimento do carve-out re-executado** (com ele desligado, o teste DEVE falhar em 1 chip conhecido — se passar, a regra ficou cega).
