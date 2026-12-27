package com.sosodo.convenientauthenticator.domain

import java.util.UUID

internal const val ALL_GROUP = "All"

enum class HashAlgorithm(val title: String) {
    SHA1("SHA1"),
    SHA256("SHA256"),
    SHA512("SHA512")
}

data class Entry(
    val secret: String = "SECRET",
    val issuer: String,
    val username: String,
    val period: Int = 30,
    val hashAlgorithm: HashAlgorithm = HashAlgorithm.SHA1,
    val digits: Int = 6,
    val group: String = "",
    val uuid: UUID = UUID.randomUUID(),
    val remoteCode: String? = null,
    val expiresAt: Long = 0,
    val lastSync: Long = 0,
) {
    override fun toString(): String = "Entry(uuid=$uuid)"
}
