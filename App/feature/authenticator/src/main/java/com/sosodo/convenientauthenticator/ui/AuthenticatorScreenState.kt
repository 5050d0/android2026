package com.sosodo.convenientauthenticator.ui

import com.sosodo.convenientauthenticator.domain.NetworkError
sealed interface AuthenticatorScreenState {
    data object Loading : AuthenticatorScreenState
    data object Offline : AuthenticatorScreenState
    data object Empty : AuthenticatorScreenState
    data object EmptySearch : AuthenticatorScreenState
    data class Error(val reason: NetworkError, val blocked: Boolean = false, val firstPage: Boolean = true) : AuthenticatorScreenState
    data object PermissionRequested : AuthenticatorScreenState

    data class Content(
        val entries: List<EntryUiState>,
        val loading: Boolean = false,
        val hasMore: Boolean = false,
        val failure: Error? = null,
        val stale: Boolean = false,
    ) : AuthenticatorScreenState {
        init {
            require(entries.isNotEmpty())
        }
    }
}
