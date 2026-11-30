package app.opencodex.virtualenv.sandbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Path layout, package/name sanitisation and traversal safety. Everything here
 * is pure JVM (no android.*), so it is the first line of defence for the sandbox.
 */
class SandboxPathsTest {

    private val paths = SandboxPaths("/data/user/0/app.opencodex/files/sandbox")

    @Test
    fun `layout is rooted under the sandbox directory`() {
        val pkg = "com.example.game"
        assertEquals(
            "/data/user/0/app.opencodex/files/sandbox/apps/$pkg",
            paths.appDir(pkg),
        )
        assertEquals(
            "/data/user/0/app.opencodex/files/sandbox/apps/$pkg/apk/base.apk",
            paths.baseApk(pkg),
        )
        assertEquals(
            "/data/user/0/app.opencodex/files/sandbox/apps/$pkg/apk/splits/config.arm64_v8a.apk",
            paths.splitApk(pkg, "config.arm64-v8a"),
        )
        assertEquals(
            "/data/user/0/app.opencodex/files/sandbox/apps/$pkg/obb/main.1.com.example.game.obb",
            paths.obbFile(pkg, "main.1.com.example.game"),
        )
        assertEquals(
            "/data/user/0/app.opencodex/files/sandbox/snapshots/snap-1/snapshot.zip",
            paths.snapshotArchive("snap-1"),
        )
        assertEquals(
            "/data/user/0/app.opencodex/files/sandbox/scripts/smoke.json",
            paths.scriptFile("smoke"),
        )
    }

    @Test
    fun `package name validation accepts real packages and rejects junk`() {
        assertTrue(SandboxPaths.isValidPackageName("com.example.app"))
        assertTrue(SandboxPaths.isValidPackageName("a.b"))
        assertTrue(SandboxPaths.isValidPackageName("com.example.app_2"))
        assertFalse(SandboxPaths.isValidPackageName("nodots"))
        assertFalse(SandboxPaths.isValidPackageName(".leading.dot"))
        assertFalse(SandboxPaths.isValidPackageName("com..double"))
        assertFalse(SandboxPaths.isValidPackageName("com.1digit"))
        assertFalse(SandboxPaths.isValidPackageName("com.exa mple"))
        assertFalse(SandboxPaths.isValidPackageName(""))
    }

    @Test
    fun `requirePackage throws for invalid names`() {
        assertTrue(runCatching { SandboxPaths.requirePackage("../evil") }.isFailure)
        assertEquals("com.ok.app", SandboxPaths.requirePackage("com.ok.app"))
    }

    @Test
    fun `file name sanitisation strips separators and traversal`() {
        assertEquals("passwd", SandboxPaths.sanitizeFileName("../../etc/passwd"))
        assertEquals("config_arm64_v8a", SandboxPaths.sanitizeFileName("config/arm64-v8a"))
        assertEquals("split_1", SandboxPaths.sanitizeFileName("split 1"))
        assertEquals("unnamed", SandboxPaths.sanitizeFileName("..."))
        assertEquals("base.apk", SandboxPaths.sanitizeFileName("base.apk"))
    }

    @Test
    fun `normalize collapses dot segments without touching the disk`() {
        assertEquals("/a/b", SandboxPaths.normalize("/a/./b"))
        assertEquals("/a", SandboxPaths.normalize("/a/b/.."))
        assertEquals("/etc/passwd", SandboxPaths.normalize("/a/../../etc/passwd"))
        assertEquals("relative/b", SandboxPaths.normalize("relative/./b"))
    }

    @Test
    fun `isInsideSandbox rejects traversal that escapes the root`() {
        assertTrue(paths.isInsideSandbox("/data/user/0/app.opencodex/files/sandbox/apps/com.x/base.apk"))
        assertTrue(paths.isInsideSandbox("/data/user/0/app.opencodex/files/sandbox"))
        assertFalse(paths.isInsideSandbox("/data/user/0/app.opencodex/files/sandbox-evil/x"))
        assertFalse(paths.isInsideSandbox("/data/user/0/app.opencodex/files/sandbox/../../secret"))
        assertFalse(paths.isInsideSandbox("/data/data/other"))
    }
}