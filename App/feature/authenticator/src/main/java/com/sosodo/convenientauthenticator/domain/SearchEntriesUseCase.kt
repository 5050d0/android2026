package com.sosodo.convenientauthenticator.domain

import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*

internal class SearchEntriesUseCase @Inject constructor(private val repository: AuthenticatorRepository) {
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    operator fun invoke(query: Flow<String>, group: Flow<String>, retry: Flow<Int>) = combine(
        query.map { it.trim() }.debounce(0.3.seconds).distinctUntilChanged(),
        group,
        retry,
    ) { text, selectedGroup, _ -> text to selectedGroup }
        .flatMapLatest { (text, selectedGroup) ->
            repository.search(text, selectedGroup)
                .onStart { emit(SearchResult(loading = true)) }
                .catch { emit(SearchResult(error = NetworkError.Unknown)) }
        }
}
