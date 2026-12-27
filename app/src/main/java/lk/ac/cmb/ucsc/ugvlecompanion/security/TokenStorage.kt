package lk.ac.cmb.ucsc.ugvlecompanion.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Abstraction for storing and clearing the active Moodle web-service token.
 * Passwords are never persisted by this interface.
 */
interface TokenStorage {
    fun saveToken(token: String)
    fun getToken(): String?
    fun hasToken(): Boolean
    fun clear()
}

/**
 * Stores the Moodle web-service token encrypted with an AES-256-GCM key
 * held inside the Android Keystore.
 */
class KeystoreTokenStorage(
    context: Context,
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
    prefsName: String = DEFAULT_PREFS_NAME
) : TokenStorage {

    private val prefs = context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    @Synchronized
    override fun saveToken(token: String) {
        if (token.isBlank()) {
            clear()
            return
        }
        try {
            encryptAndPersist(token)
        } catch (_: Exception) {
            // Recover cleanly if a previous Keystore key was invalidated in the background.
            clear()
            runCatching { encryptAndPersist(token) }
        }
    }

    private fun encryptAndPersist(token: String) {
        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(token.toByteArray(StandardCharsets.UTF_8))

        val encodedIv = Base64.encodeToString(iv, Base64.NO_WRAP)
        val encodedCiphertext = Base64.encodeToString(ciphertext, Base64.NO_WRAP)

        prefs.edit()
            .putString(KEY_IV, encodedIv)
            .putString(KEY_CIPHERTEXT, encodedCiphertext)
            .apply()
    }

    @Synchronized
    override fun getToken(): String? {
        val encodedIv = prefs.getString(KEY_IV, null) ?: return null
        val encodedCiphertext = prefs.getString(KEY_CIPHERTEXT, null) ?: return null
        return try {
            val secretKey = getExistingSecretKey() ?: return null
            val iv = Base64.decode(encodedIv, Base64.NO_WRAP)
            val ciphertext = Base64.decode(encodedCiphertext, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val plaintext = cipher.doFinal(ciphertext)
            String(plaintext, StandardCharsets.UTF_8).also {
                plaintext.fill(0)
            }
        } catch (_: Exception) {
            clear()
            null
        }
    }

    @Synchronized
    override fun hasToken(): Boolean {
        return prefs.contains(KEY_IV) && prefs.contains(KEY_CIPHERTEXT)
    }

    @Synchronized
    override fun clear() {
        prefs.edit().clear().apply()
        try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(keyAlias)) {
                keyStore.deleteEntry(keyAlias)
            }
        } catch (_: Exception) {
            // Best-effort keystore alias cleanup; preferences are already cleared.
        }
    }

    private fun getExistingSecretKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return keyStore.getKey(keyAlias, null) as? SecretKey
    }

    private fun getOrCreateSecretKey(): SecretKey {
        getExistingSecretKey()?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(AES_KEY_SIZE_BITS)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val AES_KEY_SIZE_BITS = 256
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val DEFAULT_KEY_ALIAS = "ugvle_companion_token_key"
        private const val DEFAULT_PREFS_NAME = "ugvle_secure_token_store"
        private const val KEY_IV = "token_iv"
        private const val KEY_CIPHERTEXT = "token_ciphertext"
    }
}
