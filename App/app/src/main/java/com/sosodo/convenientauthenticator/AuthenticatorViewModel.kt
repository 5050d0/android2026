package com.sosodo.convenientauthenticator

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

internal const val ALL_GROUP = "All"
private const val GROUP_KEY = "authenticator.group"
private const val DRAFT_KEY = "authenticator.draft"
private const val RESULT_KEY = "authenticator.result"

enum class AuthenticatorScreenState {
    Loading,
    Content,
    Empty,
    Error,
}

data class EntryUiState(
    val id: String,
    val issuer: String,
    val username: String,
    val code: String,
)

data class AddEntryUiState(
    val link: String = "",
    @get:StringRes val error: Int? = null,
)

data class SnackbarMessage(val id: Long, @get:StringRes val text: Int)

data class AuthenticatorUiState(
    val status: AuthenticatorScreenState = AuthenticatorScreenState.Loading,
    val entries: List<EntryUiState> = emptyList(),
    val selectedGroup: String = ALL_GROUP,
    val addEntry: AddEntryUiState? = null,
    val messages: List<SnackbarMessage> = emptyList(),
)

private fun createExampleEntries() = listOf(
    Entry(issuer = "Google", username = "example@gmail.com", group = "Personal"),
    Entry(issuer = "Yandex", username = "example2@ya.ru", group = "Other"),
    Entry(issuer = "Github", username = "example@gmail.com", group = "Work"),
    Entry(issuer = "Google", username = "example@gmail.com", group = "Personal"),
)

private fun Entry.toUiState() = EntryUiState(
    id = uuid.toString(),
    issuer = issuer,
    username = username,
    code = getCode().toString().padStart(digits, '0').chunked(3).joinToString(" "),
)

private fun List<Entry>.toUiEntries(group: String) =
    filter { group == ALL_GROUP || it.group == group }
        .map { it.toUiState() }

private val PreviewEntries = createExampleEntries()

internal fun exampleUiEntries(group: String = ALL_GROUP) = PreviewEntries.toUiEntries(group)

class AuthenticatorViewModel(
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private var entries = createExampleEntries()
    private var result = AuthenticatorScreenState.Loading
    private var loading: Job? = null
    private var nextMessageId = 0L

    private val _uiState = MutableStateFlow(
        AuthenticatorUiState(
            selectedGroup = savedState.get<String>(GROUP_KEY) ?: ALL_GROUP,
            addEntry = savedState.get<String>(DRAFT_KEY)?.let { AddEntryUiState(link = it) },
        )
    )
    val uiState = _uiState.asStateFlow()

    init {
        val savedResult = savedState.get<String>(RESULT_KEY)
        val initial = AuthenticatorScreenState.entries.firstOrNull { it.name == savedResult }
            ?: AuthenticatorScreenState.entries.random()
        load(initial)
    }

    fun retry() = load(AuthenticatorScreenState.Loading)

    private fun load(requested: AuthenticatorScreenState) {
        loading?.cancel()
        savedState[RESULT_KEY] = requested.name
        result = requested
        _uiState.update { withVisibleEntries(it) }
        if (requested != AuthenticatorScreenState.Loading) return

        loading = viewModelScope.launch {
            delay(1.5.seconds)
            result = listOf(
                AuthenticatorScreenState.Content,
                AuthenticatorScreenState.Empty,
                AuthenticatorScreenState.Error,
            ).random()
            savedState[RESULT_KEY] = result.name
            _uiState.update { withVisibleEntries(it) }
        }
    }

    fun selectGroup(group: String) {
        savedState[GROUP_KEY] = group
        _uiState.update { withVisibleEntries(it.copy(selectedGroup = group)) }
    }

    private fun withVisibleEntries(state: AuthenticatorUiState): AuthenticatorUiState {
        val visible = if (result == AuthenticatorScreenState.Content) {
            entries.toUiEntries(state.selectedGroup)
        } else {
            emptyList()
        }
        val status = if (result == AuthenticatorScreenState.Content && visible.isEmpty()) {
            AuthenticatorScreenState.Empty
        } else {
            result
        }
        return state.copy(status = status, entries = visible)
    }

    fun openAddEntry() {
        if (_uiState.value.addEntry != null) return
        savedState[DRAFT_KEY] = ""
        _uiState.update { it.copy(addEntry = AddEntryUiState()) }
    }

    fun changeLink(link: String) {
        if (_uiState.value.addEntry == null) return
        savedState[DRAFT_KEY] = link
        _uiState.update { it.copy(addEntry = AddEntryUiState(link = link)) }
    }

    fun closeAddEntry() {
        savedState.remove<String>(DRAFT_KEY)
        _uiState.update { it.copy(addEntry = null) }
    }

    fun addEntry() {
        val state = _uiState.value
        val draft = state.addEntry ?: return
        val link = draft.link.trim()
        if (link.isEmpty()) return
        val entry = try {
            parseOtpAuthLink(link)
        } catch (_: IllegalArgumentException) {
            null
        }
        if (entry == null) {
            _uiState.update { it.copy(addEntry = draft.copy(error = R.string.invalid_authenticator_link)) }
            return
        }

        entry.group = if (state.selectedGroup == ALL_GROUP) "Other" else state.selectedGroup
        loading?.cancel()
        entries = entries + listOf(entry)
        result = AuthenticatorScreenState.Content
        savedState[RESULT_KEY] = result.name
        savedState.remove<String>(DRAFT_KEY)
        val message = SnackbarMessage(nextMessageId++, R.string.entry_added)
        _uiState.update {
            withVisibleEntries(it.copy(addEntry = null, messages = it.messages + message))
        }
    }

    fun messageShown(id: Long) {
        _uiState.update { state ->
            if (state.messages.firstOrNull()?.id == id) {
                state.copy(messages = state.messages.drop(1))
            } else {
                state
            }
        }
    }
}
