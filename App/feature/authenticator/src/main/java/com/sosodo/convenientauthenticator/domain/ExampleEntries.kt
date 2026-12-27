package com.sosodo.convenientauthenticator.domain

import java.util.UUID

internal fun createExampleEntries() = listOf(
    example(0, "Google", "example@gmail.com", "Personal"),
    example(1, "Yandex", "example2@ya.ru", "Other"),
    example(2, "Github", "example@gmail.com", "Work"),
    example(3, "Google", "example@gmail.com", "Personal"),
)

private fun example(index: Int, issuer: String, username: String, group: String) = Entry(
    uuid = UUID.fromString("00000000-0000-4000-8000-${index.toString().padStart(12, '0')}"),
    issuer = issuer, username = username, group = group,
)
