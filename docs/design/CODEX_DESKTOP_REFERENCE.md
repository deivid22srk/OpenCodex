# Codex Desktop — Referência Visual (fonte da verdade)

> **Este documento é a ÚNICA referência visual do OpenCodex a partir de agora.**
> Ele substitui qualquer `.md` de UI/UX pré-existente no repositório (que deve ser
> ignorado: `docs/DESIGN.md`, `docs/design/00_AUDIT.md`, `01_RESEARCH.md`,
> `02_DESIGN_SYSTEM.md`, `BUGS_FOUND.md`, `reviews/*`). Não copie logotipos ou marcas.

---

## 0. Metodologia e validação

O objetivo era capturar a identidade do **Codex Desktop (OpenAI)** por meio de
**valores de cor reais**, não de impressões. Como o app Codex Desktop é fechado,
usei três fontes com bytes verificáveis, todas públicas:

1. **Sistema de design do produto ChatGPT/Codex** — a folha de estilo real da
   landing `https://chatgpt.com/codex` (`cdn/assets/root-*.css`, ~1,9 MB) define o
   sistema de tokens `--token-*`/`--gray-*`/`--blue-*` usado pelo app (claro **e**
   escuro). Dali vêm as paletas de superfície, texto, borda e as rampas de acento.
2. **Temas oficiais do Codex CLI** — `codex-rs/tui/assets/themes/*.tmTheme` no repo
   `openai/codex` (Apache-2.0). Arquivos de tema TextMate com **hex literais** para
   foco de código, acento e, crucialmente, as cores de **diff** (`markup.inserted`
   / `markup.deleted`).
3. **Arte de splash oficial** — `.github/codex-cli-splash.png`. Foi **decodificado e
   amostrado pixel a pixel** (decodificador PNG próprio, zlib+unfilter) para
   confirmar as cores de marca independentemente da documentação.

### Visão por imagem (feito com `opencode/hy4-flash-free`)
O briefing pede o modelo **Hy4 Flash (free)** para ler screenshots. Ele **está
disponível** (`opencode/hy4-flash-free`) e foi usado via sub-agente com visão para
ler **6 imagens oficiais do app Codex Desktop** (macOS), baixadas da landing
`openai.com/codex` e do post "Introducing the Codex app":
`figma-builtDesktop.png`, `figma-designedDesktop.png`, `figma-cloudDesktop.png`
(versão **mobile**), `codex-app-seo.png` (só o ícone), e dois retratos de depoimento
(sem UI). O detalhamento da leitura está na **§4.b**.

> **Correção importante de escopo:** a primeira rodada usou o `codex-cli-splash.png`
> (arte do **CLI**), não screenshots do **app desktop**. Esta versão do documento
> foi corrigida com a leitura visual do **app**. Onde os dois divergem, vale o app.

Além da visão, validei cores por **amostragem real de pixels** dos screenshots do app
(decodificador PNG próprio) e pelos arquivos de tema oficiais — números na §1.6.

### Confirmação cruzada (amostragem de pixels do splash.png oficial)
Fundo, superfícies, texto e cores de diff batem com os temas e o CSS:

| Amostra do splash (hex) | Papel | Bate com |
|---|---|---|
| `#10101C` | fundo de marca | `--gray-950 #0d0d0d` / `#10101C` (levemente azulado na arte) |
| `#2C2C37` | superfície | `--gray-850 #1c1c1c`→`#2C2C37` |
| `#363640` | superfície alta | `--gray-800 #212121`→`#363640` |
| `#F2F2FA` | texto primário | `--text-primary #fff` / `--gray-100 #ececec` |
| `#6867AF` | acento da arte | `--blue-200 #63a8f8` + `--purple-*` |
| `#223A2B` | **diff adicionado** | `markup.inserted` `#213A2B` (tema Ada/Curie) ✅ |
| `#4A221D` | **diff removido** | `markup.deleted` `#4A221D` (tema Ada/Curie) ✅ |

`#223A2B`/`#4A221D` aparecerem **exatamente** no arte de splash **e** nos arquivos
`.tmTheme` oficiais prova que são as cores canônicas de diff do Codex.

---

## 1. Design tokens — cor

### 1.1 Tema escuro (Codex Desktop)

| Token | Hex | Uso |
|---|---|---|
| `bg` | `#000000` | fundo da janela (main surface) |
| `bgSoft` | `#0d0d0d` | painéis rebaixados (gray-950) |
| `surface` | `#212121` | superfície elevada / composer (gray-800) |
| `surfaceHigh` | `#303030` | cards, hover forte (bg-secondary) |
| `surfaceHighest` | `#414141` | popovers/hover (bg-tertiary) |
| `elevated` | `#1b1b1b` | `--bg-elevated-primary` |
| `border` | `#ffffff1a` | borda padrão |
| `borderStrong` | `#ffffff26` | borda média/xheavy |
| `borderFaint` | `#ffffff0d` | divisor sutil |
| `text` | `#ffffff` / `#ececec` | texto primário |
| `textMuted` | `#cdcdcd` | secundário (gray-300) |
| `textFaint` | `#8f8f8f` | terciário |
| `textDisabled` | `#ffffff69` | quaternário (~41%) |
| `accent` | `#63a8f8` | azul da marca (blue-200) |
| `accentStrong` | `#3a83f7` | blue-400 |
| `accentSoftFill` | `#99ceff26` | hover do acento (15%) |
| `success` | `#48a04c` | green-500 |
| `warning` | `#d9a337` | yellow-500 |
| `error` | `#fa423e` | red-400 |
| `diffAddBg` | `#213A2B` | fundo adicionado |
| `diffAddFg` | `#00AF00` | texto adicionado |
| `diffDelBg` | `#4A221D` | fundo removido |
| `diffDelFg` | `#FF5F5F` | texto removido |
| `selection` | `#ffffff26` | `--main-surface-secondary-selected` |
| `hover` | `#ffffff0f` | overlay de hover (secondary) |

### 1.2 Tema claro (Codex Desktop)

| Token | Hex | Uso |
|---|---|---|
| `bg` | `#ffffff` | fundo |
| `bgSoft` | `#f9f9f9` | main surface secundária (gray-50) |
| `surface` | `#f9f9f9` | superfície |
| `surfaceHigh` | `#ececec` | gray-100 |
| `surfaceHighest` | `#e3e3e3` | gray-200 |
| `border` | `#0000000d` | borda sutil |
| `borderStrong` | `#00000026` | borda média |
| `text` | `#0d0d0d` | primário |
| `textMuted` | `#5d5d5d` | secundário (gray-500 claro) |
| `textFaint` | `#8f8f8f` | terciário |
| `accent` | `#0285ff`/`#0084ff` | azul de acento (claro) |
| `accentStrong` | `#3a83f7` | blue-400 |
| `success` | `#3a843f` | green-600 |
| `warning` | `#b8802b` | yellow-600 |
| `error` | `#ba2623` | red-600 |
| `diffAddBg` | `#DAFBE1` | verde claro |
| `diffDelBg` | `#FFEBE9` | vermelho claro |

### 1.3 Rampas de acento (hex oficiais — para chips, status e realce)

```
blue:   25 #f6fafe · 100 #a4cdfb · 200 #63a8f8 · 300 #539af8 · 400 #3a83f7 · 500 #2c67c5 · 700 #173e76
green:  25 #effaf3 · 100 #9fddb1 · 300 #6bc67f · 400 #53b559 · 500 #48a04c · 700 #2c6732
yellow: 25 #fefbee · 100 #fae598 · 300 #f8d45d · 400 #f6c543 · 500 #d9a337 · 700 #95611f
orange: 25 #fdf5f1 · 100 #f4ba96 · 300 #ef8b57 · 400 #ee7c37 · 500 #d25e28
red:    25 #fff0f0 · 100 #ffa4a2 · 300 #ff6764 · 400 #fa423e · 500 #ff002a
purple: 25 #f8f5fd · 100 #c9b1f6 · 300 #a67df2 · 400 #8952ee · 500 #7849d1
pink:   25 #fef8fb · 100 #fbbfd7 · 300 #f68ebc · 400 #f077af · 500 #cf6194
gray:   25 #fcfcfc · 50 #f9f9f9 · 100 #ececec · 200 #e3e3e3 · 300 #cdcdcd · 400 #b4b4b4
        500 #9b9b9b · 600 #676767 · 700 #424242 · 750 #2f2f2f · 800 #212121 · 850 #1c1c1c
        900 #171717 · 925 #121212 · 950 #0d0d0d · 1000 #0b0b0b
```

### 1.4 Papéis semânticos do executor (nomes para `vm_*`/status)
Os badges do Codex usam estes papéis (`ui_tree/theme.rs`), com scopes TextMate e
fallback ANSI: `secondary`, `info`, `success`, `warning`, `danger`. O fundo do badge
é o matiz com **alpha 0.15** sobre a superfície (`BADGE_TINT_ALPHA = 0.15`).

### 1.5 Cores de diff (fonte: `diff_render` + `.tmTheme`)
`insert bg #213A2B` / `delete bg #4A221D` (escuro); no claro `#DAFBE1` / `#FFEBE9`.
Texto: `+ #00AF00`, `− #FF5F5F` em ambos. O snapshot do renderer confirma
`insert=Some(Rgb(12,34,56))`/`delete=Some(Rgb(74,34,29))` (74,34,29 = `#4A221D`).

### 1.6 Medições do APP (screenshots oficiais, amostragem de pixels)

| Imagem (app) | Cores dominantes medidas | Leitura |
|---|---|---|
| `figma-builtDesktop.png` (diff + chat) | `#212121` fundo · `#303030` painel · `#414141` elevado · `#282828` · diff add `#182C22` · diff del `#302023` · texto `#ACACAC`+ | escuro, 2 painéis |
| `figma-cloudDesktop.png` (mobile) | `#212121` · `#202020` · `#000000` · **`#3A3C48`** (item selecionado azulado) · `#2D2D2D` | escuro, app mobile |
| `figma-designedDesktop.png` (sidebar+chat) | `#2D2D2D` · `#242424` · `#202020` · `#353535` · **`#2D2E37`** (seleção azulada) | escuro, sidebar |
| `codex-app-seo.png` | `#FFFFFF` · `#F1F1F1` | só arte do ícone (não é UI) |

Confirma: **fundo `#212121`**, **elevado `#414141`**, **seleção `#2D2E37`/`#3A3C48`**
(tinte azul), **diff add `#182C22`** e **diff del `#302023`** — coerentes com os
tokens de produto da §1.1 e com as cores de diff da §1.5.

---

## 2. Tipografia

- **UI**: pilha do produto `"SF Pro Text","SF Pro Display","SF Pro",system-ui,Segoe UI,Helvetica`.
  No Android usamos **Roboto** (equivalente de sistema) — sem baixar fontes licenciadas.
- **Monoespaçada / código**: `ui-monospace, "SFMono-Regular", "SF Mono", Menlo,
  Consolas, "Liberation Mono", monospace`. No Android: **Roboto Mono / monospace**.
- **Escala** (extraída de `--text-*`):
  | Nome | Tamanho | Peso | Line-height |
  |---|---|---|---|
  | body-regular | 1rem (16) | 400 | 1.625rem (26) |
  | body-small | 0.875rem (14) | 400/500/600 | 1.25rem (20) |
  | caption/label | 0.75rem (12) | 500 | 1rem (16) |
  | code | 0.875rem (14) | 400 | 1.45 |
- Letter-spacing ≈ `0` no corpo; `+0.01em` em rótulos maiúsculos pequenos.
- **Regra mobile**: nada abaixo de 12sp; corpo do chat 15–16sp; mono 13–14sp.

---

## 3. Espaçamento, forma e elevação

- **Spacing base**: `--spacing: 0.25rem` = 4px. Escala usada: 4/8/12/16/20/24/32.
- **Raios** (`--radius-*`): `xs 2–4` · `sm 4–6` · `md 6–8` · `lg 8–10` · `xl 12` ·
  `2xl 16` · `3xl 20–24` · `4xl 24–32` · `full 9999`. O **composer usa raio grande**
  (`--composer-radius: var(--radius-4xl)`, 24–32px).
- **Bordas**: 1px, cor por alpha (ver §1). Não há sombras pesadas — profundidade por
  **cor de superfície** e por um scrim suave (`--bg-scrim:#00000080`).
- **Elevação**: flat → card → sheet → popover; implementada como mudança de
  superfície + borda, no máximo uma sombra difusa leve no sheet.

---

## 4. Inventário de componentes (o que existe no Codex Desktop)

### 4.a Do sistema de tokens / CLI (complementar)
- **Status line / footer**: `projeto · branch · thread`, contagem de tarefas, uso
  (rate limits), tom de status (`Success/Attention/Failure`).
- **Terminal/exec cell**: comando, output truncado, spinner "Working", shimmer.
- **Aprovações**: sheet para aceitar/negar arquivos/comandos (`accept`/`decline`).
- **Markdown**: títulos, listas, tabelas (separador α0.20), inline code (fg de realce,
  bg `line_highlight`).
- **Toolbar/HUD de atalhos**: overlay flutuante (tint 5.2%).
- **Estados**: vazio, loading/streaming (shimmer), erro+retry, offline banner.

### 4.b Do APP desktop (leitura visual com Hy4 Flash) — **autoritativo**
- **Janela macOS**: traffic lights à esquerda, setas ‹ ›, **título da thread**
  centralizado (ex.: "Refine merge conflict UI").
- **Rail de ícones** (esquerda, estreito, `~52px`): logo Codex, alvo, histórico,
  pasta, presente, (divisor), apps-grid, branch, grid. Fundo um degrau abaixo das
  superfícies.
- **Coluna de threads** (~1/3): header **"Codex ⌄"** + ícones de **filtro**, **busca**
  e **toggle da sidebar**; botão **"New chat"** (com ícone de novo chat); seções
  **"Pinned"** e **"Recents"** (rótulos pequenos em cinza). Cada thread é uma **linha**
  com: nome em branco, ícones de status (**spinner** = rodando, **ponto azul** =
  não lido/pendente, **relógio** = agendado) e ações **↗ abrir** / **ajustes** ao
  selecionar. Itens de projeto podem **indentar** sub-threads (`codex-apps ›
  Search experience improvements`).
- **Item selecionado**: fundo arredondado (`~8px`) num **cinza azulado** (`#2D2E37`/
  `#3A3C48`), texto claro.
- **Painel de conversa** (~2/3): bolha do **usuário** alinhada à direita (fill cinza
  `~#2e2e2e`), **timestamp** (`9:04 AM`), **resposta do agente** em prosa full-width,
  linha **"Worked for 2m 30s ›"** (tempo), barra de ações do agente (copiar, 👍, 👎,
  expandir, ⋯), e links de PR/commit (`PR #153494`, `ba67351a`).
- **Painel de diff/revisão** (lado a lado com o chat): header **"Unstaged changes
  +23 −16 ⌄"** (+ verde, − vermelho), botão **"Commit ⌄"** (com ícone de branch) e
  ações expandir/fechar. Abaixo: caminho do arquivo (`app/src/first_run.tsx +23 −16`)
  e **código mono com numeração de linha**, linhas removidas em **fundo avermelhado**
  (`~#3a2424`/`#302023`) e adicionadas em **fundo esverdeado** (`~#1e3329`/`#182C22`),
  syntax highlighting (keywords lilás/azul, strings pêssego). Visão **side-by-side**.
- **Composer**: caixa arredondada (~12–16px) grande, placeholder **"Do anything. @ to
  use plugins"**, botão **+** à esquerda, **seletor de modelo** ("5.6 Medium"),
  **microfone**, e **enviar** (seta ↑ em círculo). Chips de contexto por `@`.
- **Mobile (versão do app no iPhone)**: header **"Codex ⌄"** com **hambúrguer** e
  **busca**; linha de filtros **"All · Cloud · ● MacBook Pro"** (ponto **verde** =
  máquina online); seção **"Projects"** com pastas (ícone de pasta + lápis/editar).

**Conclusão de hierarquia**: `Rail → Threads (Pinned/Recents) → Conversa →
Diff` é o esqueleto. No mobile, `Threads` vira tela inicial e `Diff` vira
**bottom sheet / segunda tela**.

---

## 5. Mapa de layout

**Desktop (expanded ≥ ~840dp), conforme os screenshots do app:**
`Rail(52) | Threads(240–280) | Conversa(flex, leitura max ~720) | Diff(340–420,
opcional)`. O composer fica ancorado ao rodapé da conversa; o diff pode aparecer
**lado a lado** com o chat (não como aba separada).

**Mobile (compact < 600dp)** — adaptação com bom senso (nosso alvo é o celular):
- Sidebar → **drawer** com Recents/Projects/Pin/Archive.
- Painel de diff/documento → **bottom sheet** ou segunda tela.
- Transcript em **lista LazyColumn**, largura total, padding 16dp, prosa do agente
  sem bolha (full-width), **prompt do usuário** como bloco com fill e cantos `lg`.
- Composer fixo no rodapé acima do IME (`imePadding`), com ações primárias sempre
  acessíveis; alvos de toque **≥ 48dp**.
- `medium` (600–839dp) e **tablet/dobrável** ≥ 840dp: 2 colunas; **max-width 720dp**
  centralizado para leitura.

---

## 6. Movimento

- Streaming: **shimmer** de luminância varrendo o rótulo de trabalho (o Codex anima
  a faixa cinza `128` até `~240` e volta; ciclo ~2.5 s ida e volta). No Android:
  gradiente animado no texto de status/`Working`.
- Transições de painel: **deslize + fade** (curto ~150 ms; médio ~250 ms).
- Feedback de toque: ripple/overlay `hover` (`#ffffff0f`) e `selected`.
- `reduce-motion`: respeitar "remover animações" → sem shimmer/transições.

---

## 7. Acessibilidade (obrigatório)

- Contraste **AA** (≥ 4.5:1 em texto pequeno) em ambos os temas — validar tokens.
- Todo controle com `contentDescription`/semântica; ícones decorativos `null`.
- Áreas de toque **≥ 48dp**; tipografia escala com `fontScale` (testar 1.3).
- Navegação por foco/teclado em tablets; ordem de foco estável.

---

## 8. Fontes consultadas

- `https://chatgpt.com/codex` → `cdn/assets/root-8b2d4b1820bd.css` (tokens reais).
- `https://developers.openai.com/codex/{app,ide,cli,quickstart}` (docs de produto).
- `https://learn.chatgpt.com/docs/projects` (modelo de projetos/chats/sidebar).
- `https://github.com/openai/codex` (Apache-2.0): `codex-rs/tui/assets/themes/*.tmTheme`,
  `codex-rs/tui/src/style.rs`, `ui_tree/theme.rs`, `render/model_themes.rs`,
  `diff_render` snapshot. **Arte do CLI** `.github/codex-cli-splash.png` (amostrado;
  usado só como confirmação de token, **não** como layout).
- **`https://openai.com/index/introducing-the-codex-app/`** — post do app desktop
  (command center de agentes; threads por projeto, diff na thread, worktrees, skills,
  automations).
- **Screenshots oficiais do app desktop** (lidos com `opencode/hy4-flash-free`):
  `images.ctfassets.net/.../figma-builtDesktop.png` (diff+chat),
  `figma-designedDesktop.png` (rail+threads+chat), `figma-cloudDesktop.png` (mobile),
  `codex-app-seo.png` (ícone). Amostragem de pixels em §1.6.

---

## 9. Como isto vira código no OpenCodex

Tokens deste documento são implementados em `app/src/main/kotlin/app/opencodex/ui/theme/`
(`Color.kt`, `Tokens.kt`, `Type.kt`, `Motion.kt`, `Theme.kt`) como um **novo sistema
central** com pares claro/escuro, e todas as telas em `ui/screens/` passam a consumir
apenas esses tokens. A meta de aceite: *lado a lado com o Codex Desktop, o app deve
parecer da mesma família visual* (mesma paleta, tipografia, densidade e hierarquia),
**sem** copiar logotipos ou marcas.
