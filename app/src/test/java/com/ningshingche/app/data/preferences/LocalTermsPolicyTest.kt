package com.ningshingche.app.data.preferences

import org.junit.Assert.*
import org.junit.Test

class LocalTermsPolicyTest {
    @Test fun scopesKeysByAccountWithoutStoringRawId() {
        val alice = localTermsAccountKey("11111111-1111-1111-1111-111111111111")
        assertEquals(alice, localTermsAccountKey("11111111-1111-1111-1111-111111111111"))
        assertNotEquals(alice, localTermsAccountKey("22222222-2222-2222-2222-222222222222"))
        assertFalse(alice.contains("11111111"))
    }
    @Test fun onlyCurrentExplicitVersionIsAccepted() {
        assertTrue(localTermsVersionAccepted("2026-11-21", "2026-11-21"))
        assertFalse(localTermsVersionAccepted("old", "new"))
        assertFalse(localTermsVersionAccepted(null, "new"))
        assertFalse(localTermsVersionAccepted("", ""))
    }
}
