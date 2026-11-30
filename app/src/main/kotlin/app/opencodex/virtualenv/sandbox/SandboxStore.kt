package app.opencodex.virtualenv.sandbox

import app.opencodex.virtualenv.model.ApkArtifact
import app.opencodex.virtualenv.model.ArtifactKind
import app.opencodex.virtualenv.model.InstallStrategy
import app.opencodex.virtualenv.model.StagedApp
import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvException
import app.opencodex.virtualenv.session.InstallRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Stores staged apps in private app storage. All filesystem I/O runs on
 * [Dispatchers.IO]; nothing is ever written outside `filesDir/sandbox`.
 *
 * Layout is defined by [SandboxPaths]. The registry (`index.json`) is a simple
 * JSON array of [StagedApp] records; it is the source of truth for `vm_list`.
 */
class SandboxStore(
    private val paths: SandboxPaths,
    private val resolver: SourceResolver,
    private val parser: AndroidPackageParser,
    /** Returns true when the package is actually installed on the device (launchable now). */
    private val deviceInstalled: (String) -> Boolean = { false },
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    // ---------------- Reads ----------------

    suspend fun list(filter: String? = null): List<StagedApp> = withContext(Dispatchers.IO) {
        val needle = filter?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        readIndex()
            .filter { needle == null || it.packageName.lowercase().contains(needle) || it.label?.lowercase()?.contains(needle) == true }
            .sortedBy { it.packageName.lowercase() }
    }

    suspend fun get(packageName: String): StagedApp? = withContext(Dispatchers.IO) {
        readIndex().firstOrNull { it.packageName == packageName }
    }

    // ---------------- Install ----------------

    suspend fun install(request: InstallRequest): StagedApp = withContext(Dispatchers.IO) {
        val baseSource = resolver.resolve(request.baseSource)
            ?: throw VirtualEnvException(
                VirtualEnvErrorCode.IO_ERROR,
                "base APK not found: ${request.baseSource}",
                hint = "pass an absolute path or a content:// URI granted to this app",
            )
        if (!baseSource.isFile) {
            throw VirtualEnvException(VirtualEnvErrorCode.IO_ERROR, "base APK is not a file: ${baseSource.absolutePath}")
        }

        // Stage into a temporary directory first: only promote once parsing succeeds,
        // so a malformed APK never leaves a half-written package behind.
        val tmpDir = File(paths.sandboxRoot, "tmp/${System.currentTimeMillis()}")
        tmpDir.mkdirs()
        try {
            val tmpBase = File(tmpDir, "base.apk")
            baseSource.copyTo(tmpBase, overwrite = true)

            val metadata = parser.parse(tmpBase.absolutePath)
                ?: throw VirtualEnvException(
                    VirtualEnvErrorCode.INVALID_ARGS,
                    "could not parse APK manifest (corrupt or not an APK): ${baseSource.name}",
                )
            val pkg = metadata.packageName
            if (!SandboxPaths.isValidPackageName(pkg)) {
                throw VirtualEnvException(VirtualEnvErrorCode.INVALID_ARGS, "APK declares an invalid package name: '$pkg'")
            }

            val existing = readIndex().firstOrNull { it.packageName == pkg }
            if (existing != null && request.strategy == InstallStrategy.REJECT) {
                throw VirtualEnvException(
                    VirtualEnvErrorCode.ALREADY_EXISTS,
                    "package $pkg is already staged",
                    hint = "use strategy=replace or strategy=keep-both",
                )
            }

            val targetPkg = if (existing != null && request.strategy == InstallStrategy.KEEP_BOTH) {
                // Distinct identity: keep the base package intact, suffix the new one.
                "$pkg.staged${System.currentTimeMillis() % 100_000}"
            } else {
                pkg
            }

            val appDir = File(paths.appDir(targetPkg))
            val apkDir = File(paths.apkDir(targetPkg)).apply { mkdirs() }
            val splitsDir = File(paths.splitsDir(targetPkg)).apply { mkdirs() }
            val obbDir = File(paths.obbDir(targetPkg)).apply { mkdirs() }
            File(paths.dataDir(targetPkg)).mkdirs()

            val artifacts = ArrayList<ApkArtifact>()

            val baseTarget = File(paths.baseApk(targetPkg))
            if (baseTarget.exists()) baseTarget.delete()
            if (!tmpBase.renameTo(baseTarget)) {
                tmpBase.copyTo(baseTarget, overwrite = true)
                tmpBase.delete()
            }
            artifacts += ApkArtifact(
                kind = ArtifactKind.BASE.name.lowercase(),
                name = "base.apk",
                path = baseTarget.absolutePath,
                sizeBytes = baseTarget.length(),
                sha256 = FileHasher.sha256(baseTarget),
            )

            request.splitSources.forEachIndexed { index, source ->
                val src = resolver.resolve(source) ?: return@forEachIndexed
                if (!src.isFile) return@forEachIndexed
                val name = src.name.ifBlank { "split-$index.apk" }
                val dstFile = File(paths.splitApk(targetPkg, name))
                src.copyTo(dstFile, overwrite = true)
                artifacts += ApkArtifact(
                    kind = ArtifactKind.SPLIT.name.lowercase(),
                    name = dstFile.name,
                    path = dstFile.absolutePath,
                    sizeBytes = dstFile.length(),
                    sha256 = FileHasher.sha256(dstFile),
                )
            }

            request.obbSources.forEachIndexed { index, source ->
                val src = resolver.resolve(source) ?: return@forEachIndexed
                if (!src.isFile) return@forEachIndexed
                val name = src.name.ifBlank { "main.$index.obb" }
                val dstFile = File(paths.obbFile(targetPkg, name))
                src.copyTo(dstFile, overwrite = true)
                artifacts += ApkArtifact(
                    kind = ArtifactKind.OBB.name.lowercase(),
                    name = dstFile.name,
                    path = dstFile.absolutePath,
                    sizeBytes = dstFile.length(),
                    sha256 = FileHasher.sha256(dstFile),
                )
            }

            val now = System.currentTimeMillis()
            val staged = StagedApp(
                packageName = targetPkg,
                label = request.label ?: metadata.label,
                versionName = metadata.versionName,
                versionCode = metadata.versionCode,
                stagedAtMs = existing?.stagedAtMs ?: now,
                updatedAtMs = now,
                appDir = appDir.absolutePath,
                artifacts = artifacts,
                obbCount = artifacts.count { it.kind == ArtifactKind.OBB.name.lowercase() },
                hasSplits = artifacts.any { it.kind == ArtifactKind.SPLIT.name.lowercase() },
                metadata = metadata,
                installedOnDevice = deviceInstalled(pkg),
                virtualReady = false,
            )

            writeMeta(staged)
            upsertIndex(staged)
            // Drop the previous record when we staged under a new identity.
            if (targetPkg != pkg && existing != null) {
                // keep-both: the original stays; nothing to remove.
            }
            staged
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    /** Removes a staged package entirely, including its sandbox data directory. */
    suspend fun remove(packageName: String): Boolean = withContext(Dispatchers.IO) {
        val dir = File(paths.appDir(packageName))
        val deleted = dir.deleteRecursively()
        val index = readIndex().filterNot { it.packageName == packageName }
        writeIndex(index)
        deleted
    }

    /** Deletes only the sandbox-managed data directory (keeps the APK + metadata). */
    suspend fun clearData(packageName: String): List<String> = withContext(Dispatchers.IO) {
        val dataDir = File(paths.dataDir(packageName))
        val entries = dataDir.list()?.toList().orEmpty()
        dataDir.deleteRecursively()
        dataDir.mkdirs()
        entries
    }

    fun dataDir(packageName: String): File = File(paths.dataDir(packageName))

    // ---------------- Registry ----------------

    private fun readIndex(): List<StagedApp> {
        val file = File(paths.indexFile)
        if (!file.isFile) return emptyList()
        return runCatching {
            json.decodeFromString(appListSerializer, file.readText())
        }.getOrDefault(emptyList())
    }

    private fun writeIndex(apps: List<StagedApp>) {
        val file = File(paths.indexFile)
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(appListSerializer, apps))
    }

    private fun upsertIndex(app: StagedApp) {
        val updated = readIndex().filterNot { it.packageName == app.packageName } + app
        writeIndex(updated)
    }

    private fun writeMeta(app: StagedApp) {
        val file = File(paths.metaFile(app.packageName))
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(StagedApp.serializer(), app))
    }

    private companion object {
        val appListSerializer = ListSerializer(StagedApp.serializer())
    }
}

/** Resolves a user-supplied path/URI into a readable [File]. */
interface SourceResolver {
    fun resolve(source: String): File?
}