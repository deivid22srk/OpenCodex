package app.opencodex.github

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SECURITY regression tests for the runtime environment builder.
 *
 * The core guarantee: the token travels only through the child environment.
 * No generated file (`config.toml`, `.gitconfig`, helper scripts) may contain
 * it, and the environment must expose it as both `GITHUB_TOKEN` and `GH_TOKEN`
 * with the credential helper pointed at a script (never at the raw token).
 */
class GitHubRuntimeEnvTest {

    private val token = "ghp_THIS_IS_A_FAKE_TOKEN_1234567890"

    private fun asMap(entries: List<String>): Map<String, String> =
        entries.associate { it.substringBefore('=') to it.substringAfter('=') }

    @Test
    fun `env exposes token under both names`() {
        val env = asMap(GitHubRuntimeEnv.env(token))
        assertEquals(token, env[GitHubRuntimeEnv.TOKEN_ENV])
        assertEquals(token, env[GitHubRuntimeEnv.GH_TOKEN_ENV])
    }

    @Test
    fun `env disables interactive prompts and wires credential helper`() {
        val entries = GitHubRuntimeEnv.env(token)
        assertTrue(entries.contains("GIT_TERMINAL_PROMPT=0"))
        val value = entries.first { it.startsWith("GIT_CONFIG_VALUE_0=") }
        // The helper must reference the variable, not interpolate the secret.
        assertTrue(value.contains("\$GITHUB_TOKEN"))
        assertTrue(value.contains("x-access-token"))
        assertFalse(value.contains(token))
    }

    @Test
    fun `blank or missing token yields no env entries`() {
        assertTrue(GitHubRuntimeEnv.env(null).isEmpty())
        assertTrue(GitHubRuntimeEnv.env("").isEmpty())
        assertTrue(GitHubRuntimeEnv.env("   ").isEmpty())
    }

    @Test
    fun `token is trimmed`() {
        val env = asMap(GitHubRuntimeEnv.env("  $token  "))
        assertEquals(token, env[GitHubRuntimeEnv.TOKEN_ENV])
    }

    @Test
    fun `generated gitconfig never contains the token`() {
        val gitconfig = GitHubRuntimeEnv.gitConfig()
        assertFalse(GitHubRuntimeEnv.containsSecret(gitconfig, token))
        assertTrue(gitconfig.contains("opencodex-git-credential"))
        assertTrue(gitconfig.contains("defaultBranch = main"))
    }

    @Test
    fun `credential helper script reads token from environment only`() {
        val script = GitHubRuntimeEnv.credentialHelperScript()
        assertFalse(GitHubRuntimeEnv.containsSecret(script, token))
        assertTrue(script.contains("GITHUB_TOKEN"))
        assertTrue(script.contains("x-access-token"))
        // Must be a valid shell script with the get branch.
        assertTrue(script.startsWith("#!/bin/sh"))
        // The `$` placeholder must have been expanded, not left literal.
        assertFalse(script.contains("§"))
    }

    @Test
    fun `gh shim never embeds a token and delegates to real gh when present`() {
        val script = GitHubRuntimeEnv.ghShimScript()
        assertFalse(GitHubRuntimeEnv.containsSecret(script, token))
        assertTrue(script.contains("GH_TOKEN"))
        assertTrue(script.contains("repo create"))
        assertTrue(script.contains("repo: use 'create <nome>' ou 'list'"))
        assertTrue(script.contains("pr create"))
        // Delegation guard must skip the shim itself to avoid a recursion loop.
        assertTrue(script.contains("self=\"\$0\""))
        assertFalse(script.contains("§"))
    }

    @Test
    fun `all runtime artifacts are secret free`() {
        val artifacts = listOf(
            GitHubRuntimeEnv.gitConfig(),
            GitHubRuntimeEnv.credentialHelperScript(),
            GitHubRuntimeEnv.ghShimScript(),
        )
        artifacts.forEach { assertFalse(GitHubRuntimeEnv.containsSecret(it, token)) }
    }

    @Test
    fun `default scopes cover repo org and workflow`() {
        val scopes = GitHubRuntimeEnv.DEFAULT_SCOPES.split(' ')
        assertTrue(scopes.containsAll(listOf("repo", "read:org", "workflow")))
    }
}