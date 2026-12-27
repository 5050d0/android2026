package com.sosodo.convenientauthenticator.data

import com.sosodo.convenientauthenticator.domain.ALL_GROUP
import com.sosodo.convenientauthenticator.domain.AuthenticatorRepository
import com.sosodo.convenientauthenticator.domain.Entry
import com.sosodo.convenientauthenticator.domain.NetworkError
import com.sosodo.convenientauthenticator.domain.SearchResult
import java.util.UUID
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*

internal class DefaultAuthenticatorRepository @Inject constructor(
    private val local: EntryStore,
    private val remote: RemoteEntrySource,
) : AuthenticatorRepository {
    private data class Code(val value: String, val expiresAt: Long)

    private val codes = MutableStateFlow<Map<UUID, Code>>(emptyMap())
    private val next = MutableStateFlow(0)
    private val completedSync = MutableSharedFlow<Unit>()
    private val attempted = mutableMapOf<UUID, Long>()

    override val entries = combine(local.entries, codes) { rows, current ->
        rows.map { row ->
            val code = current[row.uuid]
            if (code == null || row.remoteCode == null) row
            else row.copy(remoteCode = code.value, expiresAt = code.expiresAt)
        }
    }

    override suspend fun save(entry: Entry) = local.save(listOf(entry))

    override suspend fun refreshRemote(visible: List<Entry>, now: Long) {
        val due = visible.filter {
            it.remoteCode != null && it.expiresAt <= now && attempted[it.uuid] != now / it.period
        }
        if (due.isEmpty()) return
        val response = remote.load("", ALL_GROUP, 1, due.map { it.uuid.toString() })
        due.forEach { attempted[it.uuid] = now / it.period }
        if (response.error == null) rememberCodes(response.items)
    }

    private fun rememberCodes(items: List<Entry>) {
        val fresh = items.associate { it.uuid to Code(it.remoteCode.orEmpty(), it.expiresAt) }
        codes.update { it + fresh }
    }

    override suspend fun onFullSync() = completedSync.emit(Unit)

    override fun loadMore() = next.update { it + 1 }

    override fun signIn(token: String) {
        remote.signIn(token)
    }

    private fun Entry.matches(query: String, selectedGroup: String) =
        (selectedGroup == ALL_GROUP || group == selectedGroup) &&
                (issuer.contains(query, ignoreCase = true) || username.contains(
                    query,
                    ignoreCase = true
                ))

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun search(query: String, group: String) = completedSync.map { true }
        .onStart { emit(false) }
        .flatMapLatest { synced ->
            if (synced) flowOf(SearchResult()) else pages(query, group)
        }.flatMapLatest { page ->
            entries.map { list ->
                val matches = list.filter { it.matches(query, group) }
                page.copy(matches = matches, noAccounts = list.isEmpty())
            }
        }

    private fun pages(query: String, group: String) = flow {
        var page = 1
        var loadedPages = (local.entries.first().count {
            it.remoteCode != null && it.matches(query, group)
        } + PAGE_SIZE - 1) / PAGE_SIZE
        while (true) {
            emit(SearchResult(loading = true))
            val response = remote.load(query, group, page)
            val request = next.value
            if (response.error != null) {
                val failure = SearchResult(error = response.error, firstPage = page == 1)
                if (response.error == NetworkError.RateLimited) {
                    emit(failure.copy(blocked = true))
                    delay(5.seconds)
                }
                emit(failure)
            } else {
                local.save(response.items)
                rememberCodes(response.items)
                loadedPages = maxOf(loadedPages, page)
                if (page < loadedPages && response.hasMore) {
                    page++
                    continue
                }
                emit(SearchResult(hasMore = response.hasMore))
                if (!response.hasMore) break
                page++
            }
            next.first { it != request }
        }
    }
}
