package com.lmline.app

/**
 * Coordinates authentication transport and encrypted local session persistence.
 *
 * All methods are synchronous and must be called from a background dispatcher.
 * The API base URL is injected through [api]; no deployment URL is hard-coded.
 */
class AuthSessionManager(
    private val api: LmlineAuthApi,
    private val tokenStore: EncryptedAuthTokenStore
) {
    fun login(identifier: String, password: String): AuthenticatedAccount {
        val account = api.login(identifier, password)
        tokenStore.save(account.tokens)
        return account
    }

    fun register(
        email: String,
        username: String,
        password: String,
        displayName: String
    ): AuthenticatedAccount {
        val account = api.register(email, username, password, displayName)
        tokenStore.save(account.tokens)
        return account
    }

    /** Returns rotated tokens and persists them before reporting success. */
    fun refresh(): AuthSessionTokens {
        val current = tokenStore.read()
            ?: throw ApiException(401, "AUTH_REQUIRED", "No stored session is available")
        val rotated = api.refresh(current.refreshToken)
        tokenStore.save(rotated)
        return rotated
    }

    /**
     * Attempts server revocation, then always clears the local session.
     * A false result means server revocation was not confirmed (for example,
     * because the device was offline); local credentials are still removed.
     */
    fun logout(): Boolean {
        val current = tokenStore.read()
        var serverRevoked = false
        try {
            if (current != null) {
                api.logout(current.refreshToken)
                serverRevoked = true
            }
        } catch (_: ApiException) {
            // Local logout must remain possible when the server cannot be reached.
        } finally {
            tokenStore.clear()
        }
        return serverRevoked
    }

    fun currentTokens(): AuthSessionTokens? = tokenStore.read()
}
