# Virtual Environment (Android App Sandbox) — Architecture

> Escopo: `app/src/main/kotlin/app/opencodex/virtualenv/**` (módulo `:app`, pacote próprio).
> Este documento registra a **decisão técnica**, a **matriz de compatibilidade**, os
> **riscos**, as **licenças** dos projetos estudados e o **status por capacidade**.

---

## 1. Problema e objetivo

O OpenCodex precisa permitir que a IA **instale, execute, controle, observe, depure,
diagnostique e automatize** apps Android (incl. jogos) — exposto como ferramentas
`vm_*` com retorno JSON estruturado e uma API pública (`VirtualEnvViewModel`) pronta
para uma tela.

A tentação é copiar a abordagem "VirtualApp/BlackBox": hooks de `AMS`/`PMS`, stub
activities e redirecionamento nativo de I/O para rodar o app-alvo **dentro do processo
do host**. Isso é **muito complexo e frágil**:
- depende de APIs ocultas (`PackageParser`, `ActivityManagerService`, `mirror/*`);
- quebra a cada release do Android (ART, `ClientTransactionHandler`, hidden-API blocklist);
- exige código nativo (`Dobby`/inline hooks) e é incompatível com W^X no Android 10+;
- na prática roda o app-alvo **sem o seu próprio UID/SELinux**, gerando `avc: denied`
  e detecção por assinatura (ver `KNOWN-ISSUES.md` do VirtualApp).

Optamos por uma arquitetura **híbrida pragmática** que **compila e funciona** com
APIs públicas de um app comum.

---

## 2. Projetos estudados (clonados read-only fora do repo)

Clonados em `~/.cache/opencode/tmp/opencode/refs/` para estudo. **Nenhum código foi
copiado** (ver §6 — conclusão de licença).

| Projeto | Abordagem | Android alvo | Licença |
|---|---|---|---|
| [ISEKHON/VirtualApp](https://github.com/ISEKHON/VirtualApp) | Hook Java (`mirror/*`, `PackageParserEx`, `VClientImpl`) + nativo (`IOUniformer`, `VMPatch`, `A64Inlinehook`) + stub activities + processos `:p0`… | 5.0–14 | Apache-2.0 |
| [Black00Z/Blacks-BlackBox](https://github.com/Black00Z/Blacks-BlackBox) | Fork do BlackBox (niunaijun): hook de serviços do sistema por reflexão (`black/android/**`), `Dobby`/`BaseHook` nativo, proxies Binder | 14–16 | Apache-2.0 |
| [josskixg/renjana](https://github.com/josskixg/renjana) | Container multi-instância não-root ("Pine"), `StubActivity`, `VirtualClassLoader`, `ActivityStubManager`, logcat/crash próprios | 10+ (API 29+) | Apache-2.0 |

### Lições aproveitadas (ideias, não código)
- **Blacks-BlackBox** valida que mesmo a abordagem "moderna" sofre com ART/hidden-API; seu
  `grep` de `AccessibilityService` só aparece como *proxy* de `AccessibilityManager`.
- **renjana** tem exatamente as peças **legítimas** que precisamos e que dá para reusar
  como *ideia*: `LogcatCapture` (via `logcat` binário), `CrashHandler` (arquivo + marker +
  `:p\d+` para morrer em silêncio), `ErrorLogManager` (CRUD de relatórios). Reimplementamos
  tudo com código próprio (ver `crash/`).
- **VirtualApp** mostra o caminho de upgrade (stubs/`InstallStrategy`) e as pedras no
  caminho (hidden APIs, W^X, SELinux) — usados na §4/§5.

---

## 3. Decisão técnica

**Arquitetura em camadas, sem hooks, com 2 modos de execução.**

```
┌─────────────── AI / agente principal ───────────────┐
│  vm_* tools  →  VirtualEnvTools.dispatch(name,json)  │  → JSON ToolEnvelope
└──────────────────────────┬───────────────────────────┘
                           │
                 VirtualEnvCatalog (schema + handlers)
                           │
        VirtualEnvSession  (interface, Android-free)
                           │
     AndroidVirtualEnvSession (implementação Android)
     ├── SandboxStore        → staging privado (APK/splits/OBB, hashes, metadata)
     ├── SnapshotManager     → snapshot/restore do data dir do sandbox
     ├── AppProcessController→ launch/stop/processos (ActivityManager público)
     ├── AccessibilityController → tap/swipe/type/key + dump de hierarquia + foco
     ├── CaptureService/Controller → screenshot via MediaProjection
     ├── LogcatReader        → logcat parseado por pid/nível
     └── DiagnosticsController → classificador puro (crash/ANR/tela preta/...)
                           │
        AppExecutor (seam de modo)
        ├── InstrumentedExecutor ✅ (implementado)
        └── VirtualExecutor      🧱 (documentado, lança UNSUPPORTED)
```

### Modo (a) — **instrumentado** (default, sem root) — IMPLEMENTADO
O app-alvo é um app **real instalado** no dispositivo. O OpenCodex o **gerencia e
instrumenta** por APIs legítimas:
- **Controle/Observação**: `AccessibilityService` (gestos, texto, teclas globais, dump
  da árvore, activity em foco);
- **Captura**: `MediaProjection` (screenshot) via foreground service;
- **Depuração**: `logcat` parseado; estado via `ActivityManager`.
- **Staging**: o APK é copiado para `filesDir/sandbox/apps/<pkg>/` e **parseado sem
  instalar** (`PackageManager.getPackageArchiveInfo`), com metadados, hashes e ABIs.

**Por quê**: funciona em qualquer Android com APIs públicas, não quebra com updates,
não precisa de código nativo nem de `execve` em diretório gravável. Honesto: **não é
isolamento de UID/SELinux**; o app roda com a própria identidade.

### Modo (b) — **virtual (hooking)** — DOCUMENTADO, NÃO IMPLEMENTADO
Caminho de upgrade atrás da interface `AppExecutor`: stub activities + proxies de
`AMS`/`PMS` + redirecionamento nativo de I/O, dentro de um processo `:vm`, no estilo
VirtualApp/BlackBox. Fixamos o contrato (`VirtualExecutor`) para que tools, VM e UI
**não precisem mudar** quando isso for implementado. Limitações e riscos em §4/§5.

---

## 4. Matriz de compatibilidade (Android / ABI)

Nosso `targetSdk = 28` (deliberado, ver `docs/ARCHITECTURE.md` D1) e `minSdk = 26`,
ABI única `arm64-v8a`.

| Capacidade | 8.0 (26) | 9 (28) | 10 (29) | 11–12 (30–32) | 13 (33) | 14 (34) | 15+ (35+) |
|---|---|---|---|---|---|---|---|
| **Staging** (copiar/parsear APK+splits+OBB) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| **Accessibility** tap/swipe/type/dump | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| **Key events** (BACK/HOME/RECENTS) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| **Key events** (ENTER/TAB/DPAD) | ⚠️ não injetável por AccessibilityService (precisa UiAutomation/shell) | ⚠️ | ⚠️ | ⚠️ | ⚠️ | ⚠️ | ⚠️ |
| **Screenshot** (MediaProjection) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| **logcat de outros apps** | ⚠️ só com `READ_LOGS` (assinatura/root) | ⚠️ | ❌ (bloqueado p/ apps não-root) | ❌ | ❌ | ❌ | ❌ |
| **`killBackgroundProcesses`** | ✅ (só background) | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| **launch em background** | ✅ | ✅ | ⚠️ restrito | ⚠️ | ⚠️ | ⚠️ | ⚠️ |
| **Screenshot em Android 14+** | — | — | — | — | — | ⚠️ token MediaProjection de uso único (pedir consentimento por sessão) | ⚠️ |
| **`FOREGROUND_SERVICE_MEDIA_PROJECTION`** | n/a | n/a | ⚠️ declarar | ⚠️ | ⚠️ | ⚠️ obrigatório | ⚠️ obrigatório |
| **Execução isolada real (UID/SELinux)** | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ (só no modo virtual, não implementado) |

Ações de diagnóstico (classificação) são **independentes do Android** — funcionam em
qualquer versão; a *qualidade* depende do que o logcat expõe (limite acima).

**Plano Android 14+**: pedir **novo consentimento** de captura por sessão (o token é
`single-use`), o que é exposto como `REQUIRES_USER_ACTION` enquanto não houver grant.

**ABI**: `arm64-v8a` apenas (consistente com o resto do app). Sem dependência nativa
nova — todo o virtualenv é Kotlin puro sobre APIs do framework.

> Nota de pesquisa: o Blacks-BlackBox usa `targetSdk = 28` (compileSdk 35, minSdk 21)
> exatamente pelo mesmo motivo documentado no OpenCodex (D1) — o `targetSdk` baixo é
> um requisito prático para hooking/W^X, não um descuido. Confirmamos que não há
> conflito com nosso `targetSdk = 28`.

---

## 5. Riscos e mitigações

| Risco | Impacto | Mitigação |
|---|---|---|
| Sem isolamento real (modo instrumentado) | App-alvo vê o device real; anti-cheat/anti-tamper detecta | Documentado; modo virtual é o upgrade; ferramentas de *observação* continuam válidas |
| logcat limitado no Android 10+ | `vm_logcat`/`vm_diagnose` veem pouco de outros apps | Reportado em `note`; funciona plenamente com `READ_LOGS`/root/ADB; optar por captura própria no futuro |
| Background activity launch (10+) | `vm_launch` pode não trazer a janela | `note` explícito no resultado; launch a partir da UI |
| Consentimento MediaProjection | IA não pode aceitar diálogo | `REQUIRES_USER_ACTION` + `CaptureConsentActivity`/VM |
| Rotação via app comum | Não dá p/ girar o sistema sem shell | `vm_rotate` retorna `applied=false` com explicação (não finge sucesso) |
| W^X (Android 10+) | Relevante só no modo virtual (DEX nativo) | `targetSdk=28` mantido |
| Vazamento de segredos em log | — | Nenhum byte de APK/UI é logado; só metadados e caminhos |

---

## 6. Licenças — conclusão copiar/não-copiar

Os três repositórios estudados usam **Apache License 2.0** (verificado nos arquivos
`LICENSE`):

| Projeto | Licença | Copiar código? |
|---|---|---|
| ISEKHON/VirtualApp | Apache-2.0 | **NÃO** copiado — abordagem não usada (hooking). Apenas consulta de arquitetura. |
| Black00Z/Blacks-BlackBox | Apache-2.0 | **NÃO** copiado — hooking nativo/reflexão não usados. |
| josskixg/renjana | Apache-2.0 | **NÃO** copiado — **ideias** (logcat/crash) foram reimplementadas com código próprio. |

**Conclusão**: Apache-2.0 **permitiria** reutilização com atribuição, mas optamos por
**não copiar nenhuma linha** para evitar: (a) trazer dependências de hooking/hidden-APIs,
(b) obrigações de aviso de modificação, (c) contaminação de estilo. Se algum trecho for
reaproveitado no futuro, incluir o `NOTICE` do projeto e a atribuição em
`THIRD_PARTY_NOTICES.md`.

---

## 7. Status por capacidade

| Capacidade | Tool(s) | Status | Notas |
|---|---|---|---|
| Instalar APK/splits/OBB | `vm_install_apk` | **Implementado (staging)** | Copia p/ `filesDir/sandbox`; parseia manifest; SHA-256; estratégia reject/replace/keep-both |
| Listar | `vm_list` | **Implementado** | Filtro por substring |
| Executar | `vm_launch` | **Implementado** | `startActivity` p/ app instalado; erro claro se só staged |
| Parar | `vm_stop` | **Parcial** | `killBackgroundProcesses` (não mata fg sem root) |
| Limpar dados | `vm_clear_data` | **Parcial** | Limpa só o data dir do sandbox |
| Desinstalar | `vm_uninstall` | **Parcial** | Remove do sandbox + pede uninstall do sistema (confirmação) |
| Tap/Swipe/Type | `vm_tap`/`vm_swipe`/`vm_type` | **Implementado** | Accessibility (API 24+) |
| Teclas | `vm_key` | **Parcial** | Globais ✅; ENTER/TAB/DPAD → `UNSUPPORTED` |
| Rotação | `vm_rotate` | **Fallback** | Reporta `applied=false` + como habilitar |
| Intent | `vm_intent` | **Implementado (best-effort)** | Restrições de background |
| Screenshot | `vm_screenshot` | **Implementado** | MediaProjection; path + base64 (se pequeno) + `allBlack` |
| UI dump | `vm_ui_dump` | **Implementado** | Árvore + lista flat de nós acionáveis |
| Activities/processos | `vm_activities` | **Implementado** | Foco (Accessibility) + `runningAppProcesses` |
| Logcat | `vm_logcat` | **Implementado (limitado)** | Parse threadtime; limitação Android 10+ |
| Crash report | `vm_crash_report` | **Implementado** | exit reasons + logcat E/F |
| Diagnóstico | `vm_diagnose` | **Implementado** | Classificador puro + tela preta via screenshot |
| Snapshot/Restore | `vm_snapshot`/`vm_restore` | **Parcial** | Só dados do sandbox (não `data/data/<pkg>` sem root) |
| Scripts | `vm_script_run/save/list/delete` | **Implementado** | Runner com resultado por passo |
| Execução isolada | (modo virtual) | **Não implementado** | `VirtualExecutor` documentado |

---

## 8. Dependências de build

**Nenhuma dependência nova é necessária.** O pacote usa apenas o que já está no
`:app`:
- `androidx.core:core-ktx` → `ServiceCompat`, `NotificationCompat`, `FileProvider`;
- `org.jetbrains.kotlinx:kotlinx-serialization-json` → envelopes/modelos;
- `org.jetbrains.kotlinx:kotlinx-coroutines-android` → concorrência;
- APIs de framework (`AccessibilityService`, `MediaProjection`, `ActivityManager`,
  `PackageManager`).

> Se o agente principal preferir um mapeamento `RecyclerView`/UI dedicada, nenhuma dep
> nova é necessária (Compose já presente). **Não foi preciso editar
> `app/build.gradle.kts` nem `settings.gradle.kts`.**

### Componentes adicionados ao `app/src/main/AndroidManifest.xml`
- permissões: `QUERY_ALL_PACKAGES`, `PACKAGE_USAGE_STATS`, `READ_LOGS (maxSdk 27)`,
  `FOREGROUND_SERVICE_MEDIA_PROJECTION`;
- `service .virtualenv.control.SandboxAccessibilityService` (`exported=true`,
  `BIND_ACCESSIBILITY_SERVICE`, meta-data → `@xml/sandbox_accessibility_service`);
- `service .virtualenv.control.CaptureService` (`exported=false`,
  `foregroundServiceType="mediaProjection"`);
- `activity .virtualenv.control.CaptureConsentActivity` (`exported=false`, tema translúcido);
- `provider androidx.core.content.FileProvider` (`${applicationId}.virtualenv.fileprovider`).

---

## 9. Fontes
- ISEKHON/VirtualApp — `docs/ARCHITECTURE.md`, `docs/KNOWN-ISSUES.md`, `lib/src/main/jni/Foundation/IOUniformer.cpp`, `lib/.../pm/parser/PackageParserEx.java`.
- Black00Z/Blacks-BlackBox — `Bcore/src/main/cpp/Hook/*`, `Bcore/src/main/java/black/android/**`.
- josskixg/renjana — `core/LogcatCapture.kt`, `core/CrashHandler.kt`, `core/ErrorLogManager.kt`, `core/ActivityStubManager.kt`, `core/ApkLoader.kt`, `docs/DIAGNOSTICS.md`.
- Android docs: `AccessibilityService.dispatchGesture`, `MediaProjection`, `PackageManager.getPackageArchiveInfo`, `ActivityManager.killBackgroundProcesses`.
