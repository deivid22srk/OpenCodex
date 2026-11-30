package app.opencodex.runtime

import android.content.Context
import app.opencodex.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/** HTTP download with resume, progress and sha256 verification. */
object Downloader {
    /**
     * P2-1: mensagens de erro localizadas na ORIGEM via [context] (título),
     * mantendo URL/números como detalhe técnico nos argumentos de formato.
     */
    suspend fun download(
        context: Context,
        url: String,
        dest: File,
        onProgress: suspend (read: Long, total: Long) -> Unit,
    ) = withContext(Dispatchers.IO) {
        dest.parentFile?.mkdirs()
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 20_000
        conn.readTimeout = 60_000
        conn.instanceFollowRedirects = true

        var existing = if (dest.exists()) dest.length() else 0L
        if (existing > 0) conn.setRequestProperty("Range", "bytes=$existing-")
        conn.connect()

        val code = conn.responseCode
        if (code !in 200..299 && code != HttpURLConnection.HTTP_PARTIAL) {
            conn.disconnect()
            throw IOException(context.getString(R.string.oc_runtime_error_http, code, url))
        }
        var resumed = code == HttpURLConnection.HTTP_PARTIAL
        val contentLength = conn.contentLengthLong.takeIf { it > 0 } ?: 0L
        if (resumed) {
            // A 206 must be accompanied by the offset we asked for. Some CDNs
            // answer 206 from byte 0; appending that body would corrupt the
            // archive and the hash check would fail much later.
            val range = conn.getHeaderField("Content-Range")
            val start = range?.let { Regex("""bytes\s+(\d+)-""").find(it)?.groupValues?.get(1)?.toLongOrNull() }
            if (start == null || start != existing) {
                resumed = false
                existing = 0L
            }
        }
        val total = if (resumed) existing + contentLength else contentLength
        val remaining = if (resumed) contentLength else total
        if (remaining > 0L) {
            val usable = dest.parentFile?.usableSpace ?: Long.MAX_VALUE
            if (remaining > usable) {
                conn.disconnect()
                throw IOException(
                    context.getString(
                        R.string.oc_runtime_error_disk_space,
                        remaining / MB,
                        usable / MB,
                    ),
                )
            }
        }

        var read = if (resumed) existing else 0L
        val raf = RandomAccessFile(dest, "rw")
        raf.use { file ->
            if (resumed) file.seek(existing) else {
                file.setLength(0)
                file.seek(0)
            }
            conn.inputStream.use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n <= 0) break
                    file.write(buffer, 0, n)
                    read += n
                    onProgress(read, total)
                }
            }
        }
        conn.disconnect()
        if (total > 0 && read != total) {
            dest.delete()
            throw IOException(context.getString(R.string.oc_runtime_error_incomplete, read, total))
        }
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n <= 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it) }
    }

    /** Downloads a small text asset (e.g. the published .sha256 sidecar). */
    fun text(url: String): String? = try {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 15_000
        conn.instanceFollowRedirects = true
        conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().trim() }
    } catch (e: Exception) {
        null
    }

    private const val MB = 1_048_576L
}
