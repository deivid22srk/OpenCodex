# Customize — índice

Implementação da área **Customize** do Codex Desktop no OpenCodex: **skills**,
**plugins** e **hooks**, falando o JSON-RPC oficial do `codex app-server`
(tag fixada `rust-v0.172.0`).

| Documento | Para quem |
|---|---|
| [`ARCHITECTURE.md`](ARCHITECTURE.md) | Arquitetura: fontes, métodos JSON-RPC, disponibilidade por versão, local vs remoto, limites. |
| [`INTEGRATION.md`](INTEGRATION.md) | Contrato exato para a tela (`StateFlow`s, funções, modelos, estados, strings, wiring). |

## Código

| Caminho | Conteúdo |
|---|---|
| `app/src/main/kotlin/app/opencodex/codex/CustomizeProtocol.kt` | Builders de request (puros) + constantes de método. |
| `app/src/main/kotlin/app/opencodex/codex/CodexClient.kt` | Adições: `listSkills`, `writeSkillConfig`, `listPlugins`, `searchPlugins`, `installPlugin`, `uninstallPlugin`, `listHooks`, `readFileBase64`, canal `notifications`, opt-in `experimentalApi`. |
| `app/src/main/kotlin/app/opencodex/customize/` | `CustomizeRepository` (StateFlows + fallback em disco), `CustomizeViewModel`, parsers, modelos, filtros, mapeamento de erros. |
| `app/src/main/kotlin/app/opencodex/features/CustomizeCommands.kt` | Registro estável/experimental para a UI desabilitar ações com motivo. |
| `app/src/test/kotlin/app/opencodex/customize/` | Testes JVM puros (parsing, paginação, frontmatter, fallback, erros, filtro). |

## Verificação local

Os testes JVM do pacote não dependem de Android:

```bash
./gradlew :app:testDebugUnitTest --tests 'app.opencodex.customize.*'
```