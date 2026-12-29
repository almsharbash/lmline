package com.lmline.app

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class LmlineAuthApiTest {
    private lateinit var server: MockWebServer

    @Before fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After fun tearDown() {
        server.shutdown()
    }

    @Test fun registerSendsEmailUsernameAndParsesAccountAndTokens() {
        server.enqueue(MockResponse().setResponseCode(201).setBody(
            """{"profile":{"id":"00000000-0000-4000-8000-000000000001","email":"user@example.com","username":"user_1","displayName":"User","about":null},"accessToken":"access-test","refreshToken":"refresh-test","tokenType":"Bearer","expiresIn":900,"refreshExpiresAt":"2027-01-28T12:00:00.000Z"}"""
        ))
        val api = LmlineAuthApi(server.url("/").toString())
        val result = api.register("user@example.com", "user_1", "long-password-123", "User")
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/register", request.path)
        assertEquals("POST", request.method)
        assertEquals("user@example.com", org.json.JSONObject(request.body.readUtf8()).getString("email"))
        assertEquals("00000000-0000-4000-8000-000000000001", result.profile.id)
        assertEquals("access-test", result.tokens.accessToken)
        assertEquals(900L, result.tokens.expiresIn)
    }

    @Test fun loginUsesIdentifierAndParsesTokens() {
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"profile":{"id":"00000000-0000-4000-8000-000000000001","email":"user@example.com","username":"user_1","displayName":"User","about":""},"accessToken":"access-test","refreshToken":"refresh-test","tokenType":"Bearer","expiresIn":900,"refreshExpiresAt":"2027-01-28T12:00:00.000Z"}"""
        ))
        val result = LmlineAuthApi(server.url("/").toString()).login("user_1", "long-password-123")
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/login", request.path)
        assertEquals("user_1", org.json.JSONObject(request.body.readUtf8()).getString("identifier"))
        assertEquals("refresh-test", result.tokens.refreshToken)
    }

    @Test fun refreshRotatesTokenPair() {
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"accessToken":"new-access","refreshToken":"new-refresh","tokenType":"Bearer","expiresIn":900,"refreshExpiresAt":"2027-01-28T12:00:00.000Z"}"""
        ))
        val result = LmlineAuthApi(server.url("/").toString()).refresh("old-refresh-token-value-1234567890")
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/refresh", request.path)
        assertEquals("old-refresh-token-value-1234567890", org.json.JSONObject(request.body.readUtf8()).getString("refreshToken"))
        assertEquals("new-access", result.accessToken)
    }

    @Test fun meUsesBearerTokenAndParsesProfile() {
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """{"profile":{"id":"00000000-0000-4000-8000-000000000001","displayName":"User","about":"Hello"}}"""
        ))
        val profile = LmlineAuthApi(server.url("/").toString()).me("access-test")
        val request = server.takeRequest()
        assertEquals("/api/v1/me", request.path)
        assertEquals("Bearer access-test", request.getHeader("Authorization"))
        assertEquals("User", profile.displayName)
        assertEquals("Hello", profile.about)
        assertEquals(null, profile.username)
    }

    @Test fun logoutPostsRefreshTokenAndAcceptsNoContent() {
        server.enqueue(MockResponse().setResponseCode(204))
        LmlineAuthApi(server.url("/").toString()).logout("refresh-token-value-1234567890")
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/logout", request.path)
        assertEquals("POST", request.method)
    }

    @Test fun serverAuthenticationErrorsKeepStructuredCode() {
        server.enqueue(MockResponse().setResponseCode(401).setBody(
            """{"error":{"code":"INVALID_CREDENTIALS","message":"Email/user ID or password is incorrect"}}"""
        ))
        val error = assertThrows(ApiException::class.java) {
            LmlineAuthApi(server.url("/").toString()).login("user_1", "wrong-password")
        }
        assertEquals(401, error.statusCode)
        assertEquals("INVALID_CREDENTIALS", error.code)
    }

    @Test fun rejectsNonHttpsProductionBaseUrl() {
        assertThrows(IllegalArgumentException::class.java) {
            LmlineAuthApi("http://example.com")
        }
    }
}
