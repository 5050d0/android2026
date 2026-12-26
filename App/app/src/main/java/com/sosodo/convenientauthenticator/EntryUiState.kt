package com.sosodo.convenientauthenticator

data class EntryUiState(
    val id: String,
    val issuer: String,
    val username: String,
    val code: String,
    val group: String = "",
    val remote: Boolean = false,
    val period: Int = 30,
    val remaining: Int = period,
    val expiresAt: Long = 0,
)

internal fun List<Entry>.toUiEntries(group: String) =
    filter { group == ALL_GROUP || it.group == group }
        .map { it.toUiState() }

internal fun Entry.toUiState(now: Long = System.currentTimeMillis() / 1000) = EntryUiState(
    id = uuid.toString(),
    issuer = issuer,
    username = username,
    remote = remoteCode != null,
    period = period,
    expiresAt = expiresAt,
    remaining = if (expiresAt == 0L) period else (expiresAt - now).coerceIn(0, period.toLong()).toInt(),
    code = when {
        expiresAt == 0L -> "123 456" // Preview
        expiresAt <= now -> "––– –––"
        else -> (remoteCode ?: localCode).chunked(3).joinToString(" ")
    },
    group = group,
)
