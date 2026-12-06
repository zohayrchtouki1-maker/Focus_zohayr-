package com.example.cloud

import com.example.data.BackupSmartMerger
import com.example.model.AppBackupState

data class CloudMergeResult(
    val mergedState: AppBackupState,
    val effectiveDeletedIds: Set<String>,
    val tombstonesToPush: List<CloudTombstone>
)

/**
 * Deterministic, Zero-Data-Loss Hybrid Merge Engine between Local Storage and Cloud Firestore.
 *
 * Handles:
 * 1. Fresh-install cloud restore: if local state is unmodified SeedData and cloud has user data,
 *    cloud project/folder/tag customizations win cleanly instead of losing to newly-minted seed timestamps.
 * 2. First-time sign-in with existing local data & empty cloud: 100% of local data is preserved and queued for upload.
 * 3. Bidirectional edits across devices: resolves per-entity conflicts by `updatedAt` / `updatedAtEpochMillis`,
 *    unions subtasks/sessions/trees/whitelist packages, and preserves cumulative Forest points & streaks.
 * 4. Soft-delete tombstones: propagates local deletions to cloud tombstones and honors newer cloud tombstones
 *    without deleting items that were updated more recently than the tombstone timestamp.
 */
object CloudSmartMergeEngine {

    fun mergeLocalAndCloud(
        localState: AppBackupState,
        localDeletedIds: Set<String>,
        cloudState: AppBackupState,
        cloudTombstones: Map<String, CloudTombstone>,
        nowMillis: Long = System.currentTimeMillis()
    ): CloudMergeResult {
        val cleanLocalDeleted = localDeletedIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()

        // Determine which cloud tombstones apply (never delete a local item edited AFTER tombstone.deletedAtEpochMillis)
        val localUpdatedById = collectEntityTimestamps(localState)
        val applicableCloudDeletedIds = cloudTombstones.values
            .filter { tomb ->
                val localTs = localUpdatedById[tomb.id]
                localTs == null || tomb.deletedAtEpochMillis >= localTs
            }
            .map { it.id }
            .toSet()

        val combinedDeletedIds = cleanLocalDeleted + applicableCloudDeletedIds

        val localIsEmpty = BackupSmartMerger.isAppStateEffectivelyEmpty(localState)
        val cloudIsNonEmpty = BackupSmartMerger.isBackupStateNonEmpty(cloudState)

        val adjustedLocal = if (localIsEmpty && cloudIsNonEmpty) {
            // Fresh install with default SeedData: zero out SeedData timestamps so customized cloud defaults win
            localState.copy(
                projects = localState.projects.map { it.copy(createdAt = 0L, updatedAt = 0L) },
                folders = localState.folders.map { it.copy(createdAt = 0L, updatedAt = 0L) },
                tags = localState.tags.map { it.copy(updatedAt = 0L) },
                persistedTimer = null
            )
        } else {
            localState
        }

        val merged = BackupSmartMerger.smartMerge(
            live = adjustedLocal,
            existingDisk = cloudState,
            localDeletedIds = combinedDeletedIds
        )

        // Build tombstones that need to be written to cloud (local deletions not yet in cloudTombstones)
        val tombstonesToPush = cleanLocalDeleted
            .filter { id -> id !in cloudTombstones }
            .map { id ->
                CloudTombstone(
                    id = id,
                    entityType = CloudTombstone.TYPE_ITEM,
                    deletedAtEpochMillis = nowMillis
                )
            }

        return CloudMergeResult(
            mergedState = merged,
            effectiveDeletedIds = combinedDeletedIds,
            tombstonesToPush = tombstonesToPush
        )
    }

    private fun collectEntityTimestamps(state: AppBackupState): Map<String, Long> {
        val map = HashMap<String, Long>()
        for (task in state.tasks) {
            map[task.id] = task.updatedAtEpochMillis
            for (sub in task.subtasks) {
                map[sub.id] = maxOf(sub.updatedAt, task.updatedAtEpochMillis)
            }
        }
        for (proj in state.projects) {
            map[proj.id] = proj.updatedAt
        }
        for (folder in state.folders) {
            map[folder.id] = folder.updatedAt
        }
        for (tag in state.tags) {
            map[tag.id] = tag.updatedAt
        }
        for (rec in state.focusRecords) {
            map[rec.id] = maxOf(rec.endTimeEpochMillis, rec.startedAtEpochMillis)
        }
        for (rec in state.pomodoroSessions) {
            map[rec.id] = maxOf(rec.endTimeEpochMillis, rec.startedAtEpochMillis)
        }
        for (tree in state.forestState.plantedHistory) {
            map[tree.id] = tree.plantedAtEpochMillis
        }
        return map
    }
}
