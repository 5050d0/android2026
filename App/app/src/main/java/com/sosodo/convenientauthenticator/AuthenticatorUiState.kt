package com.sosodo.convenientauthenticator

internal const val ALL_GROUP = "All"

data class AuthenticatorUiState(
    val screenState: AuthenticatorScreenState = AuthenticatorScreenState.Loading,
    val selectedGroup: String = ALL_GROUP,
    val addEntry: AddEntryUiState? = null,
    val messages: List<SnackbarMessage> = emptyList(),
)
