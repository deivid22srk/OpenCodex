# Virtual Environment — Integration Guide (for the main agent)

TL;DR: call `VirtualEnvCatalog.build(session).dispatch(name, argsJson)` and feed the
returned JSON string to the AI as a tool result. The screen layer only needs
`VirtualEnvViewModel` (from `viewModel(factory = VirtualEnvViewModelFactory(...))`).

## 1. Wiring the tools into the AI agent

```kotlin
// In AppContainer (or wherever the agent assembles its tool list):
val sandbox: VirtualEnvSession = AndroidVirtualEnvSession(app, File(app.filesDir, "sandbox"))
val vmTools: VirtualEnvTools = VirtualEnvCatalog.build(sandbox)

// Tool list for the model (array of {name, description, parameters[]}):
val schema: JsonElement = vmTools.describe()
// vmTools.names() -> ["vm_install_apk", "vm_list", "vm_launch", ...]

// Dispatching a tool call from the agent:
suspend fun onToolCall(name: String, argsJson: String): String =
    vmTools.dispatch(name, argsJson)                    // always returns valid JSON
```

`VirtualEnvViewModel` already exposes this registry, so the screen can hand the
*same* instance to the agent — do not build a second session:

```kotlin
val vmTools = vm.tools()   // == session.tools() == VirtualEnvCatalog.build(session)
```

`dispatch` **never throws**: success is
`{"ok":true,"tool":...,"data":...,"meta":{"elapsedMs":...,"mode":...,"warnings":[...]}}`,
failure is `{"ok":false,"tool":...,"error":{"code":"...","message":"...","hint":"...",
"requiresUserAction":false},"meta":{...}}`. Branch on `error.code`
(`INVALID_ARGS`, `PERMISSION_DENIED`, `SERVICE_UNAVAILABLE`, `REQUIRES_USER_ACTION`,
`NOT_INSTALLED`, `NOT_FOUND`, `UNSUPPORTED`, `TIMEOUT`, `IO_ERROR`, `INTERNAL`, ...).
If `requiresUserAction` is `true`, route the user to the matching readiness intent
(§2) before retrying.

### Tool catalog (24 tools)

| Group | Tools |
| --- | --- |
| Manage | `vm_install_apk`, `vm_list`, `vm_launch`, `vm_stop`, `vm_clear_data`, `vm_uninstall` |
| Control | `vm_tap`, `vm_swipe`, `vm_type`, `vm_key`, `vm_rotate`, `vm_intent` |
| Observe | `vm_screenshot`, `vm_ui_dump`, `vm_activities` |
| Debug | `vm_logcat`, `vm_crash_report`, `vm_diagnose` |
| Snapshot | `vm_snapshot`, `vm_restore` |
| Automation | `vm_script_run`, `vm_script_save`, `vm_script_list`, `vm_script_delete` |

### Calling tools directly (what the AI sends)

```jsonc
// vm_list — no args
{}

// vm_launch
{ "pkg": "com.example.game", "activity": null, "extras": { "level": "3" } }

// vm_tap / vm_swipe
{ "x": 540, "y": 960 }
{ "fromX": 540, "fromY": 1600, "toX": 540, "toY": 400, "durationMs": 300 }

// vm_rotate (enum: portrait | landscape | reverse_portrait | reverse_landscape)
{ "orientation": "landscape" }

// vm_screenshot (downscaled; small frames come back as base64 PNG)
{ "maxWidth": 720 }

// vm_ui_dump
{ "maxDepth": 12, "maxNodes": 400 }

// vm_logcat (minLevel: verbose | debug | info | warn | error | fatal)
{ "pkg": "com.example.game", "minLevel": "warn", "maxLines": 400 }

// vm_diagnose
{ "pkg": "com.example.game", "maxLines": 500, "includeScreenshotCheck": true }

// vm_snapshot / vm_restore
{ "pkg": "com.example.game", "note": "before-boss" }
{ "snapshotId": "snap-1712345678901" }

// vm_script_save — inline script object under `script`
{ "name": "smoke", "script": { "name": "smoke", "steps": [
  { "tool": "vm_launch", "args": { "pkg": "com.example.game" }, "waitAfterMs": 1500 }
] } }

// vm_script_run — either a saved `name`
{ "name": "smoke", "settleMs": 250 }
// …or an inline `script` object (same shape as vm_script_save)
{ "script": { "name": "inline", "steps": [] }, "settleMs": 250 }
```

`meta.mode` is fixed to `instrumented` in this build (root-free).

## 2. Compose screen (consuming `VirtualEnvViewModel`)

```kotlin
val vm: VirtualEnvViewModel = viewModel(factory = VirtualEnvViewModelFactory(AppContainer.instance))

val apps by vm.apps.collectAsStateWithLifecycle()
val accessibilityReady by vm.accessibilityReady.collectAsStateWithLifecycle()
val captureReady by vm.captureReady.collectAsStateWithLifecycle()
val busy by vm.busy.collectAsStateWithLifecycle()
val error by vm.error.collectAsStateWithLifecycle()
val lastToolOutput by vm.lastToolOutput.collectAsStateWithLifecycle()

val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
    vm.refreshReadiness()   // re-check after returning from settings / consent
}

// Ask the user to enable the accessibility service (special settings screen):
launcher.launch(vm.accessibilitySettingsIntent())

// Ask the user for screen-capture consent (system dialog):
launcher.launch(vm.createCaptureConsentIntent())

// Install/launch/observe:
vm.install(baseSource = apkPath, splits = listOf(splitPath), obb = listOf(obbPath))
vm.launch(pkg)
vm.tap(540, 960)
vm.type("hello")
vm.screenshot()
vm.stop(pkg)
vm.clearData(pkg)
vm.uninstall(pkg)
vm.diagnose(pkg)

// Raw tool console (optional): `argsJson` may be null/blank to mean "{}".
vm.dispatchTool("vm_list", null)
vm.dispatchTool("vm_logcat", """{"pkg":"com.example.game","minLevel":"warn"}""")
```

Notes for the screen:

- Call `vm.refreshReadiness()` in `ON_RESUME` — the user toggles accessibility in
  system settings outside the app and the flags won't update otherwise.
- Poll `vm.busy` to disable buttons during `install` / `screenshot` / `diagnose`.
- `vm.error` is a user-facing string; call `vm.clearError()` after showing it.
- `vm.stopCapture()` revokes the current MediaProjection session (Android 14+ tokens
  are single-use, so a new consent intent is needed for the next session).
- `vm.mode` reports `instrumented`; `VirtualEnvViewModel.TOOL_PREFIX` (`"vm_"`) and
  `VirtualEnvViewModel.unavailableHint(e)` are stable helpers (the latter maps
  `SERVICE_UNAVAILABLE` to "Enable the sandbox accessibility service…").
- `vm.session()` / `vm.tools()` expose richer access if a screen needs more than the
  typed actions.

## 3. What needs no change

- No `app/build.gradle.kts` or `settings.gradle.kts` edits.
- No new strings in `res/values*/strings.xml` (sandbox strings live in
  `res/values/virtualenv_strings.xml`, e.g. the capture notification channel).
- The manifest already declares the accessibility service, capture service,
  consent activity and FileProvider (see the package's `ARCHITECTURE.md` §8).

## 4. Example automation script

`docs/virtualenv/examples/smoke-launch-and-observe.json` launches a package, dumps
activities/UI, takes a screenshot, and classifies failures. Save it once, then run
by name:

```json
{ "name": "smoke-launch-and-observe", "settleMs": 250 }
```

…or pass the file's contents inline as the `script` object of `vm_script_run`.

## 5. Files

- Pure/JVM-testable: `model/`, `sandbox/SandboxPaths.kt`, `sandbox/FileHasher.kt`,
  `sandbox/ApkMetadataReader.kt`, `crash/`, `script/`, `ui/UiDump.kt`, `tools/`.
- Android: `control/`, `sandbox/AndroidPackageParser.kt`, `sandbox/SandboxStore.kt`,
  `sandbox/SnapshotManager.kt`, `session/AndroidVirtualEnvSession.kt`, `executor/`.
- ViewModel: `ui/VirtualEnvViewModel.kt`.
- Tests: `app/src/test/kotlin/app/opencodex/virtualenv/`.
