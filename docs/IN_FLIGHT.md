# Frentes em andamento (handoff)

> Registro para não perder contexto entre merges. Atualizar ao integrar cada frente.

## 1) Redesign visual (sub-agente, escopo `ui/**`)
- **Motivação**: o dono considera a UI "feia e atrasada"; a regra antiga
  (replicar o Codex) limitava a evolução → ver `docs/design/UI_POLICY.md` (v2).
- **Escopo**: `ui/**`, `res/**`, `build.gradle.kts`, `THIRD_PARTY_NOTICES.md`,
  `docs/design/VISUAL_REWORK.md`.
- **Entrega esperada**: sistema visual mais rico, chat/células de código/diff
  refinados, motion, estados completos; dependências visuais permitidas.
- **Integração**: agente principal revisa (a11y ≥ 48 dp, AA, reduzir-motion),
  roda CI e faz merge.

## 2) Login real com GitHub (sub-agente, escopo `github/**`, `data/**`, `runtime/**`)
- **Objetivo**: após login, a IA clona/pusha/cria repo/abre PR.
- **Fluxo**: PAT (fine-grained/classic) como caminho sem segredo embutido;
  device flow OAuth opcional atrás de proxy configurável (nunca guardar
  `client_secret` no APK).
- **Injeção**: `GITHUB_TOKEN`/`GH_TOKEN` + `credential.helper` no env do proot
  (`RuntimeManager`), **nunca** em `config.toml`/logs; token no `SecureStore`.
- **API**: `GitHubAuth`/`GitHubClient` no `AppContainer`; adições no `AppViewModel`.
- **Docs**: `docs/github/AUTH.md`.

## 3) Customize: plugins e skills (sub-agente, escopo `customize/**`, `codex/**` aditivo)
- **Não é API do ChatGPT**: são métodos do próprio `app-server` do Codex
  (`app-server-protocol/src/protocol/common.rs`):
  `skills/list`, `skills/extraRoots/set`, `skills/config/write`,
  `plugin/{list,search,installed,read,install,uninstall,skill/read,share/*}`,
  `hooks/list`.
- **Fallback** se `skills/list` indisponível: ler `$CODEX_HOME/skills/**/SKILL.md`.
- **Entrega**: repositório/viewmodel com `StateFlow` + busca + instalar/remover,
  contrato para a tela em `docs/customize/INTEGRATION.md`.

## Regras de integração
- Cada frente entrega no working tree; o **agente principal** commita, roda
  `build.yml` e só faz merge se estiver **verde**.
- Nenhum segredo em arquivo/log/histórico.
- Se um sub-agente pedir mudanças em arquivos fora do escopo dele
  (`AppContainer`, `AppViewModel`, `MainActivity`, tela), o principal aplica.