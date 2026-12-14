package com.sosodo.convenientauthenticator

data class EntryUiState(
    val id: String,
    val issuer: String,
    val username: String,
    val code: String,
    val group: String = "",
)

internal fun List<Entry>.toUiEntries(group: String) =
    filter { group == ALL_GROUP || it.group == group }
        .map { it.toUiState() }

internal fun Entry.toUiState() = EntryUiState(
    id = uuid.toString(),
    issuer = issuer,
    username = username,
    code = getCode().toString().padStart(digits, '0').chunked(3).joinToString(" "),
    group = group,
)
