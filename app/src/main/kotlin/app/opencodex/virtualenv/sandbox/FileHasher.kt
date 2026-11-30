package app.opencodex.virtualenv.sandbox

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/** Streaming SHA-256 helper. Pure `java.io` so it is unit-testable on the JVM. */
object FileHasher {
    private const val BUFFER = 64 * 1024

    fun sha256(file: File): String = file.inputStream().use(::sha256)

    fun sha256(stream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER)
        while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().toHex()
    }

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}