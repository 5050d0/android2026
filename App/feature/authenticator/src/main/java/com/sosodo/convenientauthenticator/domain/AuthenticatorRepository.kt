package com.sosodo.convenientauthenticator.domain

import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.Flow

internal val CACHE_TTL = 15.minutes

internal interface AuthenticatorRepository {
    val entries: Flow<List<Entry>>
    suspend fun save(entry: Entry)
    suspend fun refreshRemote(visible: List<Entry>, now: Long)
    suspend fun onFullSync()
    fun loadMore()
    fun signIn(token: String)
    fun search(query: String, group: String): Flow<SearchResult>
}

internal data class SearchResult(
    val matches: List<Entry> = emptyList(),
    val noAccounts: Boolean = false,
    val loading: Boolean = false,
    val hasMore: Boolean = false,
    val error: NetworkError? = null,
    val blocked: Boolean = false,
    val firstPage: Boolean = false,
)
