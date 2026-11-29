# ARCHITECTURE — OpenCodex

## 1. Visão geral

```
UI (Compose)  ←→  AppViewModel  ←→  CodexClient (JSONL/RPC)  ←→  RuntimeManager
                                                                  │
                                                      proot (nativeLib ou baixado)
                                                                  │
                                       rootfs Debian arm64 (filesDir/rootfs)
                                       └─ /usr/local/bin/codex app-server --listen stdio://
```

A UI **nunca** fala com um shell. `CodexClient` escreve JSON-RPC no stdin do processo e lê eventos do stdout; stderr vai para um fluxo de logs somente-leitura (Configurações > Avançado). Não existe terminal interativo em nenhuma tela.

## 2. Decisões registradas

| # | Decisão | Motivo |
|---|---|---|
| D1 | **targetSdk 28** | Android ≥ 29 bloqueia `execve` em diretórios graváveis do app (W^X). Termux usa a mesma abordagem. App é distribuído por APK, não pela Play Store. Lint `ExpiredTargetSdkVersion`/`OldTargetApi` desligado explicitamente. |
| D2 | **ABI única `arm64-v8a`** (via `splits.abi`) | Meta de APK ≤ 15 MB e foco no runtime Debian arm64. |
| D3 | **proot baixado na primeira instalação**, não embutido | Evita GPL binária no APK e mantém o build determinístico; `RuntimeManager` prefere `jniLibs` se presentes e cai para `filesDir/proot`. `scripts/fetch-proot.sh` está disponível para CI/opcional. |
| D4 | **rootfs em `.tar.gz`**, publicado junto com `.tar.xz` pelo `rootfs.yml` | `java.util.zip.GZIPInputStream` já existe no JDK Android: extrator próprio sem dependências externas, sem WebView e sem lib de compressão no APK. O `.tar.xz` continua publicado para quem quiser. |
| D5 | **Codex como binário oficial musl, baixado em runtime** | Ver `docs/CODEX_LIB_ANALYSIS.md`: opção A é a única que acompanha os releases oficiais sem portar nada. Binário ~120 MB compactado nunca entra no APK. |
| D6 | **DI manual** (`AppContainer`) | Sem Hilt/Dagger: build mais rápido, APK menor, menos código gerado. |
| D7 | **Serialização `kotlinx.serialization` com `ignoreUnknownKeys`** | Protocolo do app-server muda rapidamente (ex.: `thread/rollback` → `thread/revert`). Não confiamos em reflexão. |
| D8 | **`sandbox_mode = "danger-full-access"` + `approval_policy = "on-request"`** | Sandbox do Codex (Landlock/seccomp/bubblewrap) não funciona sob proot/Android. O isolamento real é o sandbox de apps do Android; a barreira por ação são as aprovações na UI. Documentado e visível ao usuário. |
| D9 | **Keystore gerado fora do git, assinatura no CI com `apksigner`** | Nenhum segredo no repositório; build de debug é usado como fallback com aviso no log. |
| D10 | **Repositório público** | O app baixa rootfs/Codex/proot dos Releases sem autenticação. |
| D11 | **`lint.abortOnError = false`** | Lint roda e reporta, mas finding de SDK antigo não bloqueia o APK de sideload. |
| D12 | **Baseline Profile adiado** | Requer dispositivo/emulador para gerar; não há aparelho neste ambiente. Ver checklist manual. |
| D13 | **Serviço em foreground + `PARTIAL_WAKE_LOCK`** | Evita que o Android 12+ mate o processo filho do proot durante um turno; iniciado já no setup (download longo) e encerrado por ociosidade (10 min). |
| D14 | **Hash SHA-256 do rootfs fixo no app + assets imutáveis no Release** | O `rootfs.yml` não reapaga assets existentes; o download nunca recebe um hash novo para um arquivo antigo em cache. O sidecar é apenas fallback. |

## 3. Camadas

- `data/` — `Prefs` (SharedPreferences), `SecureStore` (AES-GCM + AndroidKeyStore), modelos de domínio e conteúdo-seed das capturas.
- `runtime/` — `Downloader` (HTTP com `Range`, progresso, SHA-256), `TarExtractor` (tar POSIX: dirs, symlinks, hardlinks e chmod), `RootfsInstaller` (6 etapas), `RuntimeManager` (processo proot + flows), `RuntimeService` (foreground).
- `codex/` — `Protocol.kt` (wire types) e `CodexClient.kt`: handshake, `account/login/start` (apiKey / chatgptDeviceCode), `account/read`, `thread/list`, `thread/resume`, `thread/items/list`, `turn/start`, streaming, aprovações e `turn/interrupt`. A UI não usa dados de demonstração: threads, mensagens, comandos, diffs e arquivos vêm do app-server ou do workspace real no rootfs.
- `ui/` — tema, componentes, telas e `AppViewModel`. Manual de estilo em `docs/DESIGN.md`.

## 4. Protocolo (fixado na versão `rust-v0.172.0`)

JSON delimitado por newline, sem campo `jsonrpc`. Pedidos de aprovação chegam como requests do servidor (com `id`) e são respondidos com `{"id":…,"result":{"decision":"accept"|"decline"}}`. O cliente é tolerante a campos desconhecidos; ao atualizar o Codex, regenere o schema com `codex app-server generate-json-schema --out schemas` e rode os testes de protocolo.

## 5. Metas e verificação

| Métrica | Meta | Status |
|---|---|---|
| APK sem rootfs | ≤ 15 MB, somente arm64-v8a | ver tamanho publicado no Release após o CI |
| Cold start até 1ª tela | ≤ 800 ms | **teste manual** (sem aparelho aqui) |
| RAM em repouso | ≤ 120 MB | **teste manual** |
| Chat 60 fps | sem recomposição por delta | buffer no ViewModel + `LazyColumn` com key; **teste manual** |
| Processo Linux sob demanda | sim | implementado (`RuntimeService` + watchdog de ociosidade) |

## 5.1 Validação local sem aparelho

`scripts/local_app_server_smoke.py` executa o binário oficial `codex-aarch64-unknown-linux-musl` diretamente (ele roda no próprio dispositivo ARM64) e conversa com `app-server` em JSONL. Validação realizada na v0.172.0:

- `initialize` → `{"userAgent": "opencodex/0.172.0 ...", "codexHome": ...}` ✅
- `initialized`, `account/read`, `thread/list`, `model/list`, `thread/start` ✅
- `account/login/start` com `{"type":"apiKey","apiKey":"..."}` → `{"result":{"type":"apiKey"}}` ✅
- `thread/items/list` **retorna `-32601 not supported yet`** nesta versão → o app usa `thread/turns/list` com `itemsView=full` e mantém `items/list` como fallback.
- `thread/turns/list` só funciona depois da primeira mensagem do usuário ("not materialized yet"); a UI trata o histórico vazio sem erro.
- `chatgptDeviceCode` abre o fluxo no servidor; a UI exibe `verificationUrl` + `userCode` recebidos e aguarda `account/login/completed`. Quando a rede bloqueia `auth.openai.com/api/accounts/deviceauth/usercode` (observado no Termux), o app tenta automaticamente o fluxo `chatgpt` (browser) e abre a `authUrl` em Custom Tab; o callback `http://127.0.0.1:1455/auth/callback` é permitido pelo `network_security_config.xml` e é servido pelo próprio app-server dentro do proot. Validado localmente: retorna `loginId` + `authUrl`.

## 6. Estado após integração dos três sub-agentes

- **Núcleo (`docs/CORE_FIXES.md`)**: `JsonLineParser` (linhas parciais/CRLF/buffer 4 MiB), `TurnStateMachine` puro (deltas no item correto, dedup por id, upsert, watchdog), `RpcException` real, captura de `turn.id` na resposta de `turn/start`, decisões de aprovação `accept`/`acceptForSession`/`decline`/`cancel`, `account/logout`, reconexão e limpeza quando o processo morre.
- **UI (`docs/DESIGN.md`)**: tokens (`OCSpace`, `OCRadius`, `OCType`, `OCColors`), Markdown e syntax highlight próprios, `CodeBlock` com copiar, `CommandCard` com estados, `DiffCard` unificado/lado-a-lado, skeletons, estados vazios, haptics, layout adaptativo ≥840 dp, Material You opt-in.
- **Paridade (`docs/PARITY.md`)**: modelos/esforço, aprovação e sandbox com avisos, menu de comandos (`/`), menção `@` com `fuzzyFileSearch`, `turn/steer`, gestão de conversas (renomear/arquivar/fork/apagar), rate limits e notificações de turno/aprovação. Todos os métodos validados contra o schema gerado pelo binário 0.172.

Wiring final em `MainActivity.kt`: `FeatureChatScreen` substitui a tela de agente (com `FeaturePanelScreen` para as features), `ApprovalSheet` global continua exibindo aprovações, e Configurações tem "Sair da conta" (`vm.logout()`).

## 7. Limitações conhecidas da v1

- O parser aceita os campos observados no app-server 0.172; mudanças no wire exigem atualizar `Protocol.kt`.
- Não há editor de código (visualizador somente-leitura, como pedido).
- A extração do tar lida com nomes ustar/POSIX simples; PAX/GNU long-name são ignorados (o rootfs gerado por `rootfs.yml` não os usa).
- O fluxo device-code exige que o app-server consiga alcançar `auth.openai.com` de dentro do proot (resolv.conf e CA certificates já são gravados na instalação). Se a rede falhar, a tela mostra o erro e permite tentar novamente.
- Testes automatizados cobrem o parser de protocolo. A execução real do proot **não** pode ser validada sem dispositivo.
