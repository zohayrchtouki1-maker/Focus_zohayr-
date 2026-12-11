package com.example.cloud

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.model.AppBackupState
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Offline-First Hybrid Cloud Sync Manager for Cloud Firestore (`/users/{userId}/...`).
 *
 * Guarantees:
 * - Local storage (`FocusRepository`) is NEVER bypassed, delayed, or disabled.
 * - Uses explicit `FirestoreMappers` and `SetOptions.merge()` across chunked `WriteBatch` commits.
 * - Enables Firestore `PersistentCacheSettings` so offline edits queue locally and flush automatically when online.
 * - Tracks entity fingerprints per user in memory to minimize redundant cloud writes during active sessions.
 */
class FirebaseCloudSyncManager(private val context: Context) {

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val SUB_TASKS = "tasks"
        private const val SUB_PROJECTS = "projects"
        private const val SUB_FOLDERS = "folders"
        private const val SUB_TAGS = "tags"
        private const val SUB_FOCUS_RECORDS = "focusRecords"
        private const val SUB_PLANTED_TREES = "plantedTrees"
        private const val SUB_META = "meta"
        private const val SUB_TOMBSTONES = "tombstones"

        private const val DOC_SETTINGS = "settings"
        private const val DOC_FOREST = "forest"
        private const val DOC_TIMER = "timer"

        private const val MAX_OPS_PER_BATCH = 400

        @Volatile
        private var cacheConfigured = false
    }

    private val syncMutex = Mutex()
    private val lastPushedFingerprints = ConcurrentHashMap<String, Int>()
    private val pushedTombstoneIds = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var activeUidForCache: String? = null

    @Volatile
    private var lastLocalPushEpochMillis: Long = 0L

    @Volatile
    private var remoteRootListener: ListenerRegistration? = null

    private fun obtainFirestore(): FirebaseFirestore? {
        if (!FirebaseAuthHelper.ensureFirebaseInitialized(context)) return null
        return try {
            val db = FirebaseFirestore.getInstance()
            if (!cacheConfigured) {
                synchronized(FirebaseCloudSyncManager::class.java) {
                    if (!cacheConfigured) {
                        try {
                            val settings = FirebaseFirestoreSettings.Builder()
                                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                                .build()
                            db.firestoreSettings = settings
                        } catch (_: Throwable) {
                            // Ignore if FirebaseFirestore instance was already started
                        }
                        cacheConfigured = true
                    }
                }
            }
            db
        } catch (_: Throwable) {
            null
        }
    }

    fun isNetworkOnline(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Throwable) {
            false
        }
    }

    fun clearSessionCache() {
        try {
            remoteRootListener?.remove()
        } catch (_: Throwable) {
        }
        remoteRootListener = null
        activeUidForCache = null
        lastPushedFingerprints.clear()
        pushedTombstoneIds.clear()
    }

    private fun resetDiffCacheIfUserChanged(uid: String) {
        if (activeUidForCache != uid) {
            lastPushedFingerprints.clear()
            pushedTombstoneIds.clear()
            activeUidForCache = uid
        }
    }

    fun attachRemoteChangeListener(
        uid: String,
        onRemoteUpdateDetected: () -> Unit
    ) {
        val db = obtainFirestore() ?: return
        try {
            remoteRootListener?.remove()
            remoteRootListener = db.collection(COLLECTION_USERS)
                .document(uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                    if (snapshot.metadata.hasPendingWrites()) return@addSnapshotListener
                    val remoteUpdated = (snapshot.get("updatedAtEpochMillis") as? Number)?.toLong() ?: 0L
                    if (remoteUpdated > lastLocalPushEpochMillis + 1500L) {
                        onRemoteUpdateDetected()
                    }
                }
        } catch (_: Throwable) {
        }
    }

    /**
     * Performs a full bidirectional pull -> smart merge -> differential batch upload.
     * Invoked on first Google Sign-In, app startup when signed in, manual "Sync Now", and remote updates.
     */
    suspend fun performFullBidirectionalSync(
        profile: CloudUserProfile,
        localState: AppBackupState,
        localDeletedIds: Set<String>
    ): Result<CloudMergeResult> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val db = obtainFirestore()
                ?: return@withLock Result.failure(
                    IllegalStateException(
                        FirebaseAuthHelper.getLastInitFailureReason()
                            ?.let { "Firestore unavailable ($it)" }
                            ?: "Firestore unavailable"
                    )
                )
            val uid = profile.uid.trim()
            if (uid.isEmpty()) {
                return@withLock Result.failure(IllegalArgumentException("Blank user UID"))
            }
            resetDiffCacheIfUserChanged(uid)

            try {
                val userRef = db.collection(COLLECTION_USERS).document(uid)

                // Pull all user collections & meta docs concurrently
                val pulled = coroutineScope {
                    val tasksDef = async { userRef.collection(SUB_TASKS).get().await() }
                    val projectsDef = async { userRef.collection(SUB_PROJECTS).get().await() }
                    val foldersDef = async { userRef.collection(SUB_FOLDERS).get().await() }
                    val tagsDef = async { userRef.collection(SUB_TAGS).get().await() }
                    val recordsDef = async { userRef.collection(SUB_FOCUS_RECORDS).get().await() }
                    val treesDef = async { userRef.collection(SUB_PLANTED_TREES).get().await() }
                    val metaDef = async { userRef.collection(SUB_META).get().await() }
                    val tombstonesDef = async { userRef.collection(SUB_TOMBSTONES).get().await() }

                    PulledCloudDocs(
                        tasksSnap = tasksDef.await(),
                        projectsSnap = projectsDef.await(),
                        foldersSnap = foldersDef.await(),
                        tagsSnap = tagsDef.await(),
                        recordsSnap = recordsDef.await(),
                        treesSnap = treesDef.await(),
                        metaSnap = metaDef.await(),
                        tombstonesSnap = tombstonesDef.await()
                    )
                }

                val cloudTasks = pulled.tasksSnap.documents.mapNotNull { doc ->
                    FirestoreMappers.mapToTask(doc.data, doc.id)
                }
                val cloudProjects = pulled.projectsSnap.documents.mapNotNull { doc ->
                    FirestoreMappers.mapToProject(doc.data, doc.id)
                }
                val cloudFolders = pulled.foldersSnap.documents.mapNotNull { doc ->
                    FirestoreMappers.mapToFolder(doc.data, doc.id)
                }
                val cloudTags = pulled.tagsSnap.documents.mapNotNull { doc ->
                    FirestoreMappers.mapToTag(doc.data, doc.id)
                }
                val cloudRecords = pulled.recordsSnap.documents.mapNotNull { doc ->
                    FirestoreMappers.mapToFocusRecord(doc.data, doc.id)
                }
                val cloudTrees = pulled.treesSnap.documents.mapNotNull { doc ->
                    FirestoreMappers.mapToPlantedTree(doc.data, doc.id)
                }

                val metaById = pulled.metaSnap.documents.associateBy({ it.id }, { it.data })
                val cloudSettings = FirestoreMappers.mapToSettings(metaById[DOC_SETTINGS])
                val cloudForest = FirestoreMappers.mapToForestState(metaById[DOC_FOREST], cloudTrees)
                val cloudTimer = FirestoreMappers.mapToPersistedTimer(metaById[DOC_TIMER])

                val cloudTombstones = pulled.tombstonesSnap.documents.mapNotNull { doc ->
                    FirestoreMappers.mapToTombstone(doc.data, doc.id)
                }.associateBy { it.id }

                val cloudBackupState = AppBackupState(
                    backupVersion = FirestoreMappers.SCHEMA_VERSION,
                    exportedAt = cloudSettings.settingsUpdatedAt,
                    tasks = cloudTasks,
                    projects = cloudProjects,
                    folders = cloudFolders,
                    tags = cloudTags,
                    focusRecords = cloudRecords,
                    pomodoroSessions = cloudRecords,
                    settings = cloudSettings,
                    forestState = cloudForest,
                    persistedTimer = cloudTimer
                )

                val now = System.currentTimeMillis()
                val mergeResult = CloudSmartMergeEngine.mergeLocalAndCloud(
                    localState = localState,
                    localDeletedIds = localDeletedIds,
                    cloudState = cloudBackupState,
                    cloudTombstones = cloudTombstones,
                    nowMillis = now
                )

                // Track existing cloud IDs so any deleted items still lingering in subcollections get deleted
                val existingCloudSubDocRefs = buildList {
                    pulled.tasksSnap.documents.filter { it.id in mergeResult.effectiveDeletedIds }
                        .forEach { add(it.reference) }
                    pulled.projectsSnap.documents.filter { it.id in mergeResult.effectiveDeletedIds }
                        .forEach { add(it.reference) }
                    pulled.foldersSnap.documents.filter { it.id in mergeResult.effectiveDeletedIds }
                        .forEach { add(it.reference) }
                    pulled.tagsSnap.documents.filter { it.id in mergeResult.effectiveDeletedIds }
                        .forEach { add(it.reference) }
                    pulled.recordsSnap.documents.filter { it.id in mergeResult.effectiveDeletedIds }
                        .forEach { add(it.reference) }
                    pulled.treesSnap.documents.filter { it.id in mergeResult.effectiveDeletedIds }
                        .forEach { add(it.reference) }
                }

                pushedTombstoneIds.addAll(cloudTombstones.keys)
                pushMergedStateInternal(
                    db = db,
                    userRef = userRef,
                    profile = profile,
                    state = mergeResult.mergedState,
                    tombstonesToWrite = mergeResult.tombstonesToPush,
                    docRefsToDelete = existingCloudSubDocRefs,
                    forceAllEntities = lastPushedFingerprints.isEmpty(),
                    nowMillis = now
                )

                Result.success(mergeResult)
            } catch (e: Throwable) {
                Result.failure(e)
            }
        }
    }

    /**
     * Fast incremental differential push invoked in the background after local state saves.
     */
    suspend fun pushStateSnapshotIncremental(
        profile: CloudUserProfile,
        state: AppBackupState,
        localDeletedIds: Set<String>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val db = obtainFirestore()
                ?: return@withLock Result.failure(
                    IllegalStateException(
                        FirebaseAuthHelper.getLastInitFailureReason()
                            ?.let { "Firestore unavailable ($it)" }
                            ?: "Firestore unavailable"
                    )
                )
            val uid = profile.uid.trim()
            if (uid.isEmpty()) return@withLock Result.failure(IllegalArgumentException("Blank UID"))
            resetDiffCacheIfUserChanged(uid)

            try {
                val now = System.currentTimeMillis()
                val userRef = db.collection(COLLECTION_USERS).document(uid)

                val newDeletedIds = localDeletedIds
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && it !in pushedTombstoneIds }

                val newTombstones = newDeletedIds.map { delId ->
                    CloudTombstone(
                        id = delId,
                        entityType = CloudTombstone.TYPE_ITEM,
                        deletedAtEpochMillis = now
                    )
                }

                // Delete matching subcollection documents for newly deleted IDs (safe no-op in Firestore if doc absent)
                val candidateDeleteRefs = newDeletedIds.flatMap { delId ->
                    listOf(
                        userRef.collection(SUB_TASKS).document(delId),
                        userRef.collection(SUB_PROJECTS).document(delId),
                        userRef.collection(SUB_FOLDERS).document(delId),
                        userRef.collection(SUB_TAGS).document(delId),
                        userRef.collection(SUB_FOCUS_RECORDS).document(delId),
                        userRef.collection(SUB_PLANTED_TREES).document(delId)
                    )
                }

                pushMergedStateInternal(
                    db = db,
                    userRef = userRef,
                    profile = profile,
                    state = state,
                    tombstonesToWrite = newTombstones,
                    docRefsToDelete = candidateDeleteRefs,
                    forceAllEntities = false,
                    nowMillis = now
                )
                Result.success(Unit)
            } catch (e: Throwable) {
                Result.failure(e)
            }
        }
    }

    private suspend fun pushMergedStateInternal(
        db: FirebaseFirestore,
        userRef: DocumentReference,
        profile: CloudUserProfile,
        state: AppBackupState,
        tombstonesToWrite: List<CloudTombstone>,
        docRefsToDelete: List<DocumentReference>,
        forceAllEntities: Boolean,
        nowMillis: Long
    ) {
        val operations = ArrayList<BatchOp>()
        val pendingFingerprints = ArrayList<Pair<String, Int>>()

        fun enqueueMergeIfChanged(cacheKey: String, ref: DocumentReference, payload: Map<String, Any?>) {
            val hash = payload.hashCode()
            if (!forceAllEntities && lastPushedFingerprints[cacheKey] == hash) return
            operations.add(BatchOp.SetMerge(ref, payload))
            pendingFingerprints.add(cacheKey to hash)
        }

        for (task in state.tasks) {
            if (task.id.isBlank()) continue
            enqueueMergeIfChanged(
                cacheKey = "task:${task.id}",
                ref = userRef.collection(SUB_TASKS).document(task.id),
                payload = FirestoreMappers.taskToMap(task)
            )
        }

        for (project in state.projects) {
            if (project.id.isBlank()) continue
            enqueueMergeIfChanged(
                cacheKey = "proj:${project.id}",
                ref = userRef.collection(SUB_PROJECTS).document(project.id),
                payload = FirestoreMappers.projectToMap(project)
            )
        }

        for (folder in state.folders) {
            if (folder.id.isBlank()) continue
            enqueueMergeIfChanged(
                cacheKey = "folder:${folder.id}",
                ref = userRef.collection(SUB_FOLDERS).document(folder.id),
                payload = FirestoreMappers.folderToMap(folder)
            )
        }

        for (tag in state.tags) {
            if (tag.id.isBlank()) continue
            enqueueMergeIfChanged(
                cacheKey = "tag:${tag.id}",
                ref = userRef.collection(SUB_TAGS).document(tag.id),
                payload = FirestoreMappers.tagToMap(tag)
            )
        }

        val uniqueRecords = (state.focusRecords + state.pomodoroSessions).distinctBy { it.id }
        for (record in uniqueRecords) {
            if (record.id.isBlank()) continue
            enqueueMergeIfChanged(
                cacheKey = "rec:${record.id}",
                ref = userRef.collection(SUB_FOCUS_RECORDS).document(record.id),
                payload = FirestoreMappers.focusRecordToMap(record)
            )
        }

        for (tree in state.forestState.plantedHistory) {
            if (tree.id.isBlank()) continue
            enqueueMergeIfChanged(
                cacheKey = "tree:${tree.id}",
                ref = userRef.collection(SUB_PLANTED_TREES).document(tree.id),
                payload = FirestoreMappers.plantedTreeToMap(tree)
            )
        }

        enqueueMergeIfChanged(
            cacheKey = "meta:settings",
            ref = userRef.collection(SUB_META).document(DOC_SETTINGS),
            payload = FirestoreMappers.settingsToMap(state.settings)
        )

        val forestPayloadWithoutTimestamp = FirestoreMappers.forestMetaToMap(state.forestState, updatedAtEpochMillis = 0L)
        val forestHash = forestPayloadWithoutTimestamp.hashCode()
        if (forceAllEntities || lastPushedFingerprints["meta:forest"] != forestHash) {
            operations.add(
                BatchOp.SetMerge(
                    ref = userRef.collection(SUB_META).document(DOC_FOREST),
                    data = FirestoreMappers.forestMetaToMap(state.forestState, updatedAtEpochMillis = nowMillis)
                )
            )
            pendingFingerprints.add("meta:forest" to forestHash)
        }

        state.persistedTimer?.let { persisted ->
            val timerWithoutTs = FirestoreMappers.persistedTimerToMap(persisted, updatedAtEpochMillis = 0L)
            val timerHash = timerWithoutTs.hashCode()
            if (forceAllEntities || lastPushedFingerprints["meta:timer"] != timerHash) {
                operations.add(
                    BatchOp.SetMerge(
                        ref = userRef.collection(SUB_META).document(DOC_TIMER),
                        data = FirestoreMappers.persistedTimerToMap(persisted, updatedAtEpochMillis = nowMillis)
                    )
                )
                pendingFingerprints.add("meta:timer" to timerHash)
            }
        }

        for (tomb in tombstonesToWrite) {
            if (tomb.id.isBlank()) continue
            operations.add(
                BatchOp.SetMerge(
                    ref = userRef.collection(SUB_TOMBSTONES).document(tomb.id),
                    data = FirestoreMappers.tombstoneToMap(tomb)
                )
            )
        }

        for (delRef in docRefsToDelete) {
            operations.add(BatchOp.Delete(delRef))
        }

        // Always update root user profile & stats when there are changes or during forced full sync
        if (operations.isNotEmpty() || forceAllEntities) {
            operations.add(
                BatchOp.SetMerge(
                    ref = userRef,
                    data = FirestoreMappers.userProfileToMap(
                        profile = profile,
                        stats = state.focusStats,
                        lastSyncedAtEpochMillis = nowMillis,
                        updatedAtEpochMillis = nowMillis
                    )
                )
            )
        }

        if (operations.isEmpty()) return

        lastLocalPushEpochMillis = nowMillis

        val online = isNetworkOnline()
        for (chunk in operations.chunked(MAX_OPS_PER_BATCH)) {
            val batch = db.batch()
            for (op in chunk) {
                when (op) {
                    is BatchOp.SetMerge -> batch.set(op.ref, op.data, SetOptions.merge())
                    is BatchOp.Delete -> batch.delete(op.ref)
                }
            }
            if (online) {
                batch.commit().await()
            } else {
                // Offline: fire commit so Firestore PersistentCache queues locally without blocking forever
                batch.commit()
            }
        }

        if (online) {
            for ((k, h) in pendingFingerprints) {
                lastPushedFingerprints[k] = h
            }
            tombstonesToWrite.forEach { pushedTombstoneIds.add(it.id) }
            docRefsToDelete.forEach { lastPushedFingerprints.remove("task:${it.id}") }
        }
    }

    private sealed class BatchOp {
        data class SetMerge(val ref: DocumentReference, val data: Map<String, Any?>) : BatchOp()
        data class Delete(val ref: DocumentReference) : BatchOp()
    }

    private data class PulledCloudDocs(
        val tasksSnap: com.google.firebase.firestore.QuerySnapshot,
        val projectsSnap: com.google.firebase.firestore.QuerySnapshot,
        val foldersSnap: com.google.firebase.firestore.QuerySnapshot,
        val tagsSnap: com.google.firebase.firestore.QuerySnapshot,
        val recordsSnap: com.google.firebase.firestore.QuerySnapshot,
        val treesSnap: com.google.firebase.firestore.QuerySnapshot,
        val metaSnap: com.google.firebase.firestore.QuerySnapshot,
        val tombstonesSnap: com.google.firebase.firestore.QuerySnapshot
    )
}
