package com.sosodo.convenientauthenticator

import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.seconds

internal class GroupDataSource {
    private val assignments = MutableStateFlow(exampleGroups)
    val groups = assignments.asStateFlow()

    suspend fun load() = groups.also { delay(0.2.seconds) }

    fun assign(id: UUID, group: String) = assignments.update { it + (id to group) }
}
