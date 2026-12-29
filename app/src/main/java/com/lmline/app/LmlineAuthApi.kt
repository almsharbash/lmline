package com.lmline.app

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class AuthProfile(
    val id: String,
    val email: String?,
    val username: String?,
    val displayName: String?,
    val about: String?
)

data class AuthSessionTokens(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String,
    val expiresIn: Long,
    val refreshExpiresAt: String
)

data class AuthenticatedAccount(
    val profile: AuthProfile,
    val tokens: AuthSessionTokens
)

/**
 * Transport for the backend's email/username + password authentication API.
 *
 * This class deliberately does not persist credentials. Callers must store
 * tokens using Android Keystore-backed storage and must never log them.
 * Invoke synchronous methods from Dispatchers.IO.
 */
class LmlineAuthApi(
    baseUrl: String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val baseUrl = baseUrl.trimEnd('/')

    init {
        val parsed = this.baseUrl.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("A valid API base URL is required")
        require(parsed.isHttps || parsed.host == "10.0.2.2" || parsed.host == "localhost") {
            "The API must use HTTPS outside local development"
        }
    }

    fun register(email: String, username: String, password: String, displayName: String): AuthenticatedAccount {
        require(email.isNotBlank() && username.isNotBlank() && displayName.isNotBlank())
        require(password.length in 10..128)
        val payload = JSONObject()
            .put("email", email.trim())
            .put("username", username.trim())
            .put("password", password)
            .put("displayName", displayName.trim())
        return execute(
            Request.Builder().url("$baseUrl/api/v1/auth/register")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("Accept", "application/json").build()
        ) { json -> json.toAuthenticatedAccount() }
    }

    fun login(identifier: String, password: String): AuthenticatedAccount {
        require(identifier.isNotBlank() && password.isNotBlank())
        val payload = JSONObject()
            .put("identifier", identifier.trim())
            .put("password", password)
        return execute(
            Request.Builder().url("$baseUrl/api/v1/auth/login")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("Accept", "application/json").build()
        ) { json -> json.toAuthenticatedAccount() }
    }

    fun refresh(refreshToken: String): AuthSessionTokens {
        require(refreshToken.isNotBlank())
        val payload = JSONObject().put("refreshToken", refreshToken)
        return execute(
            Request.Builder().url("$baseUrl/api/v1/auth/refresh")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("Accept", "application/json").build()
        ) { json -> json.toAuthSessionTokens() }
    }

    fun me(accessToken: String): AuthProfile {
        require(accessToken.isNotBlank())
        val request = Request.Builder()
            .url("$baseUrl/api/v1/me")
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .get()
            .build()
        return execute(request) { json -> json.getJSONObject("profile").toAuthProfile() }
    }

    fun logout(refreshToken: String) {
        require(refreshToken.isNotBlank())
        val payload = JSONObject().put("refreshToken", refreshToken)
        execute(
            Request.Builder().url("$baseUrl/api/v1/auth/logout")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("Accept", "application/json").build()
        ) { Unit }
    }

    private fun <T> execute(request: Request, parse: (JSONObject) -> T): T {
        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
                if (!response.isSuccessful) {
                    val error = json.optJSONObject("error")
                    throw ApiException(
                        response.code,
                        error?.optString("code").orEmpty().ifBlank { "HTTP_ERROR" },
                        error?.optString("message").orEmpty().ifBlank { "Authentication request failed" }
                    )
                }
                return parse(json)
            }
        } catch (error: ApiException) {
            throw error
        } catch (error: IOException) {
            throw ApiException(0, "NETWORK_ERROR", error.message ?: "Network request failed")
        } catch (error: org.json.JSONException) {
            throw ApiException(0, "INVALID_RESPONSE", "The server returned an invalid response")
        }
    }

    private fun JSONObject.toAuthenticatedAccount() = AuthenticatedAccount(
        profile = getJSONObject("profile").toAuthProfile(),
        tokens = toAuthSessionTokens()
    )

    private fun JSONObject.toAuthProfile() = AuthProfile(
        id = getString("id"),
        email = optNullableString("email"),
        username = optNullableString("username"),
        displayName = optNullableString("displayName"),
        about = optNullableString("about")
    )

    private fun JSONObject.toAuthSessionTokens() = AuthSessionTokens(
        accessToken = getString("accessToken"),
        refreshToken = getString("refreshToken"),
        tokenType = optString("tokenType", "Bearer"),
        expiresIn = getLong("expiresIn"),
        refreshExpiresAt = getString("refreshExpiresAt")
    )

    private fun JSONObject.optNullableString(name: String): String? =
        if (isNull(name) || !has(name)) null else optString(name).takeIf { it.isNotBlank() }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
