package com.sosodo.convenientauthenticator.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sync_state")
internal data class SyncState(
    @PrimaryKey val id: Int = 1,
    val status: String = "idle",
    val pages: Int = 0,
    val snapshot: String? = null,
)
