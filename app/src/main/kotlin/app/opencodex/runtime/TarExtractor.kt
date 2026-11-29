package app.opencodex.runtime

import android.system.Os
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

/**
 * Minimal POSIX tar reader using only the JDK. Preserves directories,
 * symlinks, hardlinks and permission bits — required by a Debian rootfs.
 * PAX/GNU metadata records are skipped (names in our rootfs are plain ustar).
 */
object TarExtractor {
    private const val BLOCK = 512

    fun extract(source: InputStream, dest: File, onProgress: (Long) -> Unit = {}) {
        dest.mkdirs()
        val input = source.buffered(BLOCK * 8)
        val header = ByteArray(BLOCK)
        var written = 0L

        while (readFully(input, header)) {
            if (header.all { it == 0.toByte() }) break
            val name = ascii(header, 0, 100)
            val prefix = ascii(header, 345, 155)
            val entryName = if (prefix.isEmpty()) name else "$prefix/$name"
            val size = octal(header, 124, 12)
            val mode = octal(header, 100, 8).toInt()
            val type = header[156].toInt().toChar()
            val link = ascii(header, 157, 100)
            val target = safeResolve(dest, entryName)

            when (type) {
                '5' -> target?.mkdirs()
                '2' -> target?.let {
                    it.parentFile?.mkdirs()
                    // A retried download may have left a partial symlink.
                    runCatching {
                        if (it.exists()) it.delete()
                        Os.symlink(link, it.path)
                    }
                }
                '1' -> target?.let {
                    it.parentFile?.mkdirs()
                    val origin = safeResolve(dest, link) ?: File(dest, link)
                    // Android's sandbox often denies link(2) even inside
                    // filesDir. Fall back to a byte copy so files such as
                    // /usr/bin/perl are not silently missing.
                    if (runCatching { Os.link(origin.path, it.path) }.isFailure) {
                        runCatching {
                            if (origin.isFile) origin.copyTo(it, overwrite = true)
                        }
                    }
                }
                'x', 'g', 'L', 'K' -> skip(input, size)
                // Android apps cannot create device nodes/fifos. /dev is
                // bind-mounted from the host anyway, so just skip them.
                '3', '4', '6' -> Unit
                else -> if (target != null && !target.isDirectory) {
                    target.parentFile?.mkdirs()
                    FileOutputStream(target).use { out -> copy(input, out, size) }
                    runCatching { Os.chmod(target.path, mode) }
                } else {
                    skip(input, size)
                }
            }

            written += size
            onProgress(written)
            skip(input, (BLOCK - (size % BLOCK)) % BLOCK)
        }
    }

    private fun readFully(input: InputStream, buffer: ByteArray): Boolean {
        var off = 0
        while (off < buffer.size) {
            val n = input.read(buffer, off, buffer.size - off)
            if (n < 0) return if (off == 0) false else true
            off += n
        }
        return true
    }

    private fun copy(input: InputStream, out: java.io.OutputStream, count: Long) {
        val buffer = ByteArray(64 * 1024)
        var remaining = count
        while (remaining > 0) {
            val n = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (n < 0) break
            out.write(buffer, 0, n)
            remaining -= n
        }
    }

    private fun skip(input: InputStream, count: Long) {
        var remaining = count
        val buffer = ByteArray(64 * 1024)
        while (remaining > 0) {
            val n = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (n < 0) break
            remaining -= n
        }
    }

    private fun ascii(header: ByteArray, off: Int, len: Int): String {
        var end = off
        while (end < off + len && header[end] != 0.toByte()) end++
        return String(header, off, end - off, Charsets.UTF_8)
    }

    private fun octal(header: ByteArray, off: Int, len: Int): Long {
        var value = 0L
        for (i in off until off + len) {
            val c = header[i].toInt()
            if (c == 0 || c == 32) break
            if (c in 48..55) value = value * 8 + (c - 48)
        }
        return value
    }

    private fun safeResolve(root: File, name: String): File? {
        val clean = name.removePrefix("./").removePrefix("/")
        val file = File(root, clean)
        val base = root.canonicalPath
        val path = file.canonicalPath
        return if (path == base || path.startsWith(base + File.separator)) file else null
    }
}
