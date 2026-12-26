package com.sosodo.convenientauthenticator

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

private const val GROUP_KEY = "authenticator.group"
private const val DRAFT_KEY = "authenticator.draft"
private const val LOAD_STATUS_KEY = "authenticator.result"
private const val DETAIL_REQUEST_KEY = "authenticator.detailRequest"
private const val IMPORT_LINK_KEY = "authenticator.importLink"
private const val EDIT_DRAFT_KEY = "authenticator.editDraft"

class AuthenticatorViewModel(
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private enum class DemoLoadStatus {
        Loading,
        Content,
        Empty,
        Error,
        PermissionRequest,
    }

    private val entries = MutableStateFlow(createExampleEntries())
    private var demoLoadStatus = DemoLoadStatus.Loading
    private var loadJob: Job? = null
    private var nextMessageId = 0L

    private val _uiState = MutableStateFlow(
        AuthenticatorUiState(
            selectedGroup = savedState.get<String>(GROUP_KEY) ?: ALL_GROUP,
            addEntry = savedState.get<String>(DRAFT_KEY)?.let { AddEntryUiState(link = it) },
            editDraft = savedState.get<ArrayList<String>>(EDIT_DRAFT_KEY)?.let {
                val (id, issuer, username, group) = it
                EntryEditDraft(id, issuer, username, group)
            },
        )
    )
    val uiState = _uiState.asStateFlow()
    internal val detailRequest = savedState.getStateFlow<String?>(DETAIL_REQUEST_KEY, null)

    init {
        val savedStatus = savedState.get<String>(LOAD_STATUS_KEY)
        val initialStatus = DemoLoadStatus.entries.firstOrNull { it.name == savedStatus }
            ?: DemoLoadStatus.entries.random()
        load(initialStatus)
    }

    fun onAction(action: AuthenticatorAction) {
        when (action) {
            AuthenticatorAction.Retry -> load(DemoLoadStatus.Loading)
            is AuthenticatorAction.GroupSelected -> selectGroup(action.group)
            AuthenticatorAction.AddEntryClicked -> openAddEntry()
            is AuthenticatorAction.LinkChanged -> changeLink(action.link)
            AuthenticatorAction.AddEntryDismissed -> closeAddEntry()
            AuthenticatorAction.AddEntrySubmitted -> addEntry()
            AuthenticatorAction.MenuClicked -> Unit
            AuthenticatorAction.PermissionDeny -> load(DemoLoadStatus.Loading)
            AuthenticatorAction.PermissonOpenSettings -> Unit
            is AuthenticatorAction.MessageShown -> messageShown(action.id)
            is AuthenticatorAction.OpenEntryLink -> openEntryLink(action.id)
            is AuthenticatorAction.ImportLinkReceived -> openAddEntry(action.link)
            AuthenticatorAction.InvalidEntryLink -> showMessage(R.string.invalid_entry_link)
            is AuthenticatorAction.DetailLinkHandled -> {
                if (detailRequest.value == action.id) savedState[DETAIL_REQUEST_KEY] = null
            }
            is AuthenticatorAction.EditChanged -> updateEditDraft(action.draft)
            AuthenticatorAction.EditDismissed -> clearEditDraft()
            AuthenticatorAction.EditSaved -> saveEdit()
        }
    }

    internal fun entry(id: String): EntryUiState? =
        entries.value.firstOrNull { it.uuid.toString() == id }?.toUiState()

    internal fun observeEntry(id: String) = entries.map { accounts ->
        accounts.firstOrNull { it.uuid.toString() == id }?.toUiState()
    }.distinctUntilChanged()

    private fun openEntryLink(id: String) {
        closeAddEntry()
        entry(id)?.let { account ->
            load(DemoLoadStatus.Content)
            if (_uiState.value.selectedGroup != ALL_GROUP &&
                _uiState.value.selectedGroup != account.group
            ) {
                selectGroup(ALL_GROUP)
            }
        }
        savedState[DETAIL_REQUEST_KEY] = id
    }

    private fun updateEditDraft(draft: EntryEditDraft) {
        savedState[EDIT_DRAFT_KEY] = arrayListOf(draft.id, draft.issuer, draft.username, draft.group)
        _uiState.update { it.copy(editDraft = draft) }
    }

    private fun clearEditDraft() {
        savedState.remove<ArrayList<String>>(EDIT_DRAFT_KEY)
        _uiState.update { it.copy(editDraft = null) }
    }

    private fun saveEdit() {
        val draft = _uiState.value.editDraft ?: return
        if (!draft.canSave) return

        entries.update { accounts ->
            accounts.map { account ->
                if (account.uuid.toString() == draft.id) {
                    account.copy(
                        issuer = draft.issuer.trim(),
                        username = draft.username.trim(),
                        group = draft.group,
                    )
                } else {
                    account
                }
            }
        }
        savedState.remove<ArrayList<String>>(EDIT_DRAFT_KEY)
        _uiState.update { withScreenState(it.copy(editDraft = null)) }
    }

    private fun load(status: DemoLoadStatus) {
        loadJob?.cancel()
        setLoadStatus(status)
        _uiState.update { withScreenState(it) }
        if (status != DemoLoadStatus.Loading) return

        loadJob = viewModelScope.launch {
            delay(1.5.seconds)
            val loadedStatus = listOf(
                DemoLoadStatus.Content,
                DemoLoadStatus.Empty,
                DemoLoadStatus.Error,
                DemoLoadStatus.PermissionRequest,

                ).random()
            setLoadStatus(loadedStatus)
            _uiState.update { withScreenState(it) }
        }
    }

    private fun setLoadStatus(status: DemoLoadStatus) {
        demoLoadStatus = status
        savedState[LOAD_STATUS_KEY] = status.name
    }

    private fun selectGroup(group: String) {
        savedState[GROUP_KEY] = group
        _uiState.update { withScreenState(it.copy(selectedGroup = group)) }
    }

    private fun withScreenState(state: AuthenticatorUiState): AuthenticatorUiState {
        val screenState = when (demoLoadStatus) {
            DemoLoadStatus.Loading -> AuthenticatorScreenState.Loading
            DemoLoadStatus.Empty -> AuthenticatorScreenState.Empty
            DemoLoadStatus.Error -> AuthenticatorScreenState.Error
            DemoLoadStatus.PermissionRequest -> AuthenticatorScreenState.PermissionRequested
            DemoLoadStatus.Content -> {
                val visibleEntries = entries.value.toUiEntries(state.selectedGroup)
                if (visibleEntries.isEmpty()) AuthenticatorScreenState.Empty
                else AuthenticatorScreenState.Content(visibleEntries)
            }
        }
        return state.copy(screenState = screenState)
    }

    private fun openAddEntry(importLink: String? = null) {
        if (importLink == null && _uiState.value.addEntry != null) return
        val link = importLink.orEmpty()
        savedState[DRAFT_KEY] = link
        savedState[IMPORT_LINK_KEY] = importLink != null
        _uiState.update { it.copy(addEntry = AddEntryUiState(link = link)) }
    }

    private fun changeLink(link: String) {
        if (_uiState.value.addEntry == null) return
        savedState[DRAFT_KEY] = link
        _uiState.update { it.copy(addEntry = AddEntryUiState(link = link)) }
    }

    private fun closeAddEntry() {
        savedState.remove<String>(DRAFT_KEY)
        savedState.remove<Boolean>(IMPORT_LINK_KEY)
        _uiState.update { it.copy(addEntry = null) }
    }

    private fun addEntry() {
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

        val group = if (state.selectedGroup == ALL_GROUP) "Other" else state.selectedGroup
        loadJob?.cancel()
        entries.update { it + entry.copy(group = group) }
        setLoadStatus(DemoLoadStatus.Content)
        val fromImportLink = savedState.remove<Boolean>(IMPORT_LINK_KEY) == true
        savedState.remove<String>(DRAFT_KEY)
        val message = SnackbarMessage(nextMessageId++, R.string.entry_added)
        _uiState.update {
            withScreenState(it.copy(addEntry = null, messages = it.messages + message))
        }
        if (fromImportLink) savedState[DETAIL_REQUEST_KEY] = entry.uuid.toString()
    }

    private fun showMessage(@StringRes text: Int) {
        val message = SnackbarMessage(nextMessageId++, text)
        _uiState.update { it.copy(messages = it.messages + message) }
    }

    private fun messageShown(id: Long) {
        _uiState.update { state ->
            if (state.messages.firstOrNull()?.id == id) {
                state.copy(messages = state.messages.drop(1))
            } else {
                state
            }
        }
    }
}
