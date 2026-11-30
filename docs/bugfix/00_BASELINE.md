# 00_BASELINE — Linha de base do OpenCodex (Fase 0)

Data: 30/11/2026 · Branch: `fix/bugs-and-codex-parity` (base: `feat/ui-ux-redesign` @ `3d5fb55`, PR #1 ainda não mesclado)
Binário de referência do protocolo: `codex-cli 0.172.0` (`rust-v0.172.0`), fixado em `RuntimeConfig.CODEX_VERSION`.

## 1. Stack e estrutura

| Item | Valor |
|---|---|
| Plataforma | Android nativo, **Kotlin 2.0.21 + Jetpack Compose** (BOM 2024.10.01, Material 3) |
| Build | AGP 8.7.3, Gradle 8.9 (wrapper), JVM 17, `compileSdk 35`, `minSdk 26`, **`targetSdk 28` (intencional — W^X, ver ARCHITECTURE.md D1)** |
| ABI | `arm64-v8a` única (splits.abi) |
| DI | Manual (`AppContainer`) — sem Hilt |
| Serialização | `kotlinx.serialization` (`ignoreUnknownKeys`) |
| Runtime Linux | **proot + rootfs Debian trixie arm64** (minbase) + **binário oficial `codex-aarch64-unknown-linux-musl`** baixado dos releases |
| Protocolo | JSON-RPC por linhas (sem campo `jsonrpc`) com `codex app-server --listen stdio://` |
| Testes | JUnit4 JVM puros (`app/src/test`, 6 arquivos) + Robolectric/Roborazzi **apenas** com `-Pscreenshots` |
| i18n | `values/strings.xml` (pt-BR default) + `values-en/strings.xml` |

```
app/src/main/kotlin/app/opencodex/
├── codex/       CodexClient (JSON-RPC), Protocol (wire types), TurnStateMachine, JsonLineParser
├── runtime/     RootfsInstaller, RuntimeManager (processo proot), RuntimeService (foreground),
│                Downloader (HTTP+SHA-256), TarExtractor, RuntimeConfig (versões/URLs/hashe
s)
├── data/        Prefs (SharedPreferences), SecureStore (AES-GCM/Keystore), Models, ProviderConfig
├── features/    FeatureViewModel/FeatureCommands/FeatureProtocol — barra de comandos /,
│                menções @, modelo/esforço, renomear/arquivar/apagar thread, rate limits
├── ui/          AppViewModel (estado central), screens/ (Home, FeatureChat, Login, Setup,
│                Settings, Providers, Changes, Files, Welcome), components/, theme/
└── AppContainer.kt, MainActivity.kt, OpenCodexApplication.kt
rootfs/build-rootfs.sh · scripts/fetch-proot.sh · scripts/local_app_server_smoke.py
```

## 2. Fluxo de dados do chat (da digitação à persistência)

1. **Digitação** — `FeatureChatScreen` → `ComposerBar` (`BasicTextField` stateless) → `onSend(text)`.
2. **Envio** — `AppViewModel.send()`: anexa mensagem otimista com id local `u-<epochMillis>`, `seedThreadPreview()`, `thinking=true`, `ensureConnected()` → `codex.startTurn(text)` (`turn/start` com `input[{type:text}]`); arma watchdog (`turnMachine.arm` + timeout 180 s).
3. **Transporte** — `RuntimeManager.send()` escreve a linha JSON no stdin do proot (`writeLock`); o app-server responde/notifica no stdout; `JsonLineParser` re-monta linhas fragmentadas (limite 4 MiB).
4. **Eventos** — `CodexClient.handleLine` → `UiEvent` (TurnStarted, MessageDelta, ItemStarted/Completed, CommandOutput, TurnCompleted, Approval, RuntimeExited…).
5. **Render** — `AppViewModel.handle(event)` → `TurnStateMachine` (ordenação, dedupe por id, descarte de eventos de outra thread/turno) → efeitos aplicados na lista `_messages`.
6. **Comandos** — o app-server executa o comando **ele mesmo** dentro do rootfs (config `sandbox_mode = "danger-full-access"`, `approval_policy = "on-request"`); aprovações chegam como server requests (`item/commandExecution/requestApproval`) e a UI responde `accept|acceptForSession|decline|cancel`.
7. **Persistência** — **100% no app-server**: `/root/.codex/sessions` no rootfs (rollouts). O app Android NÃO tem banco local; listagem = `thread/list`, histórico = `thread/turns/list (itemsView=full)` com fallback `thread/items/list`; retomada = `thread/resume`.

## 3. Como compilar/rodar/testar/logar

- **Local (CI-paridade)**: `./gradlew lintRelease testReleaseUnitTest assembleRelease --no-daemon`. Sem aparelho/emulador neste ambiente; screenshots Robolectric exigem `-Pscreenshots -Dscreenshot.capture=true`.
- **Smoke do protocolo sem aparelho**: `python3 scripts/local_app_server_smoke.py <binário-codex>` (handshake, thread/list, turn notifications, vocabulário de aprovação, reconexão).
- **Logs**: stderr do proot → `RuntimeManager.logs` (visor em Configurações > Avançado, últimas 120 linhas). `RuntimeConfig.IDLE_TIMEOUT_MS = 10 min` mata o processo ocioso.
- **CI**: `gh workflow run build.yml --ref <branch>`; artefato `OpenCodex-arm64` (APK assinado + sha256).

## 4. `.github/workflows/build.yml` — estado e problema encontrado

Gatilhos declarados:

```yaml
on:
  workflow_dispatch:
  push:
    branches: [main]        # ← push em branches de trabalho NÃO dispara o build
    tags: ['v*']
```

- **Gap de CI (CI-001)**: `workflow_dispatch` e tags funcionam, mas **push só dispara em `main`** — cada rodada desta caçada precisaria de dispatch manual.
- **Correção mínima** (registrada no commit `ci:`): `branches: [main, 'fix/**', 'feat/**']` — push das branches de trabalho volta a disparar o build automaticamente; `workflow_dispatch` continua disponível para `gh workflow run build.yml --ref <branch>`.
- Jobs: `apk` (ubuntu-24.04, JDK 17 temurin, `setup-gradle@v4`, `fetch-proot.sh` opcional, `lintRelease testReleaseUnitTest assembleRelease`, assinatura com `KEYSTORE_BASE64` ou debug fallback com `::warning::`, upload do artefato `OpenCodex-arm64`, release `nightly` para refs não-tag).

## 5. Estado inicial (baseline)

| Checagem | Resultado |
|---|---|
| `git fetch --all` + branch criada de `origin/feat/ui-ux-redesign` | OK (redesign de 7 rodadas, nota final registrada em docs/design/ITERATION_LOG.md) |
| build.yml aciona em push da branch | **NÃO** (CI-001) — corrigido nesta rodada |
| Build/testes no CI da branch de base (`feat/ui-ux-redesign` R7) | Verde (run de R7) |
| Testes unitários locais | Pendente de execução neste sandbox (Android SDK instalado durante a rodada 1; CI é a verificação canônica) |
| BUG-001..004 | Reproduzidos/analizados por leitura de código + protocolo real (ver BUG_REPORT.md) |
| Warnings de compilação | `lint.abortOnError=false` (D11); sem falhas bloqueantes conhecidas |

## 6. Ambiente de reprodução usado nesta caçada

Sem aparelho Android no sandbox, a validação funcional real usa o **binário oficial x86_64-musl do Codex 0.172.0** no host Linux + **provedor-modelo mockado** (servidor Responses-API local que responde sequências scriptadas: function_call de shell → resultado → mensagem final). Isso exercita o caminho REAL de execução de comandos do app-server (`turn/start` → `exec` → `item/commandExecution/*`), a persistência real de threads (`/root/.codex/sessions`) e o eco real de `userMessage` — com o MESMO protocolo que o app fala. Limitação registrada: jank/IME/touch do Android não são cobertos aqui (CI + Robolectric cobrem o resto).
