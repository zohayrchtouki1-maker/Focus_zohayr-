package com.example.data

import com.example.model.AppLanguage
import com.example.model.FocusRecord
import com.example.model.ForestState
import com.example.model.ProjectItem
import com.example.model.TaskItem
import java.util.Calendar
import kotlin.math.roundToInt

data class UserLevelInfo(
    val level: Int,
    val title: String,
    val badgeLabel: String,
    val nextLevelTomatoes: Int?,
    val progressToNext: Float
)

data class DailyProgressSummary(
    val completedToday: Int,
    val totalToday: Int,
    val percentage: Int,
    val earnedTomatoesToday: Int,
    val focusedMinutesToday: Int
)

data class CategoryDistributionItem(
    val id: String,
    val name: String,
    val minutes: Int,
    val percentage: Int,
    val colorIndex: Int
)

data class PeriodComparisonSummary(
    val currentMinutes: Int,
    val previousMinutes: Int,
    val deltaPercent: Int?
)

object FocusGamification {

    fun effectiveHarvestedTomatoes(
        forestState: ForestState,
        focusRecords: List<FocusRecord>
    ): Int {
        val fromRecords = focusRecords.count { it.wasCompleted && it.durationMinutes >= 1 }
        return maxOf(forestState.harvestedTomatoes, fromRecords)
    }

    fun effectiveStreaks(
        forestState: ForestState,
        focusRecords: List<FocusRecord>
    ): Pair<Int, Int> {
        val (computedCurrent, computedBest) = BackupSmartMerger.computeDailyStreaks(focusRecords)
        val current = if (focusRecords.isNotEmpty()) computedCurrent else forestState.currentDailyStreak
        val best = maxOf(computedBest, current, forestState.bestDailyStreak)
        return current to best
    }

    fun computeUserLevel(harvestedTomatoes: Int, language: AppLanguage): UserLevelInfo {
        val count = harvestedTomatoes.coerceAtLeast(0)
        val (level, minT, maxT, ar, en, fr) = when {
            count < 10 -> LevelTier(1, 0, 10, "مبتدئ التركيز", "Focus Starter", "Débutant Focus")
            count < 25 -> LevelTier(2, 10, 25, "مثابر", "Persistent", "Persévérant")
            count < 50 -> LevelTier(3, 25, 50, "خبير التركيز", "Focus Expert", "Expert Focus")
            count < 100 -> LevelTier(4, 50, 100, "سيد الإنتاجية", "Productivity Master", "Maître Productivité")
            else -> LevelTier(5, 100, null, "أسطورة التركيز", "Focus Legend", "Légende Focus")
        }
        val title = when (language) {
            AppLanguage.AR -> ar
            AppLanguage.EN -> en
            AppLanguage.FR -> fr
        }
        val badgeLabel = when (language) {
            AppLanguage.AR -> "المستوى $level • $title"
            AppLanguage.EN -> "Level $level • $title"
            AppLanguage.FR -> "Niveau $level • $title"
        }
        val progress = if (maxT == null) {
            1f
        } else {
            ((count - minT).toFloat() / (maxT - minT).coerceAtLeast(1)).coerceIn(0f, 1f)
        }
        return UserLevelInfo(
            level = level,
            title = title,
            badgeLabel = badgeLabel,
            nextLevelTomatoes = maxT,
            progressToNext = progress
        )
    }

    private data class LevelTier(
        val level: Int,
        val minT: Int,
        val maxT: Int?,
        val ar: String,
        val en: String,
        val fr: String
    )

    fun computeDailyProgress(
        tasks: List<TaskItem>,
        focusRecords: List<FocusRecord>,
        todayEpochDay: Long = DateUtils.todayEpochDay()
    ): DailyProgressSummary {
        // Tasks scheduled for today (including overdue active ones) OR completed today
        val todayRelevantTasks = tasks.filter { task ->
            val due = task.dueDateEpochDay
            val completedToday = task.isCompleted && task.completedAtEpochMillis != null &&
                DateUtils.epochDayFromMillis(task.completedAtEpochMillis) == todayEpochDay
            val dueTodayOrOverdueActive = !task.isCompleted && due != null && due <= todayEpochDay
            val dueTodayCompleted = task.isCompleted && due == todayEpochDay
            completedToday || dueTodayOrOverdueActive || dueTodayCompleted
        }

        val completedToday = todayRelevantTasks.count { it.isCompleted }
        val totalToday = todayRelevantTasks.size
        val pct = if (totalToday > 0) {
            ((completedToday * 100f) / totalToday).roundToInt().coerceIn(0, 100)
        } else {
            0
        }

        val todayRecords = focusRecords.filter {
            DateUtils.epochDayFromMillis(it.startedAtEpochMillis) == todayEpochDay && it.wasCompleted
        }
        val earnedTomatoes = todayRecords.size
        val focusedMinutes = todayRecords.sumOf { it.durationMinutes }

        return DailyProgressSummary(
            completedToday = completedToday,
            totalToday = totalToday,
            percentage = pct,
            earnedTomatoesToday = earnedTomatoes,
            focusedMinutesToday = focusedMinutes
        )
    }

    fun computeCategoryDistribution(
        records: List<FocusRecord>,
        projects: List<ProjectItem>,
        language: AppLanguage
    ): List<CategoryDistributionItem> {
        val totalMinutes = records.sumOf { it.durationMinutes }
        if (totalMinutes <= 0) return emptyList()

        val projectById = projects.associateBy { it.id }
        val generalLabel = when (language) {
            AppLanguage.AR -> "تركيز عام"
            AppLanguage.EN -> "General Focus"
            AppLanguage.FR -> "Focus Général"
        }

        val grouped = records.groupBy { it.projectId ?: "__general__" }
        val sorted = grouped.entries
            .map { (key, recs) ->
                val mins = recs.sumOf { it.durationMinutes }
                val name = if (key == "__general__") generalLabel else (projectById[key]?.name ?: generalLabel)
                Triple(key, name, mins)
            }
            .filter { it.third > 0 }
            .sortedByDescending { it.third }

        // Keep top 4 and fold any remaining into "أخرى" if > 5
        val condensed = if (sorted.size <= 5) {
            sorted
        } else {
            val top = sorted.take(4)
            val restMins = sorted.drop(4).sumOf { it.third }
            val otherLabel = when (language) {
                AppLanguage.AR -> "مجالات أخرى"
                AppLanguage.EN -> "Other"
                AppLanguage.FR -> "Autres"
            }
            top + Triple("__other__", otherLabel, restMins)
        }

        return condensed.mapIndexed { idx, (id, name, mins) ->
            val pct = ((mins * 100f) / totalMinutes).roundToInt().coerceIn(1, 100)
            CategoryDistributionItem(
                id = id,
                name = name,
                minutes = mins,
                percentage = pct,
                colorIndex = idx
            )
        }
    }

    fun computePeriodComparison(
        allRecords: List<FocusRecord>,
        currentStartDay: Long,
        currentEndDay: Long
    ): PeriodComparisonSummary {
        val spanDays = (currentEndDay - currentStartDay + 1L).coerceAtLeast(1L)
        val prevEndDay = currentStartDay - 1L
        val prevStartDay = prevEndDay - spanDays + 1L

        val currentMins = allRecords.filter {
            val d = DateUtils.epochDayFromMillis(it.startedAtEpochMillis)
            d in currentStartDay..currentEndDay
        }.sumOf { it.durationMinutes }

        val prevMins = allRecords.filter {
            val d = DateUtils.epochDayFromMillis(it.startedAtEpochMillis)
            d in prevStartDay..prevEndDay
        }.sumOf { it.durationMinutes }

        val delta = when {
            prevMins > 0 -> (((currentMins - prevMins) * 100f) / prevMins).roundToInt()
            currentMins > 0 -> 100
            else -> null
        }
        return PeriodComparisonSummary(
            currentMinutes = currentMins,
            previousMinutes = prevMins,
            deltaPercent = delta
        )
    }

    fun formatDurationCompact(minutes: Int, language: AppLanguage): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when (language) {
            AppLanguage.AR -> when {
                h > 0 && m > 0 -> "${h}س ${m}د"
                h > 0 -> "${h}س"
                else -> "${m}د"
            }
            AppLanguage.EN, AppLanguage.FR -> when {
                h > 0 && m > 0 -> "${h}h ${m}m"
                h > 0 -> "${h}h"
                else -> "${m}m"
            }
        }
    }

    fun getDynamicGreeting(language: AppLanguage, userName: String): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val cleanName = userName.trim()
        val greeting = when (language) {
            AppLanguage.AR -> when (hour) {
                in 5..11 -> "صباح الخير"
                in 12..16 -> "طاب يومك"
                else -> "مساء الخير"
            }
            AppLanguage.EN -> when (hour) {
                in 5..11 -> "Good morning"
                in 12..16 -> "Good afternoon"
                else -> "Good evening"
            }
            AppLanguage.FR -> when (hour) {
                in 5..17 -> "Bonjour"
                else -> "Bonsoir"
            }
        }
        return if (cleanName.isNotEmpty()) "$greeting، $cleanName" else greeting
    }

    fun generateDynamicAnalyticsInsight(
        allRecords: List<FocusRecord>,
        projects: List<ProjectItem>,
        currentStreak: Int,
        bestStreak: Int,
        language: AppLanguage,
        userName: String
    ): String {
        val today = DateUtils.todayEpochDay()
        val weekStart = today - 6L
        val weekRecords = allRecords.filter {
            DateUtils.epochDayFromMillis(it.startedAtEpochMillis) in weekStart..today
        }
        val weekMins = weekRecords.sumOf { it.durationMinutes }
        val comparison = computePeriodComparison(allRecords, weekStart, today)
        val categories = computeCategoryDistribution(weekRecords, projects, language)
        val topCategory = categories.firstOrNull()
        val nameSuffix = userName.trim().takeIf { it.isNotEmpty() }?.let { " يا $it" } ?: ""

        if (weekMins == 0) {
            return when (language) {
                AppLanguage.AR -> "ابدأ أول جلسة تركيز اليوم$nameSuffix — حتى 25 دقيقة كافية لإشعال سلسلة تركيز جديدة وبناء زخم الأسبوع."
                AppLanguage.EN -> "Start your first focus session today — just 25 minutes is enough to ignite a new streak and build momentum."
                AppLanguage.FR -> "Lancez votre première session aujourd'hui — 25 minutes suffisent pour démarrer une nouvelle série."
            }
        }

        val formattedWeek = formatDurationCompact(weekMins, language)
        val trendTextAr = when {
            comparison.deltaPercent != null && comparison.deltaPercent > 5 ->
                "أداؤك ارتفع بنسبة ${comparison.deltaPercent}% مقارنة بالأسبوع الماضي."
            comparison.deltaPercent != null && comparison.deltaPercent < -5 ->
                "التركيز أقل قليلاً من الأسبوع الماضي، جلسة مركّزة اليوم تعيدك للصدارة."
            else -> "حافظت على وتيرة مستقرة ومتوازنة طوال الأسبوع."
        }
        val categoryTextAr = topCategory?.let {
            " مجال «${it.name}» استحوذ على ${it.percentage}% من وقتك."
        } ?: ""
        val streakTextAr = when {
            currentStreak >= 3 -> " سلسلتك الحالية ($currentStreak أيام 🔥) رائعة — واصل الحفاظ عليها!"
            currentStreak >= 1 -> " لديك سلسلة $currentStreak يوم، وأفضل رقم لك هو $bestStreak أيام."
            else -> " أكمل جلسة اليوم لبدء سلسلة تركيز جديدة."
        }

        return when (language) {
            AppLanguage.AR -> "أنجزت $formattedWeek من التركيز العميق خلال آخر 7 أيام$nameSuffix. $trendTextAr$categoryTextAr$streakTextAr"
            AppLanguage.EN -> {
                val catPart = topCategory?.let { " \"${it.name}\" led at ${it.percentage}%." } ?: ""
                val streakPart = if (currentStreak > 0) " Active streak: $currentStreak days (best: $bestStreak)." else ""
                "You logged $formattedWeek of deep focus over the last 7 days.$catPart$streakPart"
            }
            AppLanguage.FR -> {
                val catPart = topCategory?.let { " «${it.name}» représente ${it.percentage}%." } ?: ""
                val streakPart = if (currentStreak > 0) " Série actuelle : $currentStreak jours (record : $bestStreak)." else ""
                "Vous avez cumulé $formattedWeek de focus cette semaine.$catPart$streakPart"
            }
        }
    }
}
