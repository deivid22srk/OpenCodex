# OpenCodex — Análise de integração do Codex (estado atual: novembro/2026)

**Objetivo:** decidir como executar o Codex dentro do app Android OpenCodex (Kotlin/Compose), sem terminal visível, sobre um rootfs Debian em `proot`.

**Escopo pesquisado:** repositório `openai/codex` (workspace `codex-rs`: `codex-core`, `codex-exec`, `codex-app-server`, CLI `app-server`), documentação oficial OpenAI, releases do GitHub, issues sobre Android/Termux/proot, e documentação do PRoot.

**Data da pesquisa:** 29 de novembro de 2026. Versão mais recente observada: `rust-v0.174.0-alpha.9` (publicada em 2026-11-27, pré-release); último estável: `rust-v0.172.0` (2026-11-24). O ritmo médio observado é de **vários releases por semana** (9 alfas entre 24 e 27/11). Isso é o fato mais importante para o custo de manutenção.

---

## 1. Veredito resumido

| Opção | Veredito | Uma frase |
|---|---|---|
| **A** — binário oficial musl aarch64 dentro do proot | ✅ **Recomendada para v1** | É a única que usa exatamente o artefato que a OpenAI publica e suporta; o custo é o `ptrace` do proot e a obrigatoriedade de `danger-full-access`. |
| **B** — compilar para `aarch64-linux-android` (bionic) como `libcodex.so`/binário fora do proot | ⚠️ **Adiar** | É tecnicamente possível (há pacote oficial no Termux), mas exige toolchain, patches e rebuild a cada release — e **não resolve o problema do sandbox**, que é o maior obstáculo em Android. |
| **H** — `cdylib`/JNI carregado no processo do app | ❌ **Não compensa** | Nenhuma API estável de biblioteca é oferecida; panics em Rust através da FFI abortam o processo do app; você paga o custo de B **e** perde o isolamento. |

**Sobre a hipótese inicial:** confirmada com duas correções honestas:

1. **A é realmente a mais segura para v1** — mas não "funciona com sandbox". Há bugs abertos e reproduzíveis do sandbox Codex dentro de Termux+proot; a configuração viável é `sandbox_mode = "danger-full-access"` com aprovações na UI.
2. **Existem/forks Android/Termux, mas o cenário mudou**: o fork `DioNanos/codex-termux` está **EOL** e migrado para o pacote oficial do Termux. Isso mostra que patches eram necessários no passado, e que hoje existe uma receita upstream mantida por terceiros — porém essa receita é complexa (V8 compilado do fonte, patches em crates, toolchain próprio), o que reforça "B = otimização futura, não v1".

---

## 2. Estado atual do repositório e fatos verificados

### 2.1 Artefatos oficiais (release `rust-v0.174.0-alpha.9`, 2026-11-27)

Fonte: `https://api.github.com/repos/openai/codex/releases?per_page=12` e README do repo.

| Asset aarch64 | Tamanho compactado | Observação |
|---|---:|---|
| `codex-aarch64-unknown-linux-musl.tar.gz` | 112,3 MiB | binário completo do CLI (contém `codex`, inclui subcomando `app-server`) |
| `codex-aarch64-unknown-linux-musl.zst` | 81,5 MiB | mesmo conteúdo, compressão zstd |
| `codex-app-server-aarch64-unknown-linux-musl.tar.gz` | 86,5 MiB | binário dedicado do app-server |
| `codex-app-server-aarch64-unknown-linux-musl.zst` | 61,7 MiB | idem, zstd |
| No estável `rust-v0.172.0` | 121,2 MiB (tar.gz) / 87,9 MiB (zst) | tamanho cresce release a release |

O README oficial confirma os nomes: para Linux arm64 use `codex-aarch64-unknown-linux-musl.tar.gz`; cada arquivo contém **um único executável** com o triple no nome (ex.: `codex-aarch64-unknown-linux-musl`), que deve ser renomeado para `codex`. Fonte: `https://github.com/openai/codex/blob/main/README.md`.

O release também publica `bwrap-aarch64-unknown-linux-musl.tar.gz` (~249 KB) e assinaturas sigstore — o sandbox Linux usa helpers externos extraídos em runtime (`codex-linux-sandbox`, `codex-execve-wrapper`), visíveis em relatórios `codex doctor`.

**Implicação direta para o APK:** o binário **não cabe** no APK de forma sensata (112–121 MiB compactados, provavelmente >200 MiB descomprimidos, mais rootfs Debian). A estratégia realista é **download em runtime** para `/data/data/.../files`, com verificação de sha256/sigstore e cache por versão. O APK em si fica com apenas o código Kotlin + proot + bootstrap (~ poucos MiB).

### 2.2 Licenças

- O repositório `openai/codex` é **Apache-2.0** (`LICENSE`, "Copyright 2025 OpenAI"). Fonte: `https://github.com/openai/codex/blob/main/LICENSE`.
- O pacote Termux declara `Apache-2.0, MIT` com `LICENSE` e `NOTICE` — há dependências com outras licenças (ex.: V8/rusty_v8). Fonte: `https://github.com/termux/termux-packages/blob/master/packages/codex/build.sh`.
- **Atenção:** o PRoot usado no Termux é **GPL-2.0-or-later** (`https://github.com/proot-me/PRoot/blob/master/README.rst`). Distribuir o binário do proot dentro do APK obriga ao cumprimento da GPL (oferta de código-fonte daquele componente). Isso não contamina o código Kotlin/Apache do app se mantido como executável separado, mas precisa entrar no plano de compliance (NOTICE + fonte do proot).
- O repo **não aceita PRs externos**: contribuições são via issues/RCA (`https://github.com/openai/codex/blob/main/docs/contributing.md`). Ou seja: não conte com upstream aceitar seu patch Android.

### 2.3 Estabilidade da API: `codex-core` é "interno/instável"?

**Sim, para efeitos práticos.** Evidências:

- `codex-core` é um crate do workspace sem contrato de biblioteca pública documentado; `codex-rs/core/src/lib.rs` é uma lista enorme de módulos e `pub use` que muda a cada release, com aliases `#[deprecated(note = "use ThreadManager")]`, `#[deprecated(note = "use CodexThread")]`, etc. Fonte: `https://github.com/openai/codex/blob/main/codex-rs/core/src/lib.rs`.
- O **app-server**, sim, é a superfície de integração documentada e oficial: "app-server is the interface Codex uses to power rich clients" (`https://developers.openai.com/codex/app-server/`).
- A OpenAI fornece `codex app-server generate-ts --out DIR` e `codex app-server generate-json-schema --out DIR`; os artefatos são **específicos da versão executada**. Fonte: docs oficiais e README histórico do app-server (`https://github.com/openai/codex/blob/rust-v0.80.0/codex-rs/app-server/README.md`).
- Mesmo os artefatos gerados têm bugs: issue #61040 (schema de `thread/timeline/list` usa `snake_case` onde o wire usa `camelCase`) e #61068 (tipo TypeScript gerado exige campo `text_elements` que o server aceita omitir), ambos em 0.167.2/0.170.0-alpha.2. Fonte: `https://github.com/openai/codex/issues/61040`, `https://github.com/openai/codex/issues/61068`.
- A API muda de verdade entre versões: `thread/rollback` **foi removido** do app-server; use `thread/revert`. `approval_policy = "untrusted"` não é mais suportado; `on-failure` está deprecado. Fonte: README atual do app-server e config reference.

**Conclusão:** trate o protocolo JSONL do app-server como a única fronteira estável o suficiente, regenere schemas a cada upgrade e nunca linque contra `codex-core` diretamente.

---

## 3. Tabela comparativa A × B × H

Legenda: 🟢 bom / 🟡 aceitável / 🔴 ruim.

| Critério | **A** — musl oficial no proot | **B** — build bionic `aarch64-linux-android` | **H** — cdylib/JNI in-process |
|---|---|---|---|
| Tamanho do APK | 🟢 APK pequeno; payload baixado em runtime (82–112 MiB compactado); rootfs separado | 🟡 APK um pouco maior (`.so` nativo), mas evita baixar o binário; ainda precisa toolchain e helpers | 🔴 `.so` embutido + dependências (V8, OpenSSL) inflam APK; sem ganho real sobre B |
| Tempo de partida | 🟡 proot + extração + config + MCP startup (default ~1 s de graça) → segundos | 🟢 sem proot, startup nativo mais rápido | 🟢 teoricamente o mais rápido, mas inicialização de runtime dentro da JVM é complexa |
| Overhead ptrace | 🔴 real; todo syscall do agente passa por ptrace (relatos de "multiple-X slowdown" em I/O; issue de performance do PRoot aberta desde 2017) | 🟢 nenhum ptrace para o Codex | 🟢 nenhum ptrace |
| RAM / bateria | 🟡 2 processos (proot + codex) + SQLite/V8; agravado por TUI redraw se usado (~30% CPU em Termux, issue #37706) | 🟡 1 processo Codex + helpers; ainda V8/SQLite | 🔴 tudo dentro do processo do app: picos de RAM e GC/JNI, e nenhum isolamento |
| Custo por release do Codex | 🟢 trocar URL/sha da release; regen schema; rodar smoke test | 🔴 rebuild completo: toolchain, `rusty_v8` do fonte, patches em `cc`/`v8`, flag `-lgcc`, toolchain >1.98 para file locking | 🔴 tudo de B **mais** manter wrapper JNI/ABI a cada release |
| Estabilidade da API | 🟢 usa a interface documentada (app-server JSONL) | 🟢 idem | 🔴 dependeria de `codex-core` (interno) ou de shim C próprio |
| Sandbox / aprovações | 🟡 sandbox do Codex quebrado sob proot → `danger-full-access` + aprovações na UI | 🔴 sandbox **também** quebrado em Android nativo ("Bad system call", issue #55986) | 🔴 idem + sem processo para conter falhas |
| Licenças | 🟡 Apache-2.0 (Codex) + **GPL-2.0+ (proot)** — exige compliance | 🟢 Apache-2.0/MIT/V8; sem GPL do proot (se o proot ficar só para comandos do agente, ainda o distribua) | 🟡 idem B |
| Risco de crash do Rust derrubar o app | 🟢 **baixo**: app-server é outro processo; crash = reconectar | 🟢 baixo, se mantido como processo separado | 🔴 **alto**: panic cross-FFI aborta o processo (Nomicon: "panic will cause the process to safely abort"; `catch_unwind` não pega abort) |

---

## 4. Opção A — análise detalhada (plano base)

### 4.1 O que funciona

Há relatos consistentes de que **CLI + auth + Git + sockets + subprocessos funcionam** em Debian via `proot-distro` no Android, com o binário musl aarch64 oficial. O doctor report na issue #36318 mostra o instalador standalone em `/data/data/.../releases/0.145.0-aarch64-unknown-linux-musl/bin/codex` e componentes (auth, state DB, bundled `rg`) operacionais. Fonte: `https://github.com/openai/codex/issues/36318`.

### 4.2 O que **não** funciona: o sandbox

Três issues abertas/recentes, em versões diferentes (0.142 → 0.166), demonstram que não é caso isolado:

- **#47402** (0.156.0, Debian 13 under proot): `codex sandbox linux -- /bin/pwd` falha com `error building bubblewrap command: cannot establish app-server socket mount isolation`; bwrap manual falha com `Creating proc failed: File exists`. **Workaround confirmado: aprovar execução fora do sandbox ou usar full access.** Fonte: `https://github.com/openai/codex/issues/47402`.
- **#58414** (0.166.0, Ubuntu 22.04 under proot): comandos no sandbox terminam com **exit 182 sem diagnóstico**; com `--sandbox danger-full-access` funcionam. Fonte: `https://github.com/openai/codex/issues/58414`.
- **#30153** (0.142.2): `bwrap: fchdir to oldroot: No such file or directory`. Citada em #47402.
- Relação: o erro vem da validação de mount aliases do socket do app-server em `codex-rs/linux-sandbox/src/daemon_mounts.rs`, que lê `/proc/self/mountinfo` — o proot apresenta uma visão sintética de `/proc` sobre a mount table real do Android.

**Decisão de configuração para A:** aceitar `danger-full-access` no Codex e **reimplementar o limite de confiança na UI**, com aprovação humana por comando/diff. Documentar ao usuário que o sandbox interno do Codex está desligado — não fingir que ele está ativo.

### 4.3 Custo de inicialização e recursos (estimativas a validar no device)

- Start = `proot` (binds + loader) + extração/verificação do binário (primeira vez) + config load + MCP startup grace (default `mcp_optional_startup_grace_ms = 1000`) + catalog de modelos. Ordem de grandeza: **1–5 s**, não milissegundos. Meça no seu Pixel/device antes de prometer "instantâneo".
- RAM: processo do proot + processo do codex-app-server + SQLite (`state_5.sqlite`, `logs_2.sqlite`, etc.) + feature flags (~30 habilitadas em relatórios doctor) + V8 para code-mode. O app-server publica assets separados; prefira `codex-app-server-aarch64-unknown-linux-musl` (61,7 MiB zst) se o subcomando `codex app-server` não trouxer dependências adicionais — **valide com smoke test**, pois o CLI pode resolver recursos (bundled `rg`, helpers) relativos ao próprio executável.
- Bateria: use `capabilities.optOutNotificationMethods` no `initialize` para suppressar notificações que a UI não consome (ex.: `thread/started`, `item/agentMessage/delta` se você renderiza por poll), e desligue `check_for_update_on_startup` (update checker é uma das checagens do doctor).

### 4.4 Overhead do ptrace — o que dá para afirmar com honestidade

- O PRoot funciona interceptando syscalls via `ptrace(2)` e reescrevendo argumentos/retornos; não existe número universal de slowdown, e relatos confiáveis falam em **"multiple-X slowdown"** em workloads sensíveis a syscalls (discussão Termux/HN) e em **~25% de CPU** do próprio proot em certos cenários (issue #124, aberta desde 2017). Fonte: `https://github.com/proot-me/PRoot/issues/124`.
- O fork do Termux aplica patches e usa **aceleração ptrace com seccomp mode 2 / new syscall order** (visível em logs `proot info`), o que reduz o custo mas não o elimina. Fonte: `https://github.com/termux/proot/issues/78`.
- Na prática do OpenCodex, o gargalo real tende a ser **I/O do workspace dentro do rootfs** (`git status`, `rg`, leitura de arquivos), não o modelo. Mitigue com binds diretos do diretório de trabalho do usuário para dentro do proot e mantenha o rootfs mínimo.

---

## 5. Opção B — análise detalhada

### 5.1 O que existe hoje

O fork `DioNanos/codex-termux` (`@mmmbuto/codex-cli-termux`) chegou ao **fim de vida**: o README diz explicitamente "Codex is finally an official Termux package" e redireciona para `pkg install codex`. Fonte: `https://github.com/DioNanos/codex-termux/blob/main/README.md`.

O pacote oficial `termux-packages/packages/codex` (versão 0.172.0 no build script consultado) compila `codex-cli`/`codex` e `codex-code-mode-host` para o target Android. **O build.sh mostra o custo real:**

- remove `rust-toolchain.toml` porque o upstream pinou Rust 1.95.0, que **predata o file locking em Android** (rust-lang/rust#157038, apenas 1.98+) — o Termux usa toolchain própria;
- `cargo vendor` + patch em `vendor/cc` (dois patches) e em `vendor/v8` (patch de busca de arquivos com sufixo de target);
- substitui `v8 = { git = ... }` por caminho local e injeta `cc = { path = "./vendor/cc" }`;
- **compila `librusty_v8` do zero** com GN/Ninja contra o NDK, com `V8_FROM_SOURCE=1`, `CARGO_FEATURE_SIMDUTF=1`, `android_ndk_api_level`, `use_jumbo_build=true` e patches adicionais;
- no aarch64, adiciona `-C link-arg=$( $CC -print-libgcc-file-name )` por causa de `__clear_cache` indefinido;
- exclui arquiteturas `arm` e `i686`.

Fonte: `https://github.com/termux/termux-packages/blob/master/packages/codex/build.sh`.

Cada release novo do Codex pode mudar `Cargo.lock`, versão do V8, flags e patches — ou seja, **o custo Se repete a cada release**, ao contrário de A.

### 5.2 Problemas específicos de Android que o build não resolve

- **#26277** (`codex exec` em Termux): `failed to initialize in-process app-server client: lock() not supported`. Causa: `file.lock()` em `app-server-transport/src/transport/unix_socket.rs`, `flock(2)` retorna `ENOTSUP` em `/data`. O patch proposto (`#[cfg(not(target_os = "android"))]`) já existe em outros dois pontos do código. **Fechada como "Not planned" em 29/11/2026** — ou seja, não espere fix upstream. Fonte: `https://github.com/openai/codex/issues/26277`.
- **#55986** (0.163.0, Android 10 ARM64 nativo): `codex --version` funciona, mas o CLI interativo sai com **"Bad system call"**; com `--sandbox danger-full-access` o TUI renderiza, mas a sessão não fica estável. Fonte: `https://github.com/openai/codex/issues/55986`.
- **#37262**: npm recusa o pacote `@openai/codex-linux-arm64` com `EBADPLATFORM` porque `process.platform = "android"` — relevante se você pensou em distribuir via npm no app. Fonte: `https://github.com/openai/codex/issues/37262`.
- **#37706**: TUI em Termux gasta ~30% CPU em redraws a 31 fps enquanto espera background terminal; não é problema do app-server, mas mostra que build "nativo" não significa eficiente em bateria. Fonte: `https://github.com/openai/codex/issues/37706`.

**Conclusão B:** o ganho de startup e a remoção do ptrace são reais, mas você troca um problema (overhead) por outro (manutenção de toolchain + patches + sandbox continua sem solução). Só vale quando houver métrica mostrando que o ptrace é o gargalo **e** houver capacidade de manter um fork/build pipeline por release.

---

## 6. Opção H — análise detalhada (cdylib/JNI)

- O caminho técnico existe em geral: Rust com `crate-type = ["cdylib"]`, `#[no_mangle] extern "C"` e JNI (`https://doc.rust-lang.org/nomicon/ffi.html`). Mas nada disso é oferecido/suportado pelo Codex: you teria que escrever e manter seu próprio shim sobre `codex-core`, cuja API é interna e muda a cada release.
- **Risco de crash:** o Nomicon é explícito — se um panic encontra uma fronteira ABI que não permite unwinding, "panic will cause the process to safely abort"; `catch_unwind` só pega panics com unwinding, não aborts. `panic=abort` aborta sempre. Dentro do processo do app, isso é **crash do app**, não do serviço. Fonte: `https://doc.rust-lang.org/nomicon/ffi.html#ffi-and-unwinding`.
- Outros problemas: logging/stdout do Codex compete com a JVM; V8 e Tokio multi-thread dentro do processo; ciclo de vida de `JNIEnv`/threads anexadas; compatibilidade de ABI do `.so` com cada API do Android; e nenhum isolamento de memória entre o agente e a UI.
- Mesmo o "modelo B como lib" (`.so` carregado por um helper separado) não melhora nada em relação a B como executável e adiciona os riscos acima.

**Conclusão H:** rejeitada. Não há benefício que compense a perda de isolamento e o custo de API.

---

## 7. Protocolo do app-server — o que o cliente Kotlin precisa implementar

Fontes primárias: documentação oficial `https://developers.openai.com/codex/app-server/` (inclui versão Markdown em `.md`) e README histórico `https://github.com/openai/codex/blob/rust-v0.80.0/codex-rs/app-server/README.md`; README atual (notas de mudanças) `https://github.com/openai/codex/blob/main/codex-rs/app-server/README.md`.

### 7.1 Transporte e framing

- É **JSON-RPC 2.0 bidirecional com o campo `"jsonrpc":"2.0"` omitido no wire**. Transporte padrão: **stdio, newline-delimited JSON (JSONL)** — uma mensagem por linha. WebSocket (`--listen ws://IP:PORT`) é **experimental e unsupported**; Unix socket usa WebSocket com upgrade. Para o OpenCodex, **use stdio**.
- Request: `{"method": "...", "id": <int|string>, "params": {...}}`.
- Response: `{"id": ..., "result": {...}}` ou `{"id": ..., "error": {"code": ..., "message": ...}}`.
- Notification (sem `id`): `{"method": "...", "params": {...}}`.
- O cliente escreve no stdin do processo e lê linhas do stdout; stderr deve ser capturado separadamente para logs (não misturar com o protocolo).

### 7.2 Handshake e ciclo de vida

1. **Sempre primeiro:** `{"method":"initialize","id":0,"params":{"clientInfo":{"name":"opencodex","title":"OpenCodex","version":"..."}}}`. Qualquer método antes disso recebe erro `Not initialized`; um segundo `initialize` recebe `Already initialized`. `clientInfo.name` importa para compliance logs.
2. Em seguida envie a notificação `{"method":"initialized","params":{}}`.
3. `thread/start` (ou `thread/resume`/`thread/fork`) → resposta com `thread.id` e notificação `thread/started`. Novas threads persistentes usam histórico paginado por padrão: carregue com `thread/turns/list` e `thread/items/list`.
4. `turn/start` com `threadId` e `input` (ex.: `[{"type":"text","text":"..."}]`) → resposta com o `turn` inicial e notificações de streaming.
5. Stream: `item/started` → *deltas* → `item/completed`; fim em `turn/completed` com `turn.status` = `completed`, `interrupted` ou `failed`.
6. Cancelamento: `turn/interrupt` com `{threadId, turnId}`; sucesso é `{}`, e o `turn/completed` com `status: "interrupted"` é a confirmação de que a limpeza terminou (inclusive subprocessos).

Exemplo mínimo (uma linha cada):

```json
{"method":"initialize","id":0,"params":{"clientInfo":{"name":"opencodex","title":"OpenCodex","version":"1.0"}}}
{"method":"initialized","params":{}}
{"method":"thread/start","id":1,"params":{"cwd":"/home/user/proj"}}
{"method":"turn/start","id":2,"params":{"threadId":"thr_123","input":[{"type":"text","text":"Explique este diff"}]}}
{"method":"turn/interrupt","id":3,"params":{"threadId":"thr_123","turnId":"turn_456"}}
```

### 7.3 Notificações que a UI deve consumir

| Notificação | Payload útil | Uso na UI |
|---|---|---|
| `thread/started` | `thread` | registrar thread |
| `turn/started` | `turn` com `status: inProgress`, `items: []` | mostrar "pensando" |
| `item/started` | `item` completo (`type`, `id`, `commandExecution`, `fileChange`, `agentMessage`, `reasoning`, `mcpToolCall`, ...) | renderizar bloco imediatamente |
| `item/agentMessage/delta` | `delta` + `itemId` | concatenar em ordem para montar a resposta |
| `item/commandExecution/outputDelta` | chunk de stdout/stderr | terminal virtual (sem TUI) |
| `item/fileChange/outputDelta` | saída do `apply_patch` | log de edição |
| `item/completed` | `item` final (`status`, `exitCode`, `durationMs`, diff) | estado autoritativo do item |
| `turn/completed` | `turn.status`, `turn.error` | encerrar turn; checar `codexErrorInfo` |
| `thread/tokenUsage/updated` | uso de tokens | contador |
| `error` | `{error:{message, codexErrorInfo?, additionalDetails?}}` | erro no meio do turn |

`codexErrorInfo` comuns: `ContextWindowExceeded`, `UsageLimitExceeded`, `Unauthorized`, `SandboxError`, `ResponseStreamDisconnected`, `InternalServerError`.

### 7.4 Pedidos de aprovação (crítico no OpenCodex)

O servidor envia **requests iniciados por ele** (com `id`), e o cliente **deve responder** — é assim que a UI substitui o prompt do terminal:

- `item/commandExecution/requestApproval` — depois de `item/started` com o `commandExecution` contendo `command`, `cwd`, `parsedCmd`, `reason`/`risk`; responder com decisão `accept` | `decline` (com `acceptSettings.forSession` opcional). Depois vem `item/completed` com `status: completed | failed | declined`.
- `item/fileChange/requestApproval` — mostre os `changes` (diffs) e responda `accept`/`decline`.
- O README atual documenta também `item/permissions/requestApproval` e, para checagens humanas gerenciadas, `item/commandExecution/requestApproval` com `kind: "humanCommand"` e `approvalId`, exigindo `initialize` com **`experimentalApi: true` e `requiredHumanApproval: true`**; só `accept`, `decline` e `cancel` são válidos. Se não houver cliente capaz conectado, o comando é **rejeitado**. Fonte: `https://github.com/openai/codex/blob/main/codex-rs/app-server/README.md`.

Na prática, responda ao mesmo `id` com `{"id": <id do request>, "result": {"decision": "accept"}}` (valide a forma exata com o schema gerado da sua versão). **Nunca aprove tudo automaticamente**: com `danger-full-access`, essa resposta é a única barreira.

### 7.5 Schema versionado

```bash
codex app-server generate-json-schema --out ./schemas
# para métodos experimentais, some --experimental (ex.: issue #61040)
codex app-server generate-ts --out ./schemas
```

Gere esses artefatos **dentro do processo de build/CI do OpenCodex a cada atualização do Codex**, commit-os com a versão do release e use-os para validar o parser Kotlin. Isso mitiga o risco de mudanças silenciosas no wire (ver issues #61040/#61068).

### 7.6 Configuração recomendada para proot/Android

`$CODEX_HOME/config.toml` (dentro do rootfs):

```toml
model = "<modelo disponível para a conta>"
sandbox_mode = "danger-full-access"
approval_policy = "on-request"
check_for_update_on_startup = false
```

Notas:

- `sandbox_mode` aceita `read-only | workspace-write | danger-full-access`; `approval_policy` aceita `on-request | never | granular = {...}`. `untrusted` **não é suportado** e `on-failure` está deprecado. Fonte: `https://developers.openai.com/codex/config-reference`.
- `on-request` + UI de aprovação é o mínimo aceitável; `never` só se o usuário fizer opt-in explícito e entender que o sandbox está desligado.
- Prefira overrides por request (`thread/start` / `turn/start` aceitam `sandbox` / `sandboxPolicy` e `approvalPolicy`) para que a UI possa trocar a política por thread sem reescrever arquivos.
- Use `initialize.capabilities.optOutNotificationMethods` para reduzir tráfego/bateria; use `experimentalApi: true` somente quando precisar de um método experimental (e aceite que ele pode mudar).
- O README atual menciona **managed human command checkpoints** (`requirements.toml` com `decision = "prompt-user"`): esses prompts não podem ser satisfeitos por aprovações de sessão/persistentes. Se você usar `requirements.toml`, trate esses comandos como sempre interativos.

---

## 8. Recomendações concretas para o OpenCodex v1

1. **Adote A.** Baixe `codex-app-server-aarch64-unknown-linux-musl.zst` (ou o `codex` completo se precisar do subcomando), verifique sha256/sigstore, armazene em `$CODEX_HOME` dentro do rootfs, e mantenha cache por versão.
2. **Mini rootfs Debian** + binds do workspace do usuário; não embute rootfs no APK. Inclua NOTICE com Apache-2.0 (Codex) e GPL-2.0+ (proot), com oferta de fonte do proot.
3. **Implemente o cliente JSONL em Kotlin** com `initialize` → `initialized` → `thread/start` → `turn/start`; fila de notificações com `item/*` e `turn/completed`; requests de aprovação com botão Aceitar/Recusar/Cancelar. Use `optOutNotificationMethods` para o que a UI não consome.
4. **Desligue o sandbox interno** (`danger-full-access`) de forma explícita e documentada, com banner "sandbox do Codex indisponível neste dispositivo; aprovações protegem cada ação". Ative `approval_policy = "on-request"`.
5. **Pinne a versão do Codex** e regenere schemas na atualização; rode um smoke test automatizado (initialize + thread/start + turn/start com modelo local/mock + turn/interrupt) antes de promover o release no app.
6. **Meça no device**: cold-start (ms), CPU do proot em `git status`/`rg`, RAM pico, e bateria em sessão de 10 min. Defina limiares antes de considerar B.
7. **Reavalie B somente se**: (a) o ptrace for >30% do tempo de turn em tarefas reais; (b) o build Termux publicar artefato pronto para a versão que você usa; e (c) você aceitar manter pipeline de build por release. Mesmo assim, o sandbox continuará sem solução nativa — planeje aprovações na UI de qualquer forma.
8. **Nunca faça H.** Se algum dia quiser reduzir custo de processo, reavalie com um processo helper separado (B), não com JNI.

---

## 9. Fontes

**Documentação oficial OpenAI / repositório**

- App Server (protocolo, transports, initialize, métodos, notificações, schemas): https://developers.openai.com/codex/app-server/ (e variante Markdown: https://developers.openai.com/codex/app-server.md)
- README histórico do app-server (JSONL sem `jsonrpc`, `generate-json-schema`, aprovações, eventos): https://github.com/openai/codex/blob/rust-v0.80.0/codex-rs/app-server/README.md
- README atual do app-server (mudanças recentes, `thread/revert`, human checkpoints): https://github.com/openai/codex/blob/main/codex-rs/app-server/README.md
- Config reference (`sandbox_mode`, `approval_policy`,Features): https://developers.openai.com/codex/config-reference
- README do repo (nomes dos assets musl aarch64, licença): https://github.com/openai/codex/blob/main/README.md
- `codex-core` API interna/deprecações: https://github.com/openai/codex/blob/main/codex-rs/core/src/lib.rs
- Licença Apache-2.0: https://github.com/openai/codex/blob/main/LICENSE
- Política de contribuição (sem PRs externos): https://github.com/openai/codex/blob/main/docs/contributing.md
- Componentes open-source: https://developers.openai.com/codex/open-source

**Releases**

- Lista de releases e tamanhos de assets: https://api.github.com/repos/openai/codex/releases?per_page=12 ; https://github.com/openai/codex/releases/tag/rust-v0.174.0-alpha.9 ; https://github.com/openai/codex/releases/tag/rust-v0.172.0

**Android / Termux / proot**

- Build oficial Termux (patches, V8 do fonte, toolchain): https://github.com/termux/termux-packages/blob/master/packages/codex/build.sh
- Fork Termux EOL: https://github.com/DioNanos/codex-termux/blob/main/README.md
- #26277 — `lock() not supported` (fechada "Not planned"): https://github.com/openai/codex/issues/26277
- #47402 — sandbox mount isolation falha no proot: https://github.com/openai/codex/issues/47402
- #58414 — exit 182 no sandbox, full-access funciona: https://github.com/openai/codex/issues/58414
- #30153 — bwrap `fchdir to oldroot` no proot: https://github.com/openai/codex/issues/30153
- #55986 — "Bad system call" no Android nativo: https://github.com/openai/codex/issues/55986
- #37262 — EBADPLATFORM no npm/Android: https://github.com/openai/codex/issues/37262
- #37706 — CPU do TUI em Termux: https://github.com/openai/codex/issues/37706
- #36318 — doctor report em Termux com binário musl: https://github.com/openai/codex/issues/36318
- PRoot Termux (fork com patches): https://github.com/termux/proot ; PRoot upstream e licença GPL-2.0+: https://github.com/proot-me/PRoot/blob/master/README.rst
- Performance/overhead do PRoot: https://github.com/proot-me/PRoot/issues/124
- Aceleração ptrace/seccomp no fork Termux: https://github.com/termux/proot/issues/78

**Estabilidade dos schemas gerados**

- #61040 (schema errado): https://github.com/openai/codex/issues/61040
- #61068 (tipo TS gerado inválido): https://github.com/openai/codex/issues/61068

**Rust FFI**

- Nomicon — FFI e unwinding/panics: https://doc.rust-lang.org/nomicon/ffi.html

---

*Documento produzido por pesquisa web em 29/11/2026. Nenhum segredo, token ou credencial foi incluído. Números de tamanho são dos assets publicados (compactados); estimativas de tempo/RAM estão marcadas como tal e devem ser medidas no hardware-alvo.*
