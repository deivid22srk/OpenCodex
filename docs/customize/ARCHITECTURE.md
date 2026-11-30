# Customize (skills, plugins, hooks) — arquitetura

> Implementação: `app/src/main/kotlin/app/opencodex/customize/` (lógica) e
> `app/src/main/kotlin/app/opencodex/codex/CustomizeProtocol.kt` + adições em
> `CodexClient.kt` (protocolo). Testes JVM: `app/src/test/kotlin/app/opencodex/customize/`.
> Contrato para a tela: [`INTEGRATION.md`](INTEGRATION.md).

Este documento responde: de onde vêm os dados, **quais métodos JSON-RPC** são usados,
o que existe na versão instalada, o que é remoto vs local, limites e o que a tela precisa.

## 1. O que é "Customize"

O Codex Desktop tem uma área **Customize** com três abas: **Skills**, **Plugins** e
**Hooks**. No OpenCodex isso é exposto pela tela `CustomizeScreen` (a criar), que
consome `CustomizeRepository`/`CustomizeViewModel`.

**Não existe API escondida do ChatGPT aqui.** Tudo é o JSON-RPC do próprio
`codex app-server`, o mesmo processo/transporte (JSONL sobre stdio via proot) que o
`CodexClient` já usa para threads, turnos e aprovações.

## 2. Fontes de verdade (código do Codex)

Versão fixada: `RuntimeConfig.CODEX_VERSION = "0.172.0"` →
tag `rust-v0.172.0` em `openai/codex`.

| O quê | Arquivo |
|---|---|
| Registro de métodos (nomes no fio) | [`codex-rs/app-server-protocol/src/protocol/common.rs`](https://github.com/openai/codex/blob/rust-v0.172.0/codex-rs/app-server-protocol/src/protocol/common.rs) |
| Tipos de skills/plugins/hooks (params/responses) | [`.../protocol/v2/plugin.rs`](https://github.com/openai/codex/blob/rust-v0.172.0/codex-rs/app-server-protocol/src/protocol/v2/plugin.rs) |
| Busca de plugins (paginada) | [`.../protocol/v2/plugin_search.rs`](https://github.com/openai/codex/blob/rust-v0.172.0/codex-rs/app-server-protocol/src/protocol/v2/plugin_search.rs) |
| Implementação de skills/hooks | [`codex-rs/app-server/src/request_processors/catalog_processor.rs`](https://github.com/openai/codex/blob/rust-v0.172.0/codex-rs/app-server/src/request_processors/catalog_processor.rs) |
| Implementação de plugins | [`.../request_processors/plugins.rs`](https://github.com/openai/codex/blob/rust-v0.172.0/codex-rs/app-server/src/request_processors/plugins.rs) e [`.../plugins/search.rs`](https://github.com/openai/codex/blob/rust-v0.172.0/codex-rs/app-server/src/request_processors/plugins/search.rs) |
| Gate de métodos experimentais | [`.../app-server-protocol/src/experimental_api.rs`](https://github.com/openai/codex/blob/rust-v0.172.0/codex-rs/app-server-protocol/src/experimental_api.rs) + [`.../app-server/src/message_processor.rs`](https://github.com/openai/codex/blob/rust-v0.172.0/codex-rs/app-server/src/message_processor.rs) |
| Descoberta de roots de skills em disco | [`codex-rs/ext/skills/src/host_roots.rs`](https://github.com/openai/codex/blob/rust-v0.172.0/codex-rs/ext/skills/src/host_roots.rs) |
| Parser de frontmatter `SKILL.md` | [`codex-rs/skills/src/parser.rs`](https://github.com/openai/codex/blob/rust-v0.172.0/codex-rs/skills/src/parser.rs) |
| Config de skills (`enabled`) | [`codex-rs/config/src/skills_config.rs`](https://github.com/openai/codex/blob/rust-v0.172.0/codex-rs/config/src/skills_config.rs) |
| Códigos de erro JSON-RPC | [`codex-rs/app-server/src/error_code.rs`](https://github.com/openai/codex/blob/rust-v0.172.0/codex-rs/app-server/src/error_code.rs) |

O smoke test humano (`scripts/local_app_server_smoke.py`, do outro sub-agente) fala o
mesmo protocolo e pode servir para reproduzir manualmente.

## 3. Métodos usados (confirmados na 0.172.0)

Todos os nomes abaixo casam **exatamente** com `client_request_definitions!` em
`common.rs`. Parâmetros em **camelCase** (não há `snake_case` no fio).

### Skills

| Método | Params | Response | Notas |
|---|---|---|---|
| `skills/list` | `{ cwds?: string[], forceReload?: bool }` | `{ data: [ { cwd, skills: [SkillMetadata], errors: [{path,message}] } ] }` | `cwds` vazio = cwd da sessão. `forceReload` limpa cache do servidor. |
| `skills/config/write` | `{ path?: string, name?: string, enabled: bool }` | `{ effectiveEnabled: bool }` | **Exatamente um** de `path`/`name` — o handler rejeita ambos ou nenhum (`invalid_params`). |
| `skills/extraRoots/set` | `{ extraRoots: string[] }` | `{}` | Roots absolutos adicionais (ex.: skills fora do `$CODEX_HOME`). |
| `fs/readFile` | `{ path: string }` | `{ dataBase64: string }` | Usado para pré-visualizar `SKILL.md` sem acesso direto ao disco. |

`SkillMetadata` (v2): `name`, `description`, `shortDescription?`, `interface?`
(`displayName`, `shortDescription`, …), `dependencies?`, `path` (string — ver §6),
`scope` (`user|repo|system|admin`), `enabled`, `pluginId?`.

### Plugins

| Método | Params | Response | Notas |
|---|---|---|---|
| `plugin/list` | `{ cwds?, marketplaceKinds?, forceRefetch? }` | `{ marketplaces:[{name,path?,interface?,plugins:[PluginSummary]}], marketplaceLoadErrors, featuredPluginIds }` | **Omitir** `marketplaceKinds` habilita o catálogo remoto global implícito (`include_global_remote = !explicit_marketplace_kinds`). |
| `plugin/installed` | `{ cwds?, installSuggestionPluginNames? }` | `{ marketplaces, marketplaceLoadErrors }` | Só instalados (+ sugestões). |
| `plugin/search` | `{ searchTerm, scope?, cwds?, cursor?, limit? }` | `{ data:[{plugin, marketplaceName, marketplacePath?}], nextCursor }` | **Experimental** — exige `capabilities.experimentalApi`. Paginação por `cursor`. `limit` default 16, máx 1000. Resultados locais vêm todos na 1ª página. |
| `plugin/read` | `{ marketplacePath? \| remoteMarketplaceName?, pluginName }` | `{ plugin: PluginDetail }` | Exatamente um dos seletores de marketplace. |
| `plugin/install` | `{ marketplacePath? \| remoteMarketplaceName?, pluginName, installAttemptId? }` | `{ authPolicy: "ON_INSTALL"\|"ON_USE", appsNeedingAuth: [AppSummary] }` | O app-server baixa/materializa, escreve config, liga MCP OAuth e carrega hooks/skills. **Não reimplementar.** |
| `plugin/uninstall` | `{ pluginId }` | `{}` | Aceita id local `nome@marketplace` **ou** id remoto. |
| `plugin/skill/read` | `{ remoteMarketplaceName, remotePluginId, skillName }` | `{ contents: string \| null }` | Só skills de plugins **remotos**. |

`PluginSummary` (v2): `id`, `remotePluginId?`, `version?`, `localVersion?`, `name`,
`shareContext?`, `source` (`{type: "local"|"git"|"npm"|"remote", …}`), `installed`,
`installedAt?`, `enabled`, `installPolicy` (`AVAILABLE|NOT_AVAILABLE|INSTALLED_BY_DEFAULT`),
`installPolicySource?`, `mustShowInstallationInterstitial?`, `authPolicy`
(`ON_INSTALL|ON_USE`), `availability` (`AVAILABLE` — alias `ENABLED` — ou
`DISABLED_BY_ADMIN`), `disabledReason?`, `eligiblePlanTypes?`, `interface?`
(`displayName`, `shortDescription`, `capabilities`, …), `keywords`.

### Hooks (somente leitura)

| Método | Params | Response |
|---|---|---|
| `hooks/list` | `{ cwds?: string[], threadId?: string }` | `{ data: [ { cwd, hooks: [HookMetadata], warnings, errors } ] }` |

`HookMetadata` tem `handlerType` como discriminante (`command`, `mcpTool`, `prompt`,
`agent`) e campos achatados (`command`, `server`/`tool`). O app **nunca** edita hooks —
a aba é informativa (útil para ver o que um plugin instalou).

### Notificações

| Método (notificação do servidor) | Uso |
|---|---|
| `skills/changed` | Invalidar a lista de skills (`CustomizeRepository` pode reagir; a tela só precisa de `refresh()`). |

`CodexClient` agora publica **também** o nome cru de todas as notificações em
`CodexClient.notifications` (`MutableSharedFlow<String>`), sem alterar `UiEvent`
(os `when` exaustivos da UI continuam válidos).

## 4. Disponibilidade por versão (0.172.0) e degradação

| Método | 0.172.0 | Se ausente |
|---|---|---|
| `skills/list` | ✅ estável | **Fallback em disco** (§5). `skillsSource = DISK_FALLBACK`. |
| `skills/config/write` | ✅ estável | Ativar/desativar fica indisponível (retorna `UNSUPPORTED`; a tela mostra `oc_cz_enable_requires_server`). |
| `skills/extraRoots/set` | ✅ estável | Opcional; a tela pode esconder. |
| `plugin/list` | ✅ estável | Aba Plugins mostra erro `UNSUPPORTED`; skills/hooks seguem funcionando. |
| `plugin/installed` | ✅ estável | Lista "instalados" fica vazia; `plugin/list` já traz `installed`. |
| `plugin/search` | ⚠️ **experimental** | Exige opt-in. `CodexClient.connect()` já envia `capabilities.experimentalApi = true`. Se um servidor antigo recusar, o erro vira `EXPERIMENTAL_REQUIRED` e a busca mostra aviso (`oc_cz_error_experimental`). |
| `plugin/read` | ✅ estável | Detalhe do plugin indisponível. |
| `plugin/install` / `plugin/uninstall` | ✅ estável | Ações desabilitadas com motivo. |
| `plugin/skill/read` | ✅ estável | Só afeta skills de plugins remotos. |
| `hooks/list` | ✅ estável (porém depende do feature flag `codex_hooks`) | Lista vazia é resultado válido. |

Regras implementadas:

- **Erro `-32601`** (`method_not_found`) → `CustomizeErrorKind.UNSUPPORTED`.
- **`-32602`** → `INVALID_REQUEST` (validação de params).
- **`-32603`** com mensagem de auth/marketplace/config → classificado pelo texto
  (`AUTH_REQUIRED`, `MARKETPLACE_LOAD_FAILED`, …). Ver `CustomizeErrorMapper`.
- Nada lança exceção para a tela: toda operação devolve `CustomizeResult`.

## 5. Fallback de skills em disco (documentado)

Se `skills/list` não existir (ou a conexão recusar), `CustomizeRepository.readSkillsFromDisk()`
lê `SKILL.md` diretamente do rootfs no **processo Android** (sem shell):

```
$CODEX_HOME = /root/.codex          (rootfs: <filesDir>/rootfs/root/.codex)
/root/.codex/skills/<any>/SKILL.md                → scope user
/root/.codex/skills/.system/<any>/SKILL.md        → scope system (bundled)
/root/.agents/skills/<any>/SKILL.md               → scope user
/root/workspace/.codex/skills/<any>/SKILL.md      → scope repo
/root/workspace/.agents/skills/<any>/SKILL.md     → scope repo
```

(Ordem e escopos espelham `host_roots.rs`; `.system` é testado antes do root de user.)

Do frontmatter YAML lê-se apenas `name`, `description` e `metadata.short-description`
— o mesmo subconjunto do parser do Codex (`skills/src/parser.rs`), incluindo
descrições não-quoted com `:` e blocos `|`/`>`. `SKILL.md` sem `description` é
listado como **desativado** + erro em `skillErrors` (em vez de sumir).

**Limites do fallback:**

- Somente leitura — `skills/config/write` continua exigindo o app-server.
- Mostra o que existe em disco agora; não reflete `skills.config` (enable/disable)
  gravado no `config.toml` (sem o servidor não há como resolver `enabled`).
- Não conhece skills de plugins remotos ainda não materializados.

A origem é sempre exposta em `skillsSource` e a tela deve mostrá-la
(`oc_cz_source_server` / `oc_cz_source_disk`).

## 6. Detalhes que costumam morder

1. **`SkillMetadata.path` não é um `PathBuf` puro.** É `LegacyAppPathString`
   (`codex_utils_path_uri`), serializado como string. Normalmente é caminho nativo
   absoluto, mas pode vir como `file:` URI. `CustomizeParsers.normalizeSkillPath`
   converte URI → caminho nativo antes de qualquer uso (`fs/readFile`, chave de lista).
2. **`plugin/search` é a única chamada experimental** do escopo. Sem
   `experimentalApi` no `initialize`, o servidor responde
   `-32600 "plugin/search requires experimentalApi capability"`. O `connect()` do
   `CodexClient` já opta por isso.
3. **`plugin/list` sem `marketplaceKinds`** é o que liga o catálogo remoto. Se a tela
   filtrar por tipo, o remoto deixa de aparecer (comportamento do servidor, não bug).
4. **`plugin/install` precisa de exatamente um** `marketplacePath` ou
   `remoteMarketplaceName`. Para plugins remotos, `marketplacePath` é `null` — use
   `plugin.marketplaceName`.
5. **Ids**: local = `nome@marketplace`; remoto = `remotePluginId`. `PluginSummary.identity`
   prefere o remoto (mesmo plugin pode aparecer em marketplace local e remoto;
   `CustomizeFilter.mergeSearchResults` deduplica por isso).
6. **`hooks/list` recusa `cwds` + `threadId` juntos** (`"specify either threadId or cwds"`).
7. **`skills/config/write` por `path` exige caminho canônico** (o servidor canonicaliza
   no `config.toml`); usar o `path` devolvido por `skills/list` é o caminho seguro.
   Quando não há `path`, o repositório cai para `name`.

## 7. Local vs remoto

| Recurso | Onde vive | Precisa de login? |
|---|---|---|
| Skills do usuário/projeto/sistema | disco do rootfs (`$CODEX_HOME/skills`, `<repo>/.codex/skills`, …) | não |
| Skills de plugins instalados | materializadas pelo app-server em `$CODEX_HOME` | não (após instalar) |
| Marketplaces locais | `marketplace.json` em `<repo>/.agents/plugins/`, `~/.codex/...` (ver `core-plugins/src/marketplace.rs`) | não |
| Catálogo remoto de plugins, busca remota, share | serviço de plugins da OpenAI, via `app-server` | **sim** (conta ChatGPT/Codex: `AuthMode::uses_codex_backend`) |
| Hooks | `config.toml` / plugins | não |

O `app-server` decide isso sozinho (`auth_manager.auth()` + `Feature::Plugins` /
`Feature::RemotePlugin`). O app **não** fala HTTP com o serviço de plugins.

## 8. Limites conhecidos

- **Instalação é do servidor.** Não há progresso granular de download exposto por
  `plugin/install`; a UI deve mostrar `installing = plugin.id` e, ao terminar,
  atualizar a lista (`refresh(force = true)`).
- **`plugin/search` local não pagina**; só o remoto usa `nextCursor`.
- **Hooks são read-only** (o app-server não expõe escrita de hook).
- **Sem `plugin/reconcile`**: mudanças feitas por fora (ex.: `git pull` de um
  marketplace) só aparecem após `forceRefetch`.
- **Sem `marketplace/add|remove|upgrade`** nesta entrega (métodos existem na 0.172,
  mas ficam fora do escopo; ver Pendências no relatório).
- **`plugin/share/*`** não implementado (opcional no escopo).

## 9. O que a tela precisa

Ver [`INTEGRATION.md`](INTEGRATION.md). Em resumo: coletar
`skills/plugins/installed/hooks/skillsSource/busy/searching/installing/error`,
chamar `refresh(force)`, `searchPlugins(term)`, `loadMoreSearchResults()`,
`install(plugin)`, `uninstall(plugin)`, `setSkillEnabled(skill, enabled)`.