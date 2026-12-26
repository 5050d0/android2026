package com.sosodo.convenientauthenticator

import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

internal class AuthenticatorRepository {
    private val accounts = EntryDataSource()
    private val memberships = GroupDataSource()

    private fun find(id: String, entries: List<Entry>, groups: Map<UUID, String>): Entry? =
        entries.firstOrNull { it.uuid.toString() == id }?.withGroup(groups)

    fun entry(id: String) = find(id, accounts.entries.value, memberships.groups.value)

    fun observeEntry(id: String) = combine(accounts.entries, memberships.groups) { list, groups ->
        find(id, list, groups)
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
        emitAll(combine(entries, groups) { list, assignments ->
            val matches = list.map { it.withGroup(assignments) }.filter {
                (group == ALL_GROUP || it.group == group) &&
                        (it.issuer.contains(query, ignoreCase = true) ||
                                it.username.contains(query, ignoreCase = true))
            }
            SearchResult(list.isEmpty(), matches)
        })
    }

    data class SearchResult(val noAccounts: Boolean, val matches: List<Entry>)
}

internal fun Entry.withGroup(groups: Map<UUID, String>) = copy(group = groups[uuid] ?: "Other")
