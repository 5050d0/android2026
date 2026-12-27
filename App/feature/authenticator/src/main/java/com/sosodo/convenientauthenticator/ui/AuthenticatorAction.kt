package com.sosodo.convenientauthenticator.ui

sealed interface AuthenticatorAction {
    data object Retry : AuthenticatorAction
    data object LoadMore : AuthenticatorAction
    data class SignIn(val token: String) : AuthenticatorAction
    data class QueryChanged(val query: String) : AuthenticatorAction
    data class GroupSelected(val group: String) : AuthenticatorAction
    data object AddEntryClicked : AuthenticatorAction
    data class LinkChanged(val link: String) : AuthenticatorAction
    data object AddEntryDismissed : AuthenticatorAction
    data object AddEntrySubmitted : AuthenticatorAction
    data object Sync : AuthenticatorAction
    data object CancelSync : AuthenticatorAction
    data class NotifyChanges(val enabled: Boolean) : AuthenticatorAction
    data object PermissonOpenSettings : AuthenticatorAction
    data object PermissionDeny : AuthenticatorAction
    data class MessageShown(val id: Long) : AuthenticatorAction
    data class OpenEntryLink(val id: String) : AuthenticatorAction
    data class ImportLinkReceived(val link: String) : AuthenticatorAction
    data object InvalidEntryLink : AuthenticatorAction
    data class DetailLinkHandled(val id: String) : AuthenticatorAction
    data class EditChanged(val draft: EntryEditDraft) : AuthenticatorAction
    data object EditDismissed : AuthenticatorAction
    data object EditSaved : AuthenticatorAction
}
