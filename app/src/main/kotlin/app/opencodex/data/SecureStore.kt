package app.opencodex.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Secrets are encrypted with a 256-bit AES key held by AndroidKeyStore and
 * never written in plain text. No extra dependency (Tink) is required.
 */
class SecureStore(context: Context) {
    private val prefs = context.getSharedPreferences("oc_secrets", Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
        val spec = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply { init(spec) }
            .generateKey()
    }

    fun put(key: String, value: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val blob = iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(key, Base64.encodeToString(blob, Base64.DEFAULT))
            .apply()
    }

    fun get(key: String): String? {
        val encoded = prefs.getString(key, null) ?: return null
        return try {
            val blob = Base64.decode(encoded, Base64.DEFAULT)
            val iv = blob.copyOfRange(0, GCM_IV_BYTES)
            val body = blob.copyOfRange(GCM_IV_BYTES, blob.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(body), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    fun remove(key: String) = prefs.edit().remove(key).apply()

    companion object {
        private const val ALIAS = "opencodex_kek"
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        const val OPENAI_KEY = "openai_api_key"
        const val CODEX_AUTH = "codex_auth_json"
        const val PROVIDER_KEY = "custom_provider_key"

        /** GitHub OAuth/PAT access token (Keystore-encrypted; never logged). */
        const val GITHUB_TOKEN = "github_access_token"

        /** Optional GitHub refresh token (only for expiring-token OAuth apps). */
        const val GITHUB_REFRESH_TOKEN = "github_refresh_token"
    }
}
