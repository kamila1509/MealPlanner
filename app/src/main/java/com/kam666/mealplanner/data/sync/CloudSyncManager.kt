package com.kam666.mealplanner.data.sync

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.kam666.mealplanner.data.local.MealPlannerDatabase
import com.kam666.mealplanner.domain.repository.CloudBackupRepository
import com.kam666.mealplanner.domain.repository.CloudSnapshot
import com.kam666.mealplanner.domain.usecase.backup.BackupData
import com.kam666.mealplanner.domain.usecase.backup.ExportBackupUseCase
import com.kam666.mealplanner.domain.usecase.backup.ImportBackupUseCase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps the local Room database and the user's Firestore snapshot in step.
 *
 * Room stays the source of truth for the UI. While a user is signed in:
 *  1. On start, reconcile: take the cloud copy if it is newer than this
 *     device's last sync (or this device has never synced this user),
 *     otherwise upload the local data.
 *  2. Every local change is uploaded a few seconds later (debounced).
 *  3. Changes uploaded by another device are applied as they arrive.
 * Conflicts resolve as last write wins, which suits one person on a few devices.
 */
@Singleton
class CloudSyncManager @Inject constructor(
    @ApplicationContext context: Context,
    private val firebaseAuth: FirebaseAuth?,
    private val database: MealPlannerDatabase,
    // Lazy so Firestore is only created once a user is signed in.
    private val cloudLazy: dagger.Lazy<CloudBackupRepository>,
    private val exportBackup: ExportBackupUseCase,
    private val importBackup: ImportBackupUseCase
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val cloud: CloudBackupRepository get() = cloudLazy.get()

    private val deviceId: String =
        prefs.getString(KEY_DEVICE_ID, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_DEVICE_ID, it).apply()
        }

    private var started = false

    fun start() {
        if (started || firebaseAuth == null) return
        started = true
        scope.launch {
            signedInUid(firebaseAuth).distinctUntilChanged().collectLatest { uid ->
                if (uid != null) {
                    runCatching { syncWhileSignedIn(uid) }
                        .onFailure { Log.w(TAG, "Cloud sync stopped for this session", it) }
                }
            }
        }
    }

    @OptIn(FlowPreview::class)
    private suspend fun syncWhileSignedIn(uid: String) = coroutineScope {
        reconcile(uid)

        launch {
            database.invalidationTracker
                .createFlow(*TABLES, emitInitialState = false)
                .debounce(UPLOAD_DEBOUNCE_MS)
                .collect { runCatching { uploadIfChanged(uid) }.onFailure { Log.w(TAG, "Upload failed", it) } }
        }

        launch {
            cloud.observe(uid)
                .catch { Log.w(TAG, "Listening for remote changes failed", it) }
                .collect { remote ->
                    if (remote != null && remote.deviceId != deviceId && remote.updatedAtMillis > lastSync(uid)) {
                        runCatching { applyRemote(uid, remote) }.onFailure { Log.w(TAG, "Applying remote failed", it) }
                    }
                }
        }
    }

    private suspend fun reconcile(uid: String) {
        val remote = cloud.download(uid)
        val neverSyncedHere = prefs.getString(KEY_LAST_UID, null) != uid
        when {
            remote == null -> uploadIfChanged(uid, force = true)
            neverSyncedHere || remote.updatedAtMillis > lastSync(uid) -> applyRemote(uid, remote)
            else -> uploadIfChanged(uid)
        }
    }

    private suspend fun applyRemote(uid: String, remote: CloudSnapshot) = mutex.withLock {
        val backup = json.decodeFromString<BackupData>(remote.json)
        // Don't let an empty cloud copy wipe data this device has never uploaded.
        if (backup.isEmpty && prefs.getString(KEY_LAST_UID, null) != uid) {
            return@withLock
        }
        importBackup.restore(backup)
        markSynced(uid, remote.updatedAtMillis, contentHash(backup))
    }

    private suspend fun uploadIfChanged(uid: String, force: Boolean = false) = mutex.withLock {
        val backup = exportBackup.buildBackup()
        val hash = contentHash(backup)
        if (!force && hash == prefs.getString(hashKey(uid), null)) return@withLock
        val payload = Json.encodeToString(BackupData.serializer(), backup)
        val size = payload.toByteArray(Charsets.UTF_8).size
        if (size > MAX_DOC_BYTES) {
            Log.w(TAG, "Backup is $size bytes, over the Firestore document limit; not uploading")
            return@withLock
        }
        val now = System.currentTimeMillis()
        cloud.upload(uid, CloudSnapshot(payload, now, deviceId))
        markSynced(uid, now, hash)
    }

    private fun contentHash(backup: BackupData): String =
        Json.encodeToString(BackupData.serializer(), backup.copy(exportDate = "")).hashCode().toString()

    private fun lastSync(uid: String): Long = prefs.getLong(lastSyncKey(uid), 0L)

    private fun markSynced(uid: String, updatedAtMillis: Long, hash: String) {
        prefs.edit()
            .putString(KEY_LAST_UID, uid)
            .putLong(lastSyncKey(uid), updatedAtMillis)
            .putString(hashKey(uid), hash)
            .apply()
    }

    private fun signedInUid(auth: FirebaseAuth): Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    private fun lastSyncKey(uid: String) = "last_sync_$uid"
    private fun hashKey(uid: String) = "hash_$uid"

    private companion object {
        const val TAG = "CloudSync"
        const val PREFS = "cloud_sync"
        const val KEY_DEVICE_ID = "device_id"
        const val KEY_LAST_UID = "last_uid"
        const val UPLOAD_DEBOUNCE_MS = 3_000L
        // Firestore documents max out at 1 MiB; leave room for the other fields.
        const val MAX_DOC_BYTES = 900_000
        val TABLES = arrayOf("recipes", "ingredients", "recipe_ingredients", "meal_plans")
    }
}
