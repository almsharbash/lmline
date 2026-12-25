package com.lmline.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SessionDataScopeProviderTest {
    @Test
    fun startsInDeviceLocalScope() {
        val provider = SessionDataScopeProvider()

        assertEquals(LocalDataScope.DEVICE_LOCAL, provider.currentScopeId())
        assertEquals(LocalDataScope.DEVICE_LOCAL, provider.observeScopeId().value)
    }

    @Test
    fun verifiedPrincipalActivatesAccountScope() {
        val provider = SessionDataScopeProvider()
        val principal = VerifiedAccountPrincipal("123e4567-e89b-12d3-a456-426614174000")

        provider.activateVerifiedAccount(principal)

        assertEquals("account:123e4567-e89b-12d3-a456-426614174000", provider.currentScopeId())
        assertEquals(provider.currentScopeId(), provider.observeScopeId().value)
    }

    @Test
    fun deviceLocalActivationResetsAccountScope() {
        val provider = SessionDataScopeProvider()
        provider.activateVerifiedAccount(
            VerifiedAccountPrincipal("123e4567-e89b-12d3-a456-426614174000")
        )

        provider.activateDeviceLocal()

        assertEquals(LocalDataScope.DEVICE_LOCAL, provider.currentScopeId())
    }

    @Test
    fun principalRejectsMalformedSubject() {
        assertThrows(IllegalArgumentException::class.java) {
            VerifiedAccountPrincipal("not-a-uuid")
        }
    }
}
