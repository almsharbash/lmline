package com.lmline.app

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EncryptedAuthTokenStoreTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun saveAndReadRoundTripKeepsSessionValues() {
        val store = EncryptedAuthTokenStore(context)
        val tokens = AuthSessionTokens(
            accessToken = "access-secret-value",
            refreshToken = "refresh-secret-value",
            tokenType = "Bearer",
            expiresIn = 900,
            refreshExpiresAt = "2027-01-28T12:00:00.000Z"
        )

        store.save(tokens)

        assertEquals(tokens, EncryptedAuthTokenStore(context).read())
    }

    @Test
    fun clearRemovesStoredSession() {
        val store = EncryptedAuthTokenStore(context)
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
        val store = EncryptedAuthTokenStore(context)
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
        org.junit.Assert.assertFalse(rawValues.contains("access-secret-value"))
        org.junit.Assert.assertFalse(rawValues.contains("refresh-secret-value"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankAccessToken() {
        EncryptedAuthTokenStore(context).save(
            AuthSessionTokens(
                accessToken = " ",
                refreshToken = "refresh-secret-value",
                tokenType = "Bearer",
                expiresIn = 900,
                refreshExpiresAt = "2027-01-28T12:00:00.000Z"
            )
        )
    }
}
