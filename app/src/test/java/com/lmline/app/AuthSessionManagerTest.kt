package com.lmline.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AuthSessionManagerTest {
    private lateinit var server: MockWebServer
    private lateinit var store: EncryptedAuthTokenStore
    private lateinit var manager: AuthSessionManager

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val context: Context = ApplicationProvider.getApplicationContext()
        val keyProvider = InMemoryKeyProvider()
        store = EncryptedAuthTokenStore(context, keyProvider)
        store.clear()
        manager = AuthSessionManager(LmlineAuthApi(server.url("/").toString()), store)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun loginPersistsReturnedTokensEncrypted() {
        server.enqueue(MockResponse().setResponseCode(200).setBody(accountJson()))

        val account = manager.login("user_1", "long-password-123")

        assertEquals("access-one", manager.currentTokens()?.accessToken)
        assertEquals(account.tokens, manager.currentTokens())
    }

    @Test
    fun registerPersistsReturnedTokens() {
        server.enqueue(MockResponse().setResponseCode(201).setBody(accountJson()))

        manager.register("user@example.com", "user_1", "long-password-123", "User")

        assertEquals("refresh-one", manager.currentTokens()?.refreshToken)
    }

    @Test
    fun refreshRotatesAndPersistsBothTokens() {
        store.save(tokens("old-access", "old-refresh"))
        server.enqueue(MockResponse().setResponseCode(200).setBody(tokensJson("new-access", "new-refresh")))

        val rotated = manager.refresh()

        assertEquals("new-access", rotated.accessToken)
        assertEquals("new-refresh", manager.currentTokens()?.refreshToken)
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/refresh", request.path)
    }

    @Test
    fun failedRefreshKeepsExistingSessionForRetry() {
        val old = tokens("old-access", "old-refresh")
        store.save(old)
        server.enqueue(MockResponse().setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.DISCONNECT_AT_START))

        try {
            manager.refresh()
            throw AssertionError("Expected network failure")
        } catch (error: ApiException) {
            assertEquals("NETWORK_ERROR", error.code)
        }

        assertEquals(old, manager.currentTokens())
    }

    @Test
    fun currentProfileUsesStoredAccessToken() {
        store.save(tokens("access-one", "refresh-one"))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"profile":{"id":"00000000-0000-4000-8000-000000000001","displayName":"User","about":null}}"""
        ))

        val profile = manager.currentProfile()

        assertEquals("User", profile.displayName)
        assertEquals("Bearer access-one", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun currentProfileRefreshesExpiredAccessTokenAndRetries() {
        store.save(tokens("expired-access", "refresh-one"))
        server.enqueue(MockResponse().setResponseCode(401).setBody(
            """{"error":{"code":"INVALID_TOKEN","message":"Token is invalid or expired"}}"""
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            tokensJson("new-access", "new-refresh")
        ))
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"profile":{"id":"00000000-0000-4000-8000-000000000001","displayName":"Restored User","about":null}}"""
        ))

        val profile = manager.currentProfile()

        assertEquals("Restored User", profile.displayName)
        assertEquals("new-refresh", manager.currentTokens()?.refreshToken)
        assertEquals("/api/v1/me", server.takeRequest().path)
        assertEquals("/api/v1/auth/refresh", server.takeRequest().path)
        val retry = server.takeRequest()
        assertEquals("/api/v1/me", retry.path)
        assertEquals("Bearer new-access", retry.getHeader("Authorization"))
    }

    @Test
    fun logoutRevokesServerSessionAndClearsLocalTokens() {
        store.save(tokens("access-one", "refresh-one"))
        server.enqueue(MockResponse().setResponseCode(204))

        assertTrue(manager.logout())

        assertNull(manager.currentTokens())
        assertEquals("/api/v1/auth/logout", server.takeRequest().path)
    }

    @Test
    fun logoutClearsLocalTokensEvenWhenServerIsUnavailable() {
        store.save(tokens("access-one", "refresh-one"))
        server.shutdown()

        assertFalse(manager.logout())

        assertNull(manager.currentTokens())
    }

    private fun accountJson(): String =
        """{"profile":{"id":"00000000-0000-4000-8000-000000000001","email":"user@example.com","username":"user_1","displayName":"User","about":null},${tokensJson("access-one", "refresh-one").removePrefix("{").removeSuffix("}")}}"""

    private fun tokensJson(access: String, refresh: String): String =
        """{"accessToken":"$access","refreshToken":"$refresh","tokenType":"Bearer","expiresIn":900,"refreshExpiresAt":"2027-01-28T12:00:00.000Z"}"""

    private fun tokens(access: String, refresh: String) = AuthSessionTokens(
        accessToken = access,
        refreshToken = refresh,
        tokenType = "Bearer",
        expiresIn = 900,
        refreshExpiresAt = "2027-01-28T12:00:00.000Z"
    )

    private class InMemoryKeyProvider : AuthEncryptionKeyProvider {
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply {
            init(256, SecureRandom())
        }.generateKey()

        override fun getOrCreateKey(): SecretKey = key
    }
}
