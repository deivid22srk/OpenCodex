# BUGS_FOUND.md — Bugs encontrados durante o redesign

> Regra do projeto: bugs são registrados; corrigidos apenas quando triviais ou bloqueiam a UX. Estado por rodada.

| # | Bug | Local | Severidade | Status |
|---|---|---|---|---|
| 1 | `beginSetup()` nunca seta `busy` → ETA/velocidade do download nunca aparecem; cronômetro não reseta entre retries | `AppViewModel.kt:115-130` / `SetupScreen.kt:70-75` | Maior (UX do setup) | **Corrigido na rodada 1** |
| 2 | Swipe-to-dismiss do `ApprovalSheet` nega o comando implicitamente (`onDismissRequest = DENY`) | `Cards.kt:385` | Bloqueador (segurança do agente) | **Corrigido na rodada 1** (fechar deixa pendente + banner de reabertura) |
| 3 | `FeaturePanel` renderizado acima do `ApprovalSheet` → aprovação fica oculta com o painel aberto | `MainActivity.kt:196 vs 211` | Bloqueador | **Corrigido na rodada 1** (z-order reordenado) |
| 4 | `SettingsScreen` mostra linhas mortas com chevron e `contentDescription` de ação inexistente ("Abrir X") | `SettingsScreen.kt:59-68,134` | Maior (a11y/honestidade) | **Corrigido na rodada 1** (linhas viram exibição de valores, sem affordance falsa) |
| 5 | Versão hardcoded `"OpenCodex 0.1.0"` | `SettingsScreen.kt:55` | Menor | **Corrigido na rodada 1** (`PackageManager.versionName`) |
| 6 | Validação do Provider só checa URL se `id` preenchido; aceita `http://` sem aviso | `ProviderScreen.kt:107-115` | Maior | **Corrigido na rodada 1** |
| 7 | Logout/apagar conversa sem confirmação | `SettingsScreen.kt:60` / `FeaturePanelScreen.kt:239-244` | Maior | **Corrigido na rodada 1** (`ConfirmDialog`) |
| 8 | Toast custom sem `liveRegion`, sem `maxLines` (TalkBack não anuncia; texto explode) | `MainActivity.kt:198-208` | Maior (a11y) | **Corrigido na rodada 1** (Snackbar) |
| 9 | `FilesScreen` é rota morta (nenhuma navegação até ela) | — | Menor | **Corrigido na rodada 1** (entrada a partir da aba Arquivos do painel) |
| 10 | `AgentScreen.kt` é código morto | — | Menor | **Removido na rodada 1** (arquivo não referenciado) |
| 11 | `currentProvider()` lê Keystore a cada recomposição | `MainActivity.kt:86` | Maior (perf) | **Corrigido na rodada 1** (cache em estado do VM) |
| 12 | I/O de arquivos na main thread (`readFile` na composição, `refreshFiles` no init/navegação) | `FilesScreen.kt:92` / `AppViewModel.kt:305-326` | Maior (perf) | **Corrigido na rodada 1** (`Dispatchers.IO`) |
| 13 | Busca de arquivos `@` sem debounce (dispara por tecla) | `FeatureChatScreen.kt:92` / `FeaturePanelScreen.kt:279` | Menor (perf) | **Corrigido na rodada 1** (debounce 250ms) |
| 14 | Markdown re-parseado inteiro a cada delta de streaming (O(n²)) | `Markdown.kt:184` / `AppViewModel` | Maior (perf) | **Corrigido na rodada 2**: `rememberSampledText` + `StreamSampler` (amostragem de render ~120ms com loop fixo, convergência exata no fim do turno) + `StreamSamplerTest` (coalescimento e convergência testados) |
| 15 | CI: keystore debug efêmero por run → nightlies não-instaláveis entre dias | `.github/workflows/build.yml:67-75` | Maior (distribuição) | **Pendência do mantenedor**: exige secrets `KEYSTORE_*`; documentado no README |
| 16 | Tema XML: `windowBackground`/navbar escuros mesmo em tema claro (flash escuro no cold start) | `themes.xml` / `colors.xml` | Maior (UX claro) | **Corrigido na rodada 1** (`values` / `values-night`) |
| 17 | Alvos de toque < 48dp em 8 pontos (Enviar 38dp, chips ~26-30dp) | ver audit §5.B3 | Bloqueador (a11y) | **Corrigido na rodada 1** |
| 18 | Zero `BackHandler` (voltar sai do app em telas internas) | projeto inteiro | Bloqueador (UX) | **Corrigido na rodada 1** |
| 19 | Zero `rememberSaveable` (estados perdidos em rotação) | projeto inteiro | Maior (UX) | **Corrigido na rodada 1** |
| 20 | Falha silenciosa ao abrir Custom Tab (sem navegador) | `LoginScreen.kt:234-239` | Menor | **Corrigido na rodada 1** (feedback ao usuário) |
| 21 | `build.yml` sem trigger de PR; `lint.abortOnError=false` | CI | Menor | Registrado (não alterado nesta fase para manter o pipeline do mantenedor; sugerido no README) |
| 22 | Título de conversa cai em `Conversa <id8>` quando não há nome/preview útil | `HomeScreen.kt` | Menor | **Corrigido na rodada 3** (derivado de conteúdo; preview semeados pela 1ª mensagem do usuário; `<id8>` é último recurso) |
| 23 | Descoberto na rodada 1: um único estado `showKey` controlava "abrir seção da chave" e "exibir sem máscara" — o toggle do olho fechava a seção e exibia a chave plaintext | `LoginScreen.kt` | Maior (privacidade) | **Corrigido na rodada 1** (`keyFieldOpen`/`keyVisible` independentes, ambos saveable) |
| 24 | i18n pendente na camada features/core: `FeatureProtocol.riskWarning` travado por testes que assertam substrings PT; `FeatureCommands`/`FeatureViewModel` com literais PT | `features/` | Menor (dívida i18n) | **Corrigido na rodada 2**: `riskWarning` retorna `RiskWarningId` (contrato estável, testes ajustados), labels/reasons de comandos, mensagens do painel, motivo da aprovação (`CodexClient`) e erros de setup (`RootfsInstaller`/`Downloader`/`RuntimeManager`) localizados; paridade 330=330 |
| 25 | Descoberto na rodada 2: `textFaint` claro com 4.43:1 sobre `bgSoft` e 4.23:1 sobre `surfaceSheetControl` (AA insuficiente) | `Color.kt` | Maior (a11y) | **Corrigido na rodada 2** (`#67637A`: 4.76–5.77:1 em todas as superfícies claras, calculado) |
| 26 | Descoberto na rodada 2: cores de autor hardcoded `0xFFA78BFA` ×8 | `AppViewModel`/`Cards`/`Common` | Menor (consistência) | **Corrigido na rodada 2** (tokens `authorUser`/`authorAgent` por tema) |
| 27 | Descoberto na rodada 3 POR SCREENSHOT (Roborazzi): pílula de contagem da Home renderizava vazia (texto com largura ~0 no render nativo) — invisível em revisão de código | `HomeScreen.kt` / `Common.kt` | Maior (visual) | **Corrigido na rodada 3**: contagem movida para o subtítulo via `plurals` ("3 conversas do Codex") — melhor para TalkBack e sem o caso degenerado |
