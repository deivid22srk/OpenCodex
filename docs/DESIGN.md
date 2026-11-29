# DESIGN — OpenCodex

> Documento vivo da identidade visual. Toda cor, espaçamento, raio, altura e
> estilo tipográfico usado nas telas vem dos tokens descritos aqui, que vivem
> em `app/src/main/kotlin/app/opencodex/ui/theme/`. Nenhum valor solto nas telas.

## 1. Referências e identidade

Cinco capturas de tela de marketing (retrato, ~795×1719 px): manchete em duas
linhas (segunda colorida), subtítulo curto, mascotes 3D de argila sobre um
celular com UI escura, chão desértico low-poly e fundo quase preto com viagem
arroxeada. Temas: “Approve in one tap”, “Connect in seconds”, “Agents in your
pocket”, “A whole team in one chat”, “Your computer, anywhere”.

**Regra de ouro:** o produto nunca mostra um terminal. Comandos, diffs e
aprovações aparecem como cartões com linguagem humana.

Acentos Priorizados: roxo `#A78BFA` (primária), rosa `#F472B6` (aprovação/
usuário), âmbar `#FBBF24` (avisos/“anywhere”), índigo `#818CF8` (times/canais).

## 2. Tokens de cor

`OC` (em `theme/Color.kt`) preserva a paleta escura original por
compatibilidade com `MainActivity`. O código de UI usa **`OCColors.current`**,
que resolve para `OCDarkColors` ou `OCLightColors` conforme a preferência do
sistema. Assim não há `Color(...)` escondido em telas.

| Papel | Escuro | Claro | Uso |
|---|---|---|---|
| `bg` | `#0A0910` | `#F7F6FA` | fundo das telas |
| `bgSoft` | `#100F16` | `#EFEEF4` | trilha de conversas, blocos de código |
| `surface` | `#18171E` | `#FFFFFF` | cartões |
| `surfaceHigh` | `#24232C` | `#EDECF3` | bubbles, pills, headers |
| `surfaceSheet` | `#F6F6F8` | `#FFFFFF` | sheet de aprovação (sempre clara) |
| `stroke` | `#302F39` | `#D9D7E2` | bordas sutis |
| `text` | `#F4F4F5` | `#18171E` | texto primário |
| `textMuted` | `#A1A1AA` | `#555263` | legendas |
| `textFaint` | `#6B6A75` | `#6F6C7B` | metadados/placeholders |
| `purple` | `#A78BFA` | `#6D4BD8` | primária (AA no claro) |
| `pink` | `#F472B6` | `#BE3F83` | chat do usuário/aprovação |
| `indigo` | `#818CF8` | `#4F46C4` | canais/times |
| `blue` | `#60A5FA` | `#1D63B8` | links/arquivos |
| `green` | `#34D399` | `#117A55` | sucesso/adicionado |
| `amber` | `#FBBF24` | `#8A5A00` | avisos/em execução |
| `orange` | `#FB923C` | `#A64710` | servidor |
| `red` | `#FB7185` | `#C02C48` | erro/removido/negar |
| `codeKeyword/String/Number/Comment` | tokens próprios | tokens próprios | syntax highlight |

Areia (`sand0..sand4`: `#7C4A3A`, `#A9684E`, `#D08B63`, `#E8AC81`,
`#F3C9A4`) é a mesma nos dois temas: pertence ao backdrop das imagens, não à
UI do app.

### Contraste

Todos os pares texto/fundo das tabelas foram escolhidos para ≥ 4.5:1 (AA) em
texto normal e ≥ 3:1 em texto grande. No tema claro os acentos foram
escurecidos; o texto sobre acentos é branco. O bubble do usuário calcula a cor
do texto por luminância para continuar legível mesmo com `authorColor`
arbitrário vindo do protocolo.

### Material You

`OpenCodexTheme(dynamicColor = true)` (opt-in) usa
`dynamic{Dark,Light}ColorScheme` para superfícies neutras, mas mantém os
acentos de marca — a identidade das referências não depende da cor do
papel de parede. O padrão é `false`.

## 3. Tipografia (`theme/Type.kt`)

Família do sistema. Estilos em `OCType`, com line-height explícito para evitar
"salto" durante streaming:

| Estilo | Tamanho / altura | Peso |
|---|---|---|
| `displayLarge` | 40 / 44 sp | ExtraBold |
| `displayMedium` | 34 / 38 sp | ExtraBold |
| `headlineMedium` | 22 / 28 sp | Bold |
| `titleLarge` | 18 / 24 sp | Bold |
| `titleSmall` | 13 / 18 sp | SemiBold |
| `bodyLarge` | 15 / 22 sp | Regular |
| `bodyMedium` | 14 / 20 sp | Regular |
| `bodySmall` | 12 / 16 sp | Regular |
| `labelLarge` | 14 / 20 sp | SemiBold |
| `labelMedium` | 12 / 16 sp | Medium |
| `labelSmall` | 11 / 14 sp | Medium |
| `mono` | 12 / 18 sp | Regular (monoespaçado) |

Nenhum estilo fixa cor: o texto herda `LocalContentColor` e cada componente
passa `OCColors.current.<papel>`. Manchetes mantêm as duas cores na mesma caixa
visual.

## 4. Espaçamento, formas, alvos e profundidade

- `OCSpace`: `xxs=2`, `xs=4`, `sm=8`, `md=12`, `lg=16`, `xl=20`, `xxl=24`,
  `xxxl=32`, `section=40`, `hero=72` dp. Ritmo de 4 dp, principal 8 dp.
- `OCRadius`: `sm=8`, `md=12`, `lg=16`, `xl=24`, `overlay=32`, `pill=50`.
- `OCSize`: `touch=48`, `iconButton=48`, `button=52`, `input=52`, `row=56`,
  `bubbleMaxFraction=0.88`, `progress=6` dp. **Nenhum alvo de toque abaixo de
  48 dp.**
- `OCElevation`: profundidade por diferença de superfície, sem sombras
  pesadas (sheet usa canto superior 24 dp).
- `OCWindow`: `compact < 600 dp ≤ medium < 840 dp ≤ expanded`.

## 5. Componentes (`ui/components`)

| Componente | Papel |
|---|---|
| `BrandHeader`, `Mascot`, `BlobAvatar`, `BlobRow`, `DesertBackdrop` | identidade vetorial/Canvas, sem imagens raster |
| `AgentTopBar`, `SectionHeader`, `SmallPill` | navegação e hierarquia |
| `PrimaryButton`, `SecondaryButton`, `CopyButton`, `SheetButton` | ações com ≥ 48 dp e haptic leve |
| `MessageBubble` | bolha do usuário (cor do autor) ou agente (markdown) |
| `CommandCard` | estados executando/concluído/falhou, duração, saída expansível com rolagem e copiar |
| `DiffCard` | unificado ou lado a lado, contadores +/−, linhas `@@` em roxo, fundo tintado |
| `ApprovalSheet` | sheet clara, comando monoespaçado, Permitir uma vez / Negar / Sempre permitir |
| `ThinkingDots`, `StreamingCursor` | indicadores de streaming com altura estável |
| `MarkdownText`, `CodeBlock`, `CodeHighlighter` | renderizador próprio (títulos, listas, tabelas, citações, links, inline) + realce leve |
| `EmptyState`, `SkeletonBar`, `SkeletonList` | estados vazios ilustrados e carregamento sem spinner |
| `messageEnter` / `rememberOcHaptic` | animação de entrada por `graphicsLayer` e feedback tátil |

## 6. Markdown e código (sem biblioteca pesada)

`MarkdownParser` transforma o texto em blocos (`Heading`, `Paragraph`,
`Bullets`, `Quote`, `Code`, `Table`, `Rule`) uma vez por mensagem
(`remember(source)`). `inlineMarkdown` monta um `AnnotatedString` com negrito,
itálico, strike, código inline e links com `pushStringAnnotation("URL", …)`.
`ClickableText` abre links via `LocalUriHandler` ou callback injetado.

`CodeHighlighter` usa regex simples por categoria (comentário → string →
número → anotação → palavra-chave), marcando trechos já reivindicados para
não colorir dentro de strings/comentários. Blocos de código têm rolagem
horizontal + vertical limitada e botão de copiar.

## 7. Telas e estados

1. **Welcome** — layout de duas colunas em telas largas; phone preview e
   backdrop preservados; alturas reduzidas em paisagem baixa.
2. **Setup** — progresso global percentual (pesos por fase), estimativa de
   tempo restante derivada do elapsed/overall, velocidade lida de
   `X / Y MB`, pill “Retomável”, etapas com estado e retry.
3. **Login** — device code com botão copiar, URL clicável, estado de espera
   pulsante e abertura via Custom Tab; campo de chave no Keystore.
4. **Home** — busca local, ações com ícones e `contentDescription` corretos,
   cartões centralizados em tablets, estado vazio ilustrado.
5. **Agent** — chat com `LazyColumn` keyed, auto-scroll somente se o usuário
   estiver perto do fim, input fixo com `imePadding`, painel de conversas em
   telas ≥ 840 dp, cartões de comando/diff, stop em 48 dp.
6. **Approval** — sheet claro sobre qualquer tela.
7. **Alterações** — diffs com alternância de modo e estado vazio.
8. **Arquivos** — árvore, leitor somente leitura com realce e copiar.
9. **Configurações / Provedor** — grupos em cartões, linhas de 56 dp, validação
   de Base URL, logs com realce.

## 8. Animações e performance

- Mascote: `translationY` por `graphicsLayer` (sem recomposição), 1.8 s,
  `FastOutSlowInEasing`, reverso.
- `ThinkingDots`: atraso escalonado de 160 ms; altura mínima 48 dp impede
  "tremida" da lista durante streaming.
- Entrada de mensagem: `Animatable` de alpha/translação aplicado só ao
  `graphicsLayer`, keyed pelo id da mensagem.
- Diff e comando: `animateContentSize()` na expansão; chevron rotacionado
  também por `graphicsLayer`.
- Listas: `key` estável em threads, mensagens, arquivos e diffs. Deltas de
  streaming atualizam apenas o último item; `messages.size` é o gatilho de
  auto-scroll, não o conteúdo do delta.
- Skeleton usa alpha animado por `graphicsLayer`.

## 9. Acessibilidade

- `contentDescription` em português para todos os ícones sem texto.
- Alvos de toque ≥ 48 dp, incluindo pills clicáveis e botões do sheet.
- Contraste AA no claro e no escuro; fonte do sistema respeita acessibilidade.
- Nenhum conteúdo depende apenas de cor: estados de comando também têm texto
  (“Executando”, “Concluído”, “Falhou”) e diffs have `+`/`−`/`@@`.

## 10. Assinaturas públicas

As assinaturas usadas por `MainActivity` **não foram alteradas**. Parâmetros
novos, todos com valor padrão:

- `AgentScreen`: `threads: List<ThreadSummary> = emptyList()`,
  `onOpenThread: (String) -> Unit = {}`, `onNewThread: () -> Unit = {}` —
  habilitam o painel de conversas em tablets sem obrigar o orquestrador a
  mudar o chamado atual.
- `PrimaryButton`: `leadingIcon: @Composable (() -> Unit)? = null`.
- Demais componentes/telas mantêm assinatura idêntica.
- `OpenCodexTheme`: novos parâmetros opcionais `darkTheme` e `dynamicColor`.

Se precisar de uma mudança de assinatura no futuro, registre-a aqui antes de
alterar o código.

## 11. Verificação em aparelho real (fora deste ambiente)

Itens que **não podem** ser validados apenas com CI e precisam de dispositivo:
jank real de rolagem com streaming longo, fontes do sistema em tamanho
máximo, dobras/transição de fold, teclado aberto em paisagem, contraste
percebido sob luz forte, e o gesto do bottom sheet em diferente densidades.
