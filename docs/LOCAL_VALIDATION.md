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

## 5. O que ainda exige aparelho com o app instalado

- Execução do proot dentro do sandbox do Android (o binário musl sozinho roda, mas o `proot` ainda não foi testado dentro do app).
- Fluxo OAuth completo com conta real (callback, renovação de tokens).
- Aprovações e interrupção de turno com um modelo autenticado.
- Métricas de cold start / RAM / bateria.
