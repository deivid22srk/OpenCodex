# 00_AUDIT.md — Auditoria inicial do OpenCodex (Fase 0)

> Data: 2026-11-29 · Branch: `feat/ui-ux-redesign` · Base: `main` @ `67dc39d`
> Método: leitura integral do código de UI (~5.300 linhas), manifest, workflows e docs. Sem emulador neste ambiente — evidências visuais virão de `@Preview`, código e CI (ver §10).

## 1. Stack e versões

| Item | Valor |
|---|---|
| Plataforma | Android nativo (APK arm64-v8a único, `splits.abi`) |
| Linguagem | Kotlin 2.0.21 + Compose compiler plugin |
| UI | Jetpack Compose, BOM `2024.10.01`, **Material 3**, `material-icons-extended` |
| AGP / Gradle | AGP 8.7.3 / Gradle 8.9 (wrapper) / JDK 17 (CI) |
| SDK | `compileSdk 35`, `minSdk 26`, **`targetSdk 28` (intencional: permite execve de binários extraídos em filesDir — padrão proot/Termux, documentado em `app/build.gradle.kts:15-19` e `docs/ARCHITECTURE.md`) — não deve ser alterado** |
| App | `app.opencodex`, versionName `0.1.0`, `buildConfig=false` |
| Outras deps | `activity-compose 1.9.3`, `lifecycle-*-compose 2.8.6`, `browser 1.8.0` (Custom Tabs), `kotlinx-serialization-json 1.7.3`, `coroutines 1.9.0` |
| Testes | JUnit4 unit tests de protocolo (5 classes). **Sem testes de UI, sem androidTest, sem nenhum `@Preview` no projeto** |
| Propósito | Cliente do agente **Codex** (openai/codex) rodando em rootfs Debian arm64 + proot; UI mostra chat, cards de comando, diffs e aprovações — "sem terminal visível" |

## 2. Estrutura de pastas (parte de UI)

```
app/src/main/kotlin/app/opencodex/
  MainActivity.kt               — host único, when(screen) num Box, overlays manuais
  ui/
    AppViewModel.kt (656 l.)    — Screen sealed, navegação, estado de chat/install/toast
    screens/  Welcome · Setup · Login · Home · AgentScreen (morto) · FeatureChat
              FeaturePanel · Files · Changes · Settings · Provider
    components/ Common · Cards · Feedback · Blob · Markdown · CodeHighlighter
    theme/      Color(OCColors claro/escuro) · Tokens(OC*) · Type(OCType) · Theme
  features/  FeatureViewModel/Protocol/Commands/Repository/Notifications
  codex/     CodexClient, Protocol, JsonLineParser, TurnStateMachine
  runtime/   RuntimeManager, RootfsInstaller, Downloader, TarExtractor, RuntimeService
  data/      Models, Prefs, SecureStore, ProviderConfig
res/: strings.xml (4 strings, todas PT), colors.xml, themes.xml, ícone adaptativo
```

## 3. Inventário de telas e fluxos

| # | Tela/fluxo | Estado | Papel |
|---|---|---|---|
| 1 | Welcome | vivo | Branding + CTA "Começar" |
| 2 | Setup | vivo | Instalação rootfs+proot+Codex, progresso por 6 fases, retomável |
| 3 | Login | vivo | Device-code ChatGPT (Custom Tab) ou API key |
| 4 | Home | vivo | Lista de conversas + busca |
| 5 | Agent/chat | vivo (`FeatureChatScreen`; `AgentScreen.kt` é **código morto**) | Chat com streaming, comandos `/`, menções `@`, steer |
| 6 | FeaturePanel | vivo (**overlay fullscreen fora da navegação**) | Modelos, segurança, conversas, arquivos, status/limites |
| 7 | ApprovalSheet | vivo (global) | Aprovar/negar comando (`ONCE/ALWAYS/DENY`) |
| 8 | Changes | vivo | Diffs do agente |
| 9 | Files | **rota morta** (nenhum `navigate(Screen.Files)`) | Leitor de workspace |
| 10 | Settings | vivo | Conta, import codex, logs, logout |
| 11 | Providers | vivo | Provedor externo (config.toml) |

Navegação: `Screen` sealed + `MutableStateFlow` em `AppViewModel`; sem Navigation Compose; `featurePanel` é booleano paralelo no `remember` do MainActivity.

## 4. `build.yml` — conteúdo e avaliação

- **Gatilhos**: `workflow_dispatch` ✅ (funciona em qualquer branch — validado nesta branch); `push.branches: [main]`; `tags: v*`. Sem trigger de PR.
- **Job único** `apk` (ubuntu-24.04): JDK 17 temurin → setup-gradle@v4 → fetch proot (best-effort) → `./gradlew lintRelease testReleaseUnitTest assembleRelease --no-daemon --stacktrace` → assina com `apksigner` (usa secrets `KEYSTORE_*`; **se ausentes, gera keystore debug efêmero a cada run** → nightlies não-instaláveis entre dias por assinatura diferente) → artifact `OpenCodex-arm64.apk` + `.sha256` (30 dias) → release rolante `nightly` (ou versionada em tags).
- **Nenhuma alteração foi necessária**: já possui `workflow_dispatch` e roda na branch via dispatch. Run de validação nesta branch: `46309037714` → **success** (lint + testes + assemble + assinatura).
- Nota: uma leitura anterior do arquivo sugeriu `branches: ain]`; verificado byte a byte com leitura direta — o conteúdo real é `branches: [main]`. O YAML está íntegro.
- `lint.abortOnError=false` — lint nunca bloqueia o build (risco de regressões passarem).

## 5. Problemas de UX/UI (priorizados)

**B1 (bloqueadores de consistência)**
1. **Dois sistemas de estilo convivem**: telas onboarding/Home usam `OCColors.current` (tema adaptativo) + `OCType`; `FeatureChatScreen` (17 pontos), `FeaturePanelScreen` (33 pontos) e `MainActivity` (4 pontos) usam `OC.*` **escuro fixo** + `Typography` M3 direto → **tema claro quebrado/ilegível** nessas telas (fundo `OC.Bg` escuro sempre, MainActivity:122).
2. **~180 strings de UI hardcoded em PT** em 12 arquivos (incl. toasts do AppViewModel e títulos de fase em `RootfsInstaller.kt:14-21`); `strings.xml` tem 4 strings usadas só pelo `RuntimeService`; `stringResource` = 0 usos na UI. Zero i18n.
3. **Z-order perigoso**: `FeaturePanel` é renderizado **depois** do `ApprovalSheet` (MainActivity:211 vs 196) → aprovação que chega com o painel aberto fica **oculta** (bloqueia fluxo de segurança do agente).

**B2 (usabilidade)**
4. **Zero `BackHandler`**: voltar em Settings/Providers/Changes/Panel **sai do app**.
5. **Zero `rememberSaveable`**: API key digitada (Login), aba do painel, busca e `featurePanel` perdem-se em rotação/process death.
6. **Sem insets/IME conscientes**: `enableEdgeToEdge()` ausente; `imePadding()` só no AgentScreen morto; composer altura fixa 46dp; tema XML tem `windowBackground`/navbar **escuros mesmo em tema claro** (flash escuro no cold start).
7. **Swipe-to-dismiss do ApprovalSheet = DENY implícito** (Cards.kt:385) — fechar sem decidir nega o comando, sem affordance que explique.
8. **Bug do Setup**: `beginSetup()` nunca seta `busy` → ETA/velocidade (anunciadas) **nunca aparecem**; cronômetro não reseta entre retries.
9. Logout sem confirmação; delete de conversa com confirmação inline de 2 toques sem timeout; toast custom sem animação, sem `liveRegion`, sem `maxLines`; link do device-code não clicável; falha de Custom Tab engolida silenciosamente; `SettingsScreen` mostra 6 linhas mortas com chevron e `contentDescription` de ação inexistente; versão hardcoded "0.1.0".
10. **Ícone flutuante "Recursos do Codex"** posicionado à mão sobre a Home (MainActivity:187-194) — hack que disputa espaço com os IconButtons do header.
11. Busca de arquivos (`@`) dispara a cada tecla, sem debounce; formulário de Provider perde validação se só a URL é preenchida; sem guarda de alterações não salvas.

**B3 (acessibilidade)**
12. Alvos de toque < 48dp: botão Enviar **38dp** (FeatureChatScreen:238), chips de comando ~28dp, menções `@` ~28dp, abas/chips/row-actions do painel ~26-30dp (8 pontos mapeados).
13. Sem `stateDescription` nos passos do Setup; dot pulsante do Login sem semântica; "⚠" textual sem `contentDescription`; alturas fixas não escalam com fontScale (`PhonePreview` 232×330, diff 220dp, `CodeBlock` cap 280dp).
14. Nenhuma checagem de "reduzir movimento" — 6 animações infinitas sempre rodando; sem `focusRequester`/ordem de foco em formulários.
15. Ícone adaptativo sem `<monochrome>`; sem ícone redondo dedicado; **sem splash** (windowBackground escuro como "splash de facto").

**B4 (performance)**
16. Markdown re-parseado **inteiro a cada delta** de streaming (O(n²) no turno); `CodeHighlighter` re-realce por delta.
17. `_messages.value = _messages.value.map…` copia a lista por evento; `vm.diffs()` lido na composição sem observação (MainActivity:161).
18. `currentProvider()` lê **Keystore a cada recomposição** (MainActivity:86); `refreshFiles()` (walkTopDown) e `readFile` (200KB) na main thread.
19. `material-icons-extended` inteiro no APK; `SkeletonList` existe mas **nunca é usado**; FeaturePanel é LazyColumn de **1 item** (sem reciclagem).

## 6. Componentes existentes vs. faltantes

**Existem**: `PrimaryButton`/`SecondaryButton`, `AgentTopBar`, `SectionHeader`, `SmallPill`, `MessageBubble`, `CommandCard`, `DiffCard`, `ApprovalSheet`, `MarkdownText`/`CodeBlock`/tabela, `CodeHighlighter`, `ThinkingDots`, `EmptyState`, `SkeletonBar/List`, `messageEnter`, `rememberOcHaptic`, `BlobAvatar`/`Mascot`/`DesertBackdrop`, `CopyButton`, `StreamingCursor`.

**Faltam**: Snackbar/SnackbarHost temático, diálogo de confirmação, ErrorState/OfflineState, FilterChip/Tab M3 (≥48dp), DropdownMenu de seleção, Switch temático, campo de texto temático compartilhado (cores duplicadas em Login/Provider), badge de turno ativo, `@Preview`s.

## 7. Tema/tokens atuais

- `OCColors` (claro/escuro completos, acentos escurecidos p/ AA no claro) + `LocalOCColors`; mapeamento parcial para `ColorScheme` M3 (Theme.kt).
- Tokens: `OCSpace` (4/8pt), `OCRadius`, `OCSize` (touch/button/input 48/52/52), `OCElevation` (sem sombra, profundidade por superfície), `OCWindow` (compact/medium/expanded 600/840dp).
- `OCType`: escala completa 11–40sp + `mono`; problema: dois caminhos (`OCType` vs `Typography` M3) e telas fora do sistema.

## 8. Branding

Mascote blob (Canvas) + `DesertBackdrop` (areia low-poly, igual nos dois temas). Ícone: blob rosa `#F0ABFC` sobre `#0A0910`, sem monochrome. Copy mistura EN de marketing ("Your agents, anywhere.") com PT funcional. `docs/DESIGN.md` documenta paleta e componentes de referência.

## 9. Contratos que o redesign DEVE preservar

- `Screen` sealed e convenção "telas não navegam"; `OpenCodexTheme` com defaults; assinaturas de telas registradas em `docs/DESIGN.md` §10.
- Fluxo de segurança: `ApprovalChoice.ONCE/ALWAYS/DENY` → `accept`/`accept,forSession`/`decline` (AppViewModel:398-410).
- `InstallProgress`/`SetupPhase` e ordem de `phaseWeights`; evento `LoginCompleted` → `completeLogin()`; Custom Tab callback `127.0.0.1:1455`.
- Coletas do FeatureViewModel usadas pelas telas; efeito de comando que abre o painel para RESUME/DIFF/STATUS/INIT.
- `readFile` com guard de path e limite 200KB; `targetSdk 28` **não pode mudar** (W^X).

## 10. Como rodar, testar e capturar evidências

- **Local**: JDK 17 + Android SDK 35 → `./gradlew lintRelease testReleaseUnitTest assembleRelease`. APK em `app/build/outputs/apk/arm64-v8a/release/…-unsigned.apk`.
- **Protocolo sem aparelho**: `python3 scripts/local_app_server_smoke.py ./codex-…musl` (fala JSONL real com o app-server).
- **CI**: `workflow_dispatch` funciona em qualquer branch (validado); assinatura efêmera sem secrets.
- **Screenshots**: **não há emulador neste ambiente** (2 vCPU/4GB). Estratégia de evidência: `@Preview` light/dark por tela/componente (compilam no CI como parte do código), código revisável, APK artifact + build verde por rodada. Capturas em aparelho ficam documentadas como pendência do mantenedor (checklist do README).
