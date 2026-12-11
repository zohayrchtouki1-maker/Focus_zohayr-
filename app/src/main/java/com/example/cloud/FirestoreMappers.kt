package com.example.cloud

import com.example.model.AppLanguage
import com.example.model.AppSettings
import com.example.model.ExportedFocusStats
import com.example.model.FocusRecord
import com.example.model.FolderItem
import com.example.model.ForestState
import com.example.model.PersistedTimerState
import com.example.model.PlantSpecies
import com.example.model.PlantedTree
import com.example.model.ProjectItem
import com.example.model.RecurrenceRule
import com.example.model.SubtaskItem
import com.example.model.TagItem
import com.example.model.TaskItem
import com.example.model.TaskPriority
import com.example.model.TimerCountMode
import com.example.model.TimerPhase
import com.example.model.WhiteNoiseType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * 100% Explicit, Null-Safe, Reflection-Free Firestore Serialization & Deserialization Mappers.
 *
 * Prevents all Firestore runtime crashes caused by:
 * - 64-bit Long vs 32-bit Int numeric casts
 * - 64-bit Double vs 32-bit Float casts
 * - Missing or null cloud fields (always falls back to safe domain defaults)
 * - Unknown/future Enum values
 * - Missing no-arg constructors under R8/Kotlin data classes
 */
object FirestoreMappers {

    const val SCHEMA_VERSION = 4

    // --- Safe Primitive & Collection Readers ---

    fun Map<String, Any?>.getSafeString(key: String, default: String = ""): String {
        val raw = this[key] ?: return default
        return (raw as? String) ?: raw.toString()
    }

    fun Map<String, Any?>.getNullableString(key: String): String? {
        val raw = this[key] ?: return null
        val str = (raw as? String) ?: raw.toString()
        return str.trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }

    fun Map<String, Any?>.getSafeInt(key: String, default: Int = 0): Int {
        val raw = this[key] ?: return default
        return when (raw) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull() ?: raw.trim().toLongOrNull()?.toInt() ?: default
            else -> default
        }
    }

    fun Map<String, Any?>.getNullableInt(key: String): Int? {
        val raw = this[key] ?: return null
        return when (raw) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull() ?: raw.trim().toLongOrNull()?.toInt()
            else -> null
        }
    }

    fun Map<String, Any?>.getSafeLong(key: String, default: Long = 0L): Long {
        val raw = this[key] ?: return default
        return when (raw) {
            is Number -> raw.toLong()
            is String -> raw.trim().toLongOrNull() ?: raw.trim().toDoubleOrNull()?.toLong() ?: default
            else -> default
        }
    }

    fun Map<String, Any?>.getNullableLong(key: String): Long? {
        val raw = this[key] ?: return null
        return when (raw) {
            is Number -> raw.toLong()
            is String -> raw.trim().toLongOrNull() ?: raw.trim().toDoubleOrNull()?.toLong()
            else -> null
        }
    }

    fun Map<String, Any?>.getSafeFloat(key: String, default: Float = 0f): Float {
        val raw = this[key] ?: return default
        return when (raw) {
            is Number -> {
                val f = raw.toFloat()
                if (f.isNaN() || f.isInfinite()) default else f
            }
            is String -> raw.trim().toFloatOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() } ?: default
            else -> default
        }
    }

    fun Map<String, Any?>.getSafeBoolean(key: String, default: Boolean = false): Boolean {
        val raw = this[key] ?: return default
        return when (raw) {
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> when (raw.trim().lowercase(Locale.ENGLISH)) {
                "true", "1", "yes" -> true
                "false", "0", "no" -> false
                else -> default
            }
            else -> default
        }
    }

    fun Map<String, Any?>.getSafeStringList(key: String): List<String> {
        val raw = this[key] as? Iterable<*> ?: return emptyList()
        return raw.mapNotNull { item ->
            val str = (item as? String) ?: item?.toString()
            str?.trim()?.takeIf { it.isNotEmpty() }
        }
    }

    inline fun <reified E : Enum<E>> Map<String, Any?>.getSafeEnum(key: String, default: E): E {
        val rawName = getNullableString(key) ?: return default
        return enumValues<E>().firstOrNull { it.name.equals(rawName, ignoreCase = true) } ?: default
    }

    // --- 1. User Root Profile & ExportedFocusStats (/users/{userId}) ---

    fun userProfileToMap(
        profile: CloudUserProfile,
        stats: ExportedFocusStats,
        lastSyncedAtEpochMillis: Long,
        updatedAtEpochMillis: Long = lastSyncedAtEpochMillis
    ): Map<String, Any?> = linkedMapOf(
        "uid" to profile.uid,
        "email" to profile.email,
        "displayName" to profile.displayName,
        "photoUrl" to profile.photoUrl,
        "schemaVersion" to SCHEMA_VERSION,
        "lastSyncedAtEpochMillis" to lastSyncedAtEpochMillis,
        "updatedAtEpochMillis" to updatedAtEpochMillis,
        "focusStats" to focusStatsToMap(stats)
    )

    fun focusStatsToMap(stats: ExportedFocusStats): Map<String, Any?> = linkedMapOf(
        "totalFocusMinutes" to stats.totalFocusMinutes,
        "totalFocusSeconds" to stats.totalFocusSeconds,
        "totalPomodoroSessions" to stats.totalPomodoroSessions,
        "totalCompletedTasks" to stats.totalCompletedTasks,
        "totalActiveTasks" to stats.totalActiveTasks,
        "totalSubtasks" to stats.totalSubtasks,
        "completedSubtasks" to stats.completedSubtasks,
        "dailyMinutesByDateKey" to stats.dailyMinutesByDateKey
    )

    fun mapToFocusStats(map: Map<String, Any?>?): ExportedFocusStats {
        if (map == null) return ExportedFocusStats()
        val rawDaily = map["dailyMinutesByDateKey"] as? Map<*, *>
        val dailyMap = linkedMapOf<String, Int>()
        rawDaily?.forEach { (k, v) ->
            val keyStr = (k as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
            val mins = when (v) {
                is Number -> v.toInt().coerceAtLeast(0)
                is String -> v.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
                else -> 0
            }
            dailyMap[keyStr] = mins
        }
        return ExportedFocusStats(
            totalFocusMinutes = map.getSafeInt("totalFocusMinutes", 0).coerceAtLeast(0),
            totalFocusSeconds = map.getSafeInt("totalFocusSeconds", 0).coerceAtLeast(0),
            totalPomodoroSessions = map.getSafeInt("totalPomodoroSessions", 0).coerceAtLeast(0),
            totalCompletedTasks = map.getSafeInt("totalCompletedTasks", 0).coerceAtLeast(0),
            totalActiveTasks = map.getSafeInt("totalActiveTasks", 0).coerceAtLeast(0),
            totalSubtasks = map.getSafeInt("totalSubtasks", 0).coerceAtLeast(0),
            completedSubtasks = map.getSafeInt("completedSubtasks", 0).coerceAtLeast(0),
            dailyMinutesByDateKey = dailyMap
        )
    }

    // --- 2. SubtaskItem & TaskItem (/users/{userId}/tasks/{taskId}) ---

    fun subtaskToMap(sub: SubtaskItem, parentTaskId: String): Map<String, Any?> = linkedMapOf(
        "id" to sub.id,
        "title" to sub.title,
        "isDone" to sub.isDone,
        "parentTaskId" to (sub.parentTaskId ?: parentTaskId),
        "sortOrder" to sub.sortOrder,
        "createdAt" to sub.createdAt,
        "updatedAt" to sub.updatedAt
    )

    fun mapToSubtask(map: Map<String, Any?>?, parentTaskId: String, fallbackIndex: Int = 0): SubtaskItem? {
        if (map == null) return null
        val id = map.getNullableString("id") ?: UUID.randomUUID().toString()
        val title = map.getSafeString("title", "").trim()
        val createdAt = map.getSafeLong("createdAt", 0L)
        val updatedAt = map.getSafeLong("updatedAt", createdAt)
        val isDone = if (map.containsKey("isDone")) {
            map.getSafeBoolean("isDone", false)
        } else {
            map.getSafeBoolean("isCompleted", false)
        }
        return SubtaskItem(
            id = id,
            title = title,
            isDone = isDone,
            parentTaskId = map.getNullableString("parentTaskId") ?: parentTaskId,
            sortOrder = map.getSafeInt("sortOrder", fallbackIndex),
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    fun taskToMap(task: TaskItem): Map<String, Any?> = linkedMapOf(
        "id" to task.id,
        "title" to task.title,
        "projectId" to task.projectId,
        "tagIds" to task.tagIds,
        "priority" to task.priority.name,
        "estimatedPomodoros" to task.estimatedPomodoros,
        "completedPomodoros" to task.completedPomodoros,
        "customPomodoroMinutes" to task.customPomodoroMinutes,
        "elapsedFocusMinutes" to task.elapsedFocusMinutes,
        "dueDateEpochDay" to task.dueDateEpochDay,
        "isSomeday" to task.isSomeday,
        "isEvent" to task.isEvent,
        "reminderTime" to task.reminderTime,
        "recurrence" to task.recurrence.name,
        "notes" to task.notes,
        "subtasks" to task.subtasks.map { subtaskToMap(it, task.id) },
        "isCompleted" to task.isCompleted,
        "completedAtEpochMillis" to task.completedAtEpochMillis,
        "createdAtEpochMillis" to task.createdAtEpochMillis,
        "updatedAtEpochMillis" to task.updatedAtEpochMillis,
        "sortOrder" to task.sortOrder
    )

    fun mapToTask(map: Map<String, Any?>?, docId: String = ""): TaskItem? {
        if (map == null) return null
        val resolvedId = map.getNullableString("id") ?: docId.trim().takeIf { it.isNotEmpty() } ?: return null
        val createdAt = map.getSafeLong("createdAtEpochMillis", 0L)
        val updatedAt = map.getSafeLong("updatedAtEpochMillis", createdAt)

        val rawSubtasks = map["subtasks"] as? Iterable<*>
        val parsedSubtasks = rawSubtasks?.mapIndexedNotNull { idx, item ->
            @Suppress("UNCHECKED_CAST")
            val subMap = item as? Map<String, Any?>
            mapToSubtask(subMap, resolvedId, idx)
        }.orEmpty()

        return TaskItem(
            id = resolvedId,
            title = map.getSafeString("title", ""),
            projectId = map.getNullableString("projectId"),
            tagIds = map.getSafeStringList("tagIds"),
            priority = map.getSafeEnum("priority", TaskPriority.NONE),
            estimatedPomodoros = map.getSafeInt("estimatedPomodoros", 1).coerceIn(1, 100),
            completedPomodoros = map.getSafeInt("completedPomodoros", 0).coerceAtLeast(0),
            customPomodoroMinutes = map.getNullableInt("customPomodoroMinutes")?.takeIf { it > 0 },
            elapsedFocusMinutes = map.getSafeInt("elapsedFocusMinutes", 0).coerceAtLeast(0),
            dueDateEpochDay = map.getNullableLong("dueDateEpochDay"),
            isSomeday = map.getSafeBoolean("isSomeday", false),
            isEvent = map.getSafeBoolean("isEvent", false),
            reminderTime = map.getNullableString("reminderTime"),
            recurrence = map.getSafeEnum("recurrence", RecurrenceRule.NONE),
            notes = map.getSafeString("notes", ""),
            subtasks = parsedSubtasks,
            isCompleted = map.getSafeBoolean("isCompleted", false),
            completedAtEpochMillis = map.getNullableLong("completedAtEpochMillis"),
            createdAtEpochMillis = createdAt,
            updatedAtEpochMillis = updatedAt,
            sortOrder = map.getSafeInt("sortOrder", 0)
        )
    }

    // --- 3. ProjectItem (/users/{userId}/projects/{projectId}) ---

    fun projectToMap(project: ProjectItem): Map<String, Any?> = linkedMapOf(
        "id" to project.id,
        "name" to project.name,
        "colorHex" to project.colorHex,
        "folderId" to project.folderId,
        "isArchived" to project.isArchived,
        "iconName" to project.iconName,
        "sortOrder" to project.sortOrder,
        "isDefault" to project.isDefault,
        "createdAt" to project.createdAt,
        "updatedAt" to project.updatedAt
    )

    fun mapToProject(map: Map<String, Any?>?, docId: String = ""): ProjectItem? {
        if (map == null) return null
        val resolvedId = map.getNullableString("id") ?: docId.trim().takeIf { it.isNotEmpty() } ?: return null
        val createdAt = map.getSafeLong("createdAt", 0L)
        return ProjectItem(
            id = resolvedId,
            name = map.getSafeString("name", ""),
            colorHex = map.getSafeString("colorHex", "#E05246").ifBlank { "#E05246" },
            folderId = map.getNullableString("folderId"),
            isArchived = map.getSafeBoolean("isArchived", false),
            iconName = map.getSafeString("iconName", "folder").ifBlank { "folder" },
            sortOrder = map.getSafeInt("sortOrder", 0),
            isDefault = map.getSafeBoolean("isDefault", false),
            createdAt = createdAt,
            updatedAt = map.getSafeLong("updatedAt", createdAt)
        )
    }

    // --- 4. FolderItem (/users/{userId}/folders/{folderId}) ---

    fun folderToMap(folder: FolderItem): Map<String, Any?> = linkedMapOf(
        "id" to folder.id,
        "name" to folder.name,
        "isExpanded" to folder.isExpanded,
        "sortOrder" to folder.sortOrder,
        "createdAt" to folder.createdAt,
        "updatedAt" to folder.updatedAt
    )

    fun mapToFolder(map: Map<String, Any?>?, docId: String = ""): FolderItem? {
        if (map == null) return null
        val resolvedId = map.getNullableString("id") ?: docId.trim().takeIf { it.isNotEmpty() } ?: return null
        val createdAt = map.getSafeLong("createdAt", 0L)
        return FolderItem(
            id = resolvedId,
            name = map.getSafeString("name", ""),
            isExpanded = map.getSafeBoolean("isExpanded", true),
            sortOrder = map.getSafeInt("sortOrder", 0),
            createdAt = createdAt,
            updatedAt = map.getSafeLong("updatedAt", createdAt)
        )
    }

    // --- 5. TagItem (/users/{userId}/tags/{tagId}) ---

    fun tagToMap(tag: TagItem): Map<String, Any?> = linkedMapOf(
        "id" to tag.id,
        "name" to tag.name,
        "colorHex" to tag.colorHex,
        "updatedAt" to tag.updatedAt
    )

    fun mapToTag(map: Map<String, Any?>?, docId: String = ""): TagItem? {
        if (map == null) return null
        val resolvedId = map.getNullableString("id") ?: docId.trim().takeIf { it.isNotEmpty() } ?: return null
        return TagItem(
            id = resolvedId,
            name = map.getSafeString("name", ""),
            colorHex = map.getSafeString("colorHex", "#3B7BF6").ifBlank { "#3B7BF6" },
            updatedAt = map.getSafeLong("updatedAt", 0L)
        )
    }

    // --- 6. FocusRecord (/users/{userId}/focusRecords/{recordId}) ---

    fun focusRecordToMap(record: FocusRecord): Map<String, Any?> = linkedMapOf(
        "id" to record.id,
        "taskId" to record.taskId,
        "taskTitle" to record.taskTitle,
        "projectId" to record.projectId,
        "startedAtEpochMillis" to record.startedAtEpochMillis,
        "durationMinutes" to record.durationMinutes,
        "isStopwatch" to record.isStopwatch,
        "sessionType" to record.sessionType,
        "endTimeEpochMillis" to record.endTimeEpochMillis,
        "durationSeconds" to record.durationSeconds,
        "wasCompleted" to record.wasCompleted,
        "dateKey" to record.dateKey,
        "updatedAtEpochMillis" to maxOf(record.endTimeEpochMillis, record.startedAtEpochMillis)
    )

    fun mapToFocusRecord(map: Map<String, Any?>?, docId: String = ""): FocusRecord? {
        if (map == null) return null
        val resolvedId = map.getNullableString("id") ?: docId.trim().takeIf { it.isNotEmpty() } ?: return null
        val startedAt = map.getSafeLong("startedAtEpochMillis", 0L)
        val durationMins = map.getSafeInt("durationMinutes", 0).coerceAtLeast(0)
        val defaultSecs = durationMins * 60
        val durationSecs = map.getSafeInt("durationSeconds", defaultSecs).let {
            if (it > 0) it else defaultSecs
        }
        val defaultEnd = startedAt + durationSecs * 1000L
        val endMillis = map.getSafeLong("endTimeEpochMillis", defaultEnd).let {
            if (it >= startedAt) it else defaultEnd
        }
        val rawDateKey = map.getSafeString("dateKey", "").trim()
        val computedDateKey = if (rawDateKey.isNotEmpty()) {
            rawDateKey
        } else if (startedAt > 0L) {
            SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date(startedAt))
        } else {
            ""
        }
        return FocusRecord(
            id = resolvedId,
            taskId = map.getNullableString("taskId"),
            taskTitle = map.getSafeString("taskTitle", "تركيز حر").ifBlank { "تركيز حر" },
            projectId = map.getNullableString("projectId"),
            startedAtEpochMillis = startedAt,
            durationMinutes = durationMins,
            isStopwatch = map.getSafeBoolean("isStopwatch", false),
            sessionType = map.getSafeString("sessionType", "FOCUS").ifBlank { "FOCUS" },
            endTimeEpochMillis = endMillis,
            durationSeconds = durationSecs,
            wasCompleted = map.getSafeBoolean("wasCompleted", true),
            dateKey = computedDateKey
        )
    }

    // --- 7. PlantedTree (/users/{userId}/plantedTrees/{treeId}) ---

    fun plantedTreeToMap(tree: PlantedTree): Map<String, Any?> = linkedMapOf(
        "id" to tree.id,
        "species" to tree.species.name,
        "plantedAtEpochMillis" to tree.plantedAtEpochMillis,
        "durationMinutes" to tree.durationMinutes
    )

    fun mapToPlantedTree(map: Map<String, Any?>?, docId: String = ""): PlantedTree? {
        if (map == null) return null
        val resolvedId = map.getNullableString("id") ?: docId.trim().takeIf { it.isNotEmpty() } ?: return null
        return PlantedTree(
            id = resolvedId,
            species = map.getSafeEnum("species", PlantSpecies.PINE),
            plantedAtEpochMillis = map.getSafeLong("plantedAtEpochMillis", 0L),
            durationMinutes = map.getSafeInt("durationMinutes", 25).coerceAtLeast(1)
        )
    }

    // --- 8. ForestState Summary (/users/{userId}/meta/forest) ---

    fun forestMetaToMap(forest: ForestState, updatedAtEpochMillis: Long = System.currentTimeMillis()): Map<String, Any?> = linkedMapOf(
        "sunlightPoints" to forest.sunlightPoints,
        "currentGrowthMinutes" to forest.currentGrowthMinutes,
        "activeSpecies" to forest.activeSpecies.name,
        "unlockedSpecies" to forest.unlockedSpecies.map { it.name }.distinct(),
        "currentDailyStreak" to forest.currentDailyStreak,
        "bestDailyStreak" to forest.bestDailyStreak,
        "harvestedTomatoes" to forest.harvestedTomatoes,
        "updatedAtEpochMillis" to updatedAtEpochMillis
    )

    fun mapToForestState(map: Map<String, Any?>?, plantedHistory: List<PlantedTree>): ForestState {
        if (map == null) {
            return ForestState(
                sunlightPoints = 0,
                currentGrowthMinutes = 0,
                activeSpecies = PlantSpecies.PINE,
                unlockedSpecies = listOf(PlantSpecies.PINE),
                plantedHistory = plantedHistory,
                currentDailyStreak = 0,
                bestDailyStreak = 0,
                harvestedTomatoes = 0
            )
        }
        val unlockedRaw = map.getSafeStringList("unlockedSpecies").mapNotNull { rawName ->
            PlantSpecies.entries.firstOrNull { it.name.equals(rawName, ignoreCase = true) }
        }
        val unlocked = (listOf(PlantSpecies.PINE) + unlockedRaw).distinct()
        val active = map.getSafeEnum("activeSpecies", PlantSpecies.PINE).let {
            if (it in unlocked) it else PlantSpecies.PINE
        }
        return ForestState(
            sunlightPoints = map.getSafeInt("sunlightPoints", 0).coerceAtLeast(0),
            currentGrowthMinutes = map.getSafeInt("currentGrowthMinutes", 0).coerceAtLeast(0),
            activeSpecies = active,
            unlockedSpecies = unlocked,
            plantedHistory = plantedHistory.sortedByDescending { it.plantedAtEpochMillis },
            currentDailyStreak = map.getSafeInt("currentDailyStreak", 0).coerceAtLeast(0),
            bestDailyStreak = map.getSafeInt("bestDailyStreak", 0).coerceAtLeast(0),
            harvestedTomatoes = map.getSafeInt("harvestedTomatoes", 0).coerceAtLeast(0)
        )
    }

    // --- 9. AppSettings (/users/{userId}/meta/settings) ---

    fun settingsToMap(settings: AppSettings): Map<String, Any?> = linkedMapOf(
        "pomodoroMinutes" to settings.pomodoroMinutes,
        "shortBreakMinutes" to settings.shortBreakMinutes,
        "longBreakMinutes" to settings.longBreakMinutes,
        "longBreakInterval" to settings.longBreakInterval,
        "autoStartBreaks" to settings.autoStartBreaks,
        "autoStartNextPomodoro" to settings.autoStartNextPomodoro,
        "disableBreaks" to settings.disableBreaks,
        "alarmEnabled" to settings.alarmEnabled,
        "enableTaskReminders" to settings.enableTaskReminders,
        "persistentTimerNotification" to settings.persistentTimerNotification,
        "alarmSoundAndVibration" to settings.alarmSoundAndVibration,
        "lockedInRecentsConfirmed" to settings.lockedInRecentsConfirmed,
        "hasPromptedPermissionsOnLaunch" to settings.hasPromptedPermissionsOnLaunch,
        "darkTheme" to settings.darkTheme,
        "accentColorHex" to settings.accentColorHex,
        "language" to settings.language.name,
        "whiteNoise" to settings.whiteNoise.name,
        "whiteNoiseVolume" to settings.whiteNoiseVolume.toDouble(),
        "strictBlockerEnabled" to settings.strictBlockerEnabled,
        "whitelistedPackages" to settings.whitelistedPackages.distinct().sorted(),
        "blockedPackages" to settings.blockedPackages.distinct().sorted(),
        "geminiModelId" to settings.geminiModelId,
        "geminiApiKey" to settings.geminiApiKey,
        "settingsUpdatedAt" to settings.settingsUpdatedAt
    )

    fun mapToSettings(map: Map<String, Any?>?): AppSettings {
        if (map == null) return AppSettings()
        val def = AppSettings()
        return AppSettings(
            pomodoroMinutes = map.getSafeInt("pomodoroMinutes", def.pomodoroMinutes).coerceIn(1, 180),
            shortBreakMinutes = map.getSafeInt("shortBreakMinutes", def.shortBreakMinutes).coerceIn(1, 90),
            longBreakMinutes = map.getSafeInt("longBreakMinutes", def.longBreakMinutes).coerceIn(1, 120),
            longBreakInterval = map.getSafeInt("longBreakInterval", def.longBreakInterval).coerceIn(1, 20),
            autoStartBreaks = map.getSafeBoolean("autoStartBreaks", def.autoStartBreaks),
            autoStartNextPomodoro = map.getSafeBoolean("autoStartNextPomodoro", def.autoStartNextPomodoro),
            disableBreaks = map.getSafeBoolean("disableBreaks", def.disableBreaks),
            alarmEnabled = map.getSafeBoolean("alarmEnabled", def.alarmEnabled),
            enableTaskReminders = map.getSafeBoolean("enableTaskReminders", def.enableTaskReminders),
            persistentTimerNotification = map.getSafeBoolean("persistentTimerNotification", def.persistentTimerNotification),
            alarmSoundAndVibration = map.getSafeBoolean("alarmSoundAndVibration", def.alarmSoundAndVibration),
            lockedInRecentsConfirmed = map.getSafeBoolean("lockedInRecentsConfirmed", def.lockedInRecentsConfirmed),
            hasPromptedPermissionsOnLaunch = map.getSafeBoolean("hasPromptedPermissionsOnLaunch", def.hasPromptedPermissionsOnLaunch),
            darkTheme = map.getSafeBoolean("darkTheme", def.darkTheme),
            accentColorHex = map.getSafeString("accentColorHex", def.accentColorHex).ifBlank { def.accentColorHex },
            language = map.getSafeEnum("language", def.language),
            whiteNoise = map.getSafeEnum("whiteNoise", def.whiteNoise),
            whiteNoiseVolume = map.getSafeFloat("whiteNoiseVolume", def.whiteNoiseVolume).coerceIn(0f, 1f),
            strictBlockerEnabled = map.getSafeBoolean("strictBlockerEnabled", def.strictBlockerEnabled),
            whitelistedPackages = map.getSafeStringList("whitelistedPackages").distinct().sorted(),
            blockedPackages = map.getSafeStringList("blockedPackages").distinct().sorted(),
            geminiModelId = map.getSafeString("geminiModelId", def.geminiModelId).ifBlank { def.geminiModelId },
            geminiApiKey = map.getSafeString("geminiApiKey", def.geminiApiKey),
            settingsUpdatedAt = map.getSafeLong("settingsUpdatedAt", 0L).coerceAtLeast(0L)
        )
    }

    // --- 10. PersistedTimerState (/users/{userId}/meta/timer) ---

    fun persistedTimerToMap(
        timer: PersistedTimerState,
        updatedAtEpochMillis: Long = System.currentTimeMillis()
    ): Map<String, Any?> = linkedMapOf(
        "activeTaskId" to timer.activeTaskId,
        "phase" to timer.phase.name,
        "countMode" to timer.countMode.name,
        "isRunning" to timer.isRunning,
        "hasStarted" to timer.hasStarted,
        "strictMode" to timer.strictMode,
        "totalPhaseSeconds" to timer.totalPhaseSeconds,
        "remainingSeconds" to timer.remainingSeconds,
        "stopwatchSeconds" to timer.stopwatchSeconds,
        "timerEndTimeEpochMillis" to timer.timerEndTimeEpochMillis,
        "stopwatchStartTimeEpochMillis" to timer.stopwatchStartTimeEpochMillis,
        "cycleCount" to timer.cycleCount,
        "updatedAtEpochMillis" to updatedAtEpochMillis
    )

    fun mapToPersistedTimer(map: Map<String, Any?>?): PersistedTimerState? {
        if (map == null || map.isEmpty()) return null
        val def = PersistedTimerState()
        return PersistedTimerState(
            activeTaskId = map.getNullableString("activeTaskId"),
            phase = map.getSafeEnum("phase", def.phase),
            countMode = map.getSafeEnum("countMode", def.countMode),
            isRunning = map.getSafeBoolean("isRunning", false),
            hasStarted = map.getSafeBoolean("hasStarted", false),
            strictMode = map.getSafeBoolean("strictMode", false),
            totalPhaseSeconds = map.getSafeInt("totalPhaseSeconds", def.totalPhaseSeconds).coerceAtLeast(60),
            remainingSeconds = map.getSafeInt("remainingSeconds", def.remainingSeconds).coerceAtLeast(0),
            stopwatchSeconds = map.getSafeInt("stopwatchSeconds", 0).coerceAtLeast(0),
            timerEndTimeEpochMillis = map.getNullableLong("timerEndTimeEpochMillis"),
            stopwatchStartTimeEpochMillis = map.getNullableLong("stopwatchStartTimeEpochMillis"),
            cycleCount = map.getSafeInt("cycleCount", 0).coerceAtLeast(0)
        )
    }

    // --- 11. CloudTombstone (/users/{userId}/tombstones/{entityId}) ---

    fun tombstoneToMap(tombstone: CloudTombstone): Map<String, Any?> = linkedMapOf(
        "id" to tombstone.id,
        "entityType" to tombstone.entityType,
        "deletedAtEpochMillis" to tombstone.deletedAtEpochMillis
    )

    fun mapToTombstone(map: Map<String, Any?>?, docId: String = ""): CloudTombstone? {
        if (map == null) return null
        val resolvedId = map.getNullableString("id") ?: docId.trim().takeIf { it.isNotEmpty() } ?: return null
        return CloudTombstone(
            id = resolvedId,
            entityType = map.getSafeString("entityType", CloudTombstone.TYPE_ITEM).ifBlank { CloudTombstone.TYPE_ITEM },
            deletedAtEpochMillis = map.getSafeLong("deletedAtEpochMillis", 0L).coerceAtLeast(0L)
        )
    }
}
