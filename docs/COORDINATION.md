# Coordenação dos sub-agentes

## Propriedade de arquivos

| Sub-agente | Branch | Dono |
|---|---|---|
| 1 — UI/UX | `feat/ui-polish` | `ui/theme/**`, `ui/components/**`, `ui/screens/**` (exceto `AppViewModel.kt`), `docs/DESIGN.md`, recursos visuais |
| 2 — Núcleo | `fix/core-stability` | `codex/**`, `runtime/**`, `ui/AppViewModel.kt`, `app/src/test/**`, `scripts/local_app_server_smoke.py`, `docs/CORE_FIXES.md` |
| 3 — Paridade | `feat/codex-parity` | `docs/PARITY.md`, `features/**`, `ui/screens/Feature*.kt`, `MainActivity.kt` (somente wiring), `app/src/test/kotlin/app/opencodex/features/**` |

Orquestrador: `docs/COORDINATION.md`, integração/merge em `main`, CI final e relatório.

## Ordem de integração

1. `fix/core-stability` (base estável de protocolo/turno)
2. `feat/ui-polish` (componentes e tema)
3. `feat/codex-parity` (features novas sobre os componentes)

Após cada merge: `gh workflow run build.yml --ref main` e conferir verde.

**Integração concluída:** UI (merge `350120f`), núcleo (`d23d05b`), paridade (`64b1866`) e wiring final (`git` HEAD). Build final da `main`: run `46306602801` ✅ (`lintRelease`, `testReleaseUnitTest`, `assembleRelease`, assinatura e upload). Smoke local após integração: todos os fluxos validados contra o app-server real.

## Registro de pendências

| # | Problema encontrado | Responsável sugerido | Status |
|---|---|---|---|
| 1 | Execução do proot dentro do sandbox do Android não validada sem aparelho | todos / usuário | aguardando aparelho |
| 2 | Callback OAuth completo com conta real não validado | Sub-agente 2 | aguardando credencial |
| 3 | Jank/RAM/bateria em streaming longo não medidos | Sub-agente 1 | aguardando aparelho |
| 4 | `thread/items/list` não suportado na v0.172 (já contornado com `thread/turns/list`) | Sub-agente 2 | corrigido, testes em andamento |
| 5 | `chatgptDeviceCode` bloqueado em algumas redes (fallback browser implementado) | Sub-agente 2 | validado localmente |

## Regras globais lembradas

- Nenhum terminal visível; logs só em Configurações > Avançado.
- Nenhuma chave em `config.toml`, logs ou `Intent` extras.
- `minSdk 26`, `targetSdk 28`, ABI `arm64-v8a`, sem rootfs no APK.
- Toda chamada ao `app-server` validada contra a v0.172 (schema/binário real).
- commits pequenos, em português; CI verde antes da entrega.
