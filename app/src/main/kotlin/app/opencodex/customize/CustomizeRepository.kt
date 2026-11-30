package app.opencodex.customize

import app.opencodex.codex.CodexClient
import app.opencodex.codex.CustomizeProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Base64

/**
 * Single source of truth for the **Customize** surface (skills, plugins, hooks).
 *
 * Design notes
 * - Every app-server call goes through [CodexClient] (JSON-RPC stdio). Nothing
 *   here shells out or touches hidden ChatGPT APIs.
 * - The public API is `StateFlow`-first so a Compose screen can collect it
 *   directly. Every mutating operation returns a [CustomizeResult] and never
 *   throws; failures also publish to [error].
 * - `skills/list` has a documented on-disk fallback ([SkillFallbackReader]) for
 *   the case where the pinned binary does not implement the method; the
 *   [skillsSource] flow tells the UI which path produced the list.
 * - Plugin install/uninstall is delegated to the app-server: MCP servers, hooks
 *   and skills shipped by the plugin are configured by codex, never reimplemented
 *   here.
 *
 * Threading: the repository owns its own [CoroutineScope] (IO). Methods marked
 * `suspend` are safe to call from `viewModelScope`; the `*Async` helpers are for
 * one-line Compose callbacks.
 *
 * @param codex connected client
 * @param rootfsDir host directory that mirrors `/` inside the proot rootfs
 *   (`RootfsInstaller.rootfs`), used only by the fallback reader.
 * @param workspace rootfs-internal workspace path (default `/root/workspace`).
 */
class CustomizeRepository(
    private val codex: CodexClient,
    private val rootfsDir: File?,
    private val workspace: String = SkillDiskLayout.WORKSPACE,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = Mutex()

    // ---------------- observable state ----------------

    private val _skills = MutableStateFlow<List<SkillSummary>>(emptyList())
    val skills: StateFlow<List<SkillSummary>> = _skills.asStateFlow()

    private val _skillsSource = MutableStateFlow(CustomizeSource.APP_SERVER)
    /** Which path produced [skills]: app-server or the on-disk reader. */
    val skillsSource: StateFlow<CustomizeSource> = _skillsSource.asStateFlow()

    private val _skillErrors = MutableStateFlow<List<SkillLoadError>>(emptyList())
    val skillErrors: StateFlow<List<SkillLoadError>> = _skillErrors.asStateFlow()

    private val _plugins = MutableStateFlow<List<PluginSummary>>(emptyList())
    val plugins: StateFlow<List<PluginSummary>> = _plugins.asStateFlow()

    private val _installed = MutableStateFlow<List<PluginSummary>>(emptyList())
    val installed: StateFlow<List<PluginSummary>> = _installed.asStateFlow()

    private val _marketplaceErrors = MutableStateFlow<List<SkillLoadError>>(emptyList())
    val marketplaceErrors: StateFlow<List<SkillLoadError>> = _marketplaceErrors.asStateFlow()

    private val _searchResults = MutableStateFlow<List<PluginSearchHit>>(emptyList())
    val searchResults: StateFlow<List<PluginSearchHit>> = _searchResults.asStateFlow()

    private val _searchCursor = MutableStateFlow<String?>(null)
    /** Opaque `nextCursor`; non-null means "load more" is available. */
    val searchCursor: StateFlow<String?> = _searchCursor.asStateFlow()

    private val _searchTerm = MutableStateFlow("")
    val searchTerm: StateFlow<String> = _searchTerm.asStateFlow()

    private val _hooks = MutableStateFlow<List<HookSummary>>(emptyList())
    val hooks: StateFlow<List<HookSummary>> = _hooks.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    private val _installing = MutableStateFlow<String?>(null)
    /** `plugin.id` currently being installed/uninstalled, or null. */
    val installing: StateFlow<String?> = _installing.asStateFlow()

    private val _error = MutableStateFlow<CustomizeResult.Failure?>(null)
    val error: StateFlow<CustomizeResult.Failure?> = _error.asStateFlow()

    private val _lastInstall = MutableStateFlow<PluginInstallResult?>(null)
    val lastInstall: StateFlow<PluginInstallResult?> = _lastInstall.asStateFlow()

    private val _sources = MutableStateFlow(CustomizeCapabilities())
    /** Which methods this connection actually supports (graceful degradation). */
    val capabilities: StateFlow<CustomizeCapabilities> = _sources.asStateFlow()

    /** True when the currently visible plugin list came from the remote catalog. */
    val hasRemotePlugins: Boolean
        get() = _plugins.value.any { it.isRemote }

    fun close() = scope.cancel()

    fun clearError() {
        _error.value = null
    }

    // ---------------- skills ----------------

    /** Local, no-I/O filter used by the search box. */
    fun filteredSkills(query: String): List<SkillSummary> = CustomizeFilter.filterSkills(_skills.value, query)

    fun filteredPlugins(query: String): List<PluginSummary> = CustomizeFilter.filterPlugins(_plugins.value, query)

    fun filteredHooks(query: String): List<HookSummary> = CustomizeFilter.filterHooks(_hooks.value, query)

    /**
     * Refreshes skills, plugins and hooks. @param force uses `forceReload` on
     * `skills/list` and `forceRefetch` on `plugin/list` (bypasses server caches).
     */
    suspend fun refresh(force: Boolean = false): CustomizeResult<Unit> = withContext(Dispatchers.IO) {
        refreshMutex.withLock {
            _busy.value = true
            try {
                ensureConnected()?.let { return@withLock it }
                val skillsResult = refreshSkills(force)
                // Plugins/hooks are informational for the Customize screen; a
                // failure there must not hide a working skills list.
                refreshPlugins(force)
                refreshHooks()
                skillsResult
            } finally {
                _busy.value = false
            }
        }
    }

    fun refreshAsync(force: Boolean = false) {
        scope.launch { refresh(force) }
    }

    suspend fun refreshSkills(force: Boolean = false): CustomizeResult<Unit> = withContext(Dispatchers.IO) {
        ensureConnected()?.let { return@withContext it }
        val cwds = listOf(workspace)
        val result = codex.listSkills(cwds = cwds, forceReload = force)
        val parsed = result.getOrNull()?.let(CustomizeParsers::parseSkillsList)
        if (parsed != null) {
            _skillsSource.value = CustomizeSource.APP_SERVER
            _skills.value = CustomizeFilter.sortSkills(parsed)
            _skillErrors.value = CustomizeParsers.parseSkillErrors(result.getOrNull())
            _sources.value = _sources.value.copy(skillsList = true)
            return@withContext CustomizeResult.Success(Unit)
        }

        val failure = result.exceptionOrNull()
        if (failure == null || CustomizeErrorMapper.isUnsupported(failure)) {
            // Documented degradation path: read SKILL.md from the rootfs.
            val fallback = readSkillsFromDisk()
            _skillsSource.value = CustomizeSource.DISK_FALLBACK
            _skills.value = CustomizeFilter.sortSkills(fallback.skills)
            _skillErrors.value = fallback.errors
            _sources.value = _sources.value.copy(skillsList = false)
            return@withContext if (fallback.skills.isEmpty() && fallback.errors.isEmpty()) {
                _error.value = CustomizeResult.Failure(
                    kind = CustomizeErrorKind.UNSUPPORTED,
                    detail = "skills/list indisponível e nenhum SKILL.md encontrado",
                    method = CustomizeProtocol.SKILLS_LIST,
                )
                _error.value!!
            } else {
                CustomizeResult.Success(Unit)
            }
        }
        return@withContext fail(failure, CustomizeProtocol.SKILLS_LIST)
    }

    /**
     * Enables/disables a skill via `skills/config/write`. Requires the app-server
     * (the disk fallback is read-only). Pass either [SkillSummary.path] or
     * `name` — the server rejects both.
     */
    suspend fun setSkillEnabled(skill: SkillSummary, enabled: Boolean): CustomizeResult<Unit> =
        withContext(Dispatchers.IO) {
            if (_skillsSource.value == CustomizeSource.DISK_FALLBACK) {
                return@withContext CustomizeResult.Failure(
                    kind = CustomizeErrorKind.UNSUPPORTED,
                    detail = "skills/config/write unavailable: skills came from disk fallback",
                    method = CustomizeProtocol.SKILLS_CONFIG_WRITE,
                )
            }
            ensureConnected()?.let { return@withContext it }
            val path = skill.path
            val result = codex.writeSkillConfig(
                enabled = enabled,
                path = path,
                name = if (path == null) skill.name else null,
            )
            val ok = result.isSuccess && result.getOrNull() != null
            val effective = CustomizeParsers.bool(CustomizeParsers.obj(result.getOrNull()), "effectiveEnabled")
            if (!ok) return@withContext fail(result.exceptionOrNull(), CustomizeProtocol.SKILLS_CONFIG_WRITE)
            _sources.value = _sources.value.copy(skillConfigWrite = true)
            _skills.value = _skills.value.map { row ->
                if (row.id == skill.id) row.copy(enabled = effective ?: enabled) else row
            }
            CustomizeResult.Success(Unit)
        }

    fun setSkillEnabledAsync(skill: SkillSummary, enabled: Boolean) {
        scope.launch { setSkillEnabled(skill, enabled) }
    }

    /**
     * Opens a local `SKILL.md`. Uses `fs/readFile` (the server reads it inside the
     * rootfs) and falls back to the host filesystem when unavailable. Returns the
     * raw markdown so the screen can render it.
     */
    suspend fun readSkillMarkdown(skill: SkillSummary): CustomizeResult<String> = withContext(Dispatchers.IO) {
        val path = skill.path
            ?: return@withContext CustomizeResult.Failure(
                kind = CustomizeErrorKind.INVALID_REQUEST,
                detail = "skill has no path",
                method = CustomizeProtocol.FS_READ_FILE,
            )
        val viaServer = codex.readFileBase64(path)
        val encoded = viaServer.getOrNull()
        if (encoded != null) {
            return@withContext runCatching {
                String(Base64.getDecoder().decode(encoded), Charsets.UTF_8)
            }.fold(
                onSuccess = { CustomizeResult.Success(it) },
                onFailure = { CustomizeResult.Failure(CustomizeErrorKind.UNKNOWN, it.message, CustomizeProtocol.FS_READ_FILE) },
            )
        }
        val rootfsFile = resolveRootfsFile(path)
        if (rootfsFile != null && rootfsFile.isFile) {
            return@withContext runCatching {
                CustomizeResult.Success(rootfsFile.readText())
            }.getOrElse { CustomizeResult.Failure(CustomizeErrorKind.UNKNOWN, it.message, null) }
        }
        return@withContext fail(viaServer.exceptionOrNull(), CustomizeProtocol.FS_READ_FILE)
    }

    // ---------------- plugins ----------------

    /**
     * `plugin/list` — local marketplaces plus the implicit remote catalog when
     * the account uses the Codex backend. Also refreshes [installed] via
     * `plugin/installed`.
     */
    suspend fun refreshPlugins(force: Boolean = false): CustomizeResult<Unit> = withContext(Dispatchers.IO) {
        ensureConnected()?.let { return@withContext it }
        val list = codex.listPlugins(cwds = listOf(workspace), forceRefetch = force)
        val parsed = list.getOrNull()?.let(CustomizeParsers::parsePluginList)
        if (parsed == null) {
            return@withContext fail(list.exceptionOrNull(), CustomizeProtocol.PLUGIN_LIST)
        }
        _plugins.value = CustomizeFilter.sortPlugins(parsed.plugins)
        _marketplaceErrors.value = parsed.loadErrors
        _sources.value = _sources.value.copy(pluginList = true)

        val installedResult = codex.installedPlugins(cwds = listOf(workspace))
        val installedParsed = installedResult.getOrNull()?.let(CustomizeParsers::parsePluginList)
        if (installedParsed != null) {
            _installed.value = CustomizeFilter.sortPlugins(installedParsed.plugins.filter { it.installed })
            _sources.value = _sources.value.copy(pluginInstalled = true)
        }
        if (parsed.loadErrors.isNotEmpty() && parsed.plugins.isEmpty()) {
            _error.value = CustomizeResult.Failure(
                kind = CustomizeErrorKind.MARKETPLACE_LOAD_FAILED,
                detail = parsed.loadErrors.first().message,
                method = CustomizeProtocol.PLUGIN_LIST,
            )
            return@withContext _error.value!!
        }
        return@withContext CustomizeResult.Success(Unit)
    }

    fun refreshPluginsAsync(force: Boolean = false) {
        scope.launch { refreshPlugins(force) }
    }

    /**
     * `plugin/search` (experimental). Resets pagination when [term] changes;
     * call [loadMoreSearchResults] to fetch the next page with the cursor.
     */
    suspend fun searchPlugins(term: String, searchScope: String? = null): CustomizeResult<Unit> =
        withContext(Dispatchers.IO) {
            _searchTerm.value = term
            if (term.isBlank()) {
                _searchResults.value = emptyList()
                _searchCursor.value = null
                return@withContext CustomizeResult.Success(Unit)
            }
            ensureConnected()?.let { return@withContext it }
            _searching.value = true
            try {
                val params = runCatching {
                    CustomizeProtocol.pluginSearchParams(
                        searchTerm = term,
                        scope = searchScope,
                        cwds = listOf(workspace),
                        limit = CustomizeProtocol.DEFAULT_SEARCH_LIMIT,
                    )
                }.getOrElse { return@withContext CustomizeResult.Failure(CustomizeErrorKind.INVALID_REQUEST, it.message) }

                val result = codex.request(CustomizeProtocol.PLUGIN_SEARCH, params)
                val page = result.getOrNull()?.let(CustomizeParsers::parsePluginSearch)
                    ?: return@withContext fail(result.exceptionOrNull(), CustomizeProtocol.PLUGIN_SEARCH)
                _searchResults.value = page.data
                _searchCursor.value = page.nextCursor
                _sources.value = _sources.value.copy(pluginSearch = true)
                CustomizeResult.Success(Unit)
            } finally {
                _searching.value = false
            }
        }

    fun searchPluginsAsync(term: String, searchScope: String? = null) {
        scope.launch { searchPlugins(term, searchScope) }
    }

    /** Next page of the active search using the returned cursor. */
    suspend fun loadMoreSearchResults(searchScope: String? = null): CustomizeResult<Unit> =
        withContext(Dispatchers.IO) {
            val cursor = _searchCursor.value ?: return@withContext CustomizeResult.Success(Unit)
            val term = _searchTerm.value
            if (term.isBlank()) return@withContext CustomizeResult.Success(Unit)
            ensureConnected()?.let { return@withContext it }
            _searching.value = true
            try {
                val params = CustomizeProtocol.pluginSearchParams(
                    searchTerm = term,
                    scope = searchScope,
                    cwds = listOf(workspace),
                    cursor = cursor,
                    limit = CustomizeProtocol.DEFAULT_SEARCH_LIMIT,
                )
                val result = codex.request(CustomizeProtocol.PLUGIN_SEARCH, params)
                val page = result.getOrNull()?.let(CustomizeParsers::parsePluginSearch)
                    ?: return@withContext fail(result.exceptionOrNull(), CustomizeProtocol.PLUGIN_SEARCH)
                _searchResults.value = CustomizeFilter.mergeSearchResults(_searchResults.value, page.data)
                _searchCursor.value = page.nextCursor
                CustomizeResult.Success(Unit)
            } finally {
                _searching.value = false
            }
        }

    fun clearSearch() {
        _searchTerm.value = ""
        _searchResults.value = emptyList()
        _searchCursor.value = null
    }

    /**
     * `plugin/install`. The app-server does the real work: downloads the bundle,
     * writes config, starts plugin MCP OAuth logins and loads hooks/skills.
     * Afterwards the plugin lists are refreshed so the UI shows the real state.
     */
    suspend fun install(plugin: PluginSummary): CustomizeResult<PluginInstallResult> =
        withContext(Dispatchers.IO) {
            ensureConnected()?.let {
                return@withContext CustomizeResult.Failure(it.kind, it.detail, it.method)
            }
            _installing.value = plugin.id
            try {
                val result = codex.installPlugin(
                    pluginName = plugin.name,
                    marketplacePath = plugin.marketplacePath,
                    marketplaceName = plugin.marketplaceName,
                    installAttemptId = "opencodex-${System.currentTimeMillis()}-${plugin.name.hashCode()}",
                )
                val parsed = result.getOrNull()?.let(CustomizeParsers::parsePluginInstall)
                    ?: return@withContext fail(result.exceptionOrNull(), CustomizeProtocol.PLUGIN_INSTALL)
                _lastInstall.value = parsed
                _sources.value = _sources.value.copy(pluginInstall = true)
                refreshPlugins(force = true)
                if (_skillsSource.value == CustomizeSource.APP_SERVER) refreshSkills(force = true)
                CustomizeResult.Success(parsed)
            } finally {
                _installing.value = null
            }
        }

    fun installAsync(plugin: PluginSummary) {
        scope.launch { install(plugin) }
    }

    /** `plugin/uninstall` (needs the server-side `pluginId`). */
    suspend fun uninstall(plugin: PluginSummary): CustomizeResult<Unit> = withContext(Dispatchers.IO) {
        ensureConnected()?.let { return@withContext it }
        _installing.value = plugin.id
        try {
            val result = codex.uninstallPlugin(plugin.id)
            if (result.isFailure || result.getOrNull() == null) {
                return@withContext fail(result.exceptionOrNull(), CustomizeProtocol.PLUGIN_UNINSTALL)
            }
            _sources.value = _sources.value.copy(pluginUninstall = true)
            refreshPlugins(force = true)
            if (_skillsSource.value == CustomizeSource.APP_SERVER) refreshSkills(force = true)
            CustomizeResult.Success(Unit)
        } finally {
            _installing.value = null
        }
    }

    fun uninstallAsync(plugin: PluginSummary) {
        scope.launch { uninstall(plugin) }
    }

    /** `plugin/read` — full detail (skills, hooks, MCP servers). */
    suspend fun readPlugin(plugin: PluginSummary): CustomizeResult<PluginDetail> =
        withContext(Dispatchers.IO) {
            ensureConnected()?.let {
                return@withContext CustomizeResult.Failure(it.kind, it.detail, it.method)
            }
            val result = codex.readPlugin(
                pluginName = plugin.name,
                marketplacePath = plugin.marketplacePath,
                marketplaceName = plugin.marketplaceName,
            )
            val parsed = result.getOrNull()?.let(CustomizeParsers::parsePluginDetail)
                ?: return@withContext fail(result.exceptionOrNull(), CustomizeProtocol.PLUGIN_READ)
            CustomizeResult.Success(parsed)
        }

    // ---------------- hooks ----------------

    /** `hooks/list` — read-only inventory (plugin hooks included). */
    suspend fun refreshHooks(): CustomizeResult<Unit> = withContext(Dispatchers.IO) {
        ensureConnected()?.let { return@withContext it }
        val result = codex.listHooks(cwds = listOf(workspace))
        val parsed = result.getOrNull()?.let(CustomizeParsers::parseHooks)
            ?: return@withContext fail(result.exceptionOrNull(), CustomizeProtocol.HOOKS_LIST)
        _hooks.value = CustomizeFilter.sortHooks(parsed)
        _sources.value = _sources.value.copy(hooksList = true)
        CustomizeResult.Success(Unit)
    }

    fun refreshHooksAsync() {
        scope.launch { refreshHooks() }
    }

    // ---------------- internals ----------------

    private suspend fun ensureConnected(): CustomizeResult.Failure? {
        if (codex.connected.value) return null
        val result = codex.connect()
        return if (result.isSuccess) {
            null
        } else {
            val failure = CustomizeErrorMapper.failure(result.exceptionOrNull())
            _error.value = failure
            failure
        }
    }

    private fun fail(error: Throwable?, method: String): CustomizeResult.Failure {
        val failure = CustomizeErrorMapper.failure(error, method)
        _error.value = failure
        return failure
    }

    private fun resolveRootfsFile(rootfsPath: String): File? {
        val root = rootfsDir ?: return null
        if (!rootfsPath.startsWith("/")) return null
        return File(root, rootfsPath.trimStart('/'))
    }

    private data class DiskSkills(
        val skills: List<SkillSummary>,
        val errors: List<SkillLoadError>,
    )

    /**
     * Reads `SKILL.md` from the rootfs. Paths mirror codex's own root discovery
     * (`codex-rs/ext/skills/src/host_roots.rs`), see [SkillDiskLayout].
     */
    private suspend fun readSkillsFromDisk(): DiskSkills {
        val root = rootfsDir
            ?: return DiskSkills(emptyList(), listOf(SkillLoadError("<rootfs>", "rootfs não instalado")))
        if (!root.isDirectory) {
            return DiskSkills(emptyList(), listOf(SkillLoadError(root.path, "rootfs não encontrado")))
        }
        val roots = SkillDiskLayout.roots()
        val files = withContext(Dispatchers.IO) {
            roots.map { (rootfsRoot, _) ->
                async {
                    val hostRoot = File(root, rootfsRoot.trimStart('/'))
                    if (!hostRoot.isDirectory) {
                        emptyList<Pair<String, File>>()
                    } else {
                        hostRoot.walkTopDown()
                            // Skip VCS/deps and hidden dirs, but always allow the
                            // root itself (system skills live under `.system`).
                            .onEnter { dir ->
                                dir == hostRoot || (dir.name != "node_modules" && !dir.name.startsWith("."))
                            }
                            .filter { it.isFile && it.name == "SKILL.md" }
                            .map { file ->
                                val relative = file.relativeTo(hostRoot).invariantSeparatorsPath
                                "$rootfsRoot/$relative" to file
                            }
                            .toList()
                    }
                }
            }.awaitAll().flatten()
        }
        val skills = ArrayList<SkillSummary>()
        val errors = ArrayList<SkillLoadError>()
        files.forEach { (rootfsPath, hostFile) ->
            val located = SkillDiskLayout.locate(rootfsPath)
            val text = runCatching { hostFile.readText() }.getOrElse {
                errors += SkillLoadError(rootfsPath, it.message.orEmpty())
                return@forEach
            }
            val folder = hostFile.parentFile?.name ?: "skill"
            val parsed = SkillFrontmatter.parse(text, folder)
            if (parsed == null) {
                errors += SkillLoadError(rootfsPath, "frontmatter inválido ou description ausente")
                skills += SkillDiskLayout.toSummary(
                    rootfsPath = rootfsPath,
                    relativePath = located?.rootfsPath ?: rootfsPath,
                    frontmatter = null,
                    scope = located?.scope ?: SkillScope.UNKNOWN,
                )
                return@forEach
            }
            skills += SkillDiskLayout.toSummary(
                rootfsPath = rootfsPath,
                relativePath = located?.rootfsPath ?: rootfsPath,
                frontmatter = parsed,
                scope = located?.scope ?: SkillScope.UNKNOWN,
            )
        }
        return DiskSkills(skills, errors)
    }
}

/**
 * Method availability discovered lazily. A `false` value means the connection
 * rejected the method (or it is gated), and the UI should disable the action.
 */
data class CustomizeCapabilities(
    val skillsList: Boolean? = null,
    val skillConfigWrite: Boolean? = null,
    val pluginList: Boolean? = null,
    val pluginInstalled: Boolean? = null,
    val pluginSearch: Boolean? = null,
    val pluginInstall: Boolean? = null,
    val pluginUninstall: Boolean? = null,
    val hooksList: Boolean? = null,
) {
    val anyPluginSupport: Boolean get() = pluginList != false

    /** Whether the current connection negotiated `experimentalApi` (needed by search). */
    fun requiresExperimental(method: String): Boolean =
        method == CustomizeProtocol.EXPERIMENTAL_METHOD_PLUGIN_SEARCH
}