package com.sosodo.convenientauthenticator

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

internal class AuthenticatorRepository(
    private val remote: RemoteEntrySource = RemoteEntrySource(),
) {
    private val cached = MutableStateFlow<Map<UUID, Entry>>(emptyMap())
    private val next = MutableStateFlow(0)

    fun refreshLocal(now: Long) = accounts.refresh(now)

    // Avoid retrying every second when the server is offline.
    private val attempted = mutableMapOf<UUID, Long>()

    fun expiredRemote(ids: Set<String>, now: Long): List<String> =
        cached.value.values.mapNotNull { entry ->
            val id = entry.uuid.toString()
            if (id !in ids || entry.expiresAt > now) return@mapNotNull null
            val interval = now / entry.period
            if (attempted[entry.uuid] == interval) return@mapNotNull null
            id
        }

    suspend fun refreshRemote(ids: List<String>) {
        val now = System.currentTimeMillis() / 1000
        val response = remote.load("", ALL_GROUP, 1, ids)
        cached.value.values.filter { it.uuid.toString() in ids }.forEach {
            attempted[it.uuid] = now / it.period
        }
        if (response.error != null) return
        val renewed = response.items.filter { it.uuid.toString() in ids }.associateBy(Entry::uuid)
        cached.update { it + renewed }
    }

    fun loadMore() = next.update { it + 1 }

    fun signIn(token: String) {
        remote.token = token
    }

    private val accounts = EntryDataSource()
    private val memberships = GroupDataSource()

    private fun find(id: String, entries: List<Entry>, groups: Map<UUID, String>): Entry? =
        entries.firstOrNull { it.uuid.toString() == id }?.withGroup(groups)

    fun entry(id: String) = find(id, accounts.entries.value, memberships.groups.value)
        ?: cached.value.values.find { it.uuid.toString() == id }

    fun observeEntry(id: String) =
        combine(accounts.entries, memberships.groups, cached) { list, groups, cloud ->
            find(id, list, groups) ?: cloud.values.find { it.uuid.toString() == id }
        }

    fun save(entry: Entry) {
        memberships.assign(entry.uuid, entry.group)
        accounts.save(entry.copy(group = ""))
    }

    fun search(query: String, group: String) = flow {
        val (entries, groups) = coroutineScope {
            val accountsLoad = async { accounts.load() }
            val groupsLoad = async { memberships.load() }
            accountsLoad.await() to groupsLoad.await()
        }
        emitAll(combine(entries, groups, pages(query, group), cached) { list, assignments, page, cloud ->
            val matches = list.map { it.withGroup(assignments) }.filter {
                (group == ALL_GROUP || it.group == group) &&
                        (it.issuer.contains(query, ignoreCase = true) ||
                                it.username.contains(query, ignoreCase = true))
            }
            val combined = (matches + page.matches.map { cloud[it.uuid] ?: it }).distinctBy { it.uuid }
            page.copy(
                matches = combined, noAccounts = list.isEmpty() && combined.isEmpty() &&
                        query.isBlank() && group == ALL_GROUP
            )
        })
    }

    private fun pages(query: String, group: String) = flow {
        var page = 1
        var loaded = emptyList<Entry>()
        while (true) {
            emit(SearchResult(loaded, loading = true))
            val response = remote.load(query, group, page)
            val request = next.value
            if (response.error != null) {
                val failure = SearchResult(loaded, error = response.error, firstPage = page == 1)
                if (response.error == NetworkError.RateLimited) {
                    emit(failure.copy(blocked = true))
                    delay(5.seconds)
                }
                emit(failure)
            } else {
                loaded = loaded + response.items
                cached.update { it + response.items.associateBy(Entry::uuid) }
                emit(SearchResult(loaded, hasMore = response.hasMore))
                if (!response.hasMore) break
                page++
            }
            next.first { it != request }
        }
    }

    data class SearchResult(
        val matches: List<Entry>,
        val noAccounts: Boolean = false,
        val loading: Boolean = false,
        val hasMore: Boolean = false,
        val error: NetworkError? = null,
        val blocked: Boolean = false,
        val firstPage: Boolean = false,
    )
}

internal fun Entry.withGroup(groups: Map<UUID, String>) = copy(group = groups[uuid] ?: "Other")
