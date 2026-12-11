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
    val progressToNext: Float,
    val currentTomatoes: Int = 0,
    val remainingToNextLevel: Int = 0,
    val nextLevelNumber: Int? = null
)

data class LevelRoadmapItem(
    val level: Int,
    val title: String,
    val minTomatoes: Int,
    val maxTomatoes: Int?,
    val isUnlocked: Boolean,
    val isCurrent: Boolean
)

data class AchievementItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val emoji: String,
    val isUnlocked: Boolean,
    val progressText: String,
    val progressFraction: Float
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

    private val AllLevelTiers = listOf(
        LevelTier(1, 0, 10, "مبتدئ التركيز", "Focus Starter", "Débutant Focus"),
        LevelTier(2, 10, 25, "مثابر", "Persistent", "Persévérant"),
        LevelTier(3, 25, 50, "خبير التركيز", "Focus Expert", "Expert Focus"),
        LevelTier(4, 50, 100, "سيد الإنتاجية", "Productivity Master", "Maître Productivité"),
        LevelTier(5, 100, null, "أسطورة التركيز", "Focus Legend", "Légende Focus")
    )

    fun resolveDisplayName(
        profileName: String,
        cloudDisplayName: String?,
        language: AppLanguage
    ): String {
        val cleanProfile = profileName.trim()
        if (cleanProfile.isNotEmpty()) return cleanProfile
        val cleanCloud = cloudDisplayName?.trim().orEmpty()
        if (cleanCloud.isNotEmpty()) return cleanCloud
        return when (language) {
            AppLanguage.AR -> "بطل التركيز"
            AppLanguage.EN -> "Focus Hero"
            AppLanguage.FR -> "Héros Focus"
        }
    }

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
        val tier = AllLevelTiers.firstOrNull { t ->
            t.maxT == null || count < t.maxT
        } ?: AllLevelTiers.last()

        val title = tier.titleFor(language)
        val badgeLabel = when (language) {
            AppLanguage.AR -> "المستوى ${tier.level} • $title"
            AppLanguage.EN -> "Level ${tier.level} • $title"
            AppLanguage.FR -> "Niveau ${tier.level} • $title"
        }
        val progress = if (tier.maxT == null) {
            1f
        } else {
            ((count - tier.minT).toFloat() / (tier.maxT - tier.minT).coerceAtLeast(1)).coerceIn(0f, 1f)
        }
        val remaining = if (tier.maxT == null) 0 else (tier.maxT - count).coerceAtLeast(0)
        val nextLevelNum = if (tier.maxT == null) null else tier.level + 1
        return UserLevelInfo(
            level = tier.level,
            title = title,
            badgeLabel = badgeLabel,
            nextLevelTomatoes = tier.maxT,
            progressToNext = progress,
            currentTomatoes = count,
            remainingToNextLevel = remaining,
            nextLevelNumber = nextLevelNum
        )
    }

    fun getLevelsRoadmap(
        harvestedTomatoes: Int,
        language: AppLanguage
    ): List<LevelRoadmapItem> {
        val count = harvestedTomatoes.coerceAtLeast(0)
        val currentLevel = computeUserLevel(count, language).level
        return AllLevelTiers.map { tier ->
            LevelRoadmapItem(
                level = tier.level,
                title = tier.titleFor(language),
                minTomatoes = tier.minT,
                maxTomatoes = tier.maxT,
                isUnlocked = count >= tier.minT,
                isCurrent = tier.level == currentLevel
            )
        }
    }

    fun computeAchievements(
        forestState: ForestState,
        focusRecords: List<FocusRecord>,
        tasks: List<TaskItem>,
        language: AppLanguage
    ): List<AchievementItem> {
        val completedRecords = focusRecords.filter { it.wasCompleted && it.durationMinutes >= 1 }
        val completedSessions = completedRecords.size
        val totalFocusMinutes = completedRecords.sumOf { it.durationMinutes }
        val totalFocusHours = totalFocusMinutes / 60f
        val harvested = effectiveHarvestedTomatoes(forestState, focusRecords)
        val (_, bestStreak) = effectiveStreaks(forestState, focusRecords)
        val completedTasksCount = tasks.count { it.isCompleted }
        val isAr = language == AppLanguage.AR
        val isFr = language == AppLanguage.FR

        val hoursFormatted = if (totalFocusHours >= 10f) {
            "${totalFocusHours.toInt()}"
        } else {
            String.format(java.util.Locale.US, "%.1f", totalFocusHours)
        }

        return listOf(
            AchievementItem(
                id = "first_session",
                title = when {
                    isAr -> "البداية القوية"
                    isFr -> "Premier pas"
                    else -> "First Spark"
                },
                subtitle = when {
                    isAr -> "أكمل أول جلسة تركيز بنجاح"
                    isFr -> "Complétez votre 1re session focus"
                    else -> "Complete your first focus session"
                },
                emoji = "🌱",
                isUnlocked = completedSessions >= 1,
                progressText = "${completedSessions.coerceAtMost(1)} / 1",
                progressFraction = (completedSessions / 1f).coerceIn(0f, 1f)
            ),
            AchievementItem(
                id = "streak_3",
                title = when {
                    isAr -> "شعلة الاستمرار"
                    isFr -> "Série de 3 jours"
                    else -> "3-Day Momentum"
                },
                subtitle = when {
                    isAr -> "حقق سلسلة تركيز لمدة 3 أيام متتالية"
                    isFr -> "Atteignez 3 jours consécutifs"
                    else -> "Reach a 3-day focus streak"
                },
                emoji = "🔥",
                isUnlocked = bestStreak >= 3,
                progressText = if (isAr) "${bestStreak.coerceAtMost(3)} / 3 أيام" else "${bestStreak.coerceAtMost(3)} / 3d",
                progressFraction = (bestStreak / 3f).coerceIn(0f, 1f)
            ),
            AchievementItem(
                id = "sessions_10",
                title = when {
                    isAr -> "إيقاع منضبط"
                    isFr -> "10 sessions complétées"
                    else -> "10 Sessions Logged"
                },
                subtitle = when {
                    isAr -> "أنجز 10 جلسات تركيز مكتملة"
                    isFr -> "Terminez 10 sessions de focus"
                    else -> "Complete 10 full focus sessions"
                },
                emoji = "🍅",
                isUnlocked = completedSessions >= 10,
                progressText = "${completedSessions.coerceAtMost(10)} / 10",
                progressFraction = (completedSessions / 10f).coerceIn(0f, 1f)
            ),
            AchievementItem(
                id = "focus_10h",
                title = when {
                    isAr -> "10 ساعات من العمق"
                    isFr -> "10 heures de focus"
                    else -> "10 Focus Hours"
                },
                subtitle = when {
                    isAr -> "اجمع 10 ساعات من التركيز العميق"
                    isFr -> "Cumulez 10 heures de travail profond"
                    else -> "Accumulate 10 hours of deep focus"
                },
                emoji = "⏱️",
                isUnlocked = totalFocusMinutes >= 600,
                progressText = if (isAr) "$hoursFormatted / 10 س" else "${hoursFormatted}h / 10h",
                progressFraction = (totalFocusMinutes / 600f).coerceIn(0f, 1f)
            ),
            AchievementItem(
                id = "streak_7",
                title = when {
                    isAr -> "أسبوع بلا توقف"
                    isFr -> "Semaine parfaite"
                    else -> "7-Day Unstoppable"
                },
                subtitle = when {
                    isAr -> "حافظ على سلسلة تركيز لـ 7 أيام متتالية"
                    isFr -> "Maintenez une série de 7 jours"
                    else -> "Maintain a 7-day focus streak"
                },
                emoji = "🏆",
                isUnlocked = bestStreak >= 7,
                progressText = if (isAr) "${bestStreak.coerceAtMost(7)} / 7 أيام" else "${bestStreak.coerceAtMost(7)} / 7d",
                progressFraction = (bestStreak / 7f).coerceIn(0f, 1f)
            ),
            AchievementItem(
                id = "harvest_50",
                title = when {
                    isAr -> "حصاد النخبة"
                    isFr -> "Récolte d'élite"
                    else -> "Elite Harvest"
                },
                subtitle = when {
                    isAr -> "احصد 50 طماطم وأنجز مهامك بثبات"
                    isFr -> "Récoltez 50 tomates de focus"
                    else -> "Harvest 50 focus tomatoes"
                },
                emoji = "👑",
                isUnlocked = harvested >= 50,
                progressText = "${harvested.coerceAtMost(50)} / 50 🍅",
                progressFraction = (harvested / 50f).coerceIn(0f, 1f)
            ),
            AchievementItem(
                id = "tasks_15",
                title = when {
                    isAr -> "منجز المهام"
                    isFr -> "Finisseur de tâches"
                    else -> "Task Finisher"
                },
                subtitle = when {
                    isAr -> "أتمم 15 مهمة من قوائمك ومشاريعك"
                    isFr -> "Terminez 15 tâches dans vos listes"
                    else -> "Complete 15 tasks across your lists"
                },
                emoji = "✅",
                isUnlocked = completedTasksCount >= 15,
                progressText = "${completedTasksCount.coerceAtMost(15)} / 15",
                progressFraction = (completedTasksCount / 15f).coerceIn(0f, 1f)
            )
        )
    }

    private data class LevelTier(
        val level: Int,
        val minT: Int,
        val maxT: Int?,
        val ar: String,
        val en: String,
        val fr: String
    ) {
        fun titleFor(language: AppLanguage): String = when (language) {
            AppLanguage.AR -> ar
            AppLanguage.EN -> en
            AppLanguage.FR -> fr
        }
    }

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
