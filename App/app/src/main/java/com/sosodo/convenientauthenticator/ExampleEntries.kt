package com.sosodo.convenientauthenticator

internal fun createExampleEntries() = listOf(
    Entry(issuer = "Google", username = "example@gmail.com", group = "Personal"),
    Entry(issuer = "Yandex", username = "example2@ya.ru", group = "Other"),
    Entry(issuer = "Github", username = "example@gmail.com", group = "Work"),
    Entry(issuer = "Google", username = "example@gmail.com", group = "Personal"),
)
