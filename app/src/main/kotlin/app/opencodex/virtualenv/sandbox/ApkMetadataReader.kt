package app.opencodex.virtualenv.sandbox

import app.opencodex.virtualenv.model.ApkMetadata
import java.io.File
import java.util.zip.ZipFile

/**
 * Reads APK metadata with the platform `PackageManager.getPackageArchiveInfo`
 * and fills gaps (native ABIs from zip entries) with lightweight heuristics.
 * Best-effort: never throws for a malformed APK — returns null so the caller can
 * report a structured error.
 */
object ApkMetadataReader {

    /** Launcher-activity heuristics when the manifest doesn't expose intent filters. */
    private val LAUNCHER_HINTS = listOf(
        "MainActivity",
        ".Main",
        "Launcher",
        "SplashActivity",
        "HomeActivity",
    )

    fun read(file: File, platform: PlatformPackageParser): ApkMetadata? {
        val parsed = platform.parse(file.absolutePath) ?: return null
        val abis = nativeAbis(file)
        return parsed.copy(nativeAbis = abis)
    }

    /** Inspects `lib/<abi>/` entries to derive the packaged ABIs. */
    fun nativeAbis(apk: File): List<String> = runCatching {
        ZipFile(apk).use { zip ->
            zip.entries().asSequence()
                .mapNotNull { entry ->
                    val name = entry.name
                    if (name.startsWith("lib/") && name.count { it == '/' } >= 2) {
                        name.removePrefix("lib/").substringBefore('/')
                    } else {
                        null
                    }
                }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
                .toList()
        }
    }.getOrDefault(emptyList())

    /** Best-effort main activity: name heuristics over the exported activities. */
    fun guessLauncherActivity(activities: List<String>): String? {
        if (activities.isEmpty()) return null
        LAUNCHER_HINTS.forEach { hint ->
            activities.firstOrNull { it.contains(hint, ignoreCase = true) }?.let { return it }
        }
        return activities.firstOrNull()
    }
}

/**
 * Thin seam over `PackageManager.getPackageArchiveInfo` so [ApkMetadataReader]
 * stays testable. The Android implementation lives in `AndroidPackageParser`.
 */
interface PlatformPackageParser {
    fun parse(absolutePath: String): ApkMetadata?
}