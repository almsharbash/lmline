package com.lmline.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EncryptedAuthTokenStoreTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun testStore(): EncryptedAuthTokenStore =
        EncryptedAuthTokenStore(context, InMemoryTestKeyProvider())

    @Test
    fun saveAndReadRoundTripKeepsSessionValues() {
        val keyProvider = InMemoryTestKeyProvider()
        val store = EncryptedAuthTokenStore(context, keyProvider)
        val tokens = AuthSessionTokens(
            accessToken = "access-secret-value",
            refreshToken = "refresh-secret-value",
            tokenType = "Bearer",
            expiresIn = 900,
            refreshExpiresAt = "2027-01-28T12:00:00.000Z"
        )

        store.save(tokens)

        assertEquals(tokens, EncryptedAuthTokenStore(context, keyProvider).read())
    }

    @Test
    fun clearRemovesStoredSession() {
        val store = testStore()
        store.save(
            AuthSessionTokens(
                accessToken = "access-secret-value",
                refreshToken = "refresh-secret-value",
                tokenType = "Bearer",
                expiresIn = 900,
                refreshExpiresAt = "2027-01-28T12:00:00.000Z"
            )
        )

        store.clear()

        assertNull(store.read())
    }

    @Test
    fun preferencesDoNotContainPlaintextTokens() {
        val store = testStore()
        store.save(
            AuthSessionTokens(
                accessToken = "access-secret-value",
                refreshToken = "refresh-secret-value",
                tokenType = "Bearer",
                expiresIn = 900,
                refreshExpiresAt = "2027-01-28T12:00:00.000Z"
            )
        )

        val stored = context.getSharedPreferences("lmline_secure_session", Context.MODE_PRIVATE)
        val rawValues = stored.all.values.joinToString("|")
        assertFalse(rawValues.contains("access-secret-value"))
        assertFalse(rawValues.contains("refresh-secret-value"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankAccessToken() {
        testStore().save(
            AuthSessionTokens(
                accessToken = " ",
                refreshToken = "refresh-secret-value",
                tokenType = "Bearer",
                expiresIn = 900,
                refreshExpiresAt = "2027-01-28T12:00:00.000Z"
            )
        )
    }

    private class InMemoryTestKeyProvider : AuthEncryptionKeyProvider {
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply {
            init(256, SecureRandom())
        }.generateKey()

        override fun getOrCreateKey(): SecretKey = key
    }
}
