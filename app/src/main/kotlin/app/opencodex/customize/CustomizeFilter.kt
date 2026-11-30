package app.opencodex.customize

/**
 * Local filtering/sorting for the Customize lists. Pure functions so the
 * screen's search box is covered by JVM tests.
 *
 * Ranking mirrors the server's `plugin_search_match_rank` ordering
 * (`codex-rs/app-server/src/request_processors/plugins/search.rs`): exact
 * title match → prefix → contains → description/keyword match.
 */
object CustomizeFilter {
    /** Normalizes like codex: lowercase, keep alphanumerics, collapse separators. */
    fun normalize(value: String): String {
        val out = StringBuilder()
        value.lowercase().forEach { char ->
            when {
                char.isLetterOrDigit() -> out.append(char)
                out.isNotEmpty() && out.last() != ' ' -> out.append(' ')
            }
        }
        return out.toString().trim()
    }

    fun filterSkills(skills: List<SkillSummary>, query: String): List<SkillSummary> {
        val term = normalize(query)
        if (term.isEmpty()) return skills
        return skills
            .mapNotNull { skill -> rank(term, skill.name, skill.title, skill.searchable)?.let { it to skill } }
            .sortedWith(compareBy({ it.first }, { it.second.name.lowercase() }))
            .map { it.second }
    }

    fun filterPlugins(plugins: List<PluginSummary>, query: String): List<PluginSummary> {
        val term = normalize(query)
        if (term.isEmpty()) return plugins
        return plugins
            .mapNotNull { plugin -> rank(term, plugin.name, plugin.displayName, plugin.searchable)?.let { it to plugin } }
            .sortedWith(compareBy({ it.first }, { it.second.name.lowercase() }))
            .map { it.second }
    }

    fun filterHooks(hooks: List<HookSummary>, query: String): List<HookSummary> {
        val term = normalize(query)
        if (term.isEmpty()) return hooks
        return hooks.filter { hook ->
            listOf(hook.key, hook.eventName, hook.handlerDetail.orEmpty(), hook.matcher.orEmpty())
                .any { normalize(it).contains(term) }
        }
    }

    /** Lower is better; null means "no match". */
    private fun rank(term: String, internalName: String, displayName: String, searchable: String): Int? {
        val internal = normalize(internalName)
        val display = normalize(displayName)
        return when {
            display == term || internal == term -> 0
            display.startsWith(term) || internal.startsWith(term) -> 1
            display.contains(term) || internal.contains(term) -> 2
            normalize(searchable).contains(term) -> 3
            else -> null
        }
    }

    /**
     * Merges a freshly fetched search page into an existing list, preserving
     * order and dropping duplicates by [PluginSummary.identity] (the server can
     * return the same plugin from a local and a remote marketplace).
     */
    fun mergeSearchResults(
        existing: List<PluginSearchHit>,
        page: List<PluginSearchHit>,
    ): List<PluginSearchHit> {
        val seen = existing.mapTo(HashSet()) { it.plugin.identity }
        val merged = existing.toMutableList()
        page.forEach { hit ->
            if (seen.add(hit.plugin.identity)) merged += hit
        }
        return merged
    }

    /** Stable grouping order for the plugin list: installed first, then name. */
    fun sortPlugins(plugins: List<PluginSummary>): List<PluginSummary> =
        plugins.sortedWith(
            compareByDescending<PluginSummary> { it.installed }
                .thenByDescending { it.enabled }
                .thenBy { it.name.lowercase() },
        )

    fun sortSkills(skills: List<SkillSummary>): List<SkillSummary> =
        skills.sortedWith(
            compareBy<SkillSummary> { it.scope.ordinal }
                .thenByDescending { it.enabled }
                .thenBy { it.name.lowercase() },
        )

    fun sortHooks(hooks: List<HookSummary>): List<HookSummary> =
        hooks.sortedWith(compareBy({ it.eventName.lowercase() }, { it.key.lowercase() }))
}