package com.sosodo.convenientauthenticator

import java.util.UUID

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
    val localCode: String = "",
) {
    override fun toString(): String = "Entry(uuid=$uuid)"
}
