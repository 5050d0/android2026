package com.sosodo.convenientauthenticator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
internal fun AuthenticatorScreenContainer(viewModel: AuthenticatorViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val detailRequest by viewModel.detailRequest.collectAsStateWithLifecycle()
    val backStack = rememberNavBackStack(AuthenticatorDestination.List)
    val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>(
        backNavigationBehavior = BackNavigationBehavior.PopLatest,
    )
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(lifecycle, viewModel) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.runClock { (backStack.lastOrNull() as? AuthenticatorDestination.Detail)?.id }
        }
    }

    fun navigateBack() {
        if (backStack.size <= 1) return
        viewModel.onAction(AuthenticatorAction.EditDismissed)
        backStack.removeLastOrNull()
    }

    fun showDetail(id: String) {
        val detail = AuthenticatorDestination.Detail(id)
        if (backStack.lastOrNull() == detail) return
        while (backStack.size > 1) navigateBack()
        backStack.add(detail)
    }

    fun snackbarFor(destination: NavKey): @Composable () -> Unit = {
        if (backStack.lastOrNull() == destination) SnackbarHost(snackbarHostState)
    }

    LaunchedEffect(detailRequest) {
        detailRequest?.let { id ->
            showDetail(id)
            viewModel.onAction(AuthenticatorAction.DetailLinkHandled(id))
        }
    }

    val message = state.messages.firstOrNull()
    if (message != null) {
        val text = stringResource(message.text)
        LaunchedEffect(lifecycle, message.id, text) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                snackbarHostState.showSnackbar(text)
                viewModel.onAction(AuthenticatorAction.MessageShown(message.id))
            }
        }
    }

    NavDisplay(
        backStack = backStack,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        onBack = ::navigateBack,
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
        sceneStrategies = listOf(listDetailStrategy),
        entryProvider = entryProvider {
            entry<AuthenticatorDestination.List>(
                metadata = ListDetailSceneStrategy.listPane {
                    EntryDetailPlaceholder()
                },
            ) {
                AuthenticatorScreen(
                    state = state,
                    onAction = viewModel::onAction,
                    snackbarHost = snackbarFor(AuthenticatorDestination.List),
                    selectedEntryId = (backStack.lastOrNull() as? AuthenticatorDestination.Detail)?.id,
                    onEntrySelected = ::showDetail,
                )
            }
            entry<AuthenticatorDestination.Detail>(
                metadata = ListDetailSceneStrategy.detailPane(),
            ) { destination ->
                val accountFlow = remember(viewModel, destination.id) {
                    viewModel.observeEntry(destination.id)
                }
                val account by accountFlow.collectAsStateWithLifecycle(
                    initialValue = viewModel.entry(destination.id),
                )
                EntryDetailScreen(
                    entry = account,
                    draft = state.editDraft?.takeIf { it.id == destination.id },
                    onBack = ::navigateBack,
                    onChange = {
                        if (backStack.lastOrNull() == destination) {
                            viewModel.onAction(AuthenticatorAction.EditChanged(it))
                        }
                    },
                    onSave = {
                        if (backStack.lastOrNull() == destination) {
                            viewModel.onAction(AuthenticatorAction.EditSaved)
                        }
                    },
                    snackbarHost = snackbarFor(destination),
                )
            }
        },
    )

    state.addEntry?.let { draft ->
        AddEntryDialog(
            state = draft,
            onLinkChange = { viewModel.onAction(AuthenticatorAction.LinkChanged(it)) },
            onDismiss = { viewModel.onAction(AuthenticatorAction.AddEntryDismissed) },
            onAdd = { viewModel.onAction(AuthenticatorAction.AddEntrySubmitted) },
        )
    }
}
