package com.sosodo.convenientauthenticator

import java.util.UUID

internal fun createExampleEntries() = listOf(
    exampleEntry(1, "Google", "example@gmail.com", "Personal"),
    exampleEntry(2, "Yandex", "example2@ya.ru", "Other"),
    exampleEntry(3, "Github", "example@gmail.com", "Work"),
    exampleEntry(4, "Google", "example@gmail.com", "Personal"),
)

private fun exampleEntry(number: Int, issuer: String, username: String, group: String) = Entry(
    issuer = issuer,
    username = username,
    group = group,
    uuid = UUID.fromString("00000000-0000-4000-8000-${number.toString().padStart(12, '0')}"),
)
