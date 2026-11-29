# Validação local (sem aparelho) — 29/11/2026

Executamos o binário oficial `codex-aarch64-unknown-linux-musl` da release `rust-v0.172.0`
diretamente no dispositivo ARM64 (Termux), ou seja, **o app-server real**, não um mock.

## 1. Binário

```
$ ./codex-aarch64-unknown-linux-musl --version
codex-cli 0.172.0
```

## 2. Handshake e métodos usados pelo cliente Kotlin

`python3 scripts/local_app_server_smoke.py ./codex-aarch64-unknown-linux-musl`

Saída real (resumida):

```
OK: initialize, initialized, account/read, thread/list, model/list, thread/start
thread: 01a228b4-c39f-72c0-9b8a-8e74daab6d03
model: gpt-6.2-sol
```

`initialize` respondeu:

```json
{"id":0,"result":{"userAgent":"opencodex/0.172.0 (Linux Unknown; aarch64) xterm-256color (opencodex; 0.1.0)","codexHome":".../.codex","platformFamily":"unix","platformOs":"linux"}}
```

## 3. Login

- `account/login/start` com `{"type":"apiKey","apiKey":"sk-FAKE-TEST-KEY"}` →
  `{"id":1,"result":{"type":"apiKey"}}` ✅
- `chatgptDeviceCode` → neste ambiente retornou
  `{"error":{"code":-32603,"message":"failed to request device code: error sending request for url (https://auth.openai.com/api/accounts/deviceauth/usercode)"}}`.
  Por isso o app tenta o fallback `chatgpt` (browser):
  `{"id":1,"result":{"type":"chatgpt","loginId":"9b592b49-...","authUrl":"https://auth.openai.com/oauth/authorize?...redirect_uri=http%3A%2F%2F127.0.0.1%3A1455%2Fauth%2Fcallback..."}}` ✅
  O callback em `127.0.0.1` é permitido pelo `network_security_config.xml` e servido pelo app-server dentro do proot.

## 4. Histórico — descoberta importante

`thread/items/list` respondeu `-32601 "thread/items/list is not supported yet"` na v0.172.0.
O cliente Kotlin passou a usar `thread/turns/list` com `itemsView:"full"` (com `thread/items/list` como fallback).
`thread/turns/list` antes da primeira mensagem responde
`"thread ... is not materialized yet; thread/turns/list is unavailable before first user message"` — a UI trata isso como histórico vazio.

## 4.1 Pipeline proot + rootfs real (validado no próprio aparelho, fora do sandbox do app)

Extraímos o `rootfs-debian-arm64.tar.gz` publicado e executamos **exatamente** a linha de comando montada por `RuntimeManager.buildCommand()`, com o `proot` do Termux e o binário oficial do Codex dentro do rootfs:

```
CMD: proot --kill-on-exit --link2symlink -0 -r <rootfs> -b /dev -b /proc -b /sys \
     -w /root/workspace /usr/bin/env -i HOME=/root LANG=C.UTF-8 TERM=dumb \
     PATH=/usr/local/bin:/usr/bin:/bin CODEX_HOME=/root/.codex \
     /usr/local/bin/codex app-server --listen stdio://
<- id 0 {"result":{"userAgent":"opencodex/0.172.0 (Debian 13.0.0; aarch64) dumb ...","codexHome":"/root/.codex",...}}
<- id 1 {"result":{"account":null,"requiresOpenaiAuth":true,...}}
<- id 2 {"result":{"data":[],...}}
<- id 3 {"result":{"data":[{"id":"gpt-6.2-sol",...}],...}}
<- id 4 {"result":{"thread":{"id":"01a22907-...","environments":[{"cwd":"/root/workspace"}]}}}
PROOT PIPELINE OK: initialize/account/read/thread/list/model/list/thread/start dentro do rootfs via proot
```

Isso confirma que o rootfs publicado, o `resolv.conf`, o `config.toml`, o binário `musl` e a invocação do proot estão corretos. **Ainda não** prova o `execve` dentro do sandbox da app Android (contexto SELinux diferente do Termux).

### Descoberta da extração

Ao extrair o rootfs com `tar` neste ambiente, hardlinks falharam com `Permission denied` (`usr/bin/perl` → `perl5.40.1`) e nós de dispositivo falharam com `Operation not permitted`. O `TarExtractor` do app já pulava device nodes, mas só tentava `Os.link` para hardlinks; agora faz **fallback para cópia** quando `link(2)` é negado, e remove symlinks parciais antes de recriá-los em uma retomada.

## 5. O que ainda exige aparelho com o app instalado

- Execução do proot dentro do sandbox do Android (o binário musl sozinho roda, mas o `proot` ainda não foi testado dentro do app).
- Fluxo OAuth completo com conta real (callback, renovação de tokens).
- Aprovações e interrupção de turno com um modelo autenticado.
- Métricas de cold start / RAM / bateria.
