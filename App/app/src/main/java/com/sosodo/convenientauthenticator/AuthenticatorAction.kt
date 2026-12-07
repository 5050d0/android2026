package com.sosodo.convenientauthenticator

sealed interface AuthenticatorAction {
    data object Retry : AuthenticatorAction
    data class GroupSelected(val group: String) : AuthenticatorAction
    data object AddEntryClicked : AuthenticatorAction
    data class LinkChanged(val link: String) : AuthenticatorAction
    data object AddEntryDismissed : AuthenticatorAction
    data object AddEntrySubmitted : AuthenticatorAction
    data object MenuClicked : AuthenticatorAction
    data object PermissonOpenSettings : AuthenticatorAction
    data object PermissionDeny : AuthenticatorAction
    data class MessageShown(val id: Long) : AuthenticatorAction
}
