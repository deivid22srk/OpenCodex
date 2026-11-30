# 02_DESIGN_SYSTEM.md — Direção de design e Design System (Fase 2)

> Fonte de verdade para todas as rodadas. Decisões fundamentadas em `01_RESEARCH.md` e no estado auditado em `00_AUDIT.md`.
> Direção (v3, rodada 5): **"Modern-first, light-perfect"** — identidade própria do
> OpenCodex: canvas azul-frio, marca `>_` em squircle com gradiente, acento azul
> (+ violeta decorativo), tipografia com tracking negativo e movimento com
> propósito. O Codex Desktop é inspiração, não teto (ver `UI_POLICY.md` e
> `VISUAL_REWORK.md`). Ambos os temas são AA e o app converge para componentes
> próprios acessíveis.

## 1. Princípios

1. **Um só sistema**: nenhum `Color(...)`, `Typography.*`, dp ou sp solto fora de `ui/theme` — tudo via `OCColors.current` + tokens + componentes.
2. **Funcionalidade intocada**: navegação continua `Screen` sealed (AppViewModel); assinaturas de telas podem evoluir, contratos do §9 do audit são preservados; `targetSdk 28` não muda.
3. **Acessibilidade não negociável**: alvos ≥ 48dp, contraste AA, semântica completa, fontScale, reduce-motion.
4. **Feedback sempre**: nenhuma ação sem pressed/progresso/resultado; nenhuma espera sem skeleton/indicador; nenhum erro sem caminho de recuperação.
5. **Segurança visível**: aprovações nunca podem ser perdidas nem negadas por acidente.

## 2. Tokens (implementados em `ui/theme/Tokens.kt` e afins)

### 2.1 Cor — semântica completa (clara e escura), mapeada 1:1 para o `ColorScheme` M3

> **Rodada 5 (retrabalho visual):** a paleta evoluiu do cinza-quente "ChatGPT-ish"
> para um canvas **azul-frio** com hierarquia por superfície + hairline no escuro
> e cards brancos sobre canvas cinza no claro. Acento vivo azul + secundário
> violeta (só em gradientes decorativos). A tabela abaixo reflete
> `ui/theme/Color.kt` (1:1, verificado por `scripts/check_tokens_doc.py`).

| Token semântico | Uso | Escuro | Claro | Contraste mínimo |
|---|---|---|---|---|
| `bg` / `onBackground` | fundo do app / texto primário | `#0B0D11` / `#F3F6FA` | `#F4F6F9` / `#0D1117` | 4.5:1 |
| `bgSoft` / `surface` | poço afundado / cards e barras | `#0F1218` / `#141821` | `#EDF0F5` / `#FFFFFF` | 4.5:1 |
| `surfaceElevated` | cards sobre o canvas | `#181D27` | `#FFFFFF` | 4.5:1 |
| `surfaceHigh` | controles, chips, cabeçalho de código | `#1E2431` | `#EFF2F7` | 4.5:1 |
| `surfaceSunken` | editor/terminal (poço) | `#0C0F14` | `#F7F9FC` | — |
| `borderSubtle` / `borderStrong` | hairline de card / limites de componente (WCAG 1.4.11) | `#0FFFFFFF` / `#38FFFFFF` | `#E7EAF0` / `#CDD3DD` | `borderStrong` ≥ 3:1 |
| `textMuted` / `textFaint` | secundário / metadados | `#AAB3C0` / `#808A99` | `#4E5766` / `#6B7482` | 4.5:1 |
| `accent` (primary) | ações primárias, foco, links | `#6BA8FF` | `#2160C4` | 4.5:1 sobre `surface` |
| `accentAlt` (tertiary) | gradiente de marca (decorativo) | `#9E86FF` | `#7A5AF8` | decorativo |
| `pink` | marca/ilustração | `#F07AB1` | `#B0447E` | — |
| `amber` (warning) | avisos, "sem aprovação" | `#F5C451` | `#8A5A00` | 4.5:1 |
| `red` (error) | erro, negar, sandbox | `#FF6B6B` | `#C0362C` | 4.5:1 |
| `green` (success) | sucesso, diff add | `#5ED281` | `#1F7A45` | 4.5:1 |
| `codeKeyword/String/Number/Comment` | realce | keyword `#8FB8FF` · string `#8FE3A6` · number `#E0A6FF` · comment `#7C8698` | keyword `#1F4E94` · string `#1F7A45` · number `#8A5A00` · comment `#6B7482` | 4.5:1 sobre `codeBg` |
| `authorUser` / `authorAgent` (+`on*`) | bolha do usuário / prosa do agente | `authorUser` `#1E2431` · `authorAgent` `#0B0D11` · `onAuthorUser` `#F3F6FA` · `onAuthorAgent` `#F3F6FA` | `authorUser` `#EAF1FD` · `authorAgent` `#FFFFFF` · `onAuthorUser` `#0D1117` · `onAuthorAgent` `#0D1117` | par texto/fundo ≥4.5:1 |
| `sand0..4` | `DesertBackdrop` (ilustração do Welcome) | — | — | decorativo (WCAG 1.4.3 exceção) |

Regras: proibido `alpha` sobre texto abaixo de 0.7; estados usam cor **+** texto/ícone (nunca só cor); tintas semânticas (`accentTint`/`successTint`/`warningTint`/`dangerTint`) são pré-misturadas por tema e usadas como fundo de pílulas/faixas.

### 2.2 Espaçamento (grid 4/8pt) — `OCSpace` (existente)
`xxs 2 · xs 4 · sm 8 · md 12 · lg 16 · xl 20 · xxl 24 · xxxl 32 · section 40 · hero 72`. Margens de tela: `xl (20)`; padding interno de card: `lg (16)`; gap de listas: `sm/md`.

### 2.3 Raios — `OCRadius`: `xs 4 · sm 8 · md 12 · lg 16 · xl 24 · overlay 28 · pill 50`; sheet `topStart/topEnd 28`; `userBubble()` = 24/24/24/4 (cauda no envio).

### 2.4 Alvos e controles — `OCSize`: `touch 48 · iconButton 48 · button 50 · input 52 · row 56`. **Chip**: `chipMinHeight 48` (área de toque) com visual de `chipHeight 32`; `sendButton 48`; `proseMax 640` (largura de leitura).

### 2.5 Motion — `OCMotion`
- Durações: `short 150ms` (pressed, chips, snackbar, hover), `medium 240ms` (transições), `long 360ms` (sheets).
- Curvas: `emphasized = Cubic(0.2, 0, 0, 1)` (espacial); `standard = FastOutSlowInEasing` (fade/alpha); `exit = LinearOutSlowInEasing`.
- Microinterações: botões encolhem 2% no press; cards/contêineres animam a cor do fundo no press/focus; o composer ganha halo de acento ao focar; o ícone de envio "assenta" quando habilitado.
- **Reduce motion**: `rememberReducedMotion()` (lê `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`) desliga animações infinitas (dots, cursor, shimmer, skeleton, mascote, feedback de escala) e troca transições por trocas instantâneas.

### 2.6 Tipografia — fonte única: **Roboto (sistema)**; escala centralizada em `OCType` exposta via `Typography` M3; `mono` para código. Escala: display 38/30 (tracking negativo), headline 26/21, title 19/16/15, body 16/14/13, label 14/12/12, `overline` 11 (caixa alta, tracking 1.0), `caption` 11, mono 13/12/14. Corpo de leitura do chat: 16/26.

## 3. Biblioteca de componentes (`ui/components/`) — nenhum estilo solto

| Componente | Especificação |
|---|---|
| Estrutura de tela | Telas usam `Box` raiz + insets explícitos (`statusBarsPadding`/`navigationBarsPadding`/`imePadding`) com tokens — um wrapper `AppScaffold` foi avaliado e NÃO implementado nesta fase (backlog: migração para `Scaffold` M3 por tela; decidido na rodada 1 para não duplicar estrutura já estável) |
| `OcTopBar` | Barra própria (não M3 `TopAppBar`): `statusBarsPadding`, back 48 dp, slot `leading` (marca), título/subtítulo, ações e `showDivider` opcional. Altura por `heightIn` (fontScale seguro) |
| `PrimaryButton` / `SecondaryButton` | `PrimaryButton` com raio md, altura 50 dp e feedback de escala no press; `SecondaryButton` = superfície elevada + hairline |
| `BrandMark` / `ThemeIcon` | Marca própria: squircle com gradiente acento→violeta e glifo `>_` (Canvas vetorial). `ThemeIcon` é a marca em 24 dp com semântica |
| `OcCard` / `AmbientBackdrop` / `GradientBorderBox` | Primitivas novas: card com hairline + sombra suave só no claro; halos radiais do hero; caixa com borda em gradiente |
| `OcTextField` | Campo único do app: tokens de cor, `imeAction` configurável, trailing slot (toggle de senha, limpar), suporte a erro com `supportingText` |
| `OcChip` | Chip acessível (altura visual 32dp, área ≥48dp), estados com cor + borda animada |
| `StatusPill` | Pill de status não-clicável com ícone semântico e fundo tintado |
| `OcSnackbar` | SnackbarHost do Scaffold; `liveRegion = LiveRegionMode.Polite`; maxLines 3; ação opcional |
| `ConfirmDialog` | `AlertDialog` M3 para destrutivas; ícone em círculo tintado; ação destrutiva em `red` |
| `ErrorState` / `ErrorStateCompact` / `OfflineBanner` / `SyncErrorBanner` | Erro com ícone em círculo, título, detalhe e "Tentar novamente"; banners tintados |
| `SkeletonBar` / `SkeletonList` | Loading com shimmer (respeita reduce-motion) |
| `EmptyState` | Marca em squircle com anéis suaves + ação primária |
| `CodeBlock` | Bloco de código com barra de título (linguagem, nº de linhas, copiar), realce próprio e scroll duplo |
| `CommandCard` | Célula de comando com dot de status, verbo/comando, saída em poço `surfaceSunken`, expandir/recolher e copiar |
| `DiffCard` | Cabeçalho de arquivo (nome + diretório + +N/−M + mini-barras), modo unificado/lado a lado, diff colapsável |
| `ApprovalSheet` | Ícone semântico, comando em bloco copiável, 3 ações explícitas, **fechar ≠ negar** (fica pendente + banner de reabertura) |
| `FeaturePanelSheet` | `ModalBottomSheet` M3 (drag handle, `TabRow` ≥48dp, conteúdo lazy por aba). O painel usa a paleta do tema corrente; nos previews/testes é injetada a paleta clara |
| `ComposerBar` | Input do chat: card elevado que ganha halo ao focar, placeholder, send 48dp (seta/parar) com escala no press |
| `LiveActivityIndicator` | Faixa tintada com dot pulsante + shimmer do rótulo + tempo + "Interromper" |
| Switch temático | `Switch` M3 diretamente com cores do tema (sem wrapper próprio — `OcSwitch` foi descartado por não adicionar valor sobre o M3; usado no Provider/Settings) |

Ícones: **um único conjunto** — `material-icons-extended` já presente; nunca emoji como ícone ("⚠" removido).

## 4. Estados por tela (obrigatórios)

| Tela | Loading | Vazio | Erro | Sucesso | Offline | Desabilitado |
|---|---|---|---|---|---|---|
| Home | skeleton de 3 linhas quando carregando | `EmptyState` + "Nova conversa" | banner de erro de sync + retry | — | banner | busca vazia |
| Setup | progresso por fase + ETA/velocidade | — | card de erro + retry + import | navega p/ Login | banner + retry | import durante busy |
| Login | barra indeterminada | — | erro inline (device-code/api) | navega p/ Home | banner | botões durante busy |
| Chat | `ThinkingDots` + skeleton de comando | `EmptyState` de conversa nova | toast/snackbar de falha de envio | — | banner | chips com motivo |
| Panel | `SkeletonList` por aba | vazio por aba (modelos/conversas/arquivos) | banner do `feature.message` | — | — | comandos com `disabled` |
| Files | skeleton | "Pasta vazia" | "muito grande/binário" | conteúdo renderizado | — | — |
| Changes | — | `EmptyState` | — | diffs renderizados | — | — |
| Settings | — | logs vazios | — | — | — | logout busy |
| Providers | busy "Aplicando…" | form vazio com defaults | validação inline | snackbar de sucesso | — | save inválido |

## 5. Arquitetura de UI

1. **Host**: `MainActivity` com `enableEdgeToEdge()`; `OpenCodexApp` mantém `when(screen)` mas envolvido em `AnimatedContent`; **z-order corrigido**: telas → `FeaturePanelSheet` → **`ApprovalSheet` por último** (a aprovação é composta depois do painel e nunca pode ser coberta por ele) → `OcSnackbarHost`.
2. **BackHandler**: painel aberto → fecha painel; Providers/Settings/Changes com formulário sujo → confirmar descarte; Agent → Home; demais → comportamento padrão.
3. **rememberSaveable**: todo estado local de formulário/aba/busca (chave da API, aba do painel, busca, featurePanel via estado do host).
4. **Perf**: `collectAsStateWithLifecycle` no host; `currentProvider()` vira estado do VM (cache); leitura de arquivos com `Dispatchers.IO`; debounce 250ms na busca de `@`; diffs como `StateFlow` derivado (não chamado na composição).
5. **i18n**: default `values/strings.xml` = **pt-BR**; `values-en/strings.xml` = en. Nomenclatura `oc_<tela>_<elemento>`. Nenhum literal de UI novo em código.
6. **Branding**: ícone adaptativo refinado + `<monochrome>`; splash: `windowBackground` por modo (`values`/`values-night`) + `windowSplashScreenBackground`/icon em `values-v31`; copy de marketing unificada pt-BR/en.

## 6. Não-objetivos desta fase

- Substituir `Screen` sealed por Navigation Compose (risco > benefício; decisões documentadas).
- Mudar `targetSdk`, dependências novas além das existentes, lógica de protocolo/runtime.
- Redesenho de `rootfs.yml` ou do pipeline de release (pendência de secrets do mantenedor, registrada em `BUGS_FOUND.md`).
