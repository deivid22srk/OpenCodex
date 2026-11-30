package app.opencodex.codex

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Wire layer for the "Customize" surface of the Codex app-server:
 * **skills**, **plugins** and **hooks**.
 *
 * These are official JSON-RPC methods of `codex app-server` (the same transport
 * already used by [CodexClient]) — NOT private ChatGPT endpoints.
 *
 * Source of truth: `openai/codex` @ `rust-v0.172.0` (the version pinned by
 * `RuntimeConfig.CODEX_VERSION`):
 *
 * - method registry: `codex-rs/app-server-protocol/src/protocol/common.rs`
 *   (`SkillsList`, `SkillsExtraRootsSet`, `SkillsConfigWrite`, `HooksList`,
 *   `PluginList`, `PluginSearch`, `PluginInstalled`, `PluginRead`, `PluginInstall`,
 *   `PluginUninstall`, `PluginSkillRead`)
 * - params/responses: `codex-rs/app-server-protocol/src/protocol/v2/plugin.rs`
 *   and `.../v2/plugin_search.rs`
 * - handlers: `codex-rs/app-server/src/request_processors/catalog_processor.rs`
 *   (skills/hooks) and `.../request_processors/plugins{.rs,/search.rs}`
 *
 * Every builder here is pure (no Android, no I/O) so payload shape is covered by
 * JVM unit tests. Unknown/new fields are ignored by the tolerant parsers in
 * `app.opencodex.customize`.
 */
object CustomizeProtocol {
    // ---- methods (wire names, exactly as registered in common.rs) ----
    const val SKILLS_LIST = "skills/list"
    const val SKILLS_EXTRA_ROOTS_SET = "skills/extraRoots/set"
    const val SKILLS_CONFIG_WRITE = "skills/config/write"
    const val HOOKS_LIST = "hooks/list"

    const val PLUGIN_LIST = "plugin/list"
    const val PLUGIN_SEARCH = "plugin/search"
    const val PLUGIN_INSTALLED = "plugin/installed"
    const val PLUGIN_READ = "plugin/read"
    const val PLUGIN_INSTALL = "plugin/install"
    const val PLUGIN_UNINSTALL = "plugin/uninstall"
    const val PLUGIN_SKILL_READ = "plugin/skill/read"

    /** Local file read — used to preview a local `SKILL.md` without disk access. */
    const val FS_READ_FILE = "fs/readFile"

    /**
     * `plugin/search` is annotated `#[experimental("plugin/search")]` in the
     * registry, so the connection must opt in at `initialize`
     * (`capabilities.experimentalApi = true`). Without it the server answers
     * `-32600 "plugin/search requires experimentalApi capability"`.
     */
    const val EXPERIMENTAL_METHOD_PLUGIN_SEARCH = "plugin/search"

    /** `PluginSearchScope` (camelCase on the wire). */
    val SEARCH_SCOPES = listOf("global", "workspace", "personal")

    /** `PluginListMarketplaceKind` — kebab-case on the wire. */
    val MARKETPLACE_KINDS = listOf(
        "local",
        "vertical",
        "workspace-directory",
        "shared-with-me",
        "created-by-me-remote",
    )

    const val DEFAULT_SEARCH_LIMIT = 16
    const val MAX_SEARCH_LIMIT = 1_000

    // ---- skills ----

    /**
     * `skills/list` — `{ cwds?: string[], forceReload?: bool }`.
     * An empty `cwds` makes the server use the session working directory.
     */
    fun skillsListParams(cwds: List<String> = emptyList(), forceReload: Boolean = false): JsonObject =
        buildJsonObject {
            val clean = cwds.filter { it.isNotBlank() }
            if (clean.isNotEmpty()) {
                put("cwds", buildJsonArray { clean.forEach { add(it) } })
            }
            if (forceReload) put("forceReload", true)
        }

    /** `skills/extraRoots/set` — `{ extraRoots: string[] }` (absolute paths). */
    fun skillsExtraRootsParams(extraRoots: List<String>): JsonObject {
        val clean = extraRoots.filter { it.startsWith("/") }
        require(clean.isNotEmpty()) { "extraRoots requires at least one absolute path" }
        return buildJsonObject { put("extraRoots", buildJsonArray { clean.forEach { add(it) } }) }
    }

    /**
     * `skills/config/write` — `{ path? | name?, enabled }`.
     * The handler rejects neither-selector and both-selectors:
     * `"skills/config/write requires exactly one of path or name"`.
     */
    fun skillConfigWriteParams(
        enabled: Boolean,
        path: String? = null,
        name: String? = null,
    ): JsonObject {
        val cleanPath = path?.takeIf { it.isNotBlank() }
        val cleanName = name?.trim()?.takeIf { it.isNotEmpty() }
        require((cleanPath == null) xor (cleanName == null)) {
            "skills/config/write requires exactly one of path or name"
        }
        return buildJsonObject {
            cleanPath?.let { put("path", it) }
            cleanName?.let { put("name", it) }
            put("enabled", enabled)
        }
    }

    /** `hooks/list` — `{ cwds?: string[], threadId?: string }` (never both). */
    fun hooksListParams(cwds: List<String> = emptyList(), threadId: String? = null): JsonObject {
        val clean = cwds.filter { it.isNotBlank() }
        require(threadId.isNullOrBlank() || clean.isEmpty()) {
            "hooks/list accepts either threadId or cwds, not both"
        }
        return buildJsonObject {
            if (clean.isNotEmpty()) put("cwds", buildJsonArray { clean.forEach { add(it) } })
            threadId?.takeIf { it.isNotBlank() }?.let { put("threadId", it) }
        }
    }

    // ---- plugins ----

    /**
     * `plugin/list` — `{ cwds?, marketplaceKinds?, forceRefetch? }`.
     *
     * Important: omitting `marketplaceKinds` is what enables the implicit remote
     * global catalog (`include_global_remote = !explicit_marketplace_kinds`).
     * Pass an explicit list only when the UI really wants a subset.
     */
    fun pluginListParams(
        cwds: List<String> = emptyList(),
        marketplaceKinds: List<String>? = null,
        forceRefetch: Boolean = false,
    ): JsonObject = buildJsonObject {
        val clean = cwds.filter { it.startsWith("/") }
        if (clean.isNotEmpty()) put("cwds", buildJsonArray { clean.forEach { add(it) } })
        marketplaceKinds?.let { kinds ->
            require(kinds.isNotEmpty()) { "marketplaceKinds must not be empty when provided" }
            require(kinds.all { it in MARKETPLACE_KINDS }) { "unknown marketplace kind: $kinds" }
            put("marketplaceKinds", buildJsonArray { kinds.forEach { add(it) } })
        }
        if (forceRefetch) put("forceRefetch", true)
    }

    /** `plugin/installed` — `{ cwds?, installSuggestionPluginNames? }`. */
    fun pluginInstalledParams(cwds: List<String> = emptyList()): JsonObject = buildJsonObject {
        val clean = cwds.filter { it.startsWith("/") }
        if (clean.isNotEmpty()) put("cwds", buildJsonArray { clean.forEach { add(it) } })
    }

    /**
     * `plugin/search` — `{ searchTerm, scope?, cwds?, cursor?, limit? }`.
     * The server trims the term and returns `{data:[], nextCursor:null}` for an
     * empty one, so callers should short-circuit instead of paying a round trip.
     */
    fun pluginSearchParams(
        searchTerm: String,
        scope: String? = null,
        cwds: List<String> = emptyList(),
        cursor: String? = null,
        limit: Int? = null,
    ): JsonObject {
        val term = searchTerm.trim()
        require(term.isNotEmpty()) { "plugin/search requires a non-blank searchTerm" }
        scope?.let { require(it in SEARCH_SCOPES) { "unknown plugin search scope: $it" } }
        return buildJsonObject {
            put("searchTerm", term.take(200))
            scope?.let { put("scope", it) }
            val clean = cwds.filter { it.startsWith("/") }
            if (clean.isNotEmpty()) put("cwds", buildJsonArray { clean.forEach { add(it) } })
            cursor?.takeIf { it.isNotBlank() }?.let { put("cursor", it) }
            limit?.let { put("limit", it.coerceIn(1, MAX_SEARCH_LIMIT)) }
        }
    }

    /**
     * `plugin/read` — `{ marketplacePath? | remoteMarketplaceName?, pluginName }`.
     * The handler rejects both/neither selectors.
     */
    fun pluginReadParams(
        pluginName: String,
        marketplacePath: String? = null,
        remoteMarketplaceName: String? = null,
    ): JsonObject {
        val base = exactlyOneMarketplace(
            method = PLUGIN_READ,
            marketplacePath = marketplacePath,
            remoteMarketplaceName = remoteMarketplaceName,
        )
        return addPluginName(base, pluginName)
    }

    /**
     * `plugin/install` — `{ marketplacePath? | remoteMarketplaceName?, pluginName,
     * installAttemptId? }` → `{ authPolicy, appsNeedingAuth }`.
     */
    fun pluginInstallParams(
        pluginName: String,
        marketplacePath: String? = null,
        remoteMarketplaceName: String? = null,
        installAttemptId: String? = null,
    ): JsonObject {
        val base = exactlyOneMarketplace(
            method = PLUGIN_INSTALL,
            marketplacePath = marketplacePath,
            remoteMarketplaceName = remoteMarketplaceName,
        )
        return addPluginName(base, pluginName).let { withName ->
            if (installAttemptId.isNullOrBlank()) {
                withName
            } else {
                buildJsonObject {
                    withName.forEach { (key, value) -> put(key, value) }
                    put("installAttemptId", installAttemptId.trim())
                }
            }
        }
    }

    /**
     * Selector for `plugin/install`: local marketplaces are addressed by their
     * absolute `marketplacePath`, remote ones by `marketplaceName`.
     */
    fun installParamsFor(
        pluginName: String,
        marketplacePath: String?,
        marketplaceName: String?,
        installAttemptId: String? = null,
    ): JsonObject = pluginInstallParams(
        pluginName = pluginName,
        marketplacePath = marketplacePath,
        remoteMarketplaceName = if (marketplacePath.isNullOrBlank()) marketplaceName else null,
        installAttemptId = installAttemptId,
    )

    fun readParamsFor(
        pluginName: String,
        marketplacePath: String?,
        marketplaceName: String?,
    ): JsonObject = pluginReadParams(
        pluginName = pluginName,
        marketplacePath = marketplacePath,
        remoteMarketplaceName = if (marketplacePath.isNullOrBlank()) marketplaceName else null,
    )

    /**
     * `plugin/uninstall` — `{ pluginId }`.
     * Accepts both a local id (`name@marketplace`) and a remote plugin id.
     */
    fun pluginUninstallParams(pluginId: String): JsonObject {
        val normalized = pluginId.trim()
        require(normalized.isNotEmpty()) { "plugin/uninstall requires pluginId" }
        if (normalized.contains('@')) {
            val (name, marketplace) = normalized.split('@', limit = 2)
            require(name.isNotBlank() && marketplace.isNotBlank()) {
                "invalid local plugin id: $pluginId"
            }
        }
        return buildJsonObject { put("pluginId", normalized) }
    }

    /** `plugin/skill/read` — `{ remoteMarketplaceName, remotePluginId, skillName }`. */
    fun remoteSkillReadParams(
        remoteMarketplaceName: String,
        remotePluginId: String,
        skillName: String,
    ): JsonObject {
        require(remoteMarketplaceName.isNotBlank()) { "remoteMarketplaceName is required" }
        require(remotePluginId.isNotBlank()) { "remotePluginId is required" }
        require(skillName.isNotBlank()) { "skillName is required" }
        return buildJsonObject {
            put("remoteMarketplaceName", remoteMarketplaceName)
            put("remotePluginId", remotePluginId)
            put("skillName", skillName.trim())
        }
    }

    /** `fs/readFile` — `{ path }` → `{ dataBase64 }`. */
    fun readFileParams(path: String): JsonObject {
        require(path.startsWith("/")) { "path must be absolute" }
        return buildJsonObject { put("path", path) }
    }

    // ---- helpers ----

    private fun exactlyOneMarketplace(
        method: String,
        marketplacePath: String?,
        remoteMarketplaceName: String?,
    ): JsonObject {
        val local = marketplacePath?.takeIf { it.isNotBlank() }
        val remote = remoteMarketplaceName?.takeIf { it.isNotBlank() }
        require((local == null) xor (remote == null)) {
            "$method requires exactly one of marketplacePath or remoteMarketplaceName"
        }
        local?.let { require(it.startsWith("/")) { "marketplacePath must be absolute" } }
        return buildJsonObject {
            local?.let { put("marketplacePath", it) }
            remote?.let { put("remoteMarketplaceName", it) }
        }
    }

    private fun addPluginName(base: JsonObject, pluginName: String): JsonObject {
        val name = pluginName.trim()
        require(name.isNotEmpty()) { "pluginName is required" }
        return buildJsonObject {
            base.forEach { (key, value) -> put(key, value) }
            put("pluginName", name)
        }
    }
}