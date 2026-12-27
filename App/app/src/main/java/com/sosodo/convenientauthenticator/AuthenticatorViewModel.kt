package com.sosodo.convenientauthenticator

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

internal val Context.settings by preferencesDataStore("settings")
private val GROUP_KEY = stringPreferencesKey("authenticator.group")
private const val DRAFT_KEY = "authenticator.draft"
private const val QUERY_KEY = "authenticator.query"
private const val DETAIL_REQUEST_KEY = "authenticator.detailRequest"
private const val IMPORT_LINK_KEY = "authenticator.importLink"
private const val EDIT_DRAFT_KEY = "authenticator.editDraft"

class AuthenticatorViewModel(
    application: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(application) {
    private val settings = application.settings
    private val dao = AuthenticatorDatabase.open(application).entries()
    private val repository = AuthenticatorRepository(LocalDataSource(dao))
    private val manager = WorkManager.getInstance(application)
    private val work = manager.getWorkInfosForUniqueWorkFlow(SYNC_NAME)
        .map { jobs -> jobs.firstOrNull { !it.state.isFinished }?.state }
        .distinctUntilChanged()
    private val accounts =
        repository.entries.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    init {
        viewModelScope.launch {
            dao.syncState().drop(1).collect { sync ->
                if (sync?.status == "done") repository.onFullSync()
            }
        }
    }

    private val clock = MutableStateFlow(System.currentTimeMillis() / 1000)

    internal suspend fun runClock(detailId: () -> String?) = coroutineScope {
        var request: Job? = null
        while (isActive) {
            val now = System.currentTimeMillis() / 1000
            clock.value = now
            if (request?.isActive != true) {
                val screen = uiState.value.screenState as? AuthenticatorScreenState.Content
                val ids =
                    screen?.entries.orEmpty().filter { it.remote }.map { it.id }.toMutableSet()
                detailId()?.let { ids.add(it) }
                val visible = accounts.value.filter { it.uuid.toString() in ids }
                if (visible.any { it.remoteCode != null && it.expiresAt <= now }) {
                    request = launch { repository.refreshRemote(visible, now) }
                }
            }
            delay((1000 - System.currentTimeMillis() % 1000).milliseconds)
        }
    }

    private val query = savedState.getStateFlow(QUERY_KEY, "")
    private val group = settings.data.map { it[GROUP_KEY] ?: ALL_GROUP }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ALL_GROUP)

    private fun selectGroup(value: String) {
        viewModelScope.launch { settings.edit { it[GROUP_KEY] = value } }
    }

    private val retry = MutableStateFlow(0)
    private var nextMessageId = 0L

    private val formState = MutableStateFlow(
        AuthenticatorUiState(
            addEntry = savedState.get<String>(DRAFT_KEY)?.let { AddEntryUiState(link = it) },
            editDraft = savedState.get<ArrayList<String>>(EDIT_DRAFT_KEY)?.let {
                val (id, issuer, username, group) = it
                EntryEditDraft(id, issuer, username, group)
            },
        )
    )

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private val results = combine(
        query.map { it.trim() }.debounce(0.3.seconds).distinctUntilChanged(),
        group,
        retry,
    ) { text, selectedGroup, _ -> text to selectedGroup }
        .flatMapLatest { (text, selectedGroup) ->
            repository.search(text, selectedGroup)
                .combine(clock) { result, now -> result.toScreenState(now) }
                .onStart { emit(AuthenticatorScreenState.Loading) }
                .catch { emit(AuthenticatorScreenState.Error(NetworkError.Unknown)) }
        }

    private val formWithSync = combine(formState, settings.data, dao.syncState(), work) {
        form, preferences, sync, job ->
        val message = when {
            job == WorkInfo.State.RUNNING -> R.string.sync_running
            job != null && sync?.status == "retry" -> R.string.sync_retry
            job != null -> R.string.sync_waiting
            sync?.status == "failed" -> R.string.sync_failed
            else -> null
        }
        form.copy(
            notifyChanges = preferences[NOTIFY_CHANGES] ?: false,
            syncing = job != null, syncMessage = message, syncedPages = sync?.pages ?: 0,
        )
    }

    val uiState = combine(formWithSync, query, group, results.onStart {
        emit(AuthenticatorScreenState.Loading)
    }) { state, text, selectedGroup, screen ->
        state.copy(searchQuery = text, selectedGroup = selectedGroup, screenState = screen)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5.seconds),
        formState.value.copy(searchQuery = query.value, selectedGroup = group.value),
    )

    internal val detailRequest = savedState.getStateFlow<String?>(DETAIL_REQUEST_KEY, null)

    private fun AuthenticatorRepository.SearchResult.toScreenState(now: Long): AuthenticatorScreenState =
        when {
            matches.isNotEmpty() -> AuthenticatorScreenState.Content(
                matches.map { it.toUiState(now) }, loading, hasMore,
                error?.let { AuthenticatorScreenState.Error(it, blocked, firstPage) },
                stale = matches.any {
                    it.remoteCode != null &&
                            (error != null || now - it.lastSync >= CACHE_TTL.inWholeSeconds)
                },
            )

            loading -> AuthenticatorScreenState.Loading
            error == NetworkError.Offline -> AuthenticatorScreenState.Offline
            error != null -> AuthenticatorScreenState.Error(error, blocked, firstPage)
            noAccounts -> AuthenticatorScreenState.Empty
            else -> AuthenticatorScreenState.EmptySearch
        }

    fun onAction(action: AuthenticatorAction) {
        when (action) {
            AuthenticatorAction.LoadMore -> repository.loadMore()
            is AuthenticatorAction.SignIn -> {
                repository.signIn(action.token)
                retry.update { it + 1 }
            }

            AuthenticatorAction.Retry -> retry.update { it + 1 }
            is AuthenticatorAction.QueryChanged -> savedState[QUERY_KEY] = action.query
            is AuthenticatorAction.GroupSelected -> selectGroup(action.group)
            AuthenticatorAction.AddEntryClicked -> openAddEntry()
            is AuthenticatorAction.LinkChanged -> changeLink(action.link)
            AuthenticatorAction.AddEntryDismissed -> closeAddEntry()
            AuthenticatorAction.AddEntrySubmitted -> viewModelScope.launch { addEntry() }
            AuthenticatorAction.Sync -> manager.syncEntries()
            AuthenticatorAction.CancelSync -> viewModelScope.launch {
                manager.cancelUniqueWork(SYNC_NAME).await()
                dao.lastSync()?.let { dao.setSync(it.copy(status = "cancelled")) }
            }
            is AuthenticatorAction.NotifyChanges -> viewModelScope.launch {
                settings.edit { it[NOTIFY_CHANGES] = action.enabled }
            }
            AuthenticatorAction.PermissionDeny -> retry.update { it + 1 }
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
            AuthenticatorAction.EditSaved -> viewModelScope.launch { saveEdit() }
        }
    }

    internal fun entry(id: String): EntryUiState? =
        accounts.value.firstOrNull { it.uuid.toString() == id }?.toUiState()

    internal fun observeEntry(id: String) = accounts.combine(clock) { list, now ->
        list.firstOrNull { it.uuid.toString() == id }?.toUiState(now)
    }.distinctUntilChanged()

    private fun openEntryLink(id: String) {
        closeAddEntry()
        entry(id)?.let { account ->
            savedState[QUERY_KEY] = ""
            if (group.value != account.group) selectGroup(ALL_GROUP)
        }
        savedState[DETAIL_REQUEST_KEY] = id
    }

    private fun updateEditDraft(draft: EntryEditDraft) {
        savedState[EDIT_DRAFT_KEY] =
            arrayListOf(draft.id, draft.issuer, draft.username, draft.group)
        formState.update { it.copy(editDraft = draft) }
    }

    private fun clearEditDraft() {
        savedState.remove<ArrayList<String>>(EDIT_DRAFT_KEY)
        formState.update { it.copy(editDraft = null) }
    }

    private suspend fun saveEdit() {
        val draft = formState.value.editDraft ?: return
        if (!draft.canSave) return

        val account = accounts.value.firstOrNull { it.uuid.toString() == draft.id } ?: return
        if (account.remoteCode != null) return
        repository.save(
            account.copy(
                issuer = draft.issuer.trim(),
                username = draft.username.trim(),
                group = draft.group,
            )
        )
        clearEditDraft()
    }

    private fun openAddEntry(importLink: String? = null) {
        if (importLink == null && formState.value.addEntry != null) return
        val link = importLink.orEmpty()
        savedState[DRAFT_KEY] = link
        savedState[IMPORT_LINK_KEY] = importLink != null
        formState.update { it.copy(addEntry = AddEntryUiState(link = link)) }
    }

    private fun changeLink(link: String) {
        if (formState.value.addEntry == null) return
        savedState[DRAFT_KEY] = link
        formState.update { it.copy(addEntry = AddEntryUiState(link = link)) }
    }

    private fun closeAddEntry() {
        savedState.remove<String>(DRAFT_KEY)
        savedState.remove<Boolean>(IMPORT_LINK_KEY)
        formState.update { it.copy(addEntry = null) }
    }

    private suspend fun addEntry() {
        val state = formState.value
        val draft = state.addEntry ?: return
        val link = draft.link.trim()
        if (link.isEmpty()) return
        val entry = try {
            parseOtpAuthLink(link)
        } catch (_: IllegalArgumentException) {
            null
        }
        if (entry == null) {
            formState.update { it.copy(addEntry = draft.copy(error = R.string.invalid_authenticator_link)) }
            return
        }

        val selectedGroup = group.value
        repository.save(entry.copy(group = if (selectedGroup == ALL_GROUP) "Other" else selectedGroup))
        savedState[QUERY_KEY] = ""
        val fromImportLink = savedState.remove<Boolean>(IMPORT_LINK_KEY) == true
        savedState.remove<String>(DRAFT_KEY)
        val message = SnackbarMessage(nextMessageId++, R.string.entry_added)
        formState.update {
            it.copy(addEntry = null, messages = it.messages + message)
        }
        if (fromImportLink) savedState[DETAIL_REQUEST_KEY] = entry.uuid.toString()
    }

    private fun showMessage(@StringRes text: Int) {
        val message = SnackbarMessage(nextMessageId++, text)
        formState.update { it.copy(messages = it.messages + message) }
    }

    private fun messageShown(id: Long) {
        formState.update { state ->
            if (state.messages.firstOrNull()?.id == id) {
                state.copy(messages = state.messages.drop(1))
            } else {
                state
            }
        }
    }
}
