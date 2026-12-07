package com.sosodo.convenientauthenticator

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class AuthenticatorViewModelTest {
    @Test
    fun changingGroupAfterAnEmptyFilterShowsMatchingEntries() {
        val savedState = SavedStateHandle(mapOf("authenticator.result" to "Content"))
        val viewModel = AuthenticatorViewModel(savedState)

        viewModel.onAction(AuthenticatorAction.GroupSelected("Missing"))
        assertSame(AuthenticatorScreenState.Empty, viewModel.uiState.value.screenState)

        viewModel.onAction(AuthenticatorAction.GroupSelected("Work"))
        val content = viewModel.uiState.value.screenState as AuthenticatorScreenState.Content
        assertEquals(listOf("Github"), content.entries.map { it.issuer })
    }

    @Test
    fun contentRequiresAtLeastOneEntry() {
        assertThrows(IllegalArgumentException::class.java) {
            AuthenticatorScreenState.Content(emptyList())
        }
    }
}
