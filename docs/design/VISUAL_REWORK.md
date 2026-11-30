# Retrabalho visual do OpenCodex (rodada 5)

> Direção vigente: `docs/design/UI_POLICY.md` — liberdade criativa, aparência
> profissional como critério de aceite. O Codex Desktop segue como **inspiração**,
> não teto. Este documento registra o que mudou, por quê, e o que ficou pendente.

## Objetivo

O dono classificou a UI como "feia e atrasada". O alvo não era copiar o Codex,
mas dar ao app **identidade própria, hierarquia clara e acabamento moderno**,
mantendo tudo acessível (AA, ≥48 dp, fontScale) e os fluxos intactos.

## O que mudou (por camada)

### 1. Tokens (`ui/theme/`)

- **Cor** (`Color.kt`): paleta refeita do zero.
  - Canvas **azul-frio** (não preto puro): `bg #0B0D11` no escuro, `#F4F6F9` no
    claro. No escuro a profundidade vem de **superfícies escalonadas + hairline**
    (`surface #141821` → `surfaceElevated #181D27` → `surfaceHigh #1E2431`); no
    claro, **cards brancos sobre canvas cinza** (a hierarquia que faltava antes).
  - **Acento único azul** (`#6BA8FF` escuro / `#2160C4` claro) + **violeta
    secundário** (`accentAlt`), usado só em gradientes de marca/hero.
  - Novos tokens **aditivos** (com default, sem quebrar telas): `surfaceElevated`,
    `surfaceSunken`, `borderSubtle`, `borderStrong`, `accentAlt`, `accentTint`,
    `successTint`/`warningTint`/`dangerTint`, família de **editor**
    (`codeBg/codeHeader/codeGutter/codeFunction/codeType/codeProperty/codeOperator`),
    `userBubbleBorder`, `shadowColor`.
  - Rampa semântica recalibrada para AA nos dois temas; realce de código com
    famílias distintas por token (keyword azul, string verde, número violeta,
    tipo âmbar, função ciano, comentário apagado).
- **Tipografia** (`Type.kt`): display 38/30 com **tracking negativo** (dá o ar
  "moderno"), headline 26/21, título 19/16/15, corpo 16/26 no chat, novo
  `OCType.overline` (caixa alta, tracking 1.0) para rótulos de seção.
- **Tokens** (`Tokens.kt`): raios `xs…overlay(28)`, `userBubble()` com cauda;
  sombra suave (`shadowBlur/shadowOffset/alpha`); `OCMotion.exit`;
  `OCWindow.formMax`; `proseMax`.

### 2. Marca e primitivas novas (`ui/components/Surfaces.kt`)

- **`BrandMark`**: squircle com gradiente acento→violeta e glifo **`>_`** (Canvas
  vetorial, nítido de 16 a 96 dp). Substitui o "rosto de blob" no chrome do app
  (headers, avatares de conversa, marca do painel). Dá **identidade própria**
  sem copiar marcas alheias.
- **`ThemeIcon`** reimplementado sobre `BrandMark`.
- **`OcCard`**: card padrão (superfície + hairline + sombra suave só no claro)
  com animação de cor no press/hover/focus.
- **`AmbientBackdrop`**: dois halos radiais suaves no hero (Welcome/Login).
- **`GradientBorderBox`**, **`ocSoftShadow`**, **`OcDivider`**.

### 3. Componentes (`ui/components/`)

- **Chat (`Cards.kt`)**:
  - Bolha do usuário com **cauda** (24/24/24/6), hairline de acento e largura
    88%; prosa do agente full-width com **overline do autor + marca 18 dp** e
    hora abaixo. Cursor de streaming virou um bloco de acento.
  - **`CommandCard`** repensada: dot de status com halo, verbo colorido,
    comando em mono com fade, chevron animado, e a **saída em poço
    (`surfaceSunken`)** com gutter `└`, preview de 6 linhas e copiar.
  - **`DiffCard`**: cabeçalho de arquivo (nome + diretório + `+N/−M` + **mini
    barras de proporção**), modo unificado/lado a lado, diff colapsável.
  - **`ApprovalSheet`**: ícone em círculo tintado, comando em bloco, botões
    com raio coerente; "negar" agora neutro com texto vermelho (menos agressivo).
- **`CodeHighlighter`**: tokenizer em duas fases (varredura léxica de
  comentários/strings que "claim" regiões + classes por regex sobre o texto
  livre), **por família de linguagem** (`//`, `#`, `--`). Sem dependência.
- **`Markdown`**: cabeçalhos com barra de acento, **listas com marcador
  alinhado** (texto pendura sob o texto, não sob o bullet), citação em faixa
  tintada, tabelas com divisórias, e **`CodeBlock` com barra de título** (3
  "luzes", linguagem, nº de linhas, copiar).
- **`ComposerBar`**: card elevado que **ganha halo de acento ao focar**; botão
  de envio virou **seta** com escala no press; stop em vermelho.
- **`OcTopBar`**: barra própria (sem M3 `TopAppBar`), fundo do canvas, hairline
  inferior opcional (`showDivider`).
- **`PrimaryButton`/`SecondaryButton`**: raio md, altura 50 dp, microinteração
  de escala no press (respeita reduce-motion); secundário com hairline.
- **`OcTextField`**: container `surfaceElevated` (campo "flutua" no claro).
- **`EmptyState`**: marca em squircle rodeada de anéis.
- **`ErrorState`/`ErrorStateCompact`/banners**: ícones em círculo tintado e
  faixas tintadas (warning/danger) em vez de cinza chapado.
- **`OcSnackbar`**: superfície elevada do tema (sem inversão dissonante).
- **`ConfirmDialog`**: ícone em círculo tintado para ações destrutivas.
- **`OcChip`/`StatusPill`**: transição animada de cor; status com fundo tintado
  e hairline na mesma cor.

### 4. Telas (`ui/screens/`)

- **Welcome**: hero com **halos ambientes**, marca grande, manchete com
  gradiente, **3 provas de valor** e um mock de conversa mais rico (célula de
  comando, composer). Wide = duas colunas.
- **Home**: header com marca + título grande, **régua de ações** (busca,
  alterações, painel em pílulas; sandbox/config em ícones), busca expansível
  com foco, **linhas/cards com avatar de marca, seta e hora**, rótulo
  "Recentes"/"Resultados da busca", skeleton e estados completos.
- **Chat**: top bar com marca e divisor; dica de composer com **teclas `/` e
  `@`**; pills de status e chips de comando reorganizados abaixo do composer.
- **Changes**: **card de sumário** (arquivos + `+N/−M` agregados) acima dos diffs.
- **Files**: árvore com indentação suave, ícone por estado, **conteúdo em card**
  com borda e cantos, `CodeBlock` com barra de título.
- **Settings**: grupos com **overline**, conta com marca em squircle, linhas em
  cards com ícone em chip tintado e chevron.
- **Provider**: switch em card; validação inline mantida.
- **Setup**: marca, **stepper** com anel de acento no passo ativo e estados
  done/active/failed por cor + ícone; progresso em pill.
- **Login**: marca em vez do mascote; card de device-code com hairline.

### 5. Recursos (`res/`)

- **Ícone adaptativo** refeito: squircle com **gradiente** (`aapt` gradient) e
  glifo `>_`; `<monochrome>` com contorno + glifo para o launcher temático.
- `colors.xml`: cores de janela alinhadas ao novo canvas (cold start sem flash).
- Strings novas (pt-BR + en): `oc_home_recent`, `oc_home_search_results`,
  `oc_welcome_value_*`, `oc_chat_hint_commands`, `oc_chat_hint_files`.

## Decisões de design

1. **Azul-frio + superfícies escalonadas** em vez de preto puro/cinza-quente:
   lê como "ferramenta séria" e evita o ar "ChatGPT genérico".
2. **Marca própria (`>_` em squircle gradiente)** no chrome: diferencia o app e
   resolve o header antes dominado por um rosto de blob.
3. **Um acento; violeta só decorativo**: cor de ação consistente em todo o app.
4. **Código e diff são cidadãos de primeira classe**: barra de título, realce
   por token, poço de saída, mini-barras de diff — é o que o produto faz.
5. **Motion com propósito e sempre desligável**: press-scale, halo de foco,
   chevrons — tudo gated por `rememberReducedMotion()`.
6. **Sem dependências novas**: realce/markdown/ilustrações continuam vetoriais e
   próprios (menos risco de CI vermelho e menos licenças a manter).

## Dependências

**Nenhuma dependência nova.** O trabalho usa apenas o que já existia
(Compose BOM 2024.10.01, material3, material-icons-extended). O realce de código
foi reimplementado internamente e as ilustrações/marca são `Canvas`/vetores.
`THIRD_PARTY_NOTICES.md` permanece inalterado (nada a registrar).

## Acessibilidade

- Todos os alvos mantidos/expostos ≥48 dp (`OcChip` 48, ações 48, FAB, etc.).
- Contraste recalibrado para AA nos dois temas (tabela §2.1 do design system).
- `contentDescription` preservado em ícones-ação; marca decorativa quando sem
  `contentDescription` (`clearAndSetSemantics`).
- `fontScale` 1.3: alturas por `heightIn`, textos com `maxLines`+ellipsis,
  listas rolam.
- Reduce-motion: todas as animações infinitas e microinterações de escala
  desligam.

## Verificação

- Sem SDK Android neste ambiente, o build não pôde ser executado localmente.
  A verificação foi estática (imports, tokens, assinaturas) + `check_tokens_doc.py`
  (tabela §2.1 1:1 com `Color.kt`). O CI (`build.yml`) é a validação final.
- Testes de screenshot/a11y (`app/src/screenshots`) mantêm as **assinaturas** que
  consomem; o visual dos PNGs muda (esperado para este retrabalho).

## Pendências / pedidos ao agente principal

- **Nada de novo é necessário no `AppViewModel`** para este retrabalho.
- Se quiserem evoluir depois: (a) agrupar mensagens por turno com cabeçalho de
  thread usando metadados já existentes (`turnSummary`); (b) um modo
  "compacto/comfortável" de densidade lendo uma preferência — exigiria estado
  novo no VM/prefs (fora do escopo desta frente).
- Regenerar os PNGs de `docs/design/screenshots` no CI (`-Pscreenshots`) para
  refletir a nova UI; os testes só rodam com a flag.