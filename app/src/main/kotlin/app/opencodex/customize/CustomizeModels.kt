package app.opencodex.customize

/**
 * Immutable view models for the Customize surface. They are deliberately
 * decoupled from the wire types: parsing happens in `CustomizeParsers.kt`
 * (pure JVM, unit-tested) and the UI/Repository only ever sees these.
 *
 * Field provenance (app-server `rust-v0.172.0`):
 * - [SkillSummary]    ← `SkillsListEntry.skills[]` (`v2/SkillMetadata`) / `SkillSummary` (`v2/plugin.rs`)
 * - [PluginSummary]   ← `PluginSummary` (`v2/plugin.rs`)
 * - [PluginSearchHit] ← `PluginSearchResult` (`v2/plugin_search.rs`)
 * - [HookSummary]     ← `HookMetadata` (`v2/plugin.rs`)
 */

/** Where a skill came from — mirrors `SkillScope` on the wire. */
enum class SkillScope {
    USER, REPO, SYSTEM, ADMIN, UNKNOWN;

    companion object {
        fun fromWire(value: String?): SkillScope = when (value?.trim()?.lowercase()) {
            "user" -> USER
            "repo" -> REPO
            "system" -> SYSTEM
            "admin" -> ADMIN
            else -> UNKNOWN
        }
    }
}

/**
 * One skill row. `id` is stable for list keys: the canonical `SKILL.md` path
 * when the server reports one, otherwise `scope:name` (fallback reader).
 */
data class SkillSummary(
    val id: String,
    val name: String,
    val description: String,
    val shortDescription: String? = null,
    val scope: SkillScope = SkillScope.UNKNOWN,
    /** Absolute path of `SKILL.md` inside the rootfs, when known. */
    val path: String? = null,
    val enabled: Boolean = true,
    /** Owning plugin id (`name@marketplace`) when the skill ships in a plugin. */
    val pluginId: String? = null,
    /** `interface.displayName` when present. */
    val displayName: String? = null,
    /** True when this row came from the on-disk fallback reader, not `skills/list`. */
    val fromFallback: Boolean = false,
) {
    /** Text used by the local filter (name + description, case-insensitive). */
    val searchable: String
        get() = buildString {
            append(name)
            append(' ')
            append(displayName.orEmpty())
            append(' ')
            append(description)
            append(' ')
            append(shortDescription.orEmpty())
        }.lowercase()

    val title: String get() = displayName?.takeIf { it.isNotBlank() } ?: name
}

/** A skill as it arrives from `plugin/read` / `plugin/skill/read`. */
data class PluginSkill(
    val name: String,
    val description: String,
    val shortDescription: String? = null,
    val path: String? = null,
    val enabled: Boolean = true,
)

/** `PluginSource` (tagged enum on the wire: local / git / npm / remote). */
enum class PluginSource { LOCAL, GIT, NPM, REMOTE, UNKNOWN }

data class PluginInterface(
    val displayName: String? = null,
    val shortDescription: String? = null,
    val longDescription: String? = null,
    val developerName: String? = null,
    val category: String? = null,
    val capabilities: List<String> = emptyList(),
    val websiteUrl: String? = null,
)

/**
 * One plugin row (`PluginSummary`). `installed`/`enabled` come straight from the
 * server; the repository never guesses them.
 */
data class PluginSummary(
    /** Local plugin id: `name@marketplace` (or the remote id for remote plugins). */
    val id: String,
    val name: String,
    val installed: Boolean = false,
    val enabled: Boolean = false,
    val source: PluginSource = PluginSource.UNKNOWN,
    val marketplaceName: String = "",
    /** Absolute local marketplace file path; null for remote-only marketplaces. */
    val marketplacePath: String? = null,
    val remotePluginId: String? = null,
    val version: String? = null,
    val localVersion: String? = null,
    val installPolicy: String? = null,
    val authPolicy: String? = null,
    val availability: String? = null,
    val interfaceInfo: PluginInterface? = null,
    val keywords: List<String> = emptyList(),
) {
    val displayName: String get() = interfaceInfo?.displayName?.takeIf { it.isNotBlank() } ?: name
    val description: String?
        get() = interfaceInfo?.shortDescription?.takeIf { it.isNotBlank() }
            ?: interfaceInfo?.longDescription?.takeIf { it.isNotBlank() }

    /** True when this marketplace is remote (installed via `remoteMarketplaceName`). */
    val isRemote: Boolean get() = marketplacePath == null

    val canInstall: Boolean
        get() = !installed && availability?.uppercase() != "DISABLED_BY_ADMIN" &&
            installPolicy?.uppercase() != "NOT_AVAILABLE"

    /** Identity key across marketplaces (remote id wins, else local id). */
    val identity: String get() = remotePluginId?.takeIf { it.isNotBlank() } ?: id

    val searchable: String
        get() = buildString {
            append(name)
            append(' ')
            append(displayName)
            append(' ')
            append(description.orEmpty())
            append(' ')
            append(keywords.joinToString(" "))
        }.lowercase()
}

/** One `plugin/search` hit: plugin + owning marketplace. */
data class PluginSearchHit(
    val plugin: PluginSummary,
    val marketplaceName: String,
    val marketplacePath: String? = null,
)

/** One page of `plugin/search`. */
data class PluginSearchPage(
    val data: List<PluginSearchHit> = emptyList(),
    val nextCursor: String? = null,
) {
    val hasMore: Boolean get() = !nextCursor.isNullOrBlank()
}

/** Result of a successful `plugin/install`. */
data class PluginInstallResult(
    /** `ON_INSTALL` | `ON_USE` (whatever the server answered). */
    val authPolicy: String? = null,
    /** Apps that still need OAuth/authorization before use. */
    val appsNeedingAuth: List<PluginApp> = emptyList(),
)

data class PluginApp(
    val id: String,
    val name: String,
    val description: String? = null,
    val installUrl: String? = null,
    val category: String? = null,
)

/** `PluginDetail` (subset) returned by `plugin/read`. */
data class PluginDetail(
    val plugin: PluginSummary,
    val marketplaceName: String = "",
    val marketplacePath: String? = null,
    val description: String? = null,
    val skills: List<PluginSkill> = emptyList(),
    val hooks: List<PluginHook> = emptyList(),
    val mcpServers: List<String> = emptyList(),
)

data class PluginHook(val key: String, val eventName: String)

/** Read-only hook row (`HookMetadata`). Informational: the app never edits hooks. */
data class HookSummary(
    val key: String,
    val eventName: String,
    val handlerType: String? = null,
    /** Human summary of the handler (command line, MCP tool, …). */
    val handlerDetail: String? = null,
    val matcher: String? = null,
    val sourcePath: String? = null,
    val source: String? = null,
    val pluginId: String? = null,
    val enabled: Boolean = true,
    val trustStatus: String? = null,
    val timeoutSec: Long? = null,
)

/** Errors surfaced by the on-disk fallback readers and by `skills/list`. */
data class SkillLoadError(val path: String, val message: String)

/**
 * Where a list came from. The UI must be able to say *how* the data was
 * obtained, so this is part of the contract (see `docs/customize/INTEGRATION.md`).
 */
enum class CustomizeSource {
    /** Official `skills/list` and `plugin/…` app-server methods. */
    APP_SERVER,

    /**
     * `skills/list` unavailable (method not found / experimental gate):
     * `SKILL.md` files were read from the rootfs by the host (see
     * `SkillFallbackReader`). Read-only: enable/disable needs the app-server.
     */
    DISK_FALLBACK,
}

/** Result envelope used by every repository operation. Never throws. */
sealed interface CustomizeResult<out T> {
    data class Success<T>(val value: T) : CustomizeResult<T>

    /**
     * @param kind machine-readable failure kind (UI maps to `oc_cz_*` strings)
     * @param detail raw server message / exception text (technical, may be shown
     *   only behind the debug flag — see `uiErrorFor`)
     */
    data class Failure(
        val kind: CustomizeErrorKind,
        val detail: String? = null,
        val method: String? = null,
    ) : CustomizeResult<Nothing>

    fun getOrNull(): T? = (this as? Success)?.value
}

/**
 * Failure taxonomy. The UI resolves each to a localized message; nothing here
 * is user-facing text.
 */
enum class CustomizeErrorKind {
    /** Method is not implemented by this app-server version (`-32601`). */
    UNSUPPORTED,

    /** Method exists but the connection did not opt into `experimentalApi`. */
    EXPERIMENTAL_REQUIRED,

    /** Not signed in (remote marketplace / plugin catalog needs ChatGPT auth). */
    AUTH_REQUIRED,

    /** Plugins/skills feature flag disabled on the server config. */
    FEATURE_DISABLED,

    /** Bad arguments rejected locally before hitting the server. */
    INVALID_REQUEST,

    /** `plugin/list` reported marketplace load errors. */
    MARKETPLACE_LOAD_FAILED,

    /** Transport died / timed out. */
    TRANSPORT,

    UNKNOWN,
}