package app.opencodex.features

/**
 * Registry of the Customize methods (skills / plugins / hooks) for the feature
 * availability UI.
 *
 * This is additive metadata only: it does not duplicate the request builders
 * (those live in `app.opencodex.codex.CustomizeProtocol` so they can be unit
 * tested without Android) nor the parsing (`app.opencodex.customize`).
 *
 * Why here: `FeatureCommands.kt` already turns a `disabled: Map<String,String>`
 * (populated by `FeatureRepository` when the server rejects a method) into
 * enabled/disabled menu entries. The Customize screen can reuse the same map to
 * grey out actions with an honest reason instead of failing silently.
 */
object CustomizeCommands {
    /** Methods that are safe on every 0.172 connection (no experimental gate). */
    val STABLE: List<String> = listOf(
        "skills/list",
        "skills/extraRoots/set",
        "skills/config/write",
        "hooks/list",
        "plugin/list",
        "plugin/installed",
        "plugin/read",
        "plugin/install",
        "plugin/uninstall",
        "plugin/skill/read",
    )

    /**
     * Methods that require `capabilities.experimentalApi` in `initialize`
     * (`#[experimental(...)]` in `common.rs`). `CodexClient.connect()` opts in,
     * but an older server may still reject them.
     */
    val EXPERIMENTAL: List<String> = listOf("plugin/search")

    val ALL: List<String> = STABLE + EXPERIMENTAL

    fun isExperimental(method: String): Boolean = method in EXPERIMENTAL
}