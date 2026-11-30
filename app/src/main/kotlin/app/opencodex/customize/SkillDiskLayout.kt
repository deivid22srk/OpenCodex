package app.opencodex.customize

/**
 * Maps a rootfs-relative `SKILL.md` location to a [SkillSummary] without doing
 * any I/O. The reader in `SkillFallbackReader` walks the directories and hands
 * each file here, so the scope/path logic is unit-testable on the JVM.
 *
 * Root layout inside the rootfs (codex `rust-v0.172.0`,
 * `codex-rs/ext/skills/src/host_roots.rs`):
 * ```
 * $CODEX_HOME/skills/<any>                 → scope "user"    (deprecated-but-supported)
 * $CODEX_HOME/skills/.system/<any>         → scope "system"  (bundled from the binary)
 * ~/.agents/skills/<any>                   → scope "user"
 * <repo>/.codex/skills/<any>               → scope "repo"
 * <repo>/.agents/skills/<any>              → scope "repo"
 * ```
 * `$CODEX_HOME` is `/root/.codex` and the rootfs lives at
 * `<filesDir>/rootfs`, so all of the above are reachable by the host process.
 */
object SkillDiskLayout {
    /** Rootfs-internal CODEX_HOME (see `RuntimeManager.envEntries()`). */
    const val CODEX_HOME = "/root/.codex"

    /** Project workspace inside the rootfs (see `RuntimeConfig.WORKSPACE`). */
    const val WORKSPACE = "/root/workspace"

    private data class RootSpec(val rootfsPath: String, val scope: SkillScope)

    private val ROOTS = listOf(
        // System (bundled) skills must be checked before the user root so they
        // are not classified as user skills.
        RootSpec("$CODEX_HOME/skills/.system", SkillScope.SYSTEM),
        RootSpec("$CODEX_HOME/skills", SkillScope.USER),
        RootSpec("/root/.agents/skills", SkillScope.USER),
        RootSpec("$WORKSPACE/.codex/skills", SkillScope.REPO),
        RootSpec("$WORKSPACE/.agents/skills", SkillScope.REPO),
    )

    data class Located(val scope: SkillScope, val rootfsPath: String)

    /** Resolves the scope of a rootfs path, or null when it is outside known roots. */
    fun locate(rootfsPath: String): Located? {
        val normalized = rootfsPath.replace("//", "/")
        ROOTS.firstOrNull { spec ->
            normalized == spec.rootfsPath || normalized.startsWith(spec.rootfsPath.trimEnd('/') + "/")
        }?.let { spec ->
            return Located(
                scope = spec.scope,
                rootfsPath = normalized.removePrefix(spec.rootfsPath.trimEnd('/') + "/"),
            )
        }
        return null
    }

    /**
     * Builds the summary. @param frontmatter may be null when the file could not
     * be read/parsed — the row is still listed as "invalid" so users see the
     * broken skill instead of it silently disappearing.
     */
    fun toSummary(
        rootfsPath: String,
        relativePath: String,
        frontmatter: SkillFrontmatter.Parsed?,
        scope: SkillScope,
    ): SkillSummary {
        val folder = relativePath.substringBefore("/SKILL.md").substringAfterLast('/')
            .ifBlank { relativePath.substringBeforeLast('/').substringAfterLast('/') }
        val fallbackName = folder.ifBlank { "skill" }
        return SkillSummary(
            id = rootfsPath,
            name = frontmatter?.name ?: fallbackName,
            description = frontmatter?.description.orEmpty(),
            shortDescription = frontmatter?.shortDescription,
            scope = scope,
            path = rootfsPath,
            enabled = frontmatter != null,
            fromFallback = true,
        )
    }

    /** All roots, for the diagnostics row ("lido de: …"). */
    fun roots(): List<Pair<String, SkillScope>> = ROOTS.map { it.rootfsPath to it.scope }
}