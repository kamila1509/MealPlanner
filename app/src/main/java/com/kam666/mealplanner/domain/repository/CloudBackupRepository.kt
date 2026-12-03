package com.kam666.mealplanner.domain.repository

import kotlinx.coroutines.flow.Flow

/** A user's data snapshot as stored in the cloud. */
data class CloudSnapshot(
    val json: String,
    val updatedAtMillis: Long,
    val deviceId: String
)

interface CloudBackupRepository {
    /** Latest snapshot from the server, or null if the user has none yet. */
    suspend fun download(uid: String): CloudSnapshot?

    suspend fun upload(uid: String, snapshot: CloudSnapshot)

    /** Emits whenever the user's snapshot changes on the server. */
    fun observe(uid: String): Flow<CloudSnapshot?>
}
