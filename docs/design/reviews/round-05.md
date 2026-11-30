# Rodada 05 — Relatório do Crítico

**Nota final:** 8.8 / 10   **Veredito:** APROVADO COM RESSALVAS (nota <9.0 bloqueia APROVAÇÃO limpa ≥9.5)
**Data:** revisão da rodada 5 (`feat/ui-ux-redesign` @ `37a4b3f`)
**Build/CI:** run **46371757710** — **success @ 37a4b3f**, verificado por mim via página HTML do Actions (`favicon-success.svg` no cabeçalho + sha `37a4b3f` no corpo; a API REST seguiu rate-limited neste sandbox). Equivalente local RE-EXECUTADO por mim, sem flags: `./gradlew lintRelease testReleaseUnitTest assembleRelease --no-daemon -q` → **exit 0**.
**Método:** greps dirigidos + leitura das regras do SemanticsA11yTest (não confiei no log do autor — RODEI os testes) + **3 PNGs abertos (VLM + medição de pixels em Python)** + auditoria de luminância nos 28 PNGs. Reprodutibilidade provada de novo: re-renderizei os 28 PNGs + rodei os testes de semântica e `git status` ficou **limpo** (byte-identical).

---

## 1. Fechamento dos problemas da rodada 4 (verificação obrigatória)

| # | Problema R4 | Severidade | Status | Evidência |
|---|---|---|---|---|
| 1 | PNGs órfãos de motion (4 frames sem gerador; KDoc quebrado) | **MAIOR** | **FECHADO ✅** | `git ls-files | grep -iE "chat_motion\|app/docs"` → **vazio** (o único match de "motion" é o `ui/theme/Motion.kt`, token file legítimo); `docs/design/screenshots/` = **28** PNGs. O KDoc (`ScreenshotsTest.kt:100-104`) foi reescrito e AGORA CODIFICA A REGRA: "NÃO existem PNGs de frames de motion neste diretório — evidência de animação só entra commitada JUNTO com o teste que a gera". Opção (b) da R4 executada com disciplina |
| 2 | `SemanticsA11yTest` — predicado de nome era statement descartado (assert "sem botões mudos" só geométrico) | MENOR | **FECHADO ✅** | `SemanticsA11yTest.kt:473-483` — o lambda agora GUARDA a contenção: `if (!named) return@any false` antes do teste de bounds. Um descendente só "nomeia" com Text/ContentDescription **não-vazio E contido**. Li o código: a regra documentada é a regra executada |
| 3 | Regra de alvo fraca (`&&` passava 200×30dp) | MENOR | **FECHADO ✅** | `SemanticsA11yTest.kt:335` → `bounds.width < minPx \|\| bounds.height < minPx`; violação em `:343` (`!zeroArea && !clippedByViewport && smallDim`). Regra Material DURA 48×48. Carve-out de recorte exige 3 sinais simultâneos (borda + <48 + dentro de scroll) — documentado como achado real (chip da row de comandos com fatia de ~4px). Ver MENOR 3 para o risco residual |
| 4 | Expansão do diff unidirecional | MENOR | **FECHADO ✅** | `Cards.kt:396` — `.clickable(role = Role.Button) { expanded = !expanded }` no MESMO alvo; texto condicional `oc_diff_collapse` ("− Recolher") ↔ `oc_diff_hidden_lines` (plural, :401-405); chevron gira via `graphicsLayer { rotationZ = chevron }` (:416, `animateFloatAsState` 0↔180f :314). Chaves pt+en (`values/:265`, `values-en/:265`). O `expanded = !expanded` também no toggle de saída de comando (:205) — padrão unificado |
| 5 | Cobertura a11y parcial (3 superfícies de 8) | MENOR | **FECHADO EM PARTE ⚠️ (residual p2)** | 9 superfícies com TARGETS+NAMES (Home 8, Settings 6, Chat 12, Provider 10, Approval 5, Changes 4, Files 6, Login 4, Welcome 1 = **56 clicáveis verificados, 0 violações** — rodado por mim, ver §3). **Residual:** Setup continua SEM `assertTouchTargets`/`assertAccessibleNames` (só `stateDescription`) — a R4 pediu os dois. Ficou como MENOR 1 |
| 6 | Tablet: 4dp de offset interno header↔card | MENOR | **FECHADO ✅** | `HomeScreen.kt:361-368` — padding horizontal `xs` extra removido no modo card. **Medido por pixel em `home_light_tablet.png`:** ícone do header x 217–293; avatar do 1º card x 219–307 → **2px ≈ 0,8dp** de diferença (era 12px/4,5dp na R4) — resíduo é anti-aliasing do blob, imperceptível |
| 7 | Jargão/affordance do painel (backlog) | MENOR | **REGISTRADO (sem regressão)** | Nada tratado nesta rodada — segue backlog §3 do DS, não bloqueia |

**Evidência de que a regra dura NÃO é teatro:** o teste endurecido encontrou **3 violações REAIS no produto**, todas corrigidas neste commit — (a) `SmallPill` (`Common.kt:225-240`): `clickable` movido para ANTES do padding — o alvo era o texto (~45×40dp no toggle do diff do Changes); (b) botão de copiar do CodeBlock (`Markdown.kt:447-449`): `size(OCSize.iconButton)` — o IconButton M3 anunciava 40×48dp; (c) `ComposerBar.kt:86-96`: campo de texto "mudo" ganhou `contentDescription` (ver MENOR 2 — a correção tem um anti-pattern).

---

## 2. Verificações mecânicas (todas re-executadas nesta revisão)

| Verificação | Resultado |
|---|---|
| `git ls-files \| grep motion` (PNGs órfãos / `app/docs`) | ✅ vazio (só `Motion.kt`, tema) |
| `ls docs/design/screenshots/ \| wc -l` | ✅ 28 |
| `lintRelease testReleaseUnitTest assembleRelease` SEM flags | ✅ exit 0 (re-executado) |
| `:app:testDebugUnitTest -Pscreenshots -Dscreenshot.capture=true` | ✅ ScreenshotsTest **28/0/0** + SemanticsA11yTest **13/0/0** (XML: `tests="13" failures="0" skipped="0"`, gerado NOVA execução minha) |
| Log A11Y publicado (minha execução) | ✅ 18 linhas `A11Y-TARGET/A11Y-LABEL` — ver abaixo |
| Regra de label real (descendentes unmerged) | ✅ `SemanticsA11yTest.kt:473-483` — guard `if (!named) return@any false` |
| Regra de alvo dura (`\|\|`) | ✅ `:335` + violação `:343` |
| Toggle do diff (`expanded = !expanded` ×2 + chevron) | ✅ `Cards.kt:396` e `:205`; chevron `:411-417` |
| `oc_diff_hidden_lines` / `oc_diff_collapse` pt+en | ✅ `values/:265/:271`, `values-en/:265/:271` |
| `check_tokens_doc.py` | ✅ OK (34 escuros, 34 claros, 50 hexes) |
| Paridade pt/en | ✅ **337 = 337**, zero órfã (+1 = `oc_diff_collapse`) |
| `OC.` fora de theme/Blob | ✅ zero |
| TODO/FIXME/STOPSHIP | ✅ zero (matches são "TODOS os" em comentários pt) |
| CI run 46371757710 | ✅ success @ 37a4b3f (via HTML; API rate-limited) |
| Reprodutibilidade dos PNGs | ✅ re-render local → `git status` limpo (byte-identical) |

**Log A11Y-TARGET / A11Y-LABEL (execução do Crítico, min 126px = 48dp × 2.625):**

```
A11Y-TARGET [Home]: 8 nós clicáveis verificados (min 126px) — OK        A11Y-LABEL [Home]: 8 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Settings]: 6 nós clicáveis verificados (min 126px) — OK    A11Y-LABEL [Settings]: 6 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Chat (seção visual)]: 12 nós clicáveis verificados — OK    A11Y-LABEL [Chat (seção visual)]: 12 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Provider (form)]: 10 nós clicáveis verificados — OK        A11Y-LABEL [Provider (form)]: 10 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [ApprovalSheet]: 5 nós clicáveis verificados — OK           A11Y-LABEL [ApprovalSheet]: 5 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Changes]: 4 nós clicáveis verificados — OK                 A11Y-LABEL [Changes]: 4 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Files]: 6 nós clicáveis verificados — OK                   A11Y-LABEL [Files]: 6 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Login (device-code)]: 4 nós clicáveis verificados — OK     A11Y-LABEL [Login (device-code)]: 4 nós clicáveis, sem botões mudos — OK
A11Y-TARGET [Welcome (compacto)]: 1 nós clicáveis verificados — OK      A11Y-LABEL [Welcome (compacto)]: 1 nós clicáveis, sem botões mudos — OK
```

**Total: 56 nós clicáveis × 2 regras × 9 superfícies, 0 violações.** Este é o claim de a11y mais forte do projeto até agora — e não é do autor, é da minha própria execução.

---

## 3. PNGs abertos nesta revisão (3 + auditoria de luminância)

1. **`panel_models_error_dark.png`** (VLM) — `ErrorStateCompact` visível e correto: título "Falha ao carregar os modelos", mensagem "Não foi possível carregar. Verifique a conexão e tente novamente.", ícone de alerta vermelho, ação roxa "Tentar novamente", chrome pt-BR ("atualizar", "Modelo (model/list)"). Nada cortado.
2. **`approval_sheet_light.png`** (VLM) — sheet claro totalmente legível: "Execução de comando solicita aprovação" / "Execução de comando" / comando `cargo test --all` em mono sobre caixa clara / "Permitir uma vez" (roxo), "Sempre permitir nesta sessão" (âmbar), "Negar" (vermelho), "Copiar" — todos pills reais, sem texto solto, sem cortes/sobreposições.
3. **`home_light_tablet.png`** (VLM + pixel) — offset header↔avatar **medido-cerrado** (2px ≈ 0,8dp); card 719,6dp centrado; header "Conversas / 3 conversas do Codex" pt-BR.
4. **Auditoria de luminância nos 28 PNGs** — todos os `*_dark` entre mean 14–35 **exceto** `panel_models_error_dark` (253,8) e `panel_tabs_dark` (243,2). **Não é bug**: `FeaturePanelScreen.kt:108-110` força `OCLightColors` — regra de design "o sheet é SEMPRE claro" (documentada no código desde a R3). O `dark` no nome refere-se ao tema do APP de contexto. Ver MENOR 4 (nomenclatura).

---

## 4. Notas por critério (com teto explícito onde aplicável)

| # | Critério | Peso | R3 | R4 | R5 | Evidência R5 + teto |
|---|---|---|---|---|---|---|
| 1 | Hierarquia visual/layout | 15% | 8.5 | 8.5 | **8.5** | Offset do tablet fechado com pixel (0,8dp residual); nenhum defeito NOVO nos 3 PNGs; 2 claims de truncamento do VLM refutados (§5). Mantém 8.5: o "ritmo vertical irregular no setup/painel" anotado na R3 segue sem re-verificação |
| 2 | Consistência/Design System | 15% | 8.5 | 9.0 | **9.0** | Script de tokens OK; paridade 337=337; zero `OC.`/TODO; padrão `expanded = !expanded` unificado nos 2 toggles. O drift do ITERATION_LOG (MENOR 4) impede 9.5 |
| 3 | Usabilidade/fluxos | 15% | 9.0 | 9.0 | **9.0** | Toggle bidirecional fecha a última queixa de affordance do diff. **TETO 9.0 (anti-inflação): fluxo real/IME/TalkBack não apuráveis sem device** |
| 4 | Tipografia/cor/contraste | 10% | 9.5 | 9.5 | **9.5** | Zero mudança de tokens; sheet claro VLM-legível ("todos legíveis, nada cortado"); texto novo ("− Recolher") = `c.purple` sobre sheet claro (par roxo/claro ≥5:1 medido na R3) |
| 5 | Acessibilidade | 10% | 9.0 | 9.0 | **9.0** | **A rodada mais forte em a11y**: 2 bugs de fidelidade corrigidos (regra real de label, `\|\|` de 48dp), cobertura 3→9 superfícies, 56 clicáveis × 2 regras = 0 violações — e a regra dura encontrou 3 violações REAIS que foram corrigidas (SmallPill, IconButton, ComposerBar). **TETO 9.0 mantido (parcial ≤9.0): TalkBack/IME reais não apuráveis sem device**; e os MENORES 1–3 mostram que a rede ainda tem furos |
| 6 | Estados/feedback | 10% | 9.0 | 9.0 | **9.0** | `panel_models_error_dark` agora VERIFICADO visualmente (não só existente): ErrorStateCompact com retry em pt; approval light em paridade. Empty/search da Home segue code-only |
| 7 | Motion/microinterações | 5% | 8.0 | 7.5 | **8.0** | **Disciplina restaurada**: órfãos deletados + regra codificada no KDoc (`ScreenshotsTest.kt:100-104`); chevron do diff é micro-interação real (`animateFloatAsState` 0↔180, rotação reativa a `expanded`). **TETO 8.5: fluidez/jank só em device** |
| 8 | Responsividade | 5% | 7.5 | 8.5 | **8.5** | Último resíduo do tablet (4dp) medido-cerrado em 0,8dp. Coluna dupla ≥840dp segue backlog documentado — não justifica 9.0 |
| 9 | Performance/fluidez | 5% | 8.5 | 8.5 | **8.5** | Sem trabalho novo; build verde; `FadeEdge`/`animateFloatAsState` baratos. **TETO 8.5 (sem jank/cold start real) — mantido honestamente** |
| 10 | Polimento nível-empresa | 10% | 8.5 | 8.5 | **8.5** | **A dívida da R4 está paga** (órfãos, KDoc quebrado, bugs de fidelidade). Craft continua: comentários R5 ensinam o porquê (clickable-antes-do-padding, size do IconButton). Impede 9.0: drift no ITERATION_LOG (MENOR 4), Setup sem cobertura de alvos (MENOR 1), anti-pattern de CD em TextField (MENOR 2) |

**Média ponderada: 8.825 ≈ 8.8 / 10 → APROVADO COM RESSALVAS.**
Bloqueio de APROVAÇÃO limpa (≥9.5): nota <9.0 enquanto os problemas 1–4 não fecharem e a evidência de device não chegar. As notas ≥9.0 usam evidência explícita e respeitam os tetos honestos (3 e 5 ≤9.0; 7 e 9 ≤8.5 sem device).

---

## 5. Ceticismo aplicado (claims do VLM refutados antes de virar problema)

1. **"Título do card 2 truncado ('após a muda')"** — o "título" é DERIVADO do preview do thread (`FakeData.kt:35-36`, `name = null` → título derivado do conteúdo); ellipsis em 1 linha é decisão intencional de lista (padrão de thread list). A R3 já documentou a derivação de título (problema "título derivado de conteúdo" fechado). Não é defeito de layout.
2. **"Card 3 sem subtítulo quebra o ritmo"** — é o dado fake (`preview` vazio no 3º thread), não o componente. O componente renderiza o que recebe.
3. **"`panel_models_error_dark` renderiza claro = inconsistência de tema"** — verificado no código: `FeaturePanelScreen.kt:108-110` força `OCLightColors` POR DESIGN ("o sheet é SEMPRE claro"). Rebaixado de achado para observação de nomenclatura (MENOR 4).
4. Sobreviveu: nada novo de pixel nesta rodada — os achados reais vieram do TESTE endurecido (3 violações corrigidas), que é exatamente o papel que a evidência mecanizada deve ter.

---

## 6. Problemas (priorizados — correção exigida na rodada 6)

1. **MENOR — Setup continua fora da cobertura de alvos/nomes do SemanticsA11yTest.**
   `SemanticsA11yTest.kt:504-527` só roda `setupPhaseStateDescription`. Os 6 passos e os botões do Setup têm clicáveis e `heightIn(min = touch)`, mas nada mecaniza alvos ≥48dp nem nomes nessa tela — a R4 pediu explicitamente "assertTouchTargets no Setup".
   **Correção:** adicionar `renderAndCollect { SetupScreen(...) }` + `assertTouchTargets("Setup", …)` + `assertAccessibleNames("Setup", …)` (os fakes já existem). Expectativa: 0 violações.

2. **MENOR — `ComposerBar.kt:86-96`: `contentDescription` fixo em TextField é anti-pattern de a11y.**
   O TalkBack anuncia o CD estático junto do valor editável e ele não acompanha o texto digitado; a recomendação é não pendurar CD em campos de texto (o valor já é anunciado via `EditableText`; label visual > CD).
   **Correção (pragmática):** CD **condicional** ao valor vazio (`if (value.isEmpty())`) ou label acima do campo; documentar o trade-off no comentário. Não reabrir violação do teste ao mudar (o campo não é clicável — não passa por `assertAccessibleNames`).

3. **MENOR — Carve-out `clippedByViewport` (`SemanticsA11yTest.kt:322-339`) cria zona de falso-negativo permanente.**
   Um alvo REALMENTE de 30dp encostado na borda de um scrollable passa (os 3 sinais podem ocorrer juntos por acaso). Hoje é razoável (3 sinais + caso real do chip), mas é a porta de entrada do próximo regresso.
   **Correção:** usar `touchBoundsInRoot` (inclui a área mínima de toque M3, que já cobre o chip mesmo recortado) em vez do teste geométrico de viewport, ou garantir alvo ≥48dp intrínseco nos chips (padding de toque) e DELETAR o carve-out.

4. **MENOR — Drift documental no `ITERATION_LOG.md:10`.**
   A linha da R5 diz "28 PNGs (novos: approval_sheet_light, panel_models_error_dark)" — esses dois entraram na **R4** (`b9df1b8`, confirmado por `git log`); o único PNG tocado na R5 é `home_light_tablet.png` (re-render do offset). Colunas CI/nota/relatório seguem `_pendente_`.
   **Correção:** corrigir a atribuição e preencher as colunas ao merge com este relatório (`8.8 / APROVADO COM RESSALVAS / run 46371757710 / reviews/round-05.md`).

5. **MENOR — Nomenclatura de evidência: `panel_*_dark.png` é visualmente CLARO (sheet sempre claro).**
   Meu primeiro pixel-check classificou como inconsistência — um revisor futuro vai refazer o mesmo erro. A regra existe no código e no comentário do teste, mas não no DS.
   **Correção:** documentar a regra "painel/sheet sempre claro, mesmo em dark" no §2/§3 do `02_DESIGN_SYSTEM.md` (uma linha) e, opcionalmente, renomear os 2 PNGs com sufixo que deixe explícito (`_sheet_claro`). Renomear churna histórico — se optar por não renomear, a linha no DS basta.

6. **Backlog (pré-existente, não bloqueia)** — coluna dupla ≥840dp na Home; passada de copy/affordance do painel (jargão "low/medium/high", "atualizar"/"recarregar" como texto solto); estados empty/busca da Home em PNG; re-verificar o ritmo vertical setup/painel anotado na R3 (PNG `setup_dark_font13` não existe).

---

## 7. O que está bom (curto)

- **O teste endurecido encontrou violações REAIS e o produto foi corrigido** — `SmallPill` (clickable antes do padding), botão copiar (48×48), ComposerBar (CD). É a primeira vez no projeto que a evidência mecanizada PRODUZ correção de produto em vez de só confirmar. Isso é o caminho certo.
- **A regra de evidência virou código**: "evidência de animação só entra commitada junto com o teste que a gera" está no KDoc do teste — disciplina documentada, não memorizada.
- **A regra de a11y é agora verificada por execução independente**: rodei os testes, extraí o log do XML e publiquei no §2 deste relatório — 56 clicáveis, 9 superfícies, 0 violações.
- **Toggle do diff com craft**: mesmo alvo para expandir/recolher, texto que diz QUANTAS linhas faltam ↔ "− Recolher", chevron que gira com `animateFloatAsState`, `Role.Button`, alvo ≥48dp.
- **Reprodutibilidade segue perfeita**: 28 PNGs re-renderizados byte-identical, `git status` limpo.

## 8. Critérios objetivos de APROVAÇÃO (≥9.5) — o que é atingível SEM device vs. o que EXIGE o mantenedor

**Atingível sem device (pode levar de 8.8 a ~9.2–9.3, teto dos critérios 3/5/7/9):**
1. Fechar MENORES 1–4 (Setup na cobertura a11y; CD condicional no ComposerBar; `touchBoundsInRoot` no lugar do carve-out; corrigir ITERATION_LOG).
2. Documentar a regra do sheet-claro no DS (MENOR 5) — 1 linha.
3. Re-verificar o ritmo vertical setup/painel (R3) com PNG dedicado (ex.: `setup_dark_font13`) e fechar a anotação que arrasta o critério 1 desde a R3 → habilita 1 subir para 9.0.
4. Estados empty/busca da Home em PNG (critério 6 → 9.0 com evidência).
5. Coluna dupla ≥840dp na Home (critério 8 → 9.0 com medição).

**Exige o mantenedor (desbloqueia os tetos 3/5/7/9 → APROVAÇÃO ≥9.5 possível):**
6. **Device real**: TalkBack na Home + fluxo de aprovação (vídeo/assets); IME sobre o painel; jank no streaming (FrameTime/systrace); fontScale 2.0. Publicar números + assets.
7. CI publicando o log `A11Y-TARGET/A11Y-LABEL` como artefato (hoje só existe no XML local e no relatório do Crítico).

**Roteiro de regressão da R6** (igual à R5): build sem flag verde; paridade pt/en igual; zero `OC.`/TODO; `check_tokens_doc.py` OK; todos os PNGs byte-identical ou commitados com o diff que os justifica; qualquer token novo com contraste recalculado; log A11Y re-publicado no relatório da rodada.
