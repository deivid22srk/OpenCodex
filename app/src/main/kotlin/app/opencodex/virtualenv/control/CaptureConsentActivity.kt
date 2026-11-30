package app.opencodex.virtualenv.control

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.Toast

/**
 * Transparent helper activity that shows the system MediaProjection consent
 * dialog and, on approval, starts [CaptureService].
 *
 * The AI cannot accept this dialog itself, so the sandbox reports
 * REQUIRES_USER_ACTION until a grant is present. The screen layer can launch
 * this activity directly, or use
 * [app.opencodex.virtualenv.ui.VirtualEnvViewModel.createCaptureConsentIntent].
 *
 * Declared with a framework translucent theme so no custom theme resource is
 * required (we must not edit res/values).
 */
class CaptureConsentActivity : Activity() {

    private lateinit var projectionManager: MediaProjectionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        projectionManager = getSystemService(MediaProjectionManager::class.java)
        if (savedInstanceState == null) {
            startActivityForResult(projectionManager.createScreenCaptureIntent(), REQUEST_CAPTURE)
        }
    }

    @Deprecated("startActivityForResult is intentional: no AndroidX dependency in this module")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_CAPTURE) return
        if (resultCode == RESULT_OK && data != null) {
            runCatching { CaptureService.start(this, resultCode, data) }
                .onFailure { Toast.makeText(this, "Capture failed to start", Toast.LENGTH_SHORT).show() }
        } else {
            Toast.makeText(this, "Screen capture consent denied", Toast.LENGTH_SHORT).show()
        }
        setResult(resultCode, data)
        finish()
    }

    companion object {
        private const val REQUEST_CAPTURE = 4101

        /** Intent to launch this activity from a screen. */
        fun intent(context: android.content.Context): Intent =
            Intent(context, CaptureConsentActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }
}