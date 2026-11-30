package app.opencodex.github

import java.io.File

/**
 * Writes the GitHub helper artifacts inside the Debian rootfs.
 *
 * Kept separate from [GitHubAuth] so both the auth flow and
 * `RuntimeManager.start()` (self-heal) can install them without an instance.
 * None of the produced files contains a token — they all read
 * `$GITHUB_TOKEN` from the child environment.
 */
object GitHubAuthFiles {

    private const val GITCONFIG_REL = "root/.gitconfig"
    private const val BIN_REL = "usr/local/bin"

    /** Installs the helper scripts + `.gitconfig` block under [rootfs]. Idempotent. */
    @Synchronized
    fun install(rootfs: File) {
        val bin = File(rootfs, BIN_REL).apply { mkdirs() }
        writeExecutable(File(bin, "opencodex-git-credential"), GitHubRuntimeEnv.credentialHelperScript())
        writeExecutable(File(bin, "opencodex-gh"), GitHubRuntimeEnv.ghShimScript())

        val gitconfig = File(rootfs, GITCONFIG_REL)
        gitconfig.parentFile?.mkdirs()
        // Preserve existing user settings; only ensure our helper is present.
        val existing = if (gitconfig.isFile) gitconfig.readText() else ""
        if (!existing.contains("opencodex-git-credential")) {
            gitconfig.writeText(GitHubRuntimeEnv.gitConfig() + existing)
        }
    }

    /** Convenience for `RuntimeManager`, which only knows the app `filesDir`. */
    fun installFromAppFiles(appFilesDir: File) = install(File(appFilesDir, "rootfs"))

    /**
     * Removes the `gh` token state and our credential-helper lines from
     * `.gitconfig`. The scripts stay (they are inert without the env var).
     */
    @Synchronized
    fun clear(rootfs: File) {
        runCatching { File(rootfs, ".config/gh/hosts.yml").delete() }
        val gitconfig = File(rootfs, GITCONFIG_REL)
        if (!gitconfig.isFile) return
        runCatching {
            val cleaned = gitconfig.readText()
                .lineSequence()
                .filterNot { it.contains("opencodex-git-credential") }
                .joinToString("\n")
            gitconfig.writeText(cleaned)
        }
    }

    private fun writeExecutable(file: File, content: String) {
        file.writeText(content)
        file.setExecutable(true, false)
        file.setReadable(true, false)
    }
}