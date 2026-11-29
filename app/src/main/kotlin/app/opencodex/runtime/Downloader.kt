package app.opencodex.runtime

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
    suspend fun download(
        url: String,
        dest: File,
        onProgress: suspend (read: Long, total: Long) -> Unit,
    ) = withContext(Dispatchers.IO) {
        dest.parentFile?.mkdirs()
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 20_000
        conn.readTimeout = 60_000
        conn.instanceFollowRedirects = true

        val existing = if (dest.exists()) dest.length() else 0L
        if (existing > 0) conn.setRequestProperty("Range", "bytes=$existing-")
        conn.connect()

        val code = conn.responseCode
        if (code !in 200..299 && code != HttpURLConnection.HTTP_PARTIAL) {
            throw IOException("HTTP $code while downloading $url")
        }
        val resumed = code == HttpURLConnection.HTTP_PARTIAL
        val contentLength = conn.contentLengthLong.takeIf { it > 0 } ?: 0L
        val total = if (resumed) existing + contentLength else contentLength

        val raf = RandomAccessFile(dest, "rw")
        raf.use { file ->
            if (resumed) file.seek(existing) else { file.setLength(0); file.seek(0) }
            var read = existing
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
            throw IOException("Download incompleto: $read de $total bytes")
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
}
