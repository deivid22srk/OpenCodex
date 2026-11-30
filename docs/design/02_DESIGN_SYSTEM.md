# 02_DESIGN_SYSTEM.md — Direção de design e Design System (Fase 2)

> Fonte de verdade para todas as rodadas. Decisões fundamentadas em `01_RESEARCH.md` e no estado auditado em `00_AUDIT.md`.
> Direção: **"Dark-first, light-perfect"** — a identidade (mascote blob, areia low-poly, acentos roxo/rosa/âmbar) é preservada, mas **ambos os temas ficam impecáveis** e todo o app converge para componentes M3 acessíveis.

## 1. Princípios

1. **Um só sistema**: nenhum `Color(...)`, `Typography.*`, dp ou sp solto fora de `ui/theme` — tudo via `OCColors.current` + tokens + componentes.
2. **Funcionalidade intocada**: navegação continua `Screen` sealed (AppViewModel); assinaturas de telas podem evoluir, contratos do §9 do audit são preservados; `targetSdk 28` não muda.
3. **Acessibilidade não negociável**: alvos ≥ 48dp, contraste AA, semântica completa, fontScale, reduce-motion.
4. **Feedback sempre**: nenhuma ação sem pressed/progresso/resultado; nenhuma espera sem skeleton/indicador; nenhum erro sem caminho de recuperação.
5. **Segurança visível**: aprovações nunca podem ser perdidas nem negadas por acidente.

## 2. Tokens (implementados em `ui/theme/Tokens.kt` e afins)

### 2.1 Cor — semântica completa (clara e escura), mapeada 1:1 para o `ColorScheme` M3

| Token semântico | Uso | Escuro | Claro | Contraste mínimo |
|---|---|---|---|---|
| `bg` / `onBackground` | fundo do app / texto primário | `#0A0910` / `#F4F4F5` | `#F7F6FA` / `#18171E` | 4.5:1 |
| `surface` / `onSurface` | cards, barras | `#18171E` / text | `#FFFFFF` / text | 4.5:1 |
| `surfaceHigh` | superfícies elevadas, campos | `#24232C` | `#EDECF3` | 4.5:1 |
| `surfaceSheet` / `onSurfaceSheet` | sheets/overlays | `#F6F6F8` / `#111114` | `#FFFFFF` / `#18171E` | 4.5:1 |
| `stroke` / `strokeStrong` | bordas decorativas / borda forte e limites que identificam componente (WCAG 1.4.11) | `#302F39` / `#45434F` | `#D9D7E2` / `#B8B5C4` | `stroke` = suplemento decorativo (contraste por fill do componente); `strokeStrong` ≥3:1 |
| `textMuted` / `textFaint` | secundário / metadados | `#A1A1AA` / `#9A98A6` (rodada 2: era `#6B6A75`, 3.72:1) | `#555263` / `#67637A` (rodada 2: era `#6F6C7B`, 4.43:1 sobre `bgSoft`) | 4.5:1 (verificado: escuro 5.49–7.00:1; claro 4.76–5.77:1) |
| `purple` (primary) | ações primárias, foco | `#A78BFA` | `#6D4BD8` | 4.5:1 sobre `surface` |
| `pink` (secondary) | marca, usuário | `#F472B6` | `#BE3F83` | — |
| `amber` (warning/tertiary) | avisos, "sem aprovação" | `#FBBF24` | `#8A5A00` | 4.5:1 |
| `red` (error) | erro, "negar", sandbox | `#FB7185` | `#C02C48` | 4.5:1 |
| `green` (success) | sucesso, diff add | `#34D399` | `#117A55` | 4.5:1 |
| `codeKeyword/String/Number/Comment` | realce | keyword/string/number como hoje · `codeComment` escuro `#8E8C9A` (rodada 2) | `codeComment` claro `#656070` (rodada 3: era `#6F6C7B`, 4.43:1 sobre `bgSoft`) | 4.5:1 sobre o fundo real do CodeBlock (`bgSoft`) |
| `authorUser` / `authorAgent` (+`on*`) | autor das mensagens/borrões de identidade | `authorUser` `#A78BFA` · `authorAgent` `#24232C` · `onAuthorUser` `#14131A` · `onAuthorAgent` `#F4F4F5` | `authorUser` `#6D4BD8` · `authorAgent` `#EDECF3` · `onAuthorUser` `#FFFFFF` · `onAuthorAgent` `#18171E` | par texto/fundo ≥4.5:1 (rodada 3; verificado por `scripts/check_tokens_doc.py`) |
| `sand0..4` | `DesertBackdrop` (idêntico nos dois temas, por design) | — | — | decorativo (WCAG 1.4.3 exceção) |

Regras: proibido `alpha` sobre texto abaixo de 0.7; estados usam cor **+** texto/ícone (nunca só cor); `onPrimary` no escuro = `bg`, no claro = branco.

### 2.2 Espaçamento (grid 4/8pt) — `OCSpace` (existente)
`xxs 2 · xs 4 · sm 8 · md 12 · lg 16 · xl 20 · xxl 24 · xxxl 32 · section 40 · hero 72`. Margens de tela: `xl (20)`; padding interno de card: `lg (16)`; gap de listas: `sm/md`.

### 2.3 Raios — `OCRadius` (existente): `sm 8 · md 12 · lg 16 · xl 24 · overlay 32 · pill 50`; sheet `topStart/topEnd 24`.

### 2.4 Alvos e controles — `OCSize` (existente): `touch 48 · iconButton 48 · button 52 · input 52 · row 56`. **Novo**: `chipMinHeight 48` (com visual de pill de altura menor, área de toque expandida), `sendButton 48`.

### 2.5 Motion — novo `OCMotion`
- Durações: `short 150ms` (pressed, chips, snackbar), `medium 250ms` (transições de tela, expandir/collapse), `long 350ms` (entrada de sheets).
- Curvas: `emphasized = Cubic(0.2, 0, 0, 1)` para movimento espacial; `standard = FastOutSlowInEasing` para fade/alpha.
- Transição de telas no host: `AnimatedContent` fade + slide vertical 8dp, `medium`.
- Entrada de mensagem: slide-up 8dp + fade, `medium` (mantém `messageEnter`).
- **Reduce motion**: `rememberReducedMotion()` (lê `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`) desliga animações infinitas (mascote, dots, cursor, pulse, skeleton) e troca transições por fade instantâneo.

### 2.6 Tipografia — fonte única: **Roboto (sistema)**; escala centralizada em `OCType` exposta via `Typography` M3 (única via de acesso); `mono` para código. Escala (existente, mantida): display 40/34, headline 28/22, title 18/15/13, body 15/14/12, label 14/12/11, mono 12.

## 3. Biblioteca de componentes (`ui/components/`) — nenhum estilo solto

| Componente | Especificação |
|---|---|
| Estrutura de tela | Telas usam `Box` raiz + insets explícitos (`statusBarsPadding`/`navigationBarsPadding`/`imePadding`) com tokens — um wrapper `AppScaffold` foi avaliado e NÃO implementado nesta fase (backlog: migração para `Scaffold` M3 por tela; decidido na rodada 1 para não duplicar estrutura já estável) |
| `OcTopBar` | `TopAppBar` M3 (.Experimental): back 48dp, título/subtítulo, ações; substitui `AgentTopBar` |
| `PrimaryButton` / `SecondaryButton` / `TextButton48` | Mantém tokens; `TextButton48` para ações terciárias ≥48dp |
| `OcTextField` | Campo único do app: tokens de cor, `imeAction` configurável, trailing slot (toggle de senha, limpar), suporte a erro com `supportingText` |
| `OcChip` | Chip acessível (altura visual 32dp, área ≥48dp via `heightIn`+`minimumInteractiveComponentSize`), estados enabled/disabled com cor + opacidade fixa ≥0.38 e tooltip textual |
| `StatusPill` | Pill de status (modelo/aprovação/sandbox) não-clicável com ícone semântico |
| `OcSnackbar` | SnackbarHost do Scaffold; `liveRegion = LiveRegionMode.Polite`; maxLines 3; ação opcional |
| `ConfirmDialog` | `AlertDialog` M3 para destrutivas (logout, apagar conversa); texto claro, ação destrutiva em `red` |
| `ErrorState` / `OfflineBanner` | Estado de erro com título/detalhe/ação "Tentar novamente"; banner offline discreto quando sem rede |
| `SkeletonBar` / `SkeletonList` | Já existem — passam a ser usados em loading real (painel, arquivos, conversas) |
| `EmptyState` | Mantém ilustração blob; ação primária |
| `ApprovalSheet` | Refeito: ícone semântico, comando em bloco copiável, 3 ações explícitas, **fechar ≠ negar** (fica pendente + banner de reabertura) |
| `FeaturePanelSheet` | Painel vira `ModalBottomSheet` M3 (drag handle, `TabRow` ≥48dp, conteúdo lazy por aba com estados). **O painel renderiza SEMPRE a paleta clara** (`OCLightColors` injetado — padrão "sheet sobre qualquer tema", como o ApprovalSheet); por isso os PNGs `panel_*_dark` mostram superfície clara — intencional, não bug |
| `ComposerBar` | Input do chat: card `surfaceHigh`, placeholder, send 48dp (Ícone `Send`/`Stop` por estado), `imePadding` |
| `ThemeIcon` | Ícone do app em componentes (blob vetorial) |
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
