package com.sosodo.convenientauthenticator

internal const val ALL_GROUP = "All"
internal val ENTRY_GROUPS = listOf("Personal", "Work", "Other")

data class AuthenticatorUiState(
    val screenState: AuthenticatorScreenState = AuthenticatorScreenState.Loading,
    val searchQuery: String = "",
    val selectedGroup: String = ALL_GROUP,
    val addEntry: AddEntryUiState? = null,
    val messages: List<SnackbarMessage> = emptyList(),
    val editDraft: EntryEditDraft? = null,
)
