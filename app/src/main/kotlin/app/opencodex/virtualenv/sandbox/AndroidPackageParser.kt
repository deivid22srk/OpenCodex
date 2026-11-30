package app.opencodex.virtualenv.sandbox

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import app.opencodex.virtualenv.model.ApkMetadata
import java.io.File
import java.security.MessageDigest

/**
 * Android-backed [PlatformPackageParser] using `PackageManager.getPackageArchiveInfo`.
 *
 * This parses an APK **without installing it**, which is exactly what the
 * staging sandbox needs: metadata, min/target SDK, permissions and the signing
 * certificate fingerprint, all from the copied file in private storage.
 */
class AndroidPackageParser(private val context: Context) : PlatformPackageParser {

    private val pm: PackageManager get() = context.packageManager

    override fun parse(absolutePath: String): ApkMetadata? {
        val flags = PackageManager.GET_ACTIVITIES or
            PackageManager.GET_PERMISSIONS or
            PackageManager.GET_CONFIGURATIONS or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            })
        val info: PackageInfo = try {
            pm.getPackageArchiveInfo(absolutePath, flags) ?: return null
        } catch (_: Throwable) {
            return null
        }
        val app = info.applicationInfo ?: return null

        // Required so loadLabel/loadIcon resolve assets from the archive path.
        app.sourceDir = absolutePath
        app.publicSourceDir = absolutePath

        val label = runCatching { app.loadLabel(pm).toString() }.getOrNull()
        val activities = info.activities?.map { it.name }.orEmpty()

        return ApkMetadata(
            packageName = info.packageName.orEmpty(),
            versionName = info.versionName,
            versionCode = versionCodeOf(info),
            label = label,
            minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) app.minSdkVersion else 0,
            targetSdk = app.targetSdkVersion,
            signatureSha256 = signingFingerprint(info),
            mainActivity = ApkMetadataReader.guessLauncherActivity(activities),
            launcherActivities = activities,
            permissions = info.requestedPermissions?.toList().orEmpty(),
            requestedFeatures = emptyList(),
            nativeAbis = ApkMetadataReader.nativeAbis(File(absolutePath)),
        )
    }

    @Suppress("DEPRECATION")
    private fun versionCodeOf(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()

    private fun signingFingerprint(info: PackageInfo): String? = runCatching {
        val signatures: Array<android.content.pm.Signature>? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.signingInfo?.apkContentsSigners
            } else {
                info.signatures
            }
        val first = signatures?.firstOrNull() ?: return null
        MessageDigest.getInstance("SHA-256").digest(first.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }.getOrNull()
}