package com.sosodo.convenientauthenticator

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.seconds

internal class EntryDataSource {
    private val accounts = MutableStateFlow(createExampleEntries())
    val entries = accounts.asStateFlow()

    suspend fun load() = entries.also { delay(0.3.seconds) }

    fun save(entry: Entry) = accounts.update { list ->
        if (list.any { it.uuid == entry.uuid }) {
            list.map { if (it.uuid == entry.uuid) entry else it }
        } else {
            list + entry
        }
    }
}
