package com.sosodo.convenientauthenticator.ui

import org.junit.Assert.assertThrows
import org.junit.Test

class AuthenticatorScreenStateTest {
    @Test
    fun contentRequiresAtLeastOneEntry() {
        assertThrows(IllegalArgumentException::class.java) {
            AuthenticatorScreenState.Content(emptyList())
        }
    }
}
