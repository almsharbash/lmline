package com.lmline.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the current Lmline session encrypted with AES-GCM. Production keys
 * are non-exportable and held by Android Keystore.
 *
 * Access this class from a background dispatcher. Never log token values or
 * encrypted payloads. Clearing a session does not revoke the server session.
 */
class EncryptedAuthTokenStore internal constructor(
    context: Context,
    private val keyProvider: AuthEncryptionKeyProvider
) {
    constructor(context: Context) : this(context, AndroidKeystoreAuthEncryptionKeyProvider())

    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun save(tokens: AuthSessionTokens) {
        require(tokens.accessToken.isNotBlank()) { "Access token must not be blank" }
        require(tokens.refreshToken.isNotBlank()) { "Refresh token must not be blank" }
        require(tokens.expiresIn > 0) { "Token lifetime must be positive" }

        val payload = JSONObject()
            .put("accessToken", tokens.accessToken)
            .put("refreshToken", tokens.refreshToken)
            .put("tokenType", tokens.tokenType)
            .put("expiresIn", tokens.expiresIn)
            .put("refreshExpiresAt", tokens.refreshExpiresAt)
            .toString()
            .toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider.getOrCreateKey())
        val ciphertext = cipher.doFinal(payload)
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val encrypted = Base64.encodeToString(ciphertext, Base64.NO_WRAP)

        check(
            preferences.edit()
                .putString(KEY_IV, iv)
                .putString(KEY_CIPHERTEXT, encrypted)
                .commit()
        ) { "Unable to persist encrypted authentication session" }
    }

    @Synchronized
    fun read(): AuthSessionTokens? {
        val ivValue = preferences.getString(KEY_IV, null) ?: return null
        val ciphertextValue = preferences.getString(KEY_CIPHERTEXT, null) ?: return null

        try {
            val iv = Base64.decode(ivValue, Base64.NO_WRAP)
            val ciphertext = Base64.decode(ciphertextValue, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                keyProvider.getOrCreateKey(),
                GCMParameterSpec(GCM_TAG_BITS, iv)
            )
            val json = JSONObject(String(cipher.doFinal(ciphertext), Charsets.UTF_8))
            return AuthSessionTokens(
                accessToken = json.getString("accessToken"),
                refreshToken = json.getString("refreshToken"),
                tokenType = json.getString("tokenType"),
                expiresIn = json.getLong("expiresIn"),
                refreshExpiresAt = json.getString("refreshExpiresAt")
            )
        } catch (error: Exception) {
            throw IllegalStateException(
                "Stored authentication session cannot be decrypted; sign in again",
                error
            )
        }
    }

    @Synchronized
    fun clear() {
        check(
            preferences.edit()
                .remove(KEY_IV)
                .remove(KEY_CIPHERTEXT)
                .commit()
        ) { "Unable to clear stored authentication session" }
    }

    private companion object {
        const val PREFERENCES_NAME = "lmline_secure_session"
        const val KEY_IV = "iv"
        const val KEY_CIPHERTEXT = "ciphertext"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
    }
}

/** Supplies the encryption key; production uses Android Keystore. */
internal fun interface AuthEncryptionKeyProvider {
    fun getOrCreateKey(): SecretKey
}

private class AndroidKeystoreAuthEncryptionKeyProvider : AuthEncryptionKeyProvider {
    override fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "lmline_auth_session_aes_v1"
    }
}
