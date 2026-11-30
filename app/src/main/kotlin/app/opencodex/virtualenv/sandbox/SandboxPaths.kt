package app.opencodex.virtualenv.sandbox

/**
 * Pure computation of every path used by the sandbox. Kept free of `android.*`
 * so path layout, sanitisation and traversal-safety are unit-testable on the JVM.
 *
 * Layout (under the app's private `filesDir`):
 *
 * ```
 * sandbox/
 *   index.json                     staged-app registry
 *   apps/<pkg>/
 *     meta.json                    StagedApp record
 *     apk/base.apk                 main APK
 *     apk/splits/<name>.apk        split APKs
 *     obb/<name>.obb               expansion files
 *     data/                        sandbox-managed app data (virtual mode)
 *   snapshots/<id>/                snapshot archives + manifest
 *   scripts/<name>.json            saved automation scripts
 * ```
 */
class SandboxPaths(private val root: String) {

    private val cleanRoot: String = root.trimEnd('/')

    val sandboxRoot: String get() = cleanRoot
    val appsDir: String get() = "$cleanRoot/apps"
    val snapshotsDir: String get() = "$cleanRoot/snapshots"
    val scriptsDir: String get() = "$cleanRoot/scripts"
    val indexFile: String get() = "$cleanRoot/index.json"

    fun appDir(pkg: String): String = "$appsDir/${requirePackage(pkg)}"

    fun metaFile(pkg: String): String = "${appDir(pkg)}/meta.json"

    fun apkDir(pkg: String): String = "${appDir(pkg)}/apk"

    fun baseApk(pkg: String): String = "${apkDir(pkg)}/base.apk"

    fun splitsDir(pkg: String): String = "${apkDir(pkg)}/splits"

    fun splitApk(pkg: String, splitName: String): String =
        "${splitsDir(pkg)}/${sanitizeFileName(splitName).ensureApkSuffix()}"

    fun obbDir(pkg: String): String = "${appDir(pkg)}/obb"

    fun obbFile(pkg: String, fileName: String): String =
        "${obbDir(pkg)}/${sanitizeFileName(fileName).ensureObbSuffix()}"

    fun dataDir(pkg: String): String = "${appDir(pkg)}/data"

    fun snapshotDir(id: String): String = "$snapshotsDir/${sanitizeFileName(id)}"

    fun snapshotArchive(id: String): String = "${snapshotDir(id)}/snapshot.zip"

    fun snapshotManifest(id: String): String = "${snapshotDir(id)}/manifest.json"

    fun scriptFile(name: String): String = "$scriptsDir/${sanitizeFileName(name).ensureJsonSuffix()}"

    /**
     * True when [path] is contained by [root] after resolving `..` segments
     * textually. Used to reject path traversal before touching the filesystem.
     */
    fun isInsideSandbox(path: String): Boolean = normalize(path).startsWith("$cleanRoot/") ||
        normalize(path) == cleanRoot

    companion object {
        private val PACKAGE_SEGMENT = Regex("[A-Za-z][A-Za-z0-9_]*")
        private const val MAX_PACKAGE_LENGTH = 255

        /** Android package names: dot-separated segments, each starting with a letter. */
        fun isValidPackageName(pkg: String): Boolean {
            if (pkg.isEmpty() || pkg.length > MAX_PACKAGE_LENGTH) return false
            val segments = pkg.split('.')
            if (segments.size < 2) return false
            return segments.all { PACKAGE_SEGMENT.matches(it) }
        }

        fun requirePackage(pkg: String): String {
            require(isValidPackageName(pkg)) { "invalid package name: $pkg" }
            return pkg
        }

        /** Strips directories and any character that is not safe on ext4/APK tooling. */
        fun sanitizeFileName(name: String): String {
            val base = name.substringAfterLast('/').substringAfterLast('\\')
            val cleaned = base.map { ch ->
                when {
                    ch.isLetterOrDigit() -> ch
                    ch in "._-" -> ch
                    else -> '_'
                }
            }.joinToString("")
            return cleaned.trim('.', '_').ifEmpty { "unnamed" }
        }

        /**
         * Textual normalisation of a POSIX-ish path: collapses `.` and `..`
         * without hitting the filesystem (so it is safe and testable).
         */
        fun normalize(path: String): String {
            val absolute = path.startsWith("/")
            val out = ArrayDeque<String>()
            for (segment in path.split('/')) {
                when (segment) {
                    "", "." -> Unit
                    ".." -> if (out.isNotEmpty()) out.removeLast() else Unit
                    else -> out.addLast(segment)
                }
            }
            val joined = out.joinToString("/")
            return if (absolute) "/$joined" else joined
        }

        private fun String.ensureApkSuffix(): String =
            if (endsWith(".apk", ignoreCase = true)) this else "$this.apk"

        private fun String.ensureObbSuffix(): String =
            if (endsWith(".obb", ignoreCase = true)) this else "$this.obb"

        private fun String.ensureJsonSuffix(): String =
            if (endsWith(".json", ignoreCase = true)) this else "$this.json"
    }
}
