# Customize — contrato de integração (para a tela e o agente principal)

Este é o contrato **exato** que a tela `CustomizeScreen` deve consumir. Nada aqui
depende de mudanças em `AppContainer`, `AppViewModel` ou `MainActivity` — o pacote
`customize/` se auto-integra com o que já existe.

## 0. TL;DR

```kotlin
// No composable da tela (escopo da Activity), igual a FeatureViewModel/VirtualEnvViewModel:
val customizeVm: CustomizeViewModel =
    viewModel(factory = CustomizeViewModelFactory(AppContainer.instance))

LaunchedEffect(Unit) { customizeVm.load() }          // 1ª carga (skills + plugins + hooks)

val skills   by customizeVm.skills.collectAsStateWithLifecycle()
val plugins  by customizeVm.plugins.collectAsStateWithLifecycle()
val hooks    by customizeVm.hooks.collectAsStateWithLifecycle()
val source   by customizeVm.skillsSource.collectAsStateWithLifecycle()
val busy     by customizeVm.busy.collectAsStateWithLifecycle()
val toast    by customizeVm.toast.collectAsStateWithLifecycle()
```

A tela **não** precisa de `CustomizeRepository` diretamente — o ViewModel já expõe
tudo como `StateFlow`.

## 1. Propriedades (`StateFlow`) — todas observáveis via Compose

| Propriedade | Tipo | Significado |
|---|---|---|
| `skills` | `StateFlow<List<SkillSummary>>` | Lista de skills (app-server ou fallback em disco). Ordenada por escopo/nome. |
| `skillsSource` | `StateFlow<CustomizeSource>` | `APP_SERVER` ou `DISK_FALLBACK`. **Mostre isso** (`oc_cz_source_server` / `oc_cz_source_disk`). |
| `skillErrors` | `StateFlow<List<SkillLoadError>>` | `SKILL.md` inválidos / erros por cwd. Use `oc_cz_errors_title`. |
| `plugins` | `StateFlow<List<PluginSummary>>` | Marketplaces locais + catálogo remoto. Instalados primeiro. |
| `installed` | `StateFlow<List<PluginSummary>>` | Só instalados (`plugin/installed`). |
| `marketplaceErrors` | `StateFlow<List<SkillLoadError>>` | Falhas ao ler um `marketplace.json`. |
| `searchResults` | `StateFlow<List<PluginSearchHit>>` | Página(s) de `plugin/search`, deduplicadas. |
| `searchCursor` | `StateFlow<String?>` | Não-nulo ⇒ mostrar **Carregar mais** (`oc_cz_load_more`). |
| `hooks` | `StateFlow<List<HookSummary>>` | Hooks (read-only). |
| `busy` | `StateFlow<Boolean>` | Refresh em andamento. |
| `searching` | `StateFlow<Boolean>` | Busca em andamento. |
| `installing` | `StateFlow<String?>` | `plugin.id` em instalação/remoção, ou `null`. |
| `error` | `StateFlow<CustomizeResult.Failure?>` | Último erro (para a aba relevante). |
| `lastInstall` | `StateFlow<PluginInstallResult?>` | `authPolicy` + apps que pedem autorização. |
| `capabilities` | `StateFlow<CustomizeCapabilities>` | `true/false/null` por método (desabilite botões honestamente). |
| `remotePlugins` | `StateFlow<Boolean>` | Há plugin vindo do catálogo remoto. |
| `toast` | `StateFlow<CustomizeToast?>` | Instalado / removido / falhou. Chame `dismissToast()` após exibir. |

## 2. Funções

| Função | Efeito | Quando chamar |
|---|---|---|
| `load(force: Boolean = false)` | `refresh(force)` de skills + plugins + hooks | `LaunchedEffect(Unit)`; botão **Atualizar** com `force = true`. |
| `search(term: String)` | `plugin/search` (reinicia paginação) | busca de plugins (debounce ≥ 300 ms na tela). |
| `loadMoreSearch()` | próxima página com `cursor` | clique em **Carregar mais**. |
| `clearSearch()` | limpa resultados/cursor | ao fechar a busca. |
| `install(plugin: PluginSummary)` | `plugin/install` + refresh | botão **Instalar**. |
| `uninstall(plugin: PluginSummary)` | `plugin/uninstall` + refresh | botão **Remover** (peça confirmação). |
| `setSkillEnabled(skill: SkillSummary, enabled: Boolean)` | `skills/config/write` | switch da skill (só se `skillsSource == APP_SERVER`). |
| `clearError()` | limpa `error` | ao trocar de aba. |
| `dismissToast()` | limpa `toast` | após mostrar snackbar. |
| `filteredSkills(query) / filteredPlugins(query) / filteredHooks(query)` | filtro local (sem I/O) | enquanto o usuário digita na busca local. |

Todas as operações são `suspend` internamente, mas as funções do ViewModel já
disparam em `viewModelScope` — a tela só chama e observa.

## 3. Modelos (o que renderizar)

### `SkillSummary`
`id`, `name`, `title` (displayName ?: name), `description`, `shortDescription?`,
`scope` (`USER|REPO|SYSTEM|ADMIN|UNKNOWN`), `path?`, `enabled`, `pluginId?`,
`fromFallback`.

- Switch de ativação: use `enabled`; desabilite quando
  `skillsSource == DISK_FALLBACK` (mostre `oc_cz_enable_requires_server`).
- Chips de escopo: `oc_cz_skill_scope_user|repo|system|admin|unknown`.

### `PluginSummary`
`id`, `name`, `displayName`, `description?`, `installed`, `enabled`, `source`
(`LOCAL|GIT|NPM|REMOTE|UNKNOWN`), `marketplaceName`, `marketplacePath?`, `version?`,
`localVersion?`, `installPolicy?`, `authPolicy?`, `availability?`, `keywords`,
`isRemote`, `canInstall`, `identity`.

- Ação: `install(plugin)` se `canInstall`; `uninstall(plugin)` se `installed`.
- Badge remoto/local: `isRemote` → `oc_cz_source_remote_badge` / `oc_cz_source_local_badge`.
- Use `installing == plugin.id` para spinner no botão.

### `HookSummary`
`key`, `eventName`, `handlerType?`, `handlerDetail?`, `matcher?`, `sourcePath?`,
`source?`, `pluginId?`, `enabled`, `trustStatus?`, `timeoutSec?`.
Somente leitura: rotule "informativo" (ver `oc_cz_hooks_empty_*`).

### `CustomizeResult.Failure` → texto localizado

`error.kind` é um `CustomizeErrorKind`. Mapeie **sempre** por `kind`, nunca por
`detail` (o `detail` é técnico; siga a política de `uiErrorFor`):

```kotlin
fun errorText(res: Context, kind: CustomizeErrorKind): String = res.getString(
    when (kind) {
        CustomizeErrorKind.UNSUPPORTED          -> R.string.oc_cz_error_unsupported
        CustomizeErrorKind.EXPERIMENTAL_REQUIRED-> R.string.oc_cz_error_experimental
        CustomizeErrorKind.AUTH_REQUIRED        -> R.string.oc_cz_error_auth
        CustomizeErrorKind.FEATURE_DISABLED     -> R.string.oc_cz_error_feature_disabled
        CustomizeErrorKind.INVALID_REQUEST      -> R.string.oc_cz_error_invalid_request
        CustomizeErrorKind.MARKETPLACE_LOAD_FAILED -> R.string.oc_cz_error_marketplace
        CustomizeErrorKind.TRANSPORT            -> R.string.oc_cz_error_transport
        CustomizeErrorKind.UNKNOWN              -> R.string.oc_cz_error_unknown
    },
)
```

### `CustomizeToast`

```kotlin
when (val t = toast) {
    is CustomizeToast.Installed   -> show(ctx.getString(R.string.oc_cz_install_toast, t.plugin.displayName))
    is CustomizeToast.Uninstalled -> show(ctx.getString(R.string.oc_cz_uninstall_toast, t.plugin.displayName))
    is CustomizeToast.OperationFailed -> show(errorText(ctx, t.failure.kind))
}
customizeVm.dismissToast()
```

Se `lastInstall?.appsNeedingAuth` não estiver vazio, mostre
`oc_cz_install_needs_auth` com os nomes (o app-server já abriu o fluxo OAuth dos
MCP servers do plugin).

## 4. Estados de tela (obrigatórios)

| Estado | Condição | UI |
|---|---|---|
| Loading | `busy && lista vazia` | skeleton/spinner |
| Vazio | lista vazia && `error == null` | `oc_cz_skills_empty_*` / `oc_cz_plugins_empty_*` / `oc_cz_hooks_empty_*` |
| Erro | `error != null && lista vazia` | `ErrorState` com texto por `kind` + **Tentar de novo** (`load(force = true)`) |
| Lista | itens | LazyColumn (`id` = chave estável) |
| Fresco | `busy` com dados | barra fina de progresso, sem esconder a lista |

Nunca substitua vazio real por erro (mesma regra P1-3 das outras abas).

## 5. Strings (`oc_cz_*`) já prontas

Todas foram adicionadas em `values/strings.xml` (pt-BR) e `values-en/strings.xml`:
título/abas, buscas, ações (instalar/remover/ativar), vazios, origem (server/disco),
badges local/remoto, escopos, toasts e erros por `CustomizeErrorKind`. Use
`oc_cz_installing` com o nome do plugin como argumento.

## 6. Wiring no `MainActivity` (o agente principal aplica)

O `customize/**` não edita `MainActivity`. Para a tela funcionar, o principal precisa
adicionar **apenas**:

```kotlin
// imports
import app.opencodex.customize.CustomizeViewModel
import app.opencodex.customize.CustomizeViewModelFactory

// dentro de OpenCodexApp(...)
val customizeVm: CustomizeViewModel =
    viewModel(factory = CustomizeViewModelFactory(AppContainer.instance))
```

e passar `customizeVm` para a `CustomizeScreen`. **Nenhuma** alteração em
`AppContainer` é necessária (o factory recebe o container e usa `codex` +
`installer.rootfs`, ambos já públicos).

## 7. Observações de ciclo de vida

- `CustomizeViewModel.onCleared()` fecha o `CoroutineScope` interno do repositório —
  não guarde o repositório em singleton.
- Se a Activity já tem `FeatureViewModel`, não há conflito: ambos falam com o mesmo
  `CodexClient` (as chamadas são serializadas no transporte).
- O `CodexClient` agora negocia `experimentalApi` no `initialize`; não é preciso
  nenhum passo extra para a busca de plugins.