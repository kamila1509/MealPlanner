package com.kam666.mealplanner.data.repository

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.kam666.mealplanner.domain.repository.CloudBackupRepository
import com.kam666.mealplanner.domain.repository.CloudSnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * Stores one document per user at users/{uid}. firestore.rules only lets a
 * signed-in user read and write their own document.
 */
class FirestoreCloudBackupRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : CloudBackupRepository {

    private fun doc(uid: String) = firestore.collection(USERS).document(uid)

    override suspend fun download(uid: String): CloudSnapshot? =
        doc(uid).get(Source.SERVER).await().toSnapshot()

    override suspend fun upload(uid: String, snapshot: CloudSnapshot) {
        doc(uid).set(
            mapOf(
                FIELD_DATA to snapshot.json,
                FIELD_UPDATED_AT to snapshot.updatedAtMillis,
                FIELD_DEVICE_ID to snapshot.deviceId,
                FIELD_SCHEMA to SCHEMA_VERSION
            )
        ).await()
    }

    override fun observe(uid: String): Flow<CloudSnapshot?> = callbackFlow {
        val registration = doc(uid).addSnapshotListener { value, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            // Skip local, not-yet-committed writes: those are our own uploads.
            if (value != null && !value.metadata.hasPendingWrites()) {
                trySend(value.toSnapshot())
            }
        }
        awaitClose { registration.remove() }
    }

    private fun DocumentSnapshot.toSnapshot(): CloudSnapshot? {
        if (!exists()) return null
        val json = getString(FIELD_DATA) ?: return null
        return CloudSnapshot(
            json = json,
            updatedAtMillis = getLong(FIELD_UPDATED_AT) ?: 0L,
            deviceId = getString(FIELD_DEVICE_ID).orEmpty()
        )
    }

    private companion object {
        const val USERS = "users"
        const val FIELD_DATA = "data"
        const val FIELD_UPDATED_AT = "updatedAt"
        const val FIELD_DEVICE_ID = "deviceId"
        const val FIELD_SCHEMA = "schemaVersion"
        const val SCHEMA_VERSION = 2L
    }
}
