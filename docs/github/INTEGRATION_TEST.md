# GitHub — teste de integração manual

Este teste **não roda no CI** (exige credenciais reais). Execute em um
dispositivo/emulador com o app instalado.

## Pré-requisitos

- Conta GitHub.
- Um repositório de teste (pode ser criado pelo próprio teste).

## A. Personal Access Token (caminho principal)

1. Crie um token:
   - Fine-grained: `Contents` (RW), `Pull requests` (RW), `Metadata` (R);
     `Administration` (W) se for criar repositórios.
   - Classic: `repo`, `read:org`, `workflow`.
2. No app: abra a seção GitHub, cole o token e toque em **Validar e salvar**.
3. Esperado: `Conectado como <login>` e os escopos aparecem.

## B. Operações do agente (no chat)

Peça ao agente, em sequência, e confirme cada passo no GitHub:

```bash
# 1. clonar
git clone https://github.com/<voce>/<repo-teste>.git
# 2. branch + commit + push
git -C <repo-teste> checkout -b teste-opencodex
echo hi > <repo-teste>/HELLO.md
git -C <repo-teste> add -A && git -C <repo-teste> commit -m "test: opencodex"
git -C <repo-teste> push -u origin teste-opencodex
# 3. criar repositório (shim)
opencodex-gh repo create opencodex-demo --private
# 4. abrir PR
opencodex-gh pr create --repo <voce>/<repo-teste> \
  --title "Test: OpenCodex" --body "PR automático" --base main --head teste-opencodex
```

Esperado: clone/push autenticados (sem prompt), repositório e PR aparecem no GitHub.

## C. Device flow (se `client_id` configurado)

1. Configure `githubClientId` (e habilite **Device Flow** no OAuth App).
2. Toque em **Entrar com o GitHub (device flow)**.
3. Copie `user_code`, abra `https://github.com/login/device`, autorize.
4. Esperado: app passa a `Conectado como …`.
5. Casos negativos:
   - Cancelar no navegador → `oc_github_error_access_denied`.
   - Não autorizar por 15 min → `oc_github_error_expired_token`.
   - `client_secret` não é usado (device flow só precisa de `client_id`).

## D. Logout

1. Toque em **Desconectar**.
2. Esperado:
   - `git push` passa a falhar (helper sem `GITHUB_TOKEN`);
   - `~/.config/gh/hosts.yml` não existe no rootfs;
   - ao reiniciar o app, continua desconectado.

## E. Verificações de segurança

- `grep -R "<token>" app/src/main` **não** encontra nada (o valor não está no código).
- `config.toml` do rootfs não contém o token.
- Logs do app (Configurações > Avançado) não contêm o token.
- `ps`/`/proc/<pid>/environ` do proot só é acessível ao próprio app.

## F. Smoke local sem rede (CI/dev)

`python3 scripts/opencodex_gh_smoke.py` valida o shim `opencodex-gh` contra um
mock HTTP local (`api`, `repo create`, `repo list`, `pr create`, `auth status`).