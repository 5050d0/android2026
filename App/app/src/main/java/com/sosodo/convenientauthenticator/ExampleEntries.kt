package com.sosodo.convenientauthenticator

import java.util.UUID

var exampleIds = List(4) {
    UUID.fromString("00000000-0000-4000-8000-${(it).toString().padStart(12, '0')}")
}

internal val exampleGroups = mapOf(
    exampleIds[0] to "Personal",
    exampleIds[1] to "Other",
    exampleIds[2] to "Work",
    exampleIds[3] to "Personal",
)

internal fun createExampleEntries() = listOf(
    Entry(uuid = exampleIds[0], issuer = "Google", username = "example@gmail.com"),
    Entry(uuid = exampleIds[1], issuer = "Yandex", username = "example2@ya.ru"),
    Entry(uuid = exampleIds[2], issuer = "Github", username = "example@gmail.com"),
    Entry(uuid = exampleIds[3], issuer = "Google", username = "example@gmail.com"),
)
