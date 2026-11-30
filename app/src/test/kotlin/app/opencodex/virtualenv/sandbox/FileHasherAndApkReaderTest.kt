package app.opencodex.virtualenv.sandbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FileHasherAndApkReaderTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun `sha256 of known bytes matches the canonical digest`() {
        // SHA-256("abc") = ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            FileHasher.sha256("abc".toByteArray()),
        )
    }

    @Test
    fun `file hash equals streaming hash and differs for different content`() {
        val a = temp.newFile("a.bin").apply { writeBytes("hello".toByteArray()) }
        val b = temp.newFile("b.bin").apply { writeBytes("world".toByteArray()) }
        assertEquals(FileHasher.sha256("hello".toByteArray()), FileHasher.sha256(a))
        assertNotEquals(FileHasher.sha256(a), FileHasher.sha256(b))
    }

    @Test
    fun `native abis are derived from lib entries`() {
        val apk = temp.newFile("app.apk")
        ZipOutputStream(apk.outputStream()).use { zip ->
            listOf(
                "lib/arm64-v8a/libnative.so",
                "lib/arm64-v8a/libextra.so",
                "lib/armeabi-v7a/libnative.so",
                "classes.dex",
                "assets/foo.txt",
            ).forEach { name ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(byteArrayOf(0))
                zip.closeEntry()
            }
        }
        assertEquals(listOf("arm64-v8a", "armeabi-v7a"), ApkMetadataReader.nativeAbis(apk))
    }

    @Test
    fun `non-zip file yields no abis instead of throwing`() {
        val bogus = temp.newFile("not.zip").apply { writeText("not a zip") }
        assertEquals(emptyList<String>(), ApkMetadataReader.nativeAbis(bogus))
    }

    @Test
    fun `launcher activity guess prefers common names`() {
        assertEquals(
            "com.x.ui.MainActivity",
            ApkMetadataReader.guessLauncherActivity(
                listOf("com.x.ui.SomeActivity", "com.x.ui.MainActivity"),
            ),
        )
        assertEquals(null, ApkMetadataReader.guessLauncherActivity(emptyList()))
    }
}