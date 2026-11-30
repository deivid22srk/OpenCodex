package app.opencodex.virtualenv.model

import kotlinx.serialization.Serializable

/**
 * Domain models for the virtual environment. These are deliberately free of
 * `android.*` imports so they can be unit-tested on a plain JVM and serialized
 * straight to the JSON the AI consumes.
 */

/** Artifact kind inside a staged app. */
enum class ArtifactKind {
    /** The main APK. */
    BASE,

    /** A split APK from an App Bundle (config.<abi>, config.<lang>, ...). */
    SPLIT,

    /** An expansion (OBB) file. */
    OBB,
}

@Serializable
data class ApkArtifact(
    val kind: String,
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val sha256: String,
)

/** Metadata extracted from the APK manifest via `PackageManager.getPackageArchiveInfo`. */
@Serializable
data class ApkMetadata(
    val packageName: String,
    val versionName: String? = null,
    val versionCode: Long = 0,
    val label: String? = null,
    val minSdk: Int = 0,
    val targetSdk: Int = 0,
    val signatureSha256: String? = null,
    val mainActivity: String? = null,
    val launcherActivities: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
    val requestedFeatures: List<String> = emptyList(),
    val nativeAbis: List<String> = emptyList(),
)

/** A package staged in the sandbox (`filesDir/sandbox/apps/<pkg>`). */
@Serializable
data class StagedApp(
    val packageName: String,
    val label: String? = null,
    val versionName: String? = null,
    val versionCode: Long = 0,
    val stagedAtMs: Long = 0,
    val updatedAtMs: Long = 0,
    val appDir: String,
    val artifacts: List<ApkArtifact> = emptyList(),
    val obbCount: Int = 0,
    val hasSplits: Boolean = false,
    val metadata: ApkMetadata? = null,
    /** True when the same package is also installed on the device (launchable). */
    val installedOnDevice: Boolean = false,
    /** True when a virtual-mode (hooked) execution record exists. Always false today. */
    val virtualReady: Boolean = false,
)

/** A running application process belonging to the target package. */
@Serializable
data class ProcessInfo(
    val pid: Int,
    val processName: String,
    val packageName: String?,
    val importance: Int,
    val importanceLabel: String,
)

/** The focused activity observed by the accessibility service. */
@Serializable
data class FocusedActivity(
    val packageName: String,
    val activityName: String?,
    val observedAtMs: Long,
    val title: String? = null,
)

/** Strategy used when staging an APK that already exists. */
object InstallStrategy {
    const val REJECT = "reject"
    const val REPLACE = "replace"
    const val KEEP_BOTH = "keep-both"

    val ALL = setOf(REJECT, REPLACE, KEEP_BOTH)
}

/** Snapshot of the sandbox-managed files + recorded state for one package. */
@Serializable
data class SnapshotInfo(
    val id: String,
    val packageName: String,
    val createdAtMs: Long,
    val sizeBytes: Long,
    val entries: Int,
    val path: String,
    val note: String,
)

/** A node of the accessibility hierarchy, serialized for `vm_ui_dump`. */
@Serializable
data class UiBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
}

@Serializable
data class UiNode(
    val className: String? = null,
    val packageName: String? = null,
    val text: String? = null,
    val contentDescription: String? = null,
    val viewId: String? = null,
    val bounds: UiBounds? = null,
    val clickable: Boolean = false,
    val longClickable: Boolean = false,
    val focusable: Boolean = false,
    val focused: Boolean = false,
    val enabled: Boolean = true,
    val selected: Boolean = false,
    val checkable: Boolean = false,
    val checked: Boolean = false,
    val scrollable: Boolean = false,
    val editable: Boolean = false,
    val depth: Int = 0,
    val children: List<UiNode> = emptyList(),
)
