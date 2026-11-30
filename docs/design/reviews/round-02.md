# Rodada 02 — Relatório do Crítico

**Nota final:** 8.3 / 10   **Veredito:** APROVADO COM RESSALVAS
**Data:** revisão da rodada 2 (`feat/ui-ux-redesign` @ `1ed9e95`)
**Build/CI:** claim do mantenedor: CI ✅ (run 46332489143) — não re-verificável neste ambiente (`gh` indisponível); local: `:app:compileDebugKotlin :app:testDebugUnitTest` → exit 0, **35 testes, 0 falhas** (inclui `StreamSamplerTest`)
**Método/limitação honesta:** sem emulador — evidência visual continua sendo **código + @Preview**; nada renderizado em tela. Contraste recalculado em Python (fórmula WCAG 2.x, gamma sRGB), não confiado nos comentários do código. Contagens via `rg` direcionado. Os 9 problemas da rodada 1 foram fechados item a item (abaixo); 2 novos MAIOR e 4 MENOR encontrados.

---

## Fechamento dos problemas da rodada 1 (verificação obrigatória)

| # | Problema R1 | Status | Evidência |
|---|---|---|---|
| 1 | MAIOR — claim falso #14 (throttle) | **FECHADO ✅** | Arquitetura real e correta: `StreamSampler.kt` (loop puro, `delay(intervalMs)` fixo — NÃO debounce, texto continua fluindo ~8fps), `STREAM_SAMPLE_MS = 120L` (`Markdown.kt:184`), integrado **no render**: `Cards.kt:128` `rememberSampledText(message.body, message.streaming, message.id)` → parse de markdown acontece no máximo ~8×/s durante streaming (era a cada delta). Convergência exata: `Markdown.kt:210` `if (!sampling) return source` — efeito descartado da composição quando `FinishStream` publica corpo final + `streaming=false` atomicamente (`AppViewModel.kt:610-612`); UI final nunca depende do sampler. `StreamSamplerTest` (2 testes: coalescimento ≤2 amostras em 12 deltas de 10ms; convergência para texto final exato) **passando** (35/35). BUGS #14 reescrito com honestidade |
| 2 | MAIOR — contraste AA escuro | **FECHADO ✅** | `Color.kt:31` `textFaint` escuro `#9A98A6` — **recalculado**: 7.00 (bg) / 6.73 (bgSoft) / 6.28 (surface) / 5.49 (surfaceHigh), tudo ≥4.5. `Color.kt:140` `codeComment` escuro `#8E8C9A` — 6.01 / 5.78 / 5.40 / 4.71, tudo ≥4.5. Bônus além do pedido: `textFaint` claro `#67637A` (`Color.kt:171`) — 5.36 / 5.00 / 5.77 / 4.91 / 4.76 (todas as superfícies claras) — o BUGS #25 foi **auto-reportado** pela equipe e corrigido. Hierarquia preservada (faint continua abaixo de muted nos dois temas) |
| 3 | MAIOR — erro+retry Home/painel | **FECHADO ✅** | Home: `threadsError` param (`HomeScreen.kt:92`) → `ErrorState` + "Tentar novamente" (`HomeScreen.kt:229-243`), ligado a sinal real: `AppViewModel._threadsError` setado em falha com mensagem do erro (`AppViewModel.kt:298-307`), wiring `MainActivity.kt:202-203` (`onRetryThreads = { vm.refreshThreads() }`). Painel: `ErrorStateCompact` nas **4 abas** — models (`FeaturePanelScreen.kt:146-151` → `feature::refreshAsync`), threads (`:396-401`), files (`:617-623` → refaz a busca), status/limites (`:772-779`) — todos alimentados por `modelsError/threadsError/filesError/statusError` reais do `FeatureViewModel` (`:157-219,454-470`, setados em `onFailure`) |
| 4 | MAIOR — i18n profundo | **FECHADO ✅** | Camada `features` nunca emite texto de UI: `FeatureCommandId.label` = wire labels `/new`… (locale-neutro por design, `FeatureCommands.kt:8-18`); `FeatureCommandBlock` → localizado na UI (`FeatureChatScreen.kt:314-316`); `RiskWarningId` → localizado (`FeaturePanelScreen.kt:335-338`, `FeatureProtocol.kt:200-215`); motivo da aprovação com fallback localizado (`AppViewModel.kt:728` `oc_approval_reason_default`); erros de `runtime/` via `context.getString` (`RootfsInstaller.kt:113,126-171`) — zero literais PT em `features/`/`codex/`/`runtime/` (grep de acentos + termos = 0). O que sobra no `ui/` é **dado de @Preview** apenas (FilesScreen:262, HomeScreen:382-388, FeatureChat:414-415, FeaturePanel:924, Changes:91, Previews:202, Cards:553-555). Paridade **330 = 330** (328 strings + 2 plurals por locale, verificado por diff de chaves) — claim do BUGS #24 confere |
| 5 | MENOR — doc drift AppScaffold/OcSwitch/z-order | **FECHADO ✅** | `02_DESIGN_SYSTEM.md:56` AppScaffold marcado "avaliado e NÃO implementado (backlog)" — honesto; `:71` OcSwitch "descartado por não adicionar valor sobre o M3"; `:91` z-order sem ambiguidade: telas → `FeaturePanelSheet` → **`ApprovalSheet` por último** → `OcSnackbarHost` (confere com o código). **MAS novo drift em §2.1** (problema 2 abaixo) |
| 6 | MENOR — literais de cor | **FECHADO ✅** | `rg 'Color\(0x'` fora de `ui/theme/` excluindo constantes de preview = **0 resultados**. Os 6 literais da rodada 1 eliminados; tokens `authorUser/onAuthorUser/authorAgent/onAuthorAgent` em `Color.kt:71-74` com pares calibrados por tema (escuro: texto escuro sobre #A78BFA = 6.78:1 — o branco antigo dava 2.72; claro: branco sobre #6D4BD8 = 5.76:1, #6D4BD8 como texto = 5.35-5.76:1) — todos recalculados ✅ |
| 7 | MENOR — previews faltantes | **FECHADO ✅** | 37 `@Preview`; **todas as 10 telas** com par light/dark (uiMode NIGHT_YES contado por arquivo: Welcome 2, Chat 2, Home 3, Settings 2, Setup 2, Provider 2, Files 2, Changes 2, Login 4, Panel 4) + overlay de erro na Home (preview "erro + retry" dark, `HomeScreen.kt:429-437`) |
| 8 | MENOR — responsividade só na Welcome | **FECHADO ✅** | `OCWindow.contentMax = 720.dp` (`Tokens.kt:89`) aplicado em **6 telas** com `widthIn(max=...)`: Home `:142`, Changes `:59`, Files `:94`, Settings `:112`, Chat `:169`, Panel `:108` |
| 9 | MENOR — imePadding no sheet | **FECHADO ✅** | `FeaturePanelSheet.kt:152,167` (`imePadding()` nos blocos inferiores + comentário de estratégia `:67,92`); risco mantido como "confirmar em device" |

Regra da rodada 1 cumprida: os três P1 fechados **com evidência** (código + cálculo + testes). Notas sobem onde comprovado; dois MAIORs novos impedem notas ≥9.

---

| # | Critério | Peso | R1 | R2 | Evidência R2 |
|---|---|---|---|---|---|
| 1 | Hierarquia visual/layout | 15% | 8.0 | 8.5 | Max-width 720dp centralizado em 6 telas (evidência código ✅); erro/vazio/carregando com hierarquia consistente (`ErrorState`/`ErrorStateCompact`, `States.kt:44,94`); pares de superfície intocados. Ainda sem verificação visual em device |
| 2 | Consistência/Design System | 15% | 7.5 | 8.0 | **Zero** literais `Color(0x…)` fora de theme (exc. previews) ✅; tokens de autor por tema ✅; `OC.` confinado a theme+Blob (grep = só Blob) ✅; doc §3/§5 sincronizados ✅. **MAS** §2.1 dessincronizado (problema 2) e nada impede o mesmo drift recorrer — falta checagem mecânica no CI |
| 3 | Usabilidade/fluxos (NN/g) | 15% | 7.5 | 8.5 | Erro ≠ vazio em Home e 4 abas do painel, com retry ligado a sinais reais dos VMs ✅; z-order/aprovação intocados; **MAS** refresh falho com lista existente ainda silencioso (problema 3) |
| 4 | Tipografia/cor/contraste | 10% | 7.0 | 8.0 | Escuro 100% AA recalculado (faint 5.49–7.00; codeComment 4.71–6.01) ✅; claro faint 4.76–5.77 ✅; **MAS** `codeComment` claro `#6F6C7B` = 4.43:1 sobre `bgSoft` — o fundo REAL dos code blocks (`Markdown.kt:430`) e 4.36 sobre `surfaceHigh` → AA fail marginal (problema 1) |
| 5 | Acessibilidade | 10% | 7.0 | 8.0 | AA nos dois temas quase completo; bubbles de autor recalibrados (6.78/5.76:1 — era 2.72:1 no hex fixo) ✅; previews light/dark = evidência a11y visual melhor; TalkBack/fontScale/IME **ainda não apuráveis** sem device (limite permanente do ambiente) |
| 6 | Estados/feedback | 10% | 7.5 | 8.5 | Contrato DS §4 implementado na Home e nas 4 abas (código verificado ponto a ponto); preview dedicado do estado de erro (`HomeScreen.kt:429`); **MAS** sync-banner para lista não-vazia continua prometido e ausente (problema 3) |
| 7 | Motion/microinterações | 5% | 8.0 | 8.0 | Sem trabalho novo nesta rodada e sem regressão detectada (`OCMotion`/reduce-motion/`AnimatedContent` intocados). Nota mantida por falta de evidência nova, não por deficiência |
| 8 | Responsividade | 5% | 6.5 | 8.0 | `contentMax 720dp` nas 6 telas ✅ + `imePadding` no sheet ✅ — os dois pontos da rodada 1 fechados. Falta coluna dupla ≥840dp na Home (decisão registrada no doc §5) e verificação em device |
| 9 | Performance/fluidez | 5% | 7.0 | 8.5 | BUG #14 REAL agora: amostragem 120ms no render, convergência exata, **testado** (StreamSamplerTest, 35/35 local); O(n²)→O(~8·n/s) durante streaming; debounce #13 e IO #12 intocados ✅ |
| 10 | Polimento nível-empresa | 10% | 7.5 | 8.5 | i18n 330=330 com arquitetura certa (features emite IDs, UI localiza); BUGS_FOUND continua fonte de verdade confiável (#14 agora verdadeiro; #25/#26 auto-reportados); build+testes verdes; **MAS** §2.1 e o título "Conversa <id8>" (problema 4) puxam para baixo |

**Média ponderada: 8.3 / 10 → APROVADO COM RESSALVAS** (anti-inflação rodada 2 respeitada: nenhum critério ≥9.0; os 8.5 têm evidência de código, não visual).

---

## Problemas (priorizados)

1. **MAIOR — `codeComment` do tema CLARO = 4.43:1 sobre `bgSoft` (AA fail) — exatamente os mesmos números do BUG #25 que a equipe mesma classificou "Maior".**
   `Color.kt:192` (`codeComment = #6F6C7B`, comentário no código diz "Tema claro intocado"). O fundo real onde comentários renderizam é `bgSoft` (`Markdown.kt:430` — `CodeBlock.background(c.bgSoft)`): **4.43:1 < 4.5** em texto mono 12sp (§2.6). Também 4.36:1 sobre `surfaceHigh`. A rodada 2 corrigiu o escuro e o `textFaint` claro, mas deixou o mesmo bug na cor de comentário do claro — a regra mecânica da rodada 1 ("nenhum texto informativo <4.5:1") não foi aplicada até o fim.
   **Correção exigida:** escurecer `codeComment` claro para `#656070` (verificado: 5.26 sobre bgSoft, 5.17 sobre surfaceHigh, 5.64 sobre bg — passa em todas; mantém o matiz cinza-arroxeado) ou equivalente ≥4.5 sobre `bgSoft` E `surfaceHigh`; atualizar §2.1 e registrar no BUGS_FOUND.

2. **MAIOR — doc-código dessincronizado de novo: `02_DESIGN_SYSTEM.md:25` (§2.1) lista os valores ANTIGOS de contraste e omite os tokens de autor.**
   A tabela de tokens ainda mostra `textFaint` escuro `#6B6A75` (o valor que EU reprovei na rodada 1 — hoje o código usa `#9A98A6`) e `textFaint` claro `#6F6C7B` (hoje `#67637A`); `codeComment` escuro `#8E8C9A` não aparece; e os 4 tokens `authorUser/onAuthorUser/authorAgent/onAuthorAgent` (`Color.kt:71-74`) não estão na tabela. O próprio §2.1 exige 4.5:1 na coluna "Contraste mínimo" — a tabela está internamente inconsistente com os valores que lista. O doc é declarado "fonte de verdade para todas as rodadas"; drift aqui contamina a confiança de novo (mesmo tipo do problema 5 da rodada 1).
   **Correção exigida:** atualizar §2.1 com os valores reais (`#9A98A6`/`#67637A`/`#8E8C9A`, linhas de autor) + incluir checagem de sincronia doc↔`Color.kt` no ritual de rodada (ou gerar a tabela a partir do código).

3. **MENOR — Home: refresh falho com lista EXISTENTE fica silencioso (lista stale sem aviso).**
   `HomeScreen.kt:229` — `threadsError != null && threads.isEmpty()`: se o refresh falha com conversas já carregadas, nada é exibido; o §4 do DS (`02_DESIGN_SYSTEM.md:79`) promete "banner de erro de sync + retry" na Home. O caso vazio×erro foi resolvido; o caso "dados stale" não.
   **Correção exigida:** `OfflineBanner`/snackbar de sync quando `threadsError != null && threads.isNotEmpty()`, com retry.

4. **MENOR — título de conversa `Conversa <id8>` segue em produção (BUGS #22 marcado apenas "Aceitável").**
   `HomeScreen.kt:351` — `oc_thread_fallback_title, thread.id.take(8)`. Eu aponto: id técnico como título de 1ª linha não é nível-empresa; a última mensagem do usuário está disponível no item.
   **Correção exigida:** derivar título da 1ª mensagem do usuário (ou nome do diretório/workspace); fallback com id só como último recurso — e reclassificar #22.

5. **MENOR — mensagem de exceção crua como detalhe de erro na Home.**
   `AppViewModel.kt:307` — `_threadsError.value = it.message…` (ex.: "connection reset by peer") exibido como `detail` do `ErrorState`. Para o caso vazio é aceitável como detalhe técnico, mas exceções conhecidas (timeout, conexão recusada, env não pronto) merecem recurso localizado — parte já existe (`oc_error_env_not_ready` em `:298`).
   **Correção exigida:** mapear as exceções conhecidas para `@StringRes`; texto cru só para desconhecidas.

6. **MENOR — `serverReason` do app-server exibido cru nos chips desabilitados do chat.**
   `FeatureChatScreen.kt:314` — `disabledCommand.serverReason ?: <localizado>`: texto vindo do servidor (inglês, fora do controle do app) vira UI sem template. A decisão está documentada em `FeatureCommands.kt:37` ("technical detail, shown as-is"), então não é drift — mas no locale pt-BR um chip desabilitado pode exibir uma frase em inglês.
   **Correção exigida:** embrulhar em template localizado (ex.: "Indisponível neste servidor: %s") para que a estrutura da frase seja do locale; o conteúdo do servidor segue cru.

**Regressão/consistência conferidos:** TODO/FIXME = 0; `OC.` fora de theme+Blob = 0; `0xFFA78BFA` fora do tema = 0; CI claim run 46332489143 success (não re-verificável localmente); BUGS #14/#24/#25/#26 coerentes com o código (incl. paridade 330=330 conferida com plurais).

---

## O que está bom (curto)

- **#14 virou engenharia de verdade**: sampler puro testável + integração no render + convergência garantida por construção (`streaming=false` → return direto) — o padrão de "corrigido" agora significa testes.
- **Auto-honestidade da equipe**: #25 e #26 foram descobertos e registrados pela própria equipe antes da minha revisão, com cálculo de contraste correto — confiro todos os números e batem.
- **Arquitetura i18n certa**, não patch: a camada de features emite IDs (`RiskWarningId`, `FeatureCommandBlock`) e a UI resolve recursos — erro de setup, motivo de aprovação e comandos todos localizados, 330=330.
- **Contrato de erro cumprido** nas 4 abas + Home, ligado a `onFailure` real dos VMs, com variante compacta para espaço restrito.
- **Nenhuma regressão** nos acertos da rodada 1: z-order, 48dp, reduce-motion, BackHandler, paridade de tema, `OC.` confinado — tudo re-verificado por grep.

## Instruções para a rodada 3 (checklist priorizado — alvo ≥9.5)

A partir da rodada 3 a régua anti-inflação cai: critérios podem receber ≥9.0 — e para média ≥9.5 a evidência precisa mudar de patamar (código+teste **e** device). O que precisa estar COMPROVADO:

1. **P1 Problema 1** — `codeComment` claro ≥4.5:1 sobre `bgSoft` e `surfaceHigh` (sugestão verificada: `#656070` → 5.26/5.17) + cálculo publicado na tabela §2.1. *Critério 4 não sobe sem isso.*
2. **P1 Problema 2** — §2.1 100% sincronizado com `Color.kt` (valores reais + 4 tokens de autor) e processo para não recorrer (tabela gerada/checada contra o código).
3. **P2 Problema 3** — banner/snackbar de sync com retry na Home quando `threadsError != null && threads.isNotEmpty()` (fecha o contrato §4 por completo).
4. **P2 Problema 4** — títulos de conversa derivados de conteúdo; reclassificar BUGS #22.
5. **P2 Problemas 5-6** — mapeamento de exceções conhecidas para recursos; template localizado para `serverReason`.
6. **P3 Evidência em device (obrigatória para ≥9.5 nos critérios 1, 3, 5, 7, 8)** — o mantenedor roda em emulador/device e anexa ao repo: (a) screenshots light+dark das 10 telas; (b) gravação/prints do teclado sobre `FeaturePanelSheet` (confirma o imePadding); (c) TalkBack passando na Home e no fluxo de aprovação; (d) fontScale 1.3 sem corte de texto. Sem isso, esses critérios ficam limitados a 8.x por definição do método.
7. **P3 Verificação de performance em device** — medir (SimpleFrameTime/systrace) que a tela de chat mantém jank baixo durante streaming de resposta longa; publicar número. Substitui a nota "raciocínio de código" no critério 9.
8. **P3 Doc** — BUGS #22/#25/#26 atualizados com referências de código; #14 fechado com os refs de `StreamSampler.kt`/`Cards.kt:128`.
9. **Roteiro de regressão da rodada 3**: compilar+testes, zero literais de cor/UI fora de resources, paridade 330=330, contraste ≥4.5 nos dois temas em TODAS as superfícies, §2.1↔código idênticos.
