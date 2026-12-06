package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.CloudSmartMergeEngine
import com.example.cloud.CloudSyncStatus
import com.example.cloud.CloudTombstone
import com.example.cloud.CloudUserProfile
import com.example.cloud.FirestoreMappers
import com.example.data.DateUtils
import com.example.data.SeedData
import com.example.model.AppBackupState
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
import com.example.viewmodel.FocusTodoViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudSyncAndFirestoreSchemaTest {

    @Test
    fun `type-safe FirestoreMappers roundtrip preserves every model field and handles Firestore 64-bit Long and Double types`() {
        val sub1 = SubtaskItem(
            id = "sub_a",
            title = "قراءة الفصل الأول",
            isDone = true,
            parentTaskId = "task_full_1",
            sortOrder = 0,
            createdAt = 10_000L,
            updatedAt = 12_000L
        )
        val task = TaskItem(
            id = "task_full_1",
            title = "مراجعة الفيزياء",
            projectId = "proj_study",
            tagIds = listOf("tag_imp", "tag_rev"),
            priority = TaskPriority.HIGH,
            estimatedPomodoros = 4,
            completedPomodoros = 2,
            customPomodoroMinutes = 45,
            elapsedFocusMinutes = 90,
            dueDateEpochDay = 20795L,
            isSomeday = false,
            isEvent = true,
            reminderTime = "18:30",
            recurrence = RecurrenceRule.WEEKLY,
            notes = "حل التمارين الشاملة",
            subtasks = listOf(sub1),
            isCompleted = false,
            completedAtEpochMillis = null,
            createdAtEpochMillis = 10_000L,
            updatedAtEpochMillis = 15_000L,
            sortOrder = 3
        )

        // Simulate Firestore converting all Ints -> Long and Floats -> Double on storage
        val taskMapFromFirestore: Map<String, Any?> = FirestoreMappers.taskToMap(task).mapValues { (_, v) ->
            when (v) {
                is Int -> v.toLong()
                is Float -> v.toDouble()
                else -> v
            }
        }
        val roundtripTask = FirestoreMappers.mapToTask(taskMapFromFirestore, task.id)
        assertNotNull(roundtripTask)
        assertEquals(task, roundtripTask)

        val project = ProjectItem(
            id = "proj_custom_1",
            name = "مشروع التخرج",
            colorHex = "#10B981",
            folderId = "folder_acad",
            isArchived = false,
            iconName = "folder",
            sortOrder = 2,
            isDefault = false,
            createdAt = 5_000L,
            updatedAt = 8_000L
        )
        val projMap = FirestoreMappers.projectToMap(project).mapValues { (_, v) -> if (v is Int) v.toLong() else v }
        assertEquals(project, FirestoreMappers.mapToProject(projMap, project.id))

        val folder = FolderItem(
            id = "folder_custom_1",
            name = "مجلد الأبحاث",
            isExpanded = false,
            sortOrder = 1,
            createdAt = 3_000L,
            updatedAt = 4_000L
        )
        val folderMap = FirestoreMappers.folderToMap(folder).mapValues { (_, v) -> if (v is Int) v.toLong() else v }
        assertEquals(folder, FirestoreMappers.mapToFolder(folderMap, folder.id))

        val tag = TagItem(id = "tag_c1", name = "عاجل", colorHex = "#EF4444", updatedAt = 9_000L)
        assertEquals(tag, FirestoreMappers.mapToTag(FirestoreMappers.tagToMap(tag), tag.id))

        val record = FocusRecord(
            id = "rec_101",
            taskId = task.id,
            taskTitle = task.title,
            projectId = project.id,
            startedAtEpochMillis = 1_796_000_000_000L,
            durationMinutes = 45,
            isStopwatch = false,
            sessionType = "FOCUS",
            endTimeEpochMillis = 1_796_002_700_000L,
            durationSeconds = 2700,
            wasCompleted = true,
            dateKey = "2026-12-06"
        )
        val recMap = FirestoreMappers.focusRecordToMap(record).mapValues { (_, v) -> if (v is Int) v.toLong() else v }
        assertEquals(record, FirestoreMappers.mapToFocusRecord(recMap, record.id))

        val tree = PlantedTree(
            id = "tree_101",
            species = PlantSpecies.CHERRY_BLOSSOM,
            plantedAtEpochMillis = 1_796_002_700_000L,
            durationMinutes = 45
        )
        val treeMap = FirestoreMappers.plantedTreeToMap(tree).mapValues { (_, v) -> if (v is Int) v.toLong() else v }
        assertEquals(tree, FirestoreMappers.mapToPlantedTree(treeMap, tree.id))

        val forest = ForestState(
            sunlightPoints = 2400,
            currentGrowthMinutes = 45,
            activeSpecies = PlantSpecies.CHERRY_BLOSSOM,
            unlockedSpecies = listOf(PlantSpecies.PINE, PlantSpecies.CHERRY_BLOSSOM),
            plantedHistory = listOf(tree),
            currentDailyStreak = 5,
            bestDailyStreak = 9
        )
        val forestMap = FirestoreMappers.forestMetaToMap(forest, 20_000L).mapValues { (_, v) -> if (v is Int) v.toLong() else v }
        assertEquals(forest, FirestoreMappers.mapToForestState(forestMap, listOf(tree)))

        val settings = AppSettings(
            pomodoroMinutes = 50,
            shortBreakMinutes = 10,
            longBreakMinutes = 20,
            longBreakInterval = 3,
            autoStartBreaks = true,
            autoStartNextPomodoro = false,
            disableBreaks = false,
            alarmEnabled = true,
            enableTaskReminders = true,
            persistentTimerNotification = true,
            alarmSoundAndVibration = true,
            lockedInRecentsConfirmed = true,
            hasPromptedPermissionsOnLaunch = true,
            darkTheme = true,
            accentColorHex = "#3B7BF6",
            language = AppLanguage.AR,
            whiteNoise = WhiteNoiseType.RAIN,
            whiteNoiseVolume = 0.75f,
            strictBlockerEnabled = true,
            whitelistedPackages = listOf("com.google.android.calculator", "com.whatsapp"),
            blockedPackages = listOf("com.zhiliaoapp.musically"),
            geminiModelId = "gemini-2.5-pro",
            geminiApiKey = "AIzaTestKey",
            settingsUpdatedAt = 55_000L
        )
        val settingsMap = FirestoreMappers.settingsToMap(settings).mapValues { (_, v) -> if (v is Int) v.toLong() else v }
        assertEquals(settings, FirestoreMappers.mapToSettings(settingsMap))

        val timer = PersistedTimerState(
            activeTaskId = task.id,
            phase = TimerPhase.SHORT_BREAK,
            countMode = TimerCountMode.COUNTDOWN,
            isRunning = false,
            hasStarted = true,
            strictMode = true,
            totalPhaseSeconds = 600,
            remainingSeconds = 420,
            stopwatchSeconds = 0,
            timerEndTimeEpochMillis = null,
            stopwatchStartTimeEpochMillis = null,
            cycleCount = 2
        )
        val timerMap = FirestoreMappers.persistedTimerToMap(timer, 55_000L).mapValues { (_, v) -> if (v is Int) v.toLong() else v }
        assertEquals(timer, FirestoreMappers.mapToPersistedTimer(timerMap))

        val stats = ExportedFocusStats(
            totalFocusMinutes = 150,
            totalFocusSeconds = 9000,
            totalPomodoroSessions = 3,
            totalCompletedTasks = 5,
            totalActiveTasks = 2,
            totalSubtasks = 4,
            completedSubtasks = 3,
            dailyMinutesByDateKey = mapOf("2026-12-06" to 150)
        )
        val profile = CloudUserProfile("uid_123", "user@example.com", "Zohayr", null)
        val userDoc = FirestoreMappers.userProfileToMap(profile, stats, 60_000L)
        @Suppress("UNCHECKED_CAST")
        val parsedStats = FirestoreMappers.mapToFocusStats(userDoc["focusStats"] as? Map<String, Any?>)
        assertEquals(stats, parsedStats)
    }

    @Test
    fun `missing, null, or malformed cloud document fields deserialize safely with defaults and zero crashes`() {
        val sparseTaskMap = mapOf<String, Any?>(
            "title" to null,
            "priority" to "UNKNOWN_FUTURE_PRIORITY",
            "estimatedPomodoros" to null,
            "completedPomodoros" to -5L,
            "recurrence" to "YEARLY_UNSUPPORTED",
            "subtasks" to listOf(null, mapOf("title" to "Sub", "isDone" to "true")),
            "tagIds" to listOf(null, "tag_imp", "")
        )
        val parsedTask = FirestoreMappers.mapToTask(sparseTaskMap, docId = "sparse_doc_1")
        assertNotNull(parsedTask)
        assertEquals("sparse_doc_1", parsedTask!!.id)
        assertEquals("", parsedTask.title)
        assertEquals(TaskPriority.NONE, parsedTask.priority)
        assertEquals(1, parsedTask.estimatedPomodoros)
        assertEquals(0, parsedTask.completedPomodoros)
        assertEquals(RecurrenceRule.NONE, parsedTask.recurrence)
        assertEquals(listOf("tag_imp"), parsedTask.tagIds)
        assertEquals(1, parsedTask.subtasks.size)
        assertTrue(parsedTask.subtasks.first().isDone)

        val emptySettings = FirestoreMappers.mapToSettings(mapOf("language" to "FRENCH_UNSUPPORTED", "whiteNoiseVolume" to Double.NaN))
        assertEquals(AppLanguage.AR, emptySettings.language)
        assertEquals(0.6f, emptySettings.whiteNoiseVolume)

        val emptyForest = FirestoreMappers.mapToForestState(mapOf("activeSpecies" to "FUTURE_TREE"), emptyList())
        assertEquals(PlantSpecies.PINE, emptyForest.activeSpecies)
        assertTrue(emptyForest.unlockedSpecies.contains(PlantSpecies.PINE))
    }

    @Test
    fun `guest mode launch and offline local edits work with zero crashes when user is not signed in`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = FocusTodoViewModel(app)
        vm.resetDemoData()

        assertEquals(CloudSyncStatus.SIGNED_OUT, vm.uiState.value.cloudSync.status)
        assertFalse(vm.uiState.value.cloudSync.isSignedIn)
        assertNull(vm.uiState.value.cloudSync.user)

        vm.addTask(
            title = "مهمة في وضع الضيف بدون إنترنت",
            estimatedPomodoros = 3,
            dueDateEpochDay = DateUtils.todayEpochDay(),
            isSomeday = false,
            isEvent = false,
            priority = TaskPriority.MEDIUM,
            projectId = "proj_study",
            tagIds = listOf("tag_imp"),
            reminderTime = null
        )
        assertTrue(vm.uiState.value.data.tasks.any { it.title == "مهمة في وضع الضيف بدون إنترنت" })
    }

    @Test
    fun `first sign-in smart merge preserves 100 percent of local data, resolves conflicts by timestamp, and honors tombstones`() {
        val baseSeed = SeedData.createInitialState()

        // Scenario A: Existing rich local state + completely empty cloud account -> zero data loss or duplicates
        val localRichState = baseSeed.copy(
            tasks = listOf(
                TaskItem(id = "local_t1", title = "مهمة محلية 1", completedPomodoros = 3, updatedAtEpochMillis = 5_000L),
                TaskItem(id = "local_t2", title = "مهمة محلية 2", completedPomodoros = 1, updatedAtEpochMillis = 6_000L)
            ),
            settings = baseSeed.settings.copy(
                pomodoroMinutes = 45,
                whitelistedPackages = listOf("com.whatsapp"),
                settingsUpdatedAt = 7_000L
            )
        )
        val emptyCloudState = AppBackupState()

        val firstSignInMerge = CloudSmartMergeEngine.mergeLocalAndCloud(
            localState = localRichState,
            localDeletedIds = setOf("deleted_local_old"),
            cloudState = emptyCloudState,
            cloudTombstones = emptyMap(),
            nowMillis = 10_000L
        )
        assertEquals(2, firstSignInMerge.mergedState.tasks.size)
        assertEquals(45, firstSignInMerge.mergedState.settings.pomodoroMinutes)
        assertEquals(listOf("com.whatsapp"), firstSignInMerge.mergedState.settings.whitelistedPackages)
        assertEquals(1, firstSignInMerge.tombstonesToPush.size)
        assertEquals("deleted_local_old", firstSignInMerge.tombstonesToPush.first().id)

        // Scenario B: Fresh empty install signing into non-empty cloud account -> cloud customized default project & data win
        val freshInstallLocal = SeedData.createInitialState() // freshly minted timestamps on SeedData projects
        val existingCloud = baseSeed.copy(
            projects = baseSeed.projects.map {
                if (it.id == "proj_study") it.copy(name = "الدراسة الجامعية المتقدمة 🎓", colorHex = "#10B981", updatedAt = 1_000L)
                else it.copy(updatedAt = 1_000L)
            },
            tasks = listOf(
                TaskItem(id = "cloud_t1", title = "مهمة سحابية محفوظة", updatedAtEpochMillis = 2_000L),
                TaskItem(id = "cloud_deleted_elsewhere", title = "مهمة محذوفة", updatedAtEpochMillis = 1_500L)
            ),
            settings = AppSettings(pomodoroMinutes = 50, settingsUpdatedAt = 3_000L)
        )
        val cloudTombstones = mapOf(
            "cloud_deleted_elsewhere" to CloudTombstone("cloud_deleted_elsewhere", "TASK", deletedAtEpochMillis = 2_500L)
        )

        val freshRestoreMerge = CloudSmartMergeEngine.mergeLocalAndCloud(
            localState = freshInstallLocal,
            localDeletedIds = emptySet(),
            cloudState = existingCloud,
            cloudTombstones = cloudTombstones,
            nowMillis = 20_000L
        )
        assertEquals(1, freshRestoreMerge.mergedState.tasks.size)
        assertEquals("cloud_t1", freshRestoreMerge.mergedState.tasks.first().id)
        assertEquals(
            "الدراسة الجامعية المتقدمة 🎓",
            freshRestoreMerge.mergedState.projects.first { it.id == "proj_study" }.name
        )
        assertEquals(50, freshRestoreMerge.mergedState.settings.pomodoroMinutes)
    }
}
