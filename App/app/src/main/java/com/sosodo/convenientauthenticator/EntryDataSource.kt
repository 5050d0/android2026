package com.sosodo.convenientauthenticator

import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.seconds

internal class EntryDataSource {
    private val accounts = MutableStateFlow(createExampleEntries().map { it.renew(System.currentTimeMillis() / 1000) })
    val entries = accounts.asStateFlow()

    suspend fun load() = entries.also { delay(0.3.seconds) }

    private fun Entry.renew(now: Long): Entry {
        val end = now - now % period + period
        if (expiresAt == end) return this
        val code = Random.nextInt(if (digits == 8) 100_000_000 else 1_000_000)
        return copy(localCode = code.toString().padStart(digits, '0'), expiresAt = end)
    }

    fun refresh(now: Long) = accounts.update { list -> list.map { it.renew(now) } }

    fun save(account: Entry) = accounts.update { list ->
        val entry = account.renew(System.currentTimeMillis() / 1000)
        if (list.any { it.uuid == entry.uuid }) {
            list.map { if (it.uuid == entry.uuid) entry else it }
        } else {
            list + entry
        }
    }
}
