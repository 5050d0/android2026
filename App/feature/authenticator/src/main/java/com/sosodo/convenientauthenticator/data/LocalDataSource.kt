package com.sosodo.convenientauthenticator.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.sosodo.convenientauthenticator.domain.Entry
import com.sosodo.convenientauthenticator.domain.HashAlgorithm
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal fun Entry.remoteRow(now: Long) = EntryEntity(
    uuid.toString(), issuer, username, group, period, digits, hashAlgorithm.name, null, true, now,
)

internal interface EntryStore {
    val entries: Flow<List<Entry>>
    suspend fun save(entries: List<Entry>)
}

internal class LocalDataSource @Inject constructor(private val dao: EntryDao) : EntryStore {
    override val entries = dao.observe().map { rows ->
        rows.map { (row, group) ->
            Entry(
                uuid = UUID.fromString(row.id), issuer = row.issuer, username = row.username,
                group = group.name, period = row.period, digits = row.digits,
                hashAlgorithm = HashAlgorithm.valueOf(row.algorithm),
                secret = row.encryptedSecret?.let { decrypt(it, row.id) }.orEmpty(),
                remoteCode = if (row.remote) "" else null, lastSync = row.lastSync,
            )
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun save(entries: List<Entry>) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis() / 1000
        val rows = entries.map { entry ->
            if (entry.remoteCode != null) {
                entry.remoteRow(now)
            } else {
                val id = entry.uuid.toString()
                EntryEntity(
                    id, entry.issuer, entry.username, entry.group, entry.period, entry.digits,
                    entry.hashAlgorithm.name, encrypt(entry.secret, id), false, 0,
                )
            }
        }
        dao.save(rows)
    }

    private val key by lazy {
        val alias = "authenticator.entries"
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        store.getKey(alias, null) as? SecretKey ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
            generateKey()
        }
    }

    private fun encrypt(secret: String, id: String) = Cipher.getInstance("AES/GCM/NoPadding").run {
        init(Cipher.ENCRYPT_MODE, key)
        updateAAD(id.toByteArray())
        iv + doFinal(secret.toByteArray())
    }

    private fun decrypt(data: ByteArray, id: String) = Cipher.getInstance("AES/GCM/NoPadding").run {
        init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, data, 0, 12))
        updateAAD(id.toByteArray())
        doFinal(data, 12, data.size - 12).decodeToString()
    }
}
