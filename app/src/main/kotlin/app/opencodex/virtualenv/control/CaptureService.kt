package app.opencodex.virtualenv.control

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import app.opencodex.R
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Foreground service that owns a [MediaProjection] session for screenshots.
 *
 * The projection token must be obtained interactively (the system consent
 * dialog) — see [CaptureController.requestConsent]. Once granted, this service
 * creates a [VirtualDisplay] + [ImageReader] and exposes [capture] to the tools.
 *
 * On Android 14+ each projection token is single-use, so consent is requested
 * per session; the controller surfaces REQUIRES_USER_ACTION when there is no
 * live grant.
 */
class CaptureService : Service() {

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var width = 0
    private var height = 0
    private var density = 0

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                0
            },
        )
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val data: Intent? = intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        if (projection == null && resultCode == Activity.RESULT_OK && data != null) {
            try {
                startProjection(resultCode, data)
            } catch (_: Throwable) {
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startProjection(resultCode: Int, data: Intent) {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = manager.getMediaProjection(resultCode, data)?.also { mp ->
            mp.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    releaseDisplay()
                }
            }, mainHandler())
        }
        val metrics = screenMetrics()
        width = metrics.widthPixels
        height = metrics.heightPixels
        density = metrics.densityDpi

        thread = HandlerThread("vc-capture").also { it.start() }
        handler = Handler(thread!!.looper)
        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        virtualDisplay = projection?.createVirtualDisplay(
            "opencodex-capture",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader!!.surface,
            null,
            handler,
        )
        CaptureController.attach(this)
    }

    /** Grabs the latest frame, optionally downscaled to [maxWidth]. Null on timeout. */
    fun capture(maxWidth: Int): Bitmap? {
        val reader = imageReader ?: return null
        val latch = CountDownLatch(1)
        val holder = java.util.concurrent.atomic.AtomicReference<Bitmap?>(null)
        val h = handler ?: return null
        // Drain stale frames so we return a fresh one.
        while (reader.acquireLatestImage() != null) { /* discard */ }
        reader.setOnImageAvailableListener({ r ->
            val image: Image? = runCatching { r.acquireLatestImage() }.getOrNull()
            if (image != null) {
                holder.set(runCatching { imageToBitmap(image) }.getOrNull())
                runCatching { image.close() }
            }
            latch.countDown()
        }, h)
        latch.await(3, TimeUnit.SECONDS)
        reader.setOnImageAvailableListener(null, null)
        val full = holder.get() ?: return null
        return if (maxWidth in 1 until full.width) scale(full, maxWidth) else full
    }

    private fun imageToBitmap(image: Image): Bitmap {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * width
        val bmp = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(buffer)
        return if (rowPadding == 0) bmp else Bitmap.createBitmap(bmp, 0, 0, width, height)
    }

    private fun scale(src: Bitmap, maxWidth: Int): Bitmap {
        val ratio = maxWidth.toFloat() / src.width
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, maxWidth, h, true)
    }

    private fun screenMetrics(): DisplayMetrics {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        return metrics
    }

    private fun releaseDisplay() {
        runCatching { virtualDisplay?.release() }
        runCatching { imageReader?.close() }
        runCatching { projection?.stop() }
        virtualDisplay = null
        imageReader = null
        projection = null
        CaptureController.detach(this)
    }

    override fun onDestroy() {
        releaseDisplay()
        thread?.quitSafely()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun mainHandler() = Handler(mainLooper)

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Sandbox screen capture",
            NotificationManager.IMPORTANCE_LOW,
        ).apply { description = "Keeps the sandbox screenshot session alive" }
        manager.createNotificationChannel(channel)
    }

    private fun notification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) createChannel()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle(getString(R.string.virtualenv_capture_title))
            .setContentText(getString(R.string.virtualenv_capture_channel_description))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "opencodex_capture"
        private const val NOTIFICATION_ID = 1201
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_RESULT_DATA = "result_data"

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, CaptureService::class.java).apply {
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CaptureService::class.java))
        }
    }
}

/** Process-wide handle to the live [CaptureService], mirroring AccessibilityController. */
object CaptureController {
    @Volatile
    private var service: CaptureService? = null

    fun attach(service: CaptureService) {
        this.service = service
    }

    fun detach(service: CaptureService) {
        if (this.service === service) this.service = null
    }

    fun isReady(): Boolean = service != null

    fun capture(maxWidth: Int): Bitmap? = service?.capture(maxWidth)

    /** Encodes a bitmap as PNG. Never returns null for a valid bitmap. */
    fun toPng(bitmap: Bitmap): ByteArray =
        ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }

    /** Heuristic: a frame is "all black" when sampled pixels are near-zero luminance. */
    fun isAllBlack(bitmap: Bitmap): Boolean {
        val stepX = (bitmap.width / 16).coerceAtLeast(1)
        val stepY = (bitmap.height / 16).coerceAtLeast(1)
        var samples = 0
        var dark = 0
        var x = 0
        while (x < bitmap.width) {
            var y = 0
            while (y < bitmap.height) {
                // Copy the pixel into an int[] instead of using getPixel in a
                // loop (much cheaper on real frames).
                val pixel = IntArray(1)
                bitmap.getPixels(pixel, 0, 1, x, y, 1, 1)
                val v = pixel[0]
                val r = (v shr 16) and 0xFF
                val g = (v shr 8) and 0xFF
                val b = v and 0xFF
                // Treat a pixel as "not black" when it has any visible luminance.
                if (r > 8 || g > 8 || b > 8) return false
                if (r < 8 && g < 8 && b < 8) dark++
                samples++
                y += stepY
            }
            x += stepX
        }
        return samples > 0 && dark == samples
    }
}