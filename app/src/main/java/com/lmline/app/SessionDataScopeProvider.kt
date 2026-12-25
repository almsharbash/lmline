package com.lmline.app

import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A principal created only by the trusted authentication adapter after it has
 * validated the server-issued identity token. A UUID supplied by UI is not proof
 * of identity and must never be used to construct this value.
 *
 * This type is an in-process guardrail, not a security boundary: the backend
 * remains responsible for authenticating every request.
 */
internal data class VerifiedAccountPrincipal internal constructor(val subject: String) {
    init {
        require(UUID_PATTERN.matches(subject)) {
            "Verified account subject must be a canonical UUID"
        }
    }

    private companion object {
        val UUID_PATTERN = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")
    }
}

/**
 * Runtime data namespace selector.
 *
 * The app starts in device-local mode. An account namespace can be activated
 * only by the authentication layer passing a verified principal; this class
 * does not authenticate users, issue tokens, or create sessions by itself.
 */
class SessionDataScopeProvider(
    initialScopeId: String = LocalDataScope.DEVICE_LOCAL
) : LocalDataScopeProvider {
    private val activeScope = MutableStateFlow(validateScope(initialScopeId))

    override fun currentScopeId(): String = activeScope.value

    override fun observeScopeId(): StateFlow<String> = activeScope.asStateFlow()

    fun activateDeviceLocal() {
        activeScope.value = LocalDataScope.DEVICE_LOCAL
    }

    /**
     * Internal on purpose: UI code must not activate an account using a raw
     * user ID. Only the trusted authentication adapter should call this.
     */
    internal fun activateVerifiedAccount(principal: VerifiedAccountPrincipal) {
        activeScope.value = "account:${principal.subject}"
    }

    private fun validateScope(scopeId: String): String {
        require(scopeId == LocalDataScope.DEVICE_LOCAL || scopeId.startsWith("account:")) {
            "Unsupported data scope"
        }
        if (scopeId.startsWith("account:")) {
            val userId = scopeId.removePrefix("account:")
            require(UUID_PATTERN.matches(userId)) { "Account scope must contain a canonical UUID" }
        }
        return scopeId
    }

    private companion object {
        val UUID_PATTERN = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")
    }
}
