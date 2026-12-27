package com.sosodo.convenientauthenticator.ui

data class EntryEditDraft(
    val id: String,
    val issuer: String,
    val username: String,
    val group: String,
) {
    internal val canSave: Boolean
        get() = username.isNotBlank() && ':' !in username && group in ENTRY_GROUPS
}

internal fun EntryUiState.toEditDraft() = EntryEditDraft(
    id = id,
    issuer = issuer,
    username = username,
    group = group.takeIf { it in ENTRY_GROUPS } ?: "Other",
)
