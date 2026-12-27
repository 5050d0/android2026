package com.sosodo.convenientauthenticator.ui

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

internal sealed interface AuthenticatorDestination : NavKey {
    @Serializable
    data object List : AuthenticatorDestination

    @Serializable
    data class Detail(val id: String) : AuthenticatorDestination
}
