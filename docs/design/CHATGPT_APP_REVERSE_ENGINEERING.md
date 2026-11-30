# App ChatGPT/Codex (Linux) — engenharia reversa para o OpenCodex

> Fonte: `chatgpt_arm64.deb` (486 MB) fornecido pelo usuário, extraído sem
> `dpkg`/`ar` (parser `ar` em Python + `tarfile`). Conteúdo: **Electron** em
> `/usr/lib/chatgpt/resources/` (`app.asar` 399 MB), mais os binários
> `codex` (309 MB) e **`codex-code-mode-host` (72 MB)**, ambos **ELF aarch64**.

## 1. O que é o app

O `.deb` é o **ChatGPT desktop (Electron)** com o **Codex embutido**. A UI é um
bundle minificado (`app.asar`); os binários de agente são processos Rust
(`codex app-server`) lançados por ele. O app mobile mostrado no print usa a
**mesma linguagem visual**: bolha cinza do usuário, prosa do agente sem bolha,
inline code verde, acento azul, pills de status e chips de `/comando`.

## 2. Design tokens REAIS extraídos do `app.asar`

O bundle usa CSS custom properties `--color-*` com `light-dark(claro, escuro)`:

| Token | Claro | Escuro |
|---|---|---|
| `--color-background-accent-action` | `#007aff` | — (ação primária) |
| `--color-background-accent-action-hover` | `#006ee6` | — |
| `--color-background-accent-action-active` | `#0062cc` | — |
| `--color-text-secondary` | `#5d5d5d` | `#aaa` / `#b4b4b4` |
| `--color-text-tertiary` | `#8f8f8f` | `#aaa` / `#afafaf` |
| `--color-text-success` | `green-700` | `green-200/400` |
| `--color-text-danger` | `red-700` | `red-300` |
| `--color-text-warning` | `orange-700` | `orange-300` |
| `--color-avatar-blue` | `#0485ff` | `--blue-800` |

Família de superfícies (herdada do ChatGPT web, já usada no OpenCodex):
`--main-surface-primary`, `--main-surface-secondary`, `--bg-secondary #303030`,
`--gray-800 #212121`, `--border-default #ffffff26`.

**Conclusão:** o sistema de tema implementado em
`docs/design/CODEX_DESKTOP_REFERENCE.md` (§1) está alinhado com o binário real —
o acento `#007aff` (claro) e o azul `#63a8f8` (escuro) pertencem à mesma rampa.

## 3. Anatomia da tela de conversa (app mobile)

```
┌ header: ←  avatar  │  título da thread            │ ⚙/extensão ┐
│                                                                │
│  prosa do agente (sem bolha, full-width)          [9:30]       │
│                              ┌ bolha usuário (cinza) ┐ [9:30] │
│  prosa do agente com `inline code` verde                       │
│                                                                │
│ [● modelo · esforço]  [⚠ pedir aprovação]        (pills)       │
│ ⟦/new⟧ ⟦/resume⟧ ⟦/fork⟧ ⟦/compact⟧ ⟦/diff⟧   (chips)         │
│ ┌──────────────────────────────────────────┐ (↑ envio)        │
│ │ campo de entrada (sem placeholder)       │                  │
│ └──────────────────────────────────────────┘                  │
└────────────────────────────────────────────────────────────────┘
```

Detalhes que replicamos:
- **Inline code**: monoespaçado, texto de realce sobre fundo `surfaceHigh`.
- **Pills de status** logo acima do composer: modelo · esforço (azul/info) e
  pedir aprovação (amarelo/aviso).
- **Chips de slash-command** em linha única, roláveis.
- **Dica do composer fora do campo**: "Pergunte ao Codex · / comandos · @ arquivos"
  como linha discreta acima das pills, deixando o campo limpo.
- **Envio**: botão circular no acento.

## 4. Execução de comandos e arquivos

O app não desenha um terminal cru: cada item do protocolo vira um **cartão**:

| Item do app-server | Render no app | No OpenCodex |
|---|---|---|
| `commandExecution` | cartão com comando + status + saída (streaming), colapsável | `CommandCard` (`MessageKind.COMMAND`), output em streaming |
| `fileChange` | diff inline (`+`/`−`), colapsável, com contagem | `DiffCard` (`MessageKind.DIFF`), unificado/lado a lado |
| `agentMessage` | prosa markdown full-width | `MarkdownText` |
| aprovação | sheet com "Permitir uma vez / Sempre / Negar" | `ApprovalSheet` |
| estado | pill/fluxo "Working…" com shimmer | `ThinkingDots`/`StreamingCursor` |

Cores de diff vêm dos temas oficiais (`#213A2B` add / `#4A221D` del), já
aplicadas no `DiffCard`.

## 5. Bug funcional: `codex-code-mode-host` ausente

### Sintoma observado pelo usuário
```
Tentei executar `apt --version`, mas o ambiente de comandos falhou ao iniciar:
o executável `/usr/local/bin/codex-code-mode-host` não foi encontrado.
```

### Causa raiz (código-fonte oficial)
`codex` resolve o host em `InstallContext::code_mode_host_program()`
(`codex-rs/install-context/src/lib.rs`):
1. `<dir do codex>/codex-resources/codex-code-mode-host` (se existir);
2. senão **`<dir do codex>/codex-code-mode-host`** (irmão);
3. sem o arquivo, `ProcessOwnedGrpcCodeModeSessionProvider::availability()`
   devolve *"failed to spawn code-mode host … host executable was not found"*.

Como o OpenCodex instala **somente** `codex` em `/usr/local/bin/codex`, o irmão
nunca existia → **toda** execução de shell (`apt`, `git`, `ls`…) falhava.

### Verificação empírica (sem rootfs)
O binário oficial `codex-aarch64-unknown-linux-musl` **roda nativamente no
Termux**. Com ele ao lado do host:

```
$ ./codex --version            → codex-cli 0.172.0
$ ./codex-code-mode-host --help → Usage: codex-code-mode-host [--listen …]
$ ./codex doctor --all         → feature `code_mode_host` … enabled
```

Ou seja: (a) o host é um ELF executável independente (não precisa do rootfs
para *existir*), e (b) `code_mode_host` **já é feature flag padrão** — não é
preciso escrever `[features].code_mode_host` no `config.toml`. O que faltava
era **somente o binário irmão**, que agora é instalado.

### Correção implementada
- `RuntimeConfig.CODE_MODE_HOST_URL` + `…_SHA256` pinado
  (`b6637eba…3840dc68`, asset oficial `codex-code-mode-host-aarch64-unknown-linux-musl.tar.gz`).
- `RootfsInstaller.installCodeModeHost()` baixa, verifica o SHA e grava o
  binário como **`/usr/local/bin/codex-code-mode-host`** (irmão do `codex`),
  com bit de execução. Best-effort no setup (não bloqueia o chat).
- **Auto-reparo**: `RuntimeManager.start()` detecta o host ausente em
  instalações antigas e o instala antes de subir o `app-server`.
- **Configurações → “Reinstalar ambiente (execução de comandos)”** chama o
  mesmo reparo manualmente (`AppViewModel.repairEnvironment`).

> Nota: uma tentativa inicial escreveu `[features] code_mode_host = true` no
> `config.toml`; foi **removida** após o `doctor --all` provar que a flag já é
> padrão (deixá-la seria ruído, não correção).

## 6. Limites conhecidos
- `apt` precisa de rede e de espaço; o host **habilita** a execução, não baixa
  pacotes sozinho.
- O host é musl/aarch64: roda sob o mesmo `proot` do `codex` (não é binário
  Android nativo; depende do rootfs).
- O `app.asar` é minificado; a extração de nomes de componentes é limitada —
  priorizamos os **tokens CSS** e o **fluxo de itens do protocolo**, que são
  estáveis e verificáveis.

## 7. Fontes
- `chatgpt_arm64.deb` → `usr/lib/chatgpt/resources/{app.asar,codex,codex-code-mode-host}`.
- `openai/codex` @ main: `install-context/src/lib.rs` (`code_mode_host_program`,
  `CODE_MODE_HOST_EXECUTABLE_NAME`), `core/src/code_mode_host.rs`,
  `core/src/thread_manager.rs` (`with_host_program`), `app-server/src/code_mode_host.rs`.
- Release `rust-v0.172.0`: assets `codex-…` e `codex-code-mode-host-…` (sha256 conferido).