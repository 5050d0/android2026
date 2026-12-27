package com.sosodo.convenientauthenticator.ui

import android.Manifest
import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sosodo.convenientauthenticator.domain.ALL_GROUP
import com.sosodo.convenientauthenticator.domain.NetworkError
import com.sosodo.convenientauthenticator.domain.createExampleEntries
import com.sosodo.convenientauthenticator.feature.R
import com.sosodo.convenientauthenticator.ui.theme.ConvenientAuthenticatorTheme

private val AccountGroups = listOf(ALL_GROUP) + ENTRY_GROUPS

@Composable
fun AuthenticatorScreen(
    state: AuthenticatorUiState,
    onAction: (AuthenticatorAction) -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    selectedEntryId: String? = null,
    onEntrySelected: (String) -> Unit = {},
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = snackbarHost,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                        )
                    ),
            ) {
                AuthenticatorAppBar(
                    onAdd = { onAction(AuthenticatorAction.AddEntryClicked) },
                    state = state,
                    onAction = onAction,
                )
                state.syncMessage?.let { message ->
                    Text(
                        stringResource(message, state.syncedPages),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (state.syncing) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = { onAction(AuthenticatorAction.QueryChanged(it)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp),
                    singleLine = true,
                    label = { Text(stringResource(R.string.search_entries)) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onAction(AuthenticatorAction.QueryChanged("")) }) {
                                Icon(Icons.Default.Close, stringResource(R.string.clear_search))
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            GroupSelector(
                selectedGroup = state.selectedGroup,
                onGroupSelected = { onAction(AuthenticatorAction.GroupSelected(it)) },
            )
        }
    ) { insets ->
        val statusModifier = Modifier
            .fillMaxSize()
            .padding(insets)
            .consumeWindowInsets(insets)
            .padding(24.dp)

        when (val screenState = state.screenState) {
            AuthenticatorScreenState.Loading -> AuthenticatorStatusContent(statusModifier) {
                CircularProgressIndicator()
                Text(
                    text = stringResource(R.string.loading_entries),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }

            AuthenticatorScreenState.Empty -> AuthenticatorStatusContent(statusModifier) {
                Text(
                    text = stringResource(R.string.no_entries),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                OutlinedButton(onClick = { onAction(AuthenticatorAction.Retry) }) {
                    Text(stringResource(R.string.refresh))
                }
            }

            AuthenticatorScreenState.EmptySearch -> AuthenticatorStatusContent(statusModifier) {
                Text(
                    text = stringResource(R.string.empty_search),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
            }

            AuthenticatorScreenState.Offline -> AuthenticatorStatusContent(statusModifier) {
                NetworkFailure(AuthenticatorScreenState.Error(NetworkError.Offline), onAction)
            }

            is AuthenticatorScreenState.Error -> AuthenticatorStatusContent(statusModifier) {
                NetworkFailure(screenState, onAction)
            }

            AuthenticatorScreenState.PermissionRequested -> AuthenticatorStatusContent(
                statusModifier
            ) {
                Text(
                    text = stringResource(R.string.give_us_permissions),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.give_us_permissions_text),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = { onAction(AuthenticatorAction.PermissonOpenSettings) }) {
                    Text(stringResource(R.string.give_us_permissions_button))
                }
                Button(onClick = { onAction(AuthenticatorAction.PermissionDeny) }) {
                    Text(stringResource(R.string.give_us_permissions_button_deny))
                }
            }

            is AuthenticatorScreenState.Content -> {
                AuthenticatorEntryList(
                    screenState, insets, selectedEntryId, onEntrySelected, onAction,
                )
            }
        }
    }
}

@Composable
private fun AuthenticatorEntryList(
    content: AuthenticatorScreenState.Content,
    insets: PaddingValues,
    selectedEntryId: String?,
    onEntrySelected: (String) -> Unit,
    onAction: (AuthenticatorAction) -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val frameTime = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { frameTime.longValue = System.currentTimeMillis() }
        }
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = insets.calculateStartPadding(direction),
                top = insets.calculateTopPadding(),
                end = insets.calculateEndPadding(direction),
            )
            .consumeWindowInsets(insets),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            bottom = insets.calculateBottomPadding() + 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (content.stale) {
            item { Text(stringResource(R.string.stale_entries), color = MaterialTheme.colorScheme.error) }
        }
        if (content.failure?.firstPage == true) {
            item { NetworkFailure(content.failure, onAction, content.stale) }
        }
        items(content.entries, key = { it.id }) { entry ->
            val selected = entry.id == selectedEntryId
            TotpBlock(
                entry = entry,
                nowMillis = { frameTime.longValue },
                modifier = Modifier.selectable(
                    selected = selected,
                    role = Role.Button,
                    onClick = { onEntrySelected(entry.id) },
                ),
                selected = selected,
            )
        }
        item {
            when {
                content.loading -> CircularProgressIndicator()
                content.failure?.firstPage == false -> NetworkFailure(content.failure, onAction)
                content.hasMore -> OutlinedButton(onClick = { onAction(AuthenticatorAction.LoadMore) }) {
                    Text(stringResource(R.string.more_entries))
                }
            }
        }
    }
}

@Composable
private fun NetworkFailure(
    failure: AuthenticatorScreenState.Error,
    onAction: (AuthenticatorAction) -> Unit,
    hasCache: Boolean = false,
) {
    val message = when (failure.reason) {
        NetworkError.Unauthorized -> R.string.auth_required
        NetworkError.Missing -> R.string.entry_not_found
        NetworkError.Conflict -> R.string.remote_conflict
        NetworkError.RateLimited -> R.string.rate_limited
        NetworkError.Server -> R.string.server_error
        NetworkError.Timeout -> R.string.network_timeout
        NetworkError.InvalidData -> R.string.invalid_data
        NetworkError.Offline -> R.string.network_offline
        NetworkError.Unknown -> R.string.load_entries_error
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(message),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        if (failure.reason == NetworkError.Offline && failure.firstPage && !hasCache) {
            Text(
                text = stringResource(R.string.network_offline_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
        when (failure.reason) {
            NetworkError.Unauthorized -> {
                var token by remember { mutableStateOf("") }
                OutlinedTextField(
                    value = token, onValueChange = { token = it },
                    label = { Text(stringResource(R.string.access_token)) },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                )
                Button(
                    enabled = token.matches(Regex("[!-~]+")),
                    onClick = { onAction(AuthenticatorAction.SignIn(token)) },
                ) { Text(stringResource(R.string.sign_in)) }
            }

            NetworkError.Conflict -> Button(onClick = { onAction(AuthenticatorAction.Retry) }) {
                Text(stringResource(R.string.refresh))
            }

            else -> Button(
                enabled = !failure.blocked,
                onClick = { onAction(if (failure.firstPage) AuthenticatorAction.Retry else AuthenticatorAction.LoadMore) },
            ) { Text(stringResource(R.string.retry)) }
        }
    }
}

@Composable
private fun AuthenticatorAppBar(
    onAdd: () -> Unit,
    state: AuthenticatorUiState,
    onAction: (AuthenticatorAction) -> Unit,
) {
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        onAction(AuthenticatorAction.NotifyChanges(it))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        IconButton(onClick = onAdd, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.add_entry),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IconToggleButton(
            checked = state.notifyChanges,
            onCheckedChange = { enabled ->
                if (enabled && Build.VERSION.SDK_INT >= 33) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else onAction(AuthenticatorAction.NotifyChanges(enabled))
            },
        ) {
            Icon(
                if (state.notifyChanges) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                contentDescription = stringResource(R.string.notify_changes),
                tint = if (state.notifyChanges) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IconButton(onClick = {
            onAction(if (state.syncing) AuthenticatorAction.CancelSync else AuthenticatorAction.Sync)
        }) {
            Icon(
                imageVector = if (state.syncing) Icons.Default.Close else Icons.Default.Refresh,
                contentDescription = stringResource(if (state.syncing) R.string.cancel_sync else R.string.refresh),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GroupSelector(
    selectedGroup: String,
    onGroupSelected: (String) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(4.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AccountGroups.forEach { group ->
                val selected = group == selectedGroup
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer
                        )
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onGroupSelected(group) },
                        )
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = group,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatorStatusContent(
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        content = content,
    )
}

private val PreviewEntries = createExampleEntries()

@Preview(name = "Authenticator - Light", showBackground = true)
@Preview(
    name = "Authenticator - 150% text",
    showBackground = true,
    widthDp = 360,
    fontScale = 1.5f,
)
@Preview(
    name = "Authenticator - Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun AuthenticatorScreenPreview() {
    ConvenientAuthenticatorTheme(dynamicColor = false) {
        AuthenticatorScreen(
            AuthenticatorUiState(
                screenState = AuthenticatorScreenState.Content(PreviewEntries.toUiEntries(ALL_GROUP)),
            )
        )
    }
}

@Preview(name = "Authenticator - Work", showBackground = true)
@Composable
fun AuthenticatorWorkPreview() {
    ConvenientAuthenticatorTheme(dynamicColor = false) {
        AuthenticatorScreen(
            AuthenticatorUiState(
                screenState = AuthenticatorScreenState.Content(PreviewEntries.toUiEntries("Work")),
                selectedGroup = "Work",
            )
        )
    }
}

@Preview(name = "Authenticator - Loading", showBackground = true)
@Composable
fun AuthenticatorLoadingPreview() {
    ConvenientAuthenticatorTheme(dynamicColor = false) {
        AuthenticatorScreen(AuthenticatorUiState())
    }
}

@Preview(name = "Authenticator - Empty", showBackground = true)
@Composable
fun AuthenticatorEmptyPreview() {
    ConvenientAuthenticatorTheme(dynamicColor = false) {
        AuthenticatorScreen(AuthenticatorUiState(screenState = AuthenticatorScreenState.Empty))
    }
}

@Preview(name = "Authenticator - Error", showBackground = true)
@Composable
fun AuthenticatorErrorPreview() {
    ConvenientAuthenticatorTheme(dynamicColor = false) {
        AuthenticatorScreen(
            AuthenticatorUiState(
                screenState = AuthenticatorScreenState.Error(
                    NetworkError.Server
                )
            )
        )
    }
}

@Preview(name = "Authenticator - Permission request", showBackground = true)
@Composable
fun AuthenticatorPermissionRequestPreview() {
    ConvenientAuthenticatorTheme(dynamicColor = false) {
        AuthenticatorScreen(AuthenticatorUiState(screenState = AuthenticatorScreenState.PermissionRequested))
    }
}
