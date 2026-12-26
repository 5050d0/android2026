package com.sosodo.convenientauthenticator

import java.net.URI
import java.net.URISyntaxException
import java.util.UUID

internal fun entryIdFromLink(link: String): String? {
    val uri = try {
        URI(link)
    } catch (_: URISyntaxException) {
        return null
    }

    if (uri.scheme != "convenientauthenticator" || uri.rawAuthority != "entry" ||
        uri.rawQuery != null || uri.rawFragment != null
    ) return null

    val id = uri.rawPath?.removePrefix("/") ?: return null
    val uuid = try {
        UUID.fromString(id).toString()
    } catch (_: IllegalArgumentException) {
        return null
    }
    return uuid.takeIf { it.equals(id, ignoreCase = true) }
}
