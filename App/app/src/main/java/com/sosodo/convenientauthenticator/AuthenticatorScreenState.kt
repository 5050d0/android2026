package com.sosodo.convenientauthenticator

sealed interface AuthenticatorScreenState {
    data object Loading : AuthenticatorScreenState
    data object Empty : AuthenticatorScreenState
    data object EmptySearch : AuthenticatorScreenState
    data object Error : AuthenticatorScreenState
    data object PermissionRequested : AuthenticatorScreenState

    data class Content(val entries: List<EntryUiState>) : AuthenticatorScreenState {
        init {
            require(entries.isNotEmpty())
        }
    }
}
