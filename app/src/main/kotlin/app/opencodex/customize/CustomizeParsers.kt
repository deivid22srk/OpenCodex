package app.opencodex.customize

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Tolerant readers for the Customize responses. Pure JVM: no Android, no I/O.
 *
 * Wire shapes (app-server `rust-v0.172.0`):
 * ```
 * skills/list       → { data: [ { cwd, skills: [SkillMetadata], errors: [ {path,message} ] } ] }
 * plugin/list       → { marketplaces: [ { name, path?, interface?, plugins: [PluginSummary] } ],
 *                       marketplaceLoadErrors: [...], featuredPluginIds: [...] }
 * plugin/installed  → { marketplaces: [...], marketplaceLoadErrors: [...] }
 * plugin/search     → { data: [ { plugin: PluginSummary, marketplaceName, marketplacePath? } ],
 *                       nextCursor: string|null }
 * plugin/install    → { authPolicy: "ON_INSTALL"|"ON_USE", appsNeedingAuth: [AppSummary] }
 * plugin/read       → { plugin: PluginDetail }
 * plugin/skill/read → { contents: string|null }
 * hooks/list        → { data: [ { cwd, hooks: [HookMetadata], warnings: [...], errors: [...] } ] }
 * fs/readFile       → { dataBase64 }
 * ```
 */
object CustomizeParsers {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    // ---- low-level helpers (also used by the fallback reader's tests) ----

    fun obj(element: JsonElement?): JsonObject? = element as? JsonObject

    fun arr(element: JsonElement?): JsonArray? = element as? JsonArray

    fun str(element: JsonElement?): String? {
        val primitive = element as? JsonPrimitive ?: return null
        if (primitive is JsonNull) return null
        val raw = primitive.content
        return raw.takeIf { it.isNotBlank() && it != "null" }
    }

    fun str(obj: JsonObject?, key: String): String? = obj?.get(key).let(::str)

    fun bool(element: JsonElement?): Boolean? = str(element)?.toBooleanStrictOrNull()

    fun bool(obj: JsonObject?, key: String): Boolean? = bool(obj?.get(key))

    fun long(element: JsonElement?): Long? = str(element)?.toLongOrNull()

    fun stringList(element: JsonElement?): List<String> =
        arr(element)?.mapNotNull { str(it) } ?: emptyList()

    // ---- skills/list ----

    /** `SkillsListResponse` → flat skill list (all cwds merged, de-duplicated by path). */
    fun parseSkillsList(element: JsonElement?): List<SkillSummary>? {
        val data = arr(obj(element)?.get("data")) ?: return null
        val seen = LinkedHashMap<String, SkillSummary>()
        data.forEach { entry ->
            val skills = arr(obj(entry)?.get("skills")) ?: return@forEach
            skills.forEach { raw ->
                val skill = parseSkill(raw) ?: return@forEach
                seen.putIfAbsent(skill.id, skill)
            }
        }
        return seen.values.toList()
    }

    /** `SkillsListEntry.errors[]` flattened into one list for the diagnostics row. */
    fun parseSkillErrors(element: JsonElement?): List<SkillLoadError> {
        val data = arr(obj(element)?.get("data")) ?: return emptyList()
        return data.flatMap { entry ->
            arr(obj(entry)?.get("errors")).orEmpty().mapNotNull { raw ->
                val e = obj(raw) ?: return@mapNotNull null
                val path = str(e, "path") ?: return@mapNotNull null
                SkillLoadError(path, str(e, "message").orEmpty())
            }
        }
    }

    /** `SkillMetadata` (plugin.rs) — also used for `plugin/read`'s `SkillSummary`. */
    fun parseSkill(element: JsonElement?): SkillSummary? {
        val o = obj(element) ?: return null
        val name = str(o, "name") ?: return null
        val path = normalizeSkillPath(str(o, "path"))
        val scope = SkillScope.fromWire(str(o, "scope"))
        val iface = obj(o["interface"])
        val enabled = bool(o, "enabled") ?: true
        return SkillSummary(
            id = path ?: "${scope.name.lowercase()}:$name",
            name = name,
            description = str(o, "description").orEmpty(),
            shortDescription = str(o, "shortDescription")
                ?: str(iface, "shortDescription"),
            scope = scope,
            path = path,
            enabled = enabled,
            pluginId = str(o, "pluginId"),
            displayName = str(iface, "displayName"),
        )
    }

    /**
     * `SkillMetadata.path` is a `LegacyAppPathString`: usually a native absolute
     * path (`/root/.codex/skills/x/SKILL.md`), but the field can also carry a
     * `file:` URI in newer builds. Normalize to a native absolute path when
     * possible so `fs/readFile` and the fallback reader agree.
     */
    fun normalizeSkillPath(raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (!value.startsWith("file:")) return value
        val pathPart = value.removePrefix("file://").removePrefix("file:")
        if (!pathPart.startsWith("/")) return value
        return runCatching { java.net.URLDecoder.decode(pathPart, "UTF-8") }.getOrDefault(pathPart)
    }

    // ---- plugin/list + plugin/installed ----

    /** Parsed marketplace list plus per-marketplace load errors. */
    data class PluginList(
        val plugins: List<PluginSummary> = emptyList(),
        val loadErrors: List<SkillLoadError> = emptyList(),
        val featuredPluginIds: List<String> = emptyList(),
    )

    fun parsePluginList(element: JsonElement?): PluginList? {
        val root = obj(element) ?: return null
        val marketplaces = arr(root["marketplaces"]) ?: return null
        val plugins = ArrayList<PluginSummary>()
        val seen = HashSet<String>()
        marketplaces.forEach { raw ->
            val marketplace = obj(raw) ?: return@forEach
            val marketplaceName = str(marketplace, "name").orEmpty()
            val marketplacePath = str(marketplace, "path")
            val marketplaceDisplay = str(obj(marketplace["interface"]), "displayName")
            arr(marketplace["plugins"]).orEmpty().forEach { pluginRaw ->
                val plugin = parsePlugin(
                    pluginRaw,
                    marketplaceName = marketplaceName,
                    marketplacePath = marketplacePath,
                    marketplaceDisplay = marketplaceDisplay,
                ) ?: return@forEach
                seen.add(plugin.identity)
                plugins += plugin
            }
        }
        return PluginList(
            plugins = plugins,
            loadErrors = parseLoadErrors(root["marketplaceLoadErrors"]),
            featuredPluginIds = stringList(root["featuredPluginIds"]),
        )
    }

    private fun parseLoadErrors(element: JsonElement?): List<SkillLoadError> =
        arr(element).orEmpty().mapNotNull { raw ->
            val o = obj(raw) ?: return@mapNotNull null
            val path = str(o, "marketplacePath") ?: return@mapNotNull null
            SkillLoadError(path, str(o, "message").orEmpty())
        }

    /** `PluginSummary` (camelCase). */
    fun parsePlugin(
        element: JsonElement?,
        marketplaceName: String = "",
        marketplacePath: String? = null,
        marketplaceDisplay: String? = null,
    ): PluginSummary? {
        val o = obj(element) ?: return null
        val name = str(o, "name") ?: return null
        val id = str(o, "id") ?: if (marketplaceName.isNotBlank()) {
            "$name@$marketplaceName"
        } else {
            name
        }
        return PluginSummary(
            id = id,
            name = name,
            installed = bool(o, "installed") ?: false,
            enabled = bool(o, "enabled") ?: false,
            source = parseSource(o["source"]),
            marketplaceName = marketplaceName,
            marketplacePath = marketplacePath,
            remotePluginId = str(o, "remotePluginId"),
            version = str(o, "version"),
            localVersion = str(o, "localVersion"),
            installPolicy = str(o, "installPolicy"),
            authPolicy = str(o, "authPolicy"),
            availability = str(o, "availability"),
            interfaceInfo = parseInterface(o["interface"])?.let { iface ->
                if (marketplaceDisplay != null && iface.displayName == null) {
                    iface.copy(displayName = marketplaceDisplay)
                } else {
                    iface
                }
            },
            keywords = stringList(o["keywords"]),
        )
    }

    /** `PluginSource` is `{ type: "local"|"git"|"npm"|"remote", ... }`. */
    fun parseSource(element: JsonElement?): PluginSource =
        when (str(obj(element), "type")?.lowercase()) {
            "local" -> PluginSource.LOCAL
            "git" -> PluginSource.GIT
            "npm" -> PluginSource.NPM
            "remote" -> PluginSource.REMOTE
            else -> PluginSource.UNKNOWN
        }

    fun parseInterface(element: JsonElement?): PluginInterface? {
        val o = obj(element) ?: return null
        return PluginInterface(
            displayName = str(o, "displayName"),
            shortDescription = str(o, "shortDescription"),
            longDescription = str(o, "longDescription"),
            developerName = str(o, "developerName"),
            category = str(o, "category"),
            capabilities = stringList(o["capabilities"]),
            websiteUrl = str(o, "websiteUrl"),
        )
    }

    // ---- plugin/search ----

    fun parsePluginSearch(element: JsonElement?): PluginSearchPage? {
        val root = obj(element) ?: return null
        val data = arr(root["data"]) ?: return null
        val hits = data.mapNotNull { raw ->
            val o = obj(raw) ?: return@mapNotNull null
            val marketplaceName = str(o, "marketplaceName").orEmpty()
            val marketplacePath = str(o, "marketplacePath")
            val plugin = parsePlugin(
                o["plugin"],
                marketplaceName = marketplaceName,
                marketplacePath = marketplacePath,
            ) ?: return@mapNotNull null
            PluginSearchHit(plugin, marketplaceName, marketplacePath)
        }
        return PluginSearchPage(hits, str(root, "nextCursor"))
    }

    // ---- plugin/install ----

    fun parsePluginInstall(element: JsonElement?): PluginInstallResult? {
        val root = obj(element) ?: return null
        return PluginInstallResult(
            authPolicy = str(root, "authPolicy"),
            appsNeedingAuth = parseApps(root["appsNeedingAuth"]),
        )
    }

    fun parseApps(element: JsonElement?): List<PluginApp> =
        arr(element).orEmpty().mapNotNull { raw ->
            val o = obj(raw) ?: return@mapNotNull null
            val id = str(o, "id") ?: return@mapNotNull null
            PluginApp(
                id = id,
                name = str(o, "name") ?: id,
                description = str(o, "description"),
                installUrl = str(o, "installUrl"),
                category = str(o, "category"),
            )
        }

    // ---- plugin/read ----

    fun parsePluginDetail(element: JsonElement?): PluginDetail? {
        val root = obj(element) ?: return null
        val detail = obj(root["plugin"]) ?: obj(root) ?: return null
        val marketplaceName = str(detail, "marketplaceName").orEmpty()
        val marketplacePath = str(detail, "marketplacePath")
        val summary = parsePlugin(
            detail["summary"],
            marketplaceName = marketplaceName,
            marketplacePath = marketplacePath,
        ) ?: return null
        return PluginDetail(
            plugin = summary,
            marketplaceName = marketplaceName,
            marketplacePath = marketplacePath,
            description = str(detail, "description"),
            skills = arr(detail["skills"]).orEmpty().mapNotNull { raw ->
                val o = obj(raw) ?: return@mapNotNull null
                val name = str(o, "name") ?: return@mapNotNull null
                PluginSkill(
                    name = name,
                    description = str(o, "description").orEmpty(),
                    shortDescription = str(o, "shortDescription"),
                    path = str(o, "path"),
                    enabled = bool(o, "enabled") ?: true,
                )
            },
            hooks = arr(detail["hooks"]).orEmpty().mapNotNull { raw ->
                val o = obj(raw) ?: return@mapNotNull null
                val key = str(o, "key") ?: return@mapNotNull null
                PluginHook(key, str(o, "eventName").orEmpty())
            },
            mcpServers = stringList(detail["mcpServers"]),
        )
    }

    /** `plugin/skill/read` → `{ contents: string|null }`. */
    fun parseSkillContents(element: JsonElement?): String? = str(obj(element), "contents")

    // ---- hooks/list ----

    fun parseHooks(element: JsonElement?): List<HookSummary>? {
        val data = arr(obj(element)?.get("data")) ?: return null
        return data.flatMap { entry ->
            arr(obj(entry)?.get("hooks")).orEmpty().mapNotNull { raw -> parseHook(raw) }
        }
    }

    /**
     * `HookMetadata` has `handlerType` as the tagged discriminator:
     * `command` | `mcpTool` | `prompt` | `agent`.
     */
    fun parseHook(element: JsonElement?): HookSummary? {
        val o = obj(element) ?: return null
        val key = str(o, "key") ?: return null
        val handlerType = str(o, "handlerType")
        val detail = when (handlerType?.lowercase()) {
            "command" -> str(o, "command")
            "mcptool" -> listOfNotNull(str(o, "server"), str(o, "tool")).joinToString("/")
            else -> null
        }
        return HookSummary(
            key = key,
            eventName = str(o, "eventName").orEmpty(),
            handlerType = handlerType,
            handlerDetail = detail,
            matcher = str(o, "matcher"),
            sourcePath = str(o, "sourcePath"),
            source = str(o, "source"),
            pluginId = str(o, "pluginId"),
            enabled = bool(o, "enabled") ?: true,
            trustStatus = str(o, "trustStatus"),
            timeoutSec = long(o["timeoutSec"]),
        )
    }

    // ---- misc ----

    /** True when the element is an object with `data: []` (nothing to show). */
    fun isEmptyData(element: JsonElement?): Boolean {
        val data = arr(obj(element)?.get("data"))
        return data != null && data.isEmpty()
    }
}