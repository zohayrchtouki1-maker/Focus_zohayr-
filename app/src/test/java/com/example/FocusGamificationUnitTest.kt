package com.example

import com.example.data.BackupSmartMerger
import com.example.data.DateUtils
import com.example.data.FocusGamification
import com.example.model.AppBackupState
import com.example.model.AppLanguage
import com.example.model.FocusRecord
import com.example.model.ForestState
import com.example.model.ProjectItem
import com.example.model.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusGamificationUnitTest {

    @Test
    fun harvestedTomatoesAndLevelProgressionWorkCorrectly() {
        val today = DateUtils.todayEpochDay()
        val records = (0 until 26).map { idx ->
            FocusRecord(
                id = "rec_$idx",
                taskId = null,
                taskTitle = "Session $idx",
                projectId = "proj_study",
                startedAtEpochMillis = DateUtils.millisFromEpochDay(today),
                durationMinutes = 25,
                wasCompleted = true
            )
        }
        val state = ForestState(harvestedTomatoes = 10)

        val effective = FocusGamification.effectiveHarvestedTomatoes(state, records)
        assertEquals(26, effective)

        val levelInfo = FocusGamification.computeUserLevel(effective, AppLanguage.AR)
        assertEquals(3, levelInfo.level)
        assertEquals("خبير التركيز", levelInfo.title)
        assertTrue(levelInfo.badgeLabel.contains("المستوى 3"))
    }

    @Test
    fun focusStreaksComputeConsecutiveDaysAndBestStreak() {
        val today = DateUtils.todayEpochDay()
        val records = listOf(
            FocusRecord(id = "r1", taskTitle = "Focus", startedAtEpochMillis = DateUtils.millisFromEpochDay(today), durationMinutes = 25, wasCompleted = true),
            FocusRecord(id = "r2", taskTitle = "Focus", startedAtEpochMillis = DateUtils.millisFromEpochDay(today - 1), durationMinutes = 25, wasCompleted = true),
            FocusRecord(id = "r3", taskTitle = "Focus", startedAtEpochMillis = DateUtils.millisFromEpochDay(today - 2), durationMinutes = 25, wasCompleted = true),
            // Gap on today - 3
            FocusRecord(id = "r4", taskTitle = "Focus", startedAtEpochMillis = DateUtils.millisFromEpochDay(today - 5), durationMinutes = 25, wasCompleted = true),
            FocusRecord(id = "r5", taskTitle = "Focus", startedAtEpochMillis = DateUtils.millisFromEpochDay(today - 6), durationMinutes = 25, wasCompleted = true),
            FocusRecord(id = "r6", taskTitle = "Focus", startedAtEpochMillis = DateUtils.millisFromEpochDay(today - 7), durationMinutes = 25, wasCompleted = true),
            FocusRecord(id = "r7", taskTitle = "Focus", startedAtEpochMillis = DateUtils.millisFromEpochDay(today - 8), durationMinutes = 25, wasCompleted = true)
        )
        val (current, best) = FocusGamification.effectiveStreaks(ForestState(), records)
        assertEquals(3, current)
        assertEquals(4, best)
    }

    @Test
    fun dailyProgressAndCategoryDistributionAggregateRealData() {
        val today = DateUtils.todayEpochDay()
        val todayMillis = DateUtils.millisFromEpochDay(today) + 3_600_000L
        val tasks = listOf(
            TaskItem(id = "t1", title = "Study Math", dueDateEpochDay = today, isCompleted = true, completedAtEpochMillis = todayMillis),
            TaskItem(id = "t2", title = "Read Book", dueDateEpochDay = today, isCompleted = true, completedAtEpochMillis = todayMillis),
            TaskItem(id = "t3", title = "Write Report", dueDateEpochDay = today, isCompleted = false)
        )
        val projects = listOf(
            ProjectItem(id = "p_study", name = "الدراسة", colorHex = "#E63946"),
            ProjectItem(id = "p_work", name = "العمل", colorHex = "#FF6B4A")
        )
        val records = listOf(
            FocusRecord(id = "r1", taskId = "t1", taskTitle = "Study Math", projectId = "p_study", startedAtEpochMillis = todayMillis, durationMinutes = 60, wasCompleted = true),
            FocusRecord(id = "r2", taskId = "t2", taskTitle = "Read Book", projectId = "p_work", startedAtEpochMillis = todayMillis, durationMinutes = 40, wasCompleted = true)
        )

        val progress = FocusGamification.computeDailyProgress(tasks, records, today)
        assertEquals(2, progress.completedToday)
        assertEquals(3, progress.totalToday)
        assertEquals(67, progress.percentage)
        assertEquals(2, progress.earnedTomatoesToday)
        assertEquals(100, progress.focusedMinutesToday)

        val distribution = FocusGamification.computeCategoryDistribution(records, projects, AppLanguage.AR)
        assertEquals(2, distribution.size)
        assertEquals("الدراسة", distribution[0].name)
        assertEquals(60, distribution[0].percentage)
        assertEquals("العمل", distribution[1].name)
        assertEquals(40, distribution[1].percentage)

        val insight = FocusGamification.generateDynamicAnalyticsInsight(
            allRecords = records,
            projects = projects,
            currentStreak = 3,
            bestStreak = 5,
            language = AppLanguage.AR,
            userName = "زهير"
        )
        assertTrue(insight.contains("الدراسة"))
        assertTrue(insight.contains("60%"))
        assertTrue(insight.contains("3 أيام"))
    }

    @Test
    fun backupSmartMergerPreservesHarvestedTomatoes() {
        val current = AppBackupState(
            forestState = ForestState(sunlightPoints = 100, harvestedTomatoes = 12)
        )
        val incoming = AppBackupState(
            forestState = ForestState(sunlightPoints = 250, harvestedTomatoes = 42)
        )
        val merged = BackupSmartMerger.smartMerge(current, incoming)
        assertEquals(42, merged.forestState.harvestedTomatoes)
        assertEquals(250, merged.forestState.sunlightPoints)
    }

    @Test
    fun levelsRoadmapAndAchievementsReflectRealPersistedStats() {
        val today = DateUtils.todayEpochDay()
        // 30 completed 25-minute sessions across 4 consecutive days
        val records = (0 until 30).map { idx ->
            val dayOffset = idx % 4
            FocusRecord(
                id = "r_$idx",
                taskTitle = "Deep work $idx",
                startedAtEpochMillis = DateUtils.millisFromEpochDay(today - dayOffset) + 1_000L,
                durationMinutes = 25,
                wasCompleted = true
            )
        }
        val tasks = (0 until 16).map { idx ->
            TaskItem(id = "task_$idx", title = "Task $idx", isCompleted = true)
        }
        val forestState = ForestState(harvestedTomatoes = 30)

        val levelInfo = FocusGamification.computeUserLevel(30, AppLanguage.AR)
        assertEquals(3, levelInfo.level)
        assertEquals(4, levelInfo.nextLevelNumber)
        assertEquals(20, levelInfo.remainingToNextLevel) // 50 - 30 = 20

        val roadmap = FocusGamification.getLevelsRoadmap(30, AppLanguage.AR)
        assertEquals(5, roadmap.size)
        assertTrue(roadmap[0].isUnlocked && !roadmap[0].isCurrent)
        assertTrue(roadmap[1].isUnlocked && !roadmap[1].isCurrent)
        assertTrue(roadmap[2].isUnlocked && roadmap[2].isCurrent)
        assertTrue(!roadmap[3].isUnlocked && !roadmap[3].isCurrent)
        assertTrue(!roadmap[4].isUnlocked && !roadmap[4].isCurrent)

        val achievements = FocusGamification.computeAchievements(
            forestState = forestState,
            focusRecords = records,
            tasks = tasks,
            language = AppLanguage.AR
        )
        val byId = achievements.associateBy { it.id }
        assertTrue(byId["first_session"]!!.isUnlocked)
        assertTrue(byId["streak_3"]!!.isUnlocked)
        assertTrue(byId["sessions_10"]!!.isUnlocked)
        assertTrue(byId["focus_10h"]!!.isUnlocked) // 30 * 25 = 750 mins > 600 mins
        assertTrue(!byId["streak_7"]!!.isUnlocked) // best streak is 4
        assertTrue(!byId["harvest_50"]!!.isUnlocked) // 30 < 50
        assertTrue(byId["tasks_15"]!!.isUnlocked) // 16 >= 15

        assertEquals(
            "zohayr chtouki",
            FocusGamification.resolveDisplayName("", "zohayr chtouki", AppLanguage.AR)
        )
        assertEquals(
            "زهير",
            FocusGamification.resolveDisplayName("زهير", "zohayr chtouki", AppLanguage.AR)
        )
    }
}
