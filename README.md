# OpenCodex

App Android nativo (Kotlin + Jetpack Compose) para programar com o agente [Codex](https://github.com/openai/codex) pelo celular — **sem terminal visível**.

O Codex roda em um rootfs Debian arm64 dentro de proot, "por baixo dos panos". A UI mostra apenas chat, cartões de comando, diffs e aprovações.

## Status

- ABI: `arm64-v8a` (APK separado, sem rootfs embutido).
- `minSdk 26`, `targetSdk 28` (decisão documentada em `docs/ARCHITECTURE.md`).
- Ambiente: Debian trixie minbase + Codex oficial `rust-v0.172.0`.
- Releases: APK no Release rolante `nightly`; rootfs no tag `rootfs-v1`.

## Como funciona

1. **Welcome/Setup**: baixa o rootfs (retomável, SHA-256), extrai, instala proot e o binário do Codex, escreve `resolv.conf` e `config.toml`.
2. **Login real**: `account/login/start` com `chatgptDeviceCode` (código + URL exibidos na tela; o app-server gestiona o callback e a renovação de tokens) ou `apiKey`. Tokens ficam no `CODEX_HOME` dentro do rootfs; a chave de API também é gravada no Android Keystore.
3. **Home/Agente**: `thread/list` e `thread/items/list` carregam conversas e histórico reais; `turn/start` transmite eventos `item/*`; `thread/resume` reabre conversas.
4. **Aprovações**: bottom sheet claro; o app responde `item/*/requestApproval` com `accept`/`decline`.
5. **Arquivos**: a árvore vem do workspace real em `/root/workspace` dentro do rootfs; diffs vêm dos itens `fileChange` do agente.

## Build local

Requer JDK 17 e Android SDK (compileSdk 35).

```bash
./gradlew lintRelease testReleaseUnitTest assembleRelease
# APK: app/build/outputs/apk/arm64-v8a/release/app-arm64-v8a-release-unsigned.apk
```

O CI assina o APK com `apksigner`; localmente você pode assinar com seu próprio keystore.

## Instalação no aparelho

Baixe `OpenCodex-arm64.apk` em:
`https://github.com/deivid22srk/OpenCodex/releases/download/nightly/OpenCodex-arm64.apk`

Na primeira abertura, o app baixa o ambiente (~70 MB de rootfs + ~120 MB do Codex). Use Wi-Fi. Um foreground service com notificação mantém o processo vivo durante o download; permita notificações quando o Android perguntar.

### Solução de problemas

- **"SHA-256 não confere"**: o arquivo corrompido é removido automaticamente. Toque em *Tentar novamente*. O hash esperado está fixo no app (`RuntimeConfig.ROOTFS_SHA256`) e os assets do Release `rootfs-v1` são imutáveis.
- **Download interrompido**: o download é retomável por `Range`; se o servidor não honrar, o app recomeça do zero e valida o tamanho total.

## Documentação

- `docs/DESIGN.md` — palette, tipografia e componentes extraídos das imagens.
- `docs/ARCHITECTURE.md` — decisões e limitações.
- `docs/CODEX_LIB_ANALYSIS.md` — por que o binário oficial no proot (opção A) e não uma lib JNI.
- `docs/design/00_AUDIT.md` — auditoria de UI/UX da branch `feat/ui-ux-redesign`.
- `docs/design/01_RESEARCH.md` — pesquisa (M3, WCAG 2.2, NN/g) e decisões com fontes.
- `docs/design/02_DESIGN_SYSTEM.md` — tokens, componentes, motion e regras de acessibilidade.
- `docs/design/BUGS_FOUND.md` — bugs encontrados/corrigidos durante o redesign.
- `docs/design/ITERATION_LOG.md` e `docs/design/reviews/` — loop Criador × Crítico.

## Screenshots

Capturas **renderizadas de verdade** (Roborazzi + Robolectric, JVM — pixels do Compose real, tema pt-BR/EN conforme locale) vivem em [`docs/design/screenshots/`](docs/design/screenshots/): 10 telas em light/dark, variantes com fontScale 1.3 e largura de tablet, sheet de aprovação, painel de recursos e estados de erro/empty.

<p>
  <img src="docs/design/screenshots/home_dark.png" width="220" alt="Home dark">
  <img src="docs/design/screenshots/chat_visual_dark.png" width="220" alt="Chat dark">
  <img src="docs/design/screenshots/setup_dark.png" width="220" alt="Setup dark">
  <img src="docs/design/screenshots/changes_dark.png" width="220" alt="Changes dark">
</p>

Regenerar localmente (JDK 17+ e Android SDK 35; não precisa de emulador):

```bash
./gradlew :app:testDebugUnitTest --no-daemon -Pscreenshots -Dscreenshot.capture=true
# PNGs em docs/design/screenshots/ (26 imagens)
```

Sem `-Pscreenshots`, os testes de screenshot nem compilam no CI — `lintRelease testReleaseUnitTest assembleRelease` segue verde sem baixar as dependências deles (os jars do Robolectric sofrem 429 do Maven Central nos runners do GitHub Actions).


## Provedor externo e Codex local

- **Configurações → Provedor externo**: informe `id`, nome, `base_url`, modelo e (opcionalmente) chave. O app grava `[model_providers.<id>]` no `config.toml` do rootfs e reinicia o Codex passando a chave pela variável `OPENCODEX_PROVIDER_KEY` — nunca no arquivo de config nem em logs.
- **Configurações → Importar codex musl.tar.gz do dispositivo**: escolhe o `.tar.gz` oficial (ou um build próprio) pelo seletor de arquivos do Android; o app extrai o executável para `/usr/local/bin/codex` no rootfs.

### Teste local do protocolo (sem aparelho)

```bash
# Baixe codex-aarch64-unknown-linux-musl.tar.gz do Release do openai/codex e extraia
python3 scripts/local_app_server_smoke.py ./codex-aarch64-unknown-linux-musl
```

O script fala com o `app-server` real usando exatamente os mesmos requests do cliente Kotlin.

## Funcionalidades do Codex já integradas

Painel "Recursos do Codex" (botão na Home ou no chat): escolha de modelo/esforço, modos de aprovação/sandbox, comandos `/`, menção `@` de arquivos, `turn/steer`, renomear/arquivar/fork/apagar conversa e limites de uso. Veja `docs/PARITY.md` para a matriz completa, fontes e pendências.

## Checklist de teste manual (sem aparelho neste ambiente)

- [ ] Install: setup completa, progresso retoma após sair/reabrir.
- [ ] Abrir `codex app-server` e responder `initialize` (ver logs em Configurações > Avançado).
- [ ] Enviar mensagem e receber deltas sem travar a rolagem.
- [ ] Aprovar/negar um comando pelo sheet.
- [ ] Interromper um turno em andamento.
- [ ] Login com conta real (callback `127.0.0.1:1455`), logout e troca de conta.
- [ ] Modelos, comandos `/`, `@files`, steer e gestão de conversas com modelo autenticado.
- [ ] Medir cold start, RAM e consumo de bateria em sessão de 10 min.

Relatórios de validação: `docs/LOCAL_VALIDATION.md`, `docs/CORE_FIXES.md`, `docs/PARITY.md`, `docs/DESIGN.md` e `docs/COORDINATION.md`.

## Licença

MIT para o código do app. Veja `THIRD_PARTY_NOTICES.md` para Codex (Apache-2.0) e proot (GPL-2.0+).
