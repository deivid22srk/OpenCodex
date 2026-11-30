# GitHub — autenticação e uso pelo agente

Este documento descreve como o OpenCodex conecta uma conta GitHub e como o agente
Codex (rodando no rootfs Debian via proot) usa a credencial para **clonar, dar
push, criar repositórios e abrir PRs**.

> Implementação: `app/src/main/kotlin/app/opencodex/github/`.
> Testes JVM: `app/src/test/kotlin/app/opencodex/github/`.

## 1. Modelo de segurança (resumo)

| Regra | Onde é garantida |
|---|---|
| O token **nunca** entra em `config.toml` | `RootfsInstaller.configure()` não conhece GitHub; `GitHubRuntimeEnv` só gera scripts/config com `$GITHUB_TOKEN` |
| O token **nunca** é logado | `GitHubHttp`/`GitHubAuth` não imprimem; `GitHubRuntimeEnvTest` verifica que nenhum artefato contém o valor |
| O token **nunca** fica em URL/histórico | `Authorization: Bearer <token>` em header; `git` recebe via credential helper de ambiente |
| Em repouso: criptografado | `SecureStore` (AES-GCM 256 + AndroidKeyStore) |
| Ao desconectar: apagado | `GitHubAuth.logout()` remove do Keystore + `gh hosts.yml` + helper do `.gitconfig` |
| Sem segredo embutido no APK | device flow usa apenas `client_id` (público); `client_secret` não é necessário |

## 2. Dois caminhos de login

### 2.1 Personal Access Token (recomendado, sem segredo no APK)

1. O usuário cria um token:
   - **Fine-grained**: acesso a `Contents` (read/write), `Pull requests` (read/write),
     `Metadata` (read) e, se for criar repositórios, `Administration` (write).
   - **Classic**: escopos `repo`, `read:org`, `workflow`.
2. Cola o token na tela; `GitHubAuth.loginWithToken()` valida com
   `GET https://api.github.com/user` e só então persiste no Keystore.
3. Escopos concedidos são lidos do header `X-OAuth-Scopes` e exibidos.

Este é o caminho que funciona **sem** `client_id`/`client_secret` e sem backend.

### 2.2 OAuth Device Flow (GitHub OAuth App)

Fluxo oficial (RFC 8628), implementado em `GitHubAuth.loginWithDeviceFlow()`:

```
POST https://github.com/login/device/code      (client_id, scope)
   → device_code, user_code, verification_uri, expires_in, interval
usuário abre https://github.com/login/device e digita user_code
POST https://github.com/login/oauth/access_token
     (client_id, device_code, grant_type=urn:ietf:params:oauth:grant-type:device_code)
   → access_token  (ou error=authorization_pending | slow_down | expired_token | access_denied)
```

Regras implementadas (`GitHubPollingPolicy`, testadas):

- espera **no mínimo** `interval` entre polls (o primeiro poll espera ≥ 5 s);
- cada `slow_down` soma **+5 s** ao intervalo (RFC 8628 §3.5);
- para em `expires_in` (padrão 900 s) → `expired_token`;
- `authorization_pending` continua; `access_denied`/demais encerram com erro localizado.

**Sobre o `client_secret`:** na documentação atual do GitHub, o device flow para
OAuth Apps exige **apenas o `client_id`** — o `client_secret` *não* é necessário
para essa concessão (ele é obrigatório apenas no *web flow*, na troca de
`refresh_token` de apps confidenciais e em endpoints que o exijam). Por isso o
app **não embute segredo algum**: basta configurar um `client_id` público.

> ⚠️ O device flow precisa estar **habilitado** nas configurações do OAuth App
> ("Enable Device Flow"). Caso contrário o GitHub responde `device_flow_disabled`
> (o app mostra `oc_github_error_device_flow_disabled`).

#### Configuração do `client_id`

O `client_id` é público (não é segredo) e pode ser definido de duas formas:

- **Build**: `GitHubDeviceConfig.DEFAULT_CLIENT_ID` em
  `github/GitHubAuth.kt` (vazio por padrão).
- **Runtime**: `Prefs.githubClientId` (Configurações > GitHub) — permite testar
  sem recompilar.

#### Proxy opcional (apps confidenciais / `client_secret`)

Se você **precisa** de um OAuth App confidencial (ex.: tokens com expiração e
`refresh_token`), não coloque o segredo no APK. Suba um proxy mínimo que:

1. recebe `{ client_id, device_code, grant_type }` do app;
2. injeta `client_secret` **no servidor** e chama
   `https://github.com/login/oauth/access_token`;
3. devolve a resposta do GitHub ao app.

No app, configure `Prefs.githubTokenEndpoint` com a URL do proxy. O app nunca
vê nem guarda o segredo. `GitHubDeviceConfig.viaProxy` indica esse modo.
Um esqueleto de proxy (Cloudflare Worker/Node) está em
[`docs/github/PROXY.md`](PROXY.md).

## 3. Injeção no runtime

`RuntimeManager` monta o ambiente do processo `codex app-server` com
(`GitHubRuntimeEnv.env`):

```
GITHUB_TOKEN=<token>
GH_TOKEN=<token>
GIT_TERMINAL_PROMPT=0
GIT_ASKPASS=/bin/true
GIT_CONFIG_COUNT=1
GIT_CONFIG_KEY_0=credential.helper
GIT_CONFIG_VALUE_0=!f() { echo username=x-access-token; echo password=$GITHUB_TOKEN; }; f
```

E `GitHubAuthFiles.install()` grava **sem segredo** no rootfs:

- `/usr/local/bin/opencodex-git-credential` — helper do protocolo `git credential`
  que lê `$GITHUB_TOKEN`;
- `/usr/local/bin/opencodex-gh` — shim `gh` (delega ao `gh` oficial se existir;
  senão cobre `repo create`, `repo list`, `pr create`, `api`, `auth status` via curl);
- `/root/.gitconfig` — aponta `credential.helper` para o script acima.

O app-server reinicia após login/logout para nascer com o ambiente correto.

## 4. Como o agente usa

Dentro do rootfs, o agente pode rodar (aprovação na UI conforme política):

```bash
git clone https://github.com/OWNER/REPO.git
git -C REPO checkout -b feat/minha-mudanca
# ... edita ...
git -C REPO add -A && git -C REPO commit -m "feat: minha mudança"
git -C REPO push -u origin feat/minha-mudanca

# criar repositório
opencodex-gh repo create meu-repo --private
# ou: gh repo create meu-repo --private   (se o gh oficial estiver instalado)

# abrir PR (shim) — base/head explícitos
opencodex-gh pr create --repo OWNER/REPO \
  --title "Minha mudança" --body "Descrição" \
  --base main --head feat/minha-mudanca
```

`gh auth login --with-token` também funciona se `gh` existir; o token já está em
`GH_TOKEN`, então `gh` o usa automaticamente. O credential helper cobre
clone/push mesmo sem `gh`.

## 5. API pública no app

`AppContainer`:

- `container.github` → `GitHubAuth` (`loginWithToken`, `loginWithDeviceFlow`,
  `logout`, `refreshStatus`, `isLoggedIn`, `token()`);
- `container.githubClient()` → `GitHubClient` (`whoAmI`, `listRepos`, `createRepo`).

`AppViewModel` (adições):

- `githubAccount: StateFlow<String?>`
- `githubDeviceFlow: StateFlow<GitHubFlowState>` (`Idle`/`Waiting`/`Success`/`Failed`)
- `githubBusy: StateFlow<Boolean>`
- `githubLogin(token)`, `githubLoginWithDeviceFlow()`, `cancelGitHubDeviceFlow()`,
  `githubLogout()`, `refreshGitHub()`

## 6. Tratamento de erros

Erros são identificadores estáveis (`GitHubFlowError`) mapeados para strings
`oc_github_error_*` (pt-BR em `values/`, inglês em `values-en/`). A tela nunca
mostra stack trace nem token. Nenhuma exceção de rede vira crash: todas são
capturadas e devolvidas como `Result.failure`/estado `Failed`.

## 7. Teste de integração manual (não roda no CI)

Roteiro completo em [`INTEGRATION_TEST.md`](INTEGRATION_TEST.md). Resumo abaixo.

Sem credenciais reais no CI, valide manualmente em um dispositivo:

1. Crie um PAT fine-grained (ou classic com `repo`, `read:org`, `workflow`).
2. Abra o app > configuração de GitHub > cole o token > "Validar e salvar".
3. Confirme: aparece `Conectado como <login>` com os escopos.
4. Peça ao agente: `clone https://github.com/<você>/<repo-de-teste>.git`, edite e
   faça `git push` para um branch novo. Verifique no GitHub.
5. Peça `opencodex-gh repo create teste-opencodex --private` e confirme no GitHub.
6. Abra um PR pelo agente e confirme em `https://github.com/<owner>/<repo>/pulls`.
7. Desconecte no app e confirme: `git push` passa a falhar (helper sem token) e
   `/root/.config/gh/hosts.yml` não existe.

Device flow (se `client_id` configurado):

1. Configure `client_id` (e habilite Device Flow no OAuth App).
2. Toque em "Entrar com o GitHub (device flow)"; confira `user_code` e URL.
3. Autorize no navegador; o app deve passar a "Conectado como …".
4. Teste `access_denied` (cancelar) e expiração (não autorizar por 15 min).

## 8. Fontes consultadas

- Autorizando OAuth Apps (device flow, códigos de erro, `slow_down`, `expires_in`):
  <https://docs.github.com/en/apps/oauth-apps/building-oauth-apps/authorizing-oauth-apps>
- Escopos para OAuth Apps:
  <https://docs.github.com/en/apps/oauth-apps/building-oauth-apps/scopes-for-oauth-apps>
- `GET /user` (identidade + `X-OAuth-Scopes`):
  <https://docs.github.com/en/rest/users/users#get-the-authenticated-user>
- Criar repositório (`POST /user/repos`):
  <https://docs.github.com/en/rest/repos/repos#create-a-repository-for-the-authenticated-user>
- OAuth 2.0 Device Authorization Grant (RFC 8628 §3.5):
  <https://datatracker.ietf.org/doc/html/rfc8628#section-3.5>
- Git credential helpers (`credential.helper`, protocolo `git credential`):
  <https://git-scm.com/docs/gitcredentials>
- GitHub CLI (`GH_TOKEN`, `gh auth login --with-token`):
  <https://cli.github.com/manual/gh_auth_login> e
  <https://cli.github.com/manual/gh_help_environment>

## 9. Pendências de UI (para o sub-agente de UI / agente principal)

O pacote `github/` e o `AppViewModel` estão prontos, mas **nenhuma tela foi
alterada** (fora do escopo). Falta:

- Uma tela/seção "GitHub" (ex.: em `SettingsScreen`) com:
  - campo de PAT + botão "Validar e salvar" → `vm.githubLogin(token)`;
  - botão "Entrar com o GitHub (device flow)" → `vm.githubLoginWithDeviceFlow()`
    (mostrar `GitHubFlowState.Waiting.userCode`/`verificationUri`, botão cancelar
    → `vm.cancelGitHubDeviceFlow()`);
  - estado conectado: `vm.githubAccount` + escopos; botão "Desconectar" →
    `vm.githubLogout()`;
  - lista de repos (`container.githubClient()?.listRepos()`) e criação
    (`createRepo`) — opcional.
- Strings já disponíveis: `oc_github_*` (pt/en).
- Nenhuma mudança em `MainActivity` é estritamente necessária; opcionalmente
  coletar `githubDeviceFlow`/`githubBusy` se a tela for exposta via `Screen`.