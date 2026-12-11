package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CategoryDistributionItem
import com.example.data.DateUtils
import com.example.data.FocusGamification
import com.example.i18n.Strings
import com.example.model.AppLanguage
import com.example.model.FocusRecord
import com.example.model.ProjectItem
import com.example.model.ReportPeriod
import com.example.model.TaskItem
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CoralSecondary
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkBorderSubtle
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DarkTextMuted
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.ForestContainerDark
import com.example.ui.theme.ForestEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RoyalBlueChart
import com.example.ui.theme.SunlightGold
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.theme.TrackCharcoal
import com.example.viewmodel.MainUiState
import java.util.Calendar
import java.util.TimeZone

private enum class StatsTab { POMODORO, TASKS }

private val CategoryPalette = listOf(
    CoralPrimary,
    CoralSecondary,
    SunlightGold,
    ForestEmerald,
    RoyalBlueChart
)

@Composable
fun ReportsDialog(
    uiState: MainUiState,
    s: Strings,
    onDismiss: () -> Unit,
    onAddManualRecord: (
        taskId: String?,
        projectId: String?,
        epochDay: Long,
        hour: Int,
        minute: Int,
        durationMinutes: Int
    ) -> Unit,
    isEmbeddedTab: Boolean = false
) {
    if (!isEmbeddedTab) {
        BackHandler { onDismiss() }
    }

    val data = uiState.data
    val lang = data.settings.language
    val isArabic = lang == AppLanguage.AR
    val today = remember { DateUtils.todayEpochDay() }
    var selectedTab by remember { mutableStateOf(StatsTab.POMODORO) }
    var selectedPeriod by remember { mutableStateOf(ReportPeriod.WEEK) }
    var showManualDialog by remember { mutableStateOf(false) }

    // Real gamification & streak metrics
    val harvestedTomatoes = remember(data.forestState, data.focusRecords) {
        FocusGamification.effectiveHarvestedTomatoes(data.forestState, data.focusRecords)
    }
    val (currentStreak, bestStreak) = remember(data.forestState, data.focusRecords) {
        FocusGamification.effectiveStreaks(data.forestState, data.focusRecords)
    }
    val userLevel = remember(harvestedTomatoes, lang) {
        FocusGamification.computeUserLevel(harvestedTomatoes, lang)
    }

    val periodRange = remember(selectedPeriod, today) {
        when (selectedPeriod) {
            ReportPeriod.TODAY -> today to today
            ReportPeriod.WEEK -> (today - 6L) to today
            ReportPeriod.MONTH -> (today - 29L) to today
            ReportPeriod.ALL -> 0L to today
        }
    }

    val filteredRecords = remember(data.focusRecords, periodRange) {
        data.focusRecords.filter {
            val d = DateUtils.epochDayFromMillis(it.startedAtEpochMillis)
            d in periodRange.first..periodRange.second
        }
    }

    val periodComparison = remember(data.focusRecords, periodRange) {
        FocusGamification.computePeriodComparison(data.focusRecords, periodRange.first, periodRange.second)
    }

    val periodFocusMinutes = filteredRecords.sumOf { it.durationMinutes }
    val periodSessionsCount = filteredRecords.size
    val periodDaysCount = (periodRange.second - periodRange.first + 1L).coerceAtLeast(1L)
    val avgSessionsPerDay = periodSessionsCount.toFloat() / periodDaysCount.toFloat()

    // Task stats for the Tasks tab
    val completedTasksInPeriod = remember(data.tasks, periodRange) {
        data.tasks.count {
            it.isCompleted && it.completedAtEpochMillis != null &&
                DateUtils.epochDayFromMillis(it.completedAtEpochMillis) in periodRange.first..periodRange.second
        }
    }
    val totalActiveTasks = remember(data.tasks) { data.tasks.count { !it.isCompleted } }
    val totalCompletedTasks = remember(data.tasks) { data.tasks.count { it.isCompleted } }

    // Weekly 7-day bar chart data
    val last7Days = remember(today) { (6 downTo 0).map { today - it } }
    val focusPerDay = remember(data.focusRecords, last7Days, isArabic) {
        last7Days.map { day ->
            val mins = data.focusRecords
                .filter { DateUtils.epochDayFromMillis(it.startedAtEpochMillis) == day }
                .sumOf { it.durationMinutes }
            DateUtils.formatShortDayLabel(day, isArabic) to mins
        }
    }
    val tasksPerDay = remember(data.tasks, last7Days, isArabic) {
        last7Days.map { day ->
            val count = data.tasks.count {
                it.isCompleted && it.completedAtEpochMillis != null &&
                    DateUtils.epochDayFromMillis(it.completedAtEpochMillis) == day
            }
            DateUtils.formatShortDayLabel(day, isArabic) to count
        }
    }

    // Category distribution for selected period
    val categoryDistribution = remember(filteredRecords, data.projects, lang) {
        FocusGamification.computeCategoryDistribution(filteredRecords, data.projects, lang)
    }

    // Dynamic Tomato AI Insight
    val aiInsightText = remember(data.focusRecords, data.projects, currentStreak, bestStreak, lang, uiState.userProfile.name) {
        FocusGamification.generateDynamicAnalyticsInsight(
            allRecords = data.focusRecords,
            projects = data.projects,
            currentStreak = currentStreak,
            bestStreak = bestStreak,
            language = lang,
            userName = uiState.userProfile.name
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("analytics_screen"),
        color = DarkBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .then(if (!isEmbeddedTab) Modifier.navigationBarsPadding() else Modifier)
        ) {
            // --- Header: "إحصائيات التركيز" | Tomato Pill + Add Manual Record ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isEmbeddedTab) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("close_reports_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = s.cancel,
                            tint = DarkTextPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Text(
                    text = when (lang) {
                        AppLanguage.AR -> "إحصائيات التركيز"
                        AppLanguage.EN -> "Focus Analytics"
                        AppLanguage.FR -> "Statistiques"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = DarkTextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                TomatoCounterPill(count = harvestedTomatoes)

                IconButton(
                    onClick = { showManualDialog = true },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(DarkSurface)
                        .testTag("add_manual_record_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PostAdd,
                        contentDescription = s.addFocusRecord,
                        tint = DarkTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = if (isEmbeddedTab) MatteDockBottomClearance + 24.dp else 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // --- Segmented Controls: Period ("اليوم" | "هذا الأسبوع" | "الشهر") + Mode Toggle ---
                item(key = "analytics_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MatteSegmentedControl(
                            options = listOf(
                                ReportPeriod.TODAY to when (lang) {
                                    AppLanguage.AR -> "اليوم"
                                    AppLanguage.EN -> "Today"
                                    AppLanguage.FR -> "Jour"
                                },
                                ReportPeriod.WEEK to when (lang) {
                                    AppLanguage.AR -> "هذا الأسبوع"
                                    AppLanguage.EN -> "This Week"
                                    AppLanguage.FR -> "Semaine"
                                },
                                ReportPeriod.MONTH to when (lang) {
                                    AppLanguage.AR -> "الشهر"
                                    AppLanguage.EN -> "Month"
                                    AppLanguage.FR -> "Mois"
                                }
                            ),
                            selected = selectedPeriod,
                            onSelect = { selectedPeriod = it },
                            testTagPrefix = "analytics_period"
                        )

                        MatteSegmentedControl(
                            options = listOf(
                                StatsTab.POMODORO to (if (isArabic) "بومودورو" else "Pomodoro"),
                                StatsTab.TASKS to (if (isArabic) "مهمة" else "Tasks")
                            ),
                            selected = selectedTab,
                            onSelect = { selectedTab = it },
                            activeColor = DarkSurfaceVariant,
                            testTagPrefix = "analytics_mode"
                        )
                    }
                }

                // --- 2x2 Metrics Grid ---
                item(key = "analytics_metrics_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // 1. Focus Time (or Completed Tasks in Task tab)
                            val delta = periodComparison.deltaPercent
                            AnalyticsMetricCard(
                                title = if (selectedTab == StatsTab.POMODORO) {
                                    if (isArabic) "وقت التركيز" else "Focus Time"
                                } else {
                                    if (isArabic) "المهام المنجزة" else "Completed"
                                },
                                primaryValue = if (selectedTab == StatsTab.POMODORO) {
                                    FocusGamification.formatDurationCompact(periodFocusMinutes, lang)
                                } else {
                                    completedTasksInPeriod.toString()
                                },
                                primaryColor = DarkTextPrimary,
                                subtitle = if (selectedTab == StatsTab.POMODORO) {
                                    when {
                                        delta == null -> if (isArabic) "ابدأ أول جلسة" else "Start a session"
                                        delta >= 0 -> if (isArabic) "+$delta% مقارنة بالسابق" else "+$delta% vs prev"
                                        else -> if (isArabic) "$delta% مقارنة بالسابق" else "$delta% vs prev"
                                    }
                                } else {
                                    if (isArabic) "$totalCompletedTasks إجمالي المكتملة" else "$totalCompletedTasks total done"
                                },
                                subtitleColor = if (selectedTab == StatsTab.POMODORO && delta != null) {
                                    if (delta >= 0) ForestEmerald else CoralSecondary
                                } else DarkTextMuted,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metric_focus_time")
                            )

                            // 2. Focus Streak
                            AnalyticsMetricCard(
                                title = if (isArabic) "سلسلة التركيز" else "Focus Streak",
                                primaryValue = if (isArabic) "$currentStreak أيام 🔥" else "$currentStreak days 🔥",
                                primaryColor = SunlightGold,
                                subtitle = if (isArabic) "أفضل سلسلة: $bestStreak أيام" else "Best streak: $bestStreak days",
                                subtitleColor = DarkTextMuted,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metric_focus_streak")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // 3. Completed Sessions (or Active Tasks)
                            AnalyticsMetricCard(
                                title = if (selectedTab == StatsTab.POMODORO) {
                                    if (isArabic) "الجلسات المكتملة" else "Sessions"
                                } else {
                                    if (isArabic) "المهام المتبقية" else "Active Tasks"
                                },
                                primaryValue = if (selectedTab == StatsTab.POMODORO) {
                                    periodSessionsCount.toString()
                                } else {
                                    totalActiveTasks.toString()
                                },
                                primaryColor = DarkTextPrimary,
                                subtitle = if (selectedTab == StatsTab.POMODORO) {
                                    val avgStr = String.format(java.util.Locale.US, "%.1f", avgSessionsPerDay)
                                    if (isArabic) "متوسط $avgStr / يوم" else "Avg $avgStr / day"
                                } else {
                                    if (isArabic) "مهام بانتظار الإنجاز" else "Waiting to finish"
                                },
                                subtitleColor = DarkTextMuted,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metric_sessions_count")
                            )

                            // 4. Harvested Tomatoes + Level Title
                            AnalyticsMetricCard(
                                title = if (isArabic) "طماطم محصودة" else "Harvested",
                                primaryValue = "$harvestedTomatoes 🍅",
                                primaryColor = CoralPrimary,
                                subtitle = userLevel.badgeLabel,
                                subtitleColor = ForestEmerald,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("metric_harvested_tomatoes")
                            )
                        }
                    }
                }

                // --- Weekly Activity Bar Chart ---
                item(key = "analytics_weekly_bars") {
                    val barData = if (selectedTab == StatsTab.POMODORO) focusPerDay else tasksPerDay
                    WeeklyActivityBarChartCard(
                        title = if (selectedTab == StatsTab.POMODORO) {
                            if (isArabic) "النشاط الأسبوعي" else "Weekly Activity"
                        } else {
                            if (isArabic) "إنجاز المهام (7 أيام)" else "Tasks Completed (7d)"
                        },
                        data = barData,
                        isMinutes = selectedTab == StatsTab.POMODORO,
                        language = lang
                    )
                }

                // --- Focus Categories Distribution ("توزيع مجالات التركيز") ---
                item(key = "analytics_category_distribution") {
                    CategoryDistributionCard(
                        items = categoryDistribution,
                        language = lang
                    )
                }

                // --- Preserved Hourly Timeline Heatmap ("سجلات بومودورو") ---
                if (selectedTab == StatsTab.POMODORO) {
                    item(key = "analytics_pomodoro_records") {
                        PomodoroRecordsHourlyGridCard(
                            records = data.focusRecords,
                            todayEpochDay = today,
                            isArabic = isArabic,
                            onAddRecord = { showManualDialog = true }
                        )
                    }

                    // --- Preserved Monthly Goal Calendar ("هدف التركيز اليومي") ---
                    item(key = "analytics_goal_calendar") {
                        DailyFocusGoalCalendarCard(
                            records = data.focusRecords,
                            todayEpochDay = today,
                            dailyGoalMinutes = (data.settings.pomodoroMinutes * 4).coerceAtLeast(60),
                            isArabic = isArabic
                        )
                    }
                }

                // --- Tomato AI Insight Card ("تحليل طماطم AI") ---
                item(key = "analytics_ai_insight") {
                    MatteCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("analytics_ai_insight_card"),
                        containerColor = DarkSurface,
                        borderColor = CoralPrimary.copy(alpha = 0.35f),
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CoralContainerDark),
                                contentAlignment = Alignment.Center
                            ) {
                                SmallFlatTomatoMascot(size = 30.dp)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (lang) {
                                        AppLanguage.AR -> "تحليل طماطم AI"
                                        AppLanguage.EN -> "Tomato AI Insight"
                                        AppLanguage.FR -> "Analyse Tomate IA"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkTextPrimary
                                )
                                Text(
                                    text = when (lang) {
                                        AppLanguage.AR -> "ملخص ذكي مبني على أدائك الفعلي"
                                        AppLanguage.EN -> "Smart summary from your real data"
                                        AppLanguage.FR -> "Résumé basé sur vos données"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkTextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = aiInsightText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = DarkTextMuted,
                            lineHeight = 21.sp
                        )
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        ManualFocusRecordDialog(
            tasks = data.tasks,
            projects = data.projects,
            s = s,
            onDismiss = { showManualDialog = false },
            onSave = { taskId, projectId, day, hour, minute, duration ->
                onAddManualRecord(taskId, projectId, day, hour, minute, duration)
                showManualDialog = false
            }
        )
    }
}

@Composable
private fun AnalyticsMetricCard(
    title: String,
    primaryValue: String,
    primaryColor: Color,
    subtitle: String,
    subtitleColor: Color,
    modifier: Modifier = Modifier
) {
    MatteCard(
        modifier = modifier,
        containerColor = DarkSurface,
        borderColor = DarkBorderSubtle,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = DarkTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = primaryValue,
            style = TabularMetricStyle,
            color = primaryColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = subtitleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WeeklyActivityBarChartCard(
    title: String,
    data: List<Pair<String, Int>>,
    isMinutes: Boolean,
    language: AppLanguage
) {
    val maxVal = data.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    val peakIndex = remember(data) {
        val max = data.maxOfOrNull { it.second } ?: 0
        if (max <= 0) -1 else data.indexOfLast { it.second == max }
    }

    MatteCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weekly_activity_chart_card"),
        containerColor = DarkSurface,
        borderColor = DarkBorderSubtle,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = DarkTextPrimary
            )
            if (peakIndex >= 0) {
                val peakValue = data[peakIndex].second
                val badgeText = if (isMinutes) {
                    FocusGamification.formatDurationCompact(peakValue, language)
                } else {
                    "$peakValue"
                }
                Surface(
                    shape = CircleShape,
                    color = CoralContainerDark,
                    border = BorderStroke(1.dp, CoralPrimary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "${data[peakIndex].first} • $badgeText",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = CoralPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            data.forEachIndexed { idx, (dayLabel, value) ->
                val isPeak = idx == peakIndex && value > 0
                val barFraction = if (value > 0) (value.toFloat() / maxVal.toFloat()).coerceIn(0.10f, 1f) else 0.05f
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    if (isPeak) {
                        val tip = if (isMinutes) {
                            FocusGamification.formatDurationCompact(value, language)
                        } else {
                            value.toString()
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = DarkSurfaceVariant,
                            border = BorderStroke(1.dp, CoralPrimary.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = tip,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkTextPrimary,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .fillMaxHeight(barFraction)
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                .background(
                                    when {
                                        isPeak -> CoralPrimary
                                        value > 0 -> Color(0xFF2B2F3D)
                                        else -> TrackCharcoal
                                    }
                                )
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Medium,
                        color = if (isPeak) DarkTextPrimary else DarkTextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryDistributionCard(
    items: List<CategoryDistributionItem>,
    language: AppLanguage
) {
    val isArabic = language == AppLanguage.AR
    MatteCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_distribution_card"),
        containerColor = DarkSurface,
        borderColor = DarkBorderSubtle,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Text(
            text = when (language) {
                AppLanguage.AR -> "توزيع مجالات التركيز"
                AppLanguage.EN -> "Focus Categories"
                AppLanguage.FR -> "Répartition par domaine"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = DarkTextPrimary
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (items.isEmpty()) {
            Text(
                text = if (isArabic) "لا توجد جلسات مسجلة في هذه الفترة بعد." else "No focus sessions logged in this period yet.",
                style = MaterialTheme.typography.bodySmall,
                color = DarkTextSecondary
            )
        } else {
            // Segmented horizontal matte bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(CircleShape)
                    .background(TrackCharcoal),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items.forEach { item ->
                    val barColor = CategoryPalette[item.colorIndex % CategoryPalette.size]
                    Box(
                        modifier = Modifier
                            .weight(item.minutes.coerceAtLeast(1).toFloat())
                            .fillMaxHeight()
                            .background(barColor)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items.forEach { item ->
                    val dotColor = CategoryPalette[item.colorIndex % CategoryPalette.size]
                    val durationText = FocusGamification.formatDurationCompact(item.minutes, language)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = DarkTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${item.percentage}% • $durationText",
                            style = MaterialTheme.typography.labelLarge,
                            color = DarkTextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PomodoroRecordsHourlyGridCard(
    records: List<FocusRecord>,
    todayEpochDay: Long,
    isArabic: Boolean,
    onAddRecord: () -> Unit
) {
    val days = remember(todayEpochDay) { (6 downTo 0).map { todayEpochDay - it } }
    MatteCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = DarkSurface,
        borderColor = DarkBorderSubtle,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (isArabic) "سجلات بومودورو" else "Pomodoro Records",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = DarkTextPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onAddRecord,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = DarkTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            days.forEach { day ->
                val dayRecords = records.filter { DateUtils.epochDayFromMillis(it.startedAtEpochMillis) == day }
                val dayLabel = DateUtils.formatShortDayLabel(day, isArabic)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                ) {
                    Text(
                        text = dayLabel,
                        fontSize = 10.sp,
                        color = DarkTextSecondary,
                        modifier = Modifier.width(42.dp),
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(TrackCharcoal)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            dayRecords.forEach { rec ->
                                val cal = Calendar.getInstance().apply { timeInMillis = rec.startedAtEpochMillis }
                                val startMinOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                                val startFraction = (startMinOfDay.coerceIn(360, 1440) - 360) / 1080f
                                val widthFraction = (rec.durationMinutes.coerceAtLeast(15) / 1080f).coerceAtLeast(0.035f)
                                val x = size.width * startFraction.coerceIn(0f, 0.96f)
                                val w = (size.width * widthFraction).coerceAtMost(size.width - x)
                                drawRoundRect(
                                    color = CoralPrimary,
                                    topLeft = Offset(x, 0f),
                                    size = Size(w, size.height),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 42.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("06:00", "12:00", "18:00", "24:00").forEach { hr ->
                    Text(
                        text = hr,
                        fontSize = 9.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = DarkTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyFocusGoalCalendarCard(
    records: List<FocusRecord>,
    todayEpochDay: Long,
    dailyGoalMinutes: Int,
    isArabic: Boolean
) {
    val todayCal = remember(todayEpochDay) {
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = todayEpochDay * 86_400_000L
        }
    }
    val year = todayCal.get(Calendar.YEAR)
    val month = todayCal.get(Calendar.MONTH)
    val daysInMonth = todayCal.getActualMaximum(Calendar.DAY_OF_MONTH)

    val monthStartEpochDay = remember(year, month) {
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month, 1)
        }
        c.timeInMillis / 86_400_000L
    }

    val monthName = if (isArabic) {
        listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")[month]
    } else {
        listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")[month]
    }

    MatteCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = DarkSurface,
        borderColor = DarkBorderSubtle,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isArabic) "هدف التركيز اليومي" else "Daily Focus Goal",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = DarkTextPrimary
            )
            Text(
                text = "$monthName $year",
                style = MaterialTheme.typography.labelMedium,
                color = DarkTextMuted
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        val dayHeaders = if (isArabic) {
            listOf("إث", "ثل", "أر", "خم", "جم", "سب", "أح")
        } else {
            listOf("M", "T", "W", "T", "F", "S", "S")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            dayHeaders.forEach { h ->
                Text(
                    text = h,
                    fontSize = 11.sp,
                    color = DarkTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val daysList = (1..daysInMonth).toList()
        daysList.chunked(7).forEach { weekChunk ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                for (slot in 0 until 7) {
                    val dayNum = weekChunk.getOrNull(slot)
                    if (dayNum != null) {
                        val epochDay = monthStartEpochDay + (dayNum - 1)
                        val isToday = epochDay == todayEpochDay
                        val minsForDay = records
                            .filter { DateUtils.epochDayFromMillis(it.startedAtEpochMillis) == epochDay }
                            .sumOf { it.durationMinutes }
                        val progress = (minsForDay.toFloat() / dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 4.dp)
                                .size(32.dp)
                        ) {
                            Canvas(modifier = Modifier.size(28.dp)) {
                                drawCircle(
                                    color = TrackCharcoal,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                                if (progress > 0f) {
                                    drawArc(
                                        color = if (progress >= 1f) ForestEmerald else CoralPrimary,
                                        startAngle = -90f,
                                        sweepAngle = 360f * progress,
                                        useCenter = false,
                                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                                if (isToday) {
                                    drawCircle(
                                        color = CoralPrimary,
                                        radius = size.minDimension / 2.35f
                                    )
                                }
                            }
                            Text(
                                text = dayNum.toString(),
                                fontSize = 11.sp,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                color = if (isToday) Color.White else DarkTextPrimary
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualFocusRecordDialog(
    tasks: List<TaskItem>,
    projects: List<ProjectItem>,
    s: Strings,
    onDismiss: () -> Unit,
    onSave: (String?, String?, Long, Int, Int, Int) -> Unit
) {
    val today = remember { DateUtils.todayEpochDay() }
    var selectedTaskId by remember { mutableStateOf<String?>(tasks.firstOrNull { !it.isCompleted }?.id) }
    var selectedProjectId by remember { mutableStateOf<String?>(projects.firstOrNull()?.id) }
    var selectedDay by remember { mutableStateOf(today) }
    var startHour by remember { mutableIntStateOf(10) }
    var durationText by remember { mutableStateOf("25") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        titleContentColor = DarkTextPrimary,
        textContentColor = DarkTextMuted,
        shape = RoundedCornerShape(16.dp),
        title = { Text(s.addFocusRecord, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(s.selectTaskToFocus, style = MaterialTheme.typography.labelMedium, color = DarkTextMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedTaskId == null) CoralContainerDark else DarkSurfaceVariant,
                        border = BorderStroke(1.dp, if (selectedTaskId == null) CoralPrimary else DarkBorderSubtle),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedTaskId = null }
                    ) {
                        Text(
                            s.freeFocus,
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkTextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                    tasks.take(5).forEach { t ->
                        val active = selectedTaskId == t.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) CoralContainerDark else DarkSurfaceVariant,
                            border = BorderStroke(1.dp, if (active) CoralPrimary else DarkBorderSubtle),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedTaskId = t.id
                                    selectedProjectId = t.projectId
                                }
                        ) {
                            Text(
                                t.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = DarkTextPrimary,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(today to s.today, today - 1 to (if (s.today == "اليوم") "أمس" else "Yesterday")).forEach { (d, lbl) ->
                        val active = selectedDay == d
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) CoralContainerDark else DarkSurfaceVariant,
                            border = BorderStroke(1.dp, if (active) CoralPrimary else DarkBorderSubtle),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedDay = d }
                        ) {
                            Text(
                                lbl,
                                style = MaterialTheme.typography.labelSmall,
                                color = DarkTextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Schedule, null, tint = DarkTextMuted, modifier = Modifier.size(16.dp))
                    Text(s.startTime, style = MaterialTheme.typography.labelSmall, color = DarkTextMuted)
                    listOf(9, 13, 17, 20).forEach { hr ->
                        val active = startHour == hr
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) CoralContainerDark else DarkSurfaceVariant,
                            border = BorderStroke(1.dp, if (active) CoralPrimary else DarkBorderSubtle),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { startHour = hr }
                        ) {
                            Text(
                                "$hr:00",
                                style = MaterialTheme.typography.labelSmall,
                                color = DarkTextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(s.durationMinutes) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mins = (durationText.toIntOrNull() ?: 25).coerceIn(1, 300)
                    onSave(selectedTaskId, selectedProjectId, selectedDay, startHour, 0, mins)
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CoralPrimary,
                    contentColor = Color.White
                )
            ) { Text(s.saveRecord) }
        },
        dismissButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DarkSurfaceVariant,
                    contentColor = DarkTextPrimary
                )
            ) { Text(s.cancel) }
        }
    )
}
