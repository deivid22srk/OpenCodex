package app.opencodex.virtualenv.sandbox

import app.opencodex.virtualenv.model.SnapshotInfo
import app.opencodex.virtualenv.model.VirtualEnvErrorCode
import app.opencodex.virtualenv.model.VirtualEnvException
import app.opencodex.virtualenv.model.VirtualEnvJson
import app.opencodex.virtualenv.session.RestoreResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Snapshots the sandbox-managed data of a package to a ZIP + a small JSON
 * manifest. This covers *sandbox* data only — an instrumented (non-hooked) app
 * keeps its real data in the system's `data/data/<pkg>`, which a non-root app
 * cannot read; that gap is documented in docs/virtualenv/ARCHITECTURE.md.
 */
class SnapshotManager(private val paths: SandboxPaths) {

    suspend fun create(
        packageName: String,
        dataDir: File,
        note: String?,
        installedOnDevice: Boolean,
    ): SnapshotInfo = withContext(Dispatchers.IO) {
        val id = "snap-${sanitize(packageName)}-${System.currentTimeMillis()}"
        val dir = File(paths.snapshotDir(id)).apply { mkdirs() }
        val archive = File(paths.snapshotArchive(id))

        var entries = 0
        ZipOutputStream(BufferedOutputStream(archive.outputStream())).use { zos ->
            if (dataDir.isDirectory) {
                dataDir.walkTopDown().filter { it.isFile }.forEach { file ->
                    val rel = file.relativeTo(dataDir).path
                    zos.putNextEntry(ZipEntry(rel))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                    entries++
                }
            }
            // Record the launch/installed state alongside the data.
            zos.putNextEntry(ZipEntry("__state.json"))
            val state = buildString {
                append("{\"packageName\":\"").append(packageName).append("\",")
                append("\"installedOnDevice\":").append(installedOnDevice).append(",")
                append("\"createdAtMs\":").append(System.currentTimeMillis()).append("}")
            }
            zos.write(state.toByteArray())
            zos.closeEntry()
        }

        val info = SnapshotInfo(
            id = id,
            packageName = packageName,
            createdAtMs = System.currentTimeMillis(),
            sizeBytes = archive.length(),
            entries = entries,
            path = archive.absolutePath,
            note = note.orEmpty(),
        )
        File(paths.snapshotManifest(id)).writeText(
            VirtualEnvJson.json.encodeToString(SnapshotInfo.serializer(), info),
        )
        info
    }

    suspend fun restore(snapshotId: String, targetDataDir: File): RestoreResult = withContext(Dispatchers.IO) {
        val archive = File(paths.snapshotArchive(snapshotId))
        if (!archive.isFile) {
            throw VirtualEnvException(VirtualEnvErrorCode.NOT_FOUND, "snapshot not found: $snapshotId")
        }
        targetDataDir.deleteRecursively()
        targetDataDir.mkdirs()
        var entries = 0
        val canonicalRoot = targetDataDir.canonicalPath
        ZipInputStream(BufferedInputStream(archive.inputStream())).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                if (name != "__state.json") {
                    val out = File(targetDataDir, name)
                    // Zip-slip guard: never write outside the data directory.
                    if (out.canonicalPath.startsWith(canonicalRoot)) {
                        out.parentFile?.mkdirs()
                        out.outputStream().use { zis.copyTo(it) }
                        entries++
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val manifest = runCatching {
            val f = File(paths.snapshotManifest(snapshotId))
            if (f.isFile) {
                VirtualEnvJson.json.decodeFromString(SnapshotInfo.serializer(), f.readText())
            } else null
        }.getOrNull()
        RestoreResult(
            snapshotId = snapshotId,
            restored = true,
            packageName = manifest?.packageName,
            entries = entries,
            note = "Restored sandbox data only; system app data is not touched without root.",
        )
    }

    suspend fun list(packageName: String?): List<SnapshotInfo> = withContext(Dispatchers.IO) {
        val dir = File(paths.snapshotsDir)
        dir.listFiles { f -> f.isDirectory }
            ?.mapNotNull { snapshotDir ->
                val manifest = File(snapshotDir, "manifest.json")
                runCatching {
                    VirtualEnvJson.json.decodeFromString(SnapshotInfo.serializer(), manifest.readText())
                }.getOrNull()
            }
            ?.filter { packageName == null || it.packageName == packageName }
            ?.sortedByDescending { it.createdAtMs }
            .orEmpty()
    }

    suspend fun delete(snapshotId: String): Boolean = withContext(Dispatchers.IO) {
        File(paths.snapshotDir(snapshotId)).deleteRecursively()
    }

    private fun sanitize(value: String): String =
        value.map { if (it.isLetterOrDigit() || it == '.' || it == '_' || it == '-') it else '_' }
            .joinToString("")
            .ifEmpty { "pkg" }
}