package com.sosodo.convenientauthenticator

import androidx.annotation.StringRes

data class AddEntryUiState(
    val link: String = "",
    @get:StringRes val error: Int? = null,
)
