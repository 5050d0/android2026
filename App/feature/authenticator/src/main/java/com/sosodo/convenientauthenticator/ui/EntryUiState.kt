package com.sosodo.convenientauthenticator.ui

import com.sosodo.convenientauthenticator.domain.ALL_GROUP
import com.sosodo.convenientauthenticator.domain.Entry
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

internal fun Entry.toUiState(now: Long = System.currentTimeMillis() / 1000): EntryUiState {
    val end = if (remoteCode == null) now - now % period + period else expiresAt
    val code = when {
        end <= now -> "––––––"
        remoteCode != null -> remoteCode
        else -> kotlin.random.Random(uuid.leastSignificantBits xor uuid.mostSignificantBits xor end)
            .nextInt(if (digits == 8) 100_000_000 else 1_000_000).toString().padStart(digits, '0')
    }
    return EntryUiState(
        id = uuid.toString(), issuer = issuer, username = username, group = group,
        remote = remoteCode != null, period = period, expiresAt = end,
        remaining = (end - now).coerceIn(0, period.toLong()).toInt(),
        code = code.chunked(3).joinToString(" "),
    )
}
