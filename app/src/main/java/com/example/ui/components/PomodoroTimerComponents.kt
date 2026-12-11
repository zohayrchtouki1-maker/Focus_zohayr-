package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AvTimer
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FocusGamification
import com.example.i18n.Strings
import com.example.i18n.label
import com.example.model.AppLanguage
import com.example.model.TaskItem
import com.example.model.TimerCountMode
import com.example.model.TimerPhase
import com.example.model.WhiteNoiseType
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkBorderSubtle
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DarkTextMuted
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.ForestContainerDark
import com.example.ui.theme.ForestEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LongBreakColor
import com.example.ui.theme.ShortBreakColor
import com.example.ui.theme.SunlightGold
import com.example.ui.theme.TabularStatStyle
import com.example.ui.theme.TabularTimerStyle
import com.example.ui.theme.TrackCharcoal
import com.example.viewmodel.MainUiState
import com.example.viewmodel.TimerTickState
import com.example.viewmodel.TimerUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun formatSecondsMmSs(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}

/**
 * Compact matte mini-timer pill used only in Expanded tablet layout.
 */
@Composable
fun FloatingMiniTimerBar(
    uiState: MainUiState,
    timerTickFlow: StateFlow<TimerTickState> = remember(uiState.timer) {
        MutableStateFlow(
            TimerTickState(
                remainingSeconds = uiState.timer.remainingSeconds,
                stopwatchSeconds = uiState.timer.stopwatchSeconds,
                totalPhaseSeconds = uiState.timer.totalPhaseSeconds
            )
        )
    },
    s: Strings,
    onExpand: () -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timer = uiState.timer
    val tick by timerTickFlow.collectAsStateWithLifecycle()
    val displaySecs = if (timer.countMode == TimerCountMode.STOPWATCH && timer.phase == TimerPhase.FOCUS) {
        tick.stopwatchSeconds
    } else {
        tick.remainingSeconds
    }
    val accentColor = when (timer.phase) {
        TimerPhase.FOCUS -> CoralPrimary
        TimerPhase.SHORT_BREAK -> ShortBreakColor
        TimerPhase.LONG_BREAK -> LongBreakColor
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onExpand)
                .testTag("mini_timer_bar"),
            shape = CircleShape,
            color = DarkSurface,
            border = BorderStroke(1.dp, if (timer.isRunning) accentColor else DarkBorderSubtle)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (timer.isRunning) accentColor else DarkTextSecondary)
                )
                Text(
                    text = formatSecondsMmSs(displaySecs),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = DarkTextPrimary
                )
                IconButton(
                    onClick = { if (timer.isRunning) onPause() else onStartOrResume() },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (timer.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (timer.isRunning) s.pause else s.start,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private data class TimerPresetSpec(
    val phase: TimerPhase,
    val minutes: Int,
    val labelAr: String,
    val labelEn: String,
    val labelFr: String,
    val testTag: String
)

private val QuickTimerPresets = listOf(
    TimerPresetSpec(TimerPhase.FOCUS, 25, "25 دقيقة", "25 min", "25 min", "preset_focus_25"),
    TimerPresetSpec(TimerPhase.FOCUS, 50, "50 دقيقة", "50 min", "50 min", "preset_focus_50"),
    TimerPresetSpec(TimerPhase.SHORT_BREAK, 5, "5 دقيقة راحة", "5 min break", "5 min pause", "preset_short_5"),
    TimerPresetSpec(TimerPhase.LONG_BREAK, 15, "15 دقيقة راحة", "15 min break", "15 min pause", "preset_long_15")
)

/**
 * Isolated composable that collects the 1-second timer tick StateFlow so ONLY the circular
 * progress gauge and countdown digits recompose every second (true 60fps performance).
 *
 * Strictly clean & mature interior — NO tomato mascot or logo inside the timer ring.
 */
@Composable
private fun IsolatedFocusTimerDial(
    timer: TimerUiState,
    timerTickFlow: StateFlow<TimerTickState>,
    contextLabel: String,
    statusSubtext: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val tick by timerTickFlow.collectAsStateWithLifecycle()
    val isStopwatch = timer.countMode == TimerCountMode.STOPWATCH && timer.phase == TimerPhase.FOCUS
    val displaySecs = if (isStopwatch) tick.stopwatchSeconds else tick.remainingSeconds

    val targetProgress = if (isStopwatch) {
        (tick.stopwatchSeconds % 60) / 60f
    } else {
        if (tick.totalPhaseSeconds > 0) {
            (tick.remainingSeconds.toFloat() / tick.totalPhaseSeconds.toFloat()).coerceIn(0f, 1f)
        } else 1f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 320),
        label = "timer_arc_progress"
    )
    val animatedAccent by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(durationMillis = 300),
        label = "timer_accent"
    )

    val pulseTransition = rememberInfiniteTransition(label = "focus_wave")
    val wavePhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Box(
        modifier = modifier.size(276.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasMin = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val tickOuterR = canvasMin * 0.485f
            val majorTickLen = 9.dp.toPx()
            val minorTickLen = 5.dp.toPx()
            val arcRadius = canvasMin * 0.415f
            val arcStrokeWidth = 9.dp.toPx()

            // 60 evenly spaced fine radial clock-face tick marks around circumference
            val totalTicks = 60
            for (i in 0 until totalTicks) {
                val fraction = i.toFloat() / totalTicks.toFloat()
                val angleDeg = -90f + fraction * 360f
                val angleRad = (angleDeg * PI / 180.0).toFloat()
                val isMajor = i % 5 == 0
                val isLit = fraction <= animatedProgress
                val len = if (isMajor) majorTickLen else minorTickLen
                val startR = tickOuterR - len
                val start = Offset(
                    center.x + startR * cos(angleRad),
                    center.y + startR * sin(angleRad)
                )
                val end = Offset(
                    center.x + tickOuterR * cos(angleRad),
                    center.y + tickOuterR * sin(angleRad)
                )
                drawLine(
                    color = when {
                        isLit && isMajor -> animatedAccent.copy(alpha = 0.85f)
                        isLit -> animatedAccent.copy(alpha = 0.42f)
                        isMajor -> Color(0xFF343846)
                        else -> Color(0xFF232632)
                    },
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Remaining track ring in dark charcoal (#1F2128)
            drawCircle(
                color = TrackCharcoal,
                radius = arcRadius,
                center = center,
                style = Stroke(width = arcStrokeWidth, cap = StrokeCap.Round)
            )

            // Active matte progress arc
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
            drawArc(
                color = animatedAccent,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = arcStrokeWidth, cap = StrokeCap.Round)
            )

            // Subtle inner recessed ring hairline
            drawCircle(
                color = Color.White.copy(alpha = 0.04f),
                radius = arcRadius - 14.dp.toPx(),
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Clean, centered interior: Context label, Tabular digits, Status subtext, Subtle Focus Wave
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Text(
                text = contextLabel,
                style = MaterialTheme.typography.labelLarge,
                color = animatedAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = formatSecondsMmSs(displaySecs),
                style = TabularTimerStyle,
                color = DarkTextPrimary,
                maxLines = 1,
                modifier = Modifier.testTag("timer_display_digits")
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = statusSubtext,
                style = MaterialTheme.typography.bodySmall,
                color = DarkTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Delicate animated focus wave / pulse indicator beneath time
            Canvas(
                modifier = Modifier
                    .width(72.dp)
                    .height(16.dp)
            ) {
                val barCount = 9
                val spacing = size.width / (barCount - 1)
                val centerY = size.height / 2f
                for (i in 0 until barCount) {
                    val x = i * spacing
                    val distFromCenter = kotlin.math.abs(i - (barCount - 1) / 2f) / ((barCount - 1) / 2f)
                    val envelope = (1f - distFromCenter * 0.65f).coerceIn(0.25f, 1f)
                    val amplitude = if (timer.isRunning) {
                        val osc = (sin(wavePhase + i * 0.72f) + 1f) * 0.5f
                        (2.5.dp.toPx() + osc * 5.5.dp.toPx()) * envelope
                    } else {
                        2.dp.toPx() * envelope
                    }
                    drawLine(
                        color = if (timer.isRunning) animatedAccent.copy(alpha = 0.78f) else DarkTextSecondary.copy(alpha = 0.45f),
                        start = Offset(x, centerY - amplitude),
                        end = Offset(x, centerY + amplitude),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

/**
 * Isolated composable that collects the 1-second timer tick StateFlow so ONLY the
 * Current Task card's progress bar and percentage label recompose as the session advances.
 */
@Composable
private fun LiveCurrentTaskProgressBar(
    timer: TimerUiState,
    timerTickFlow: StateFlow<TimerTickState>,
    activeTask: TaskItem?,
    accentColor: Color,
    language: AppLanguage
) {
    val tick by timerTickFlow.collectAsStateWithLifecycle()
    val isAr = language == AppLanguage.AR
    val isFr = language == AppLanguage.FR
    val isStopwatch = timer.countMode == TimerCountMode.STOPWATCH && timer.phase == TimerPhase.FOCUS

    val targetFraction = when {
        timer.hasStarted && isStopwatch -> {
            // Fills progressively across each 25-minute pomodoro cycle in stopwatch mode
            val cycleSeconds = 25 * 60
            val elapsedInCycle = tick.stopwatchSeconds % cycleSeconds
            if (tick.stopwatchSeconds > 0 && elapsedInCycle == 0) 1f
            else (elapsedInCycle.toFloat() / cycleSeconds.toFloat()).coerceIn(0f, 1f)
        }
        timer.hasStarted -> {
            val total = tick.totalPhaseSeconds.coerceAtLeast(1)
            val elapsed = (total - tick.remainingSeconds).coerceIn(0, total)
            (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
        activeTask != null -> {
            if (activeTask.subtasks.isNotEmpty()) {
                activeTask.subtasks.count { it.isDone }.toFloat() / activeTask.subtasks.size.toFloat()
            } else {
                (activeTask.completedPomodoros.toFloat() / activeTask.estimatedPomodoros.coerceAtLeast(1).toFloat())
                    .coerceIn(0f, 1f)
            }
        }
        else -> 0f
    }

    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 320),
        label = "current_task_live_progress"
    )
    val percentInt = (targetFraction * 100f).toInt().coerceIn(0, 100)
    val statusCaption = when {
        timer.hasStarted -> when {
            isAr -> "تقدم الجلسة الحالية"
            isFr -> "Progression de la session"
            else -> "Live session progress"
        }
        activeTask != null -> when {
            isAr -> "إنجاز المهمة"
            isFr -> "Avancement de la tâche"
            else -> "Task completion"
        }
        else -> when {
            isAr -> "تقدم الجلسة"
            isFr -> "Progression"
            else -> "Session progress"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("timer_current_task_live_progress"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = statusCaption,
                style = MaterialTheme.typography.labelSmall,
                color = DarkTextMuted
            )
            Text(
                text = "$percentInt%",
                style = TabularStatStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = if (timer.hasStarted || targetFraction > 0f) accentColor else DarkTextSecondary
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(TrackCharcoal)
        ) {
            if (animatedFraction > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFraction.coerceIn(0.02f, 1f))
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusTimerScreen(
    uiState: MainUiState,
    timerTickFlow: StateFlow<TimerTickState>,
    s: Strings,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onSkipPhase: () -> Unit,
    onSelectPreset: (TimerPhase, Int) -> Unit,
    onSetCountMode: (TimerCountMode) -> Unit,
    onToggleStrictMode: () -> Unit,
    onSelectTask: (String?) -> Unit,
    onCompleteActiveTask: (String) -> Unit,
    onSetWhiteNoise: (WhiteNoiseType) -> Unit,
    onSetWhiteNoiseVolume: (Float) -> Unit,
    onOpenStrictBlockerSetup: () -> Unit,
    onOpenBackgroundPermissions: () -> Unit,
    onOpenAvatarPicker: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onDismissStatusBanner: () -> Unit,
    onAdjustTimeSeconds: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val timer = uiState.timer
    val settings = uiState.data.settings
    val lang = settings.language
    val isAr = lang == AppLanguage.AR
    val haptics = LocalHapticFeedback.current

    val activeTask = remember(uiState.data.tasks, timer.activeTaskId) {
        uiState.data.tasks.find { it.id == timer.activeTaskId }
    }
    val activeProject = remember(uiState.data.projects, activeTask?.projectId) {
        activeTask?.projectId?.let { pid -> uiState.data.projects.find { it.id == pid } }
    }
    val harvestedTomatoes = remember(uiState.data.forestState, uiState.data.focusRecords) {
        FocusGamification.effectiveHarvestedTomatoes(uiState.data.forestState, uiState.data.focusRecords)
    }
    val userLevel = remember(harvestedTomatoes, lang) {
        FocusGamification.computeUserLevel(harvestedTomatoes, lang)
    }
    val displayName = remember(uiState.userProfile.name, uiState.cloudSync.user?.displayName, lang) {
        FocusGamification.resolveDisplayName(
            profileName = uiState.userProfile.name,
            cloudDisplayName = uiState.cloudSync.user?.displayName,
            language = lang
        )
    }

    var showTaskPickerSheet by remember { mutableStateOf(false) }
    var showSessionOptionsSheet by remember { mutableStateOf(false) }
    var showProfileLevelsSheet by remember { mutableStateOf(false) }
    var showAbandonDialog by remember { mutableStateOf(false) }

    val accentColor = when (timer.phase) {
        TimerPhase.FOCUS -> CoralPrimary
        TimerPhase.SHORT_BREAK -> ShortBreakColor
        TimerPhase.LONG_BREAK -> LongBreakColor
    }

    val contextLabel = when (timer.phase) {
        TimerPhase.FOCUS -> activeProject?.name ?: when (lang) {
            AppLanguage.AR -> "جلسة تركيز"
            AppLanguage.EN -> "Focus Session"
            AppLanguage.FR -> "Session Focus"
        }
        TimerPhase.SHORT_BREAK -> when (lang) {
            AppLanguage.AR -> "استراحة قصيرة"
            AppLanguage.EN -> "Short Break"
            AppLanguage.FR -> "Pause Courte"
        }
        TimerPhase.LONG_BREAK -> when (lang) {
            AppLanguage.AR -> "استراحة طويلة"
            AppLanguage.EN -> "Long Break"
            AppLanguage.FR -> "Pause Longue"
        }
    }

    val statusSubtext = when {
        timer.isRunning && timer.phase == TimerPhase.FOCUS -> when (lang) {
            AppLanguage.AR -> "تركيز عميق قيد التشغيل"
            AppLanguage.EN -> "Deep focus in progress"
            AppLanguage.FR -> "Concentration en cours"
        }
        timer.isRunning -> when (lang) {
            AppLanguage.AR -> "خذ نفساً عميقاً وأرح عينيك"
            AppLanguage.EN -> "Rest your eyes and recharge"
            AppLanguage.FR -> "Reposez-vous un instant"
        }
        timer.hasStarted -> when (lang) {
            AppLanguage.AR -> "متوقف مؤقتاً"
            AppLanguage.EN -> "Paused"
            AppLanguage.FR -> "En pause"
        }
        else -> when (lang) {
            AppLanguage.AR -> "مستعد للبدء"
            AppLanguage.EN -> "Ready to focus"
            AppLanguage.FR -> "Prêt à démarrer"
        }
    }

    val userAvatar = uiState.userProfile.avatarEmoji.ifBlank { "🍅" }
    val strictActive = timer.strictMode || settings.strictBlockerEnabled
    val soundActive = settings.whiteNoise != WhiteNoiseType.NONE
    val hasActiveSessionOption = strictActive || soundActive || timer.countMode == TimerCountMode.STOPWATCH

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .testTag("focus_timer_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = MatteDockBottomClearance + 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // --- Header: Interactive Profile Pill | Tomato Counter + Bell + Session Options Button ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                InteractiveProfileHeaderPill(
                    avatarEmoji = userAvatar,
                    displayName = displayName,
                    levelBadge = userLevel.badgeLabel,
                    onClick = { showProfileLevelsSheet = true },
                    modifier = Modifier.weight(1f, fill = false),
                    testTag = "timer_header_profile_pill"
                )

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TomatoCounterPill(
                        count = harvestedTomatoes,
                        onClick = onOpenAnalytics
                    )

                    // Notification Bell Button
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(DarkSurface)
                            .border(1.dp, DarkBorderSubtle, CircleShape)
                            .clickable(onClick = onOpenBackgroundPermissions)
                            .testTag("timer_notifications_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = if (isAr) "التنبيهات والأذونات" else "Notifications",
                            tint = DarkTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Session Options Button (Sliders / Tune) directly next to Bell
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(DarkSurface)
                            .border(
                                width = 1.dp,
                                color = if (hasActiveSessionOption) CoralPrimary.copy(alpha = 0.6f) else DarkBorderSubtle,
                                shape = CircleShape
                            )
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showSessionOptionsSheet = true
                            }
                            .testTag("timer_session_options_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = when (lang) {
                                AppLanguage.AR -> "خيارات الجلسة"
                                AppLanguage.EN -> "Session Options"
                                AppLanguage.FR -> "Options de session"
                            },
                            tint = if (hasActiveSessionOption) CoralPrimary else DarkTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        if (hasActiveSessionOption) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 7.dp, end = 7.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (strictActive) CoralPrimary else ForestEmerald)
                            )
                        }
                    }
                }
            }

            // Status banner if active (e.g. strict mode warning)
            val banner = uiState.statusBannerMessage
            if (!banner.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onDismissStatusBanner),
                    shape = RoundedCornerShape(12.dp),
                    color = CoralContainerDark,
                    border = BorderStroke(1.dp, CoralPrimary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = banner,
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkTextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(34.dp))

            // --- Center Circular Timer (CLEAN & MATURE — NO MASCOT INSIDE) ---
            IsolatedFocusTimerDial(
                timer = timer,
                timerTickFlow = timerTickFlow,
                contextLabel = contextLabel,
                statusSubtext = statusSubtext,
                accentColor = accentColor
            )

            Spacer(modifier = Modifier.height(34.dp))

            // --- Single Primary Playback Controls Row: Skip | Primary Focus CTA | Stop ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Skip phase outline pill ("تخطي")
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipPhase()
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("timer_skip_button"),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, DarkBorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DarkSurface,
                        contentColor = DarkTextPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = DarkTextMuted
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when (lang) {
                            AppLanguage.AR -> "تخطي"
                            AppLanguage.EN -> "Skip"
                            AppLanguage.FR -> "Passer"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }

                // Primary Matte Tomato-Red Pill CTA ("بدء التركيز")
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (timer.isRunning) {
                            if (timer.strictMode && timer.phase == TimerPhase.FOCUS) {
                                onOpenStrictBlockerSetup()
                            } else {
                                onPause()
                            }
                        } else {
                            onStartOrResume()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("timer_play_pause_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Icon(
                        imageVector = when {
                            timer.isRunning && timer.strictMode && timer.phase == TimerPhase.FOCUS -> Icons.Default.Lock
                            timer.isRunning -> Icons.Default.Pause
                            else -> Icons.Default.PlayArrow
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            timer.isRunning && timer.strictMode && timer.phase == TimerPhase.FOCUS ->
                                if (isAr) "وضع صارم" else "Strict Mode"
                            timer.isRunning -> when (lang) {
                                AppLanguage.AR -> "إيقاف مؤقت"
                                AppLanguage.EN -> "Pause"
                                AppLanguage.FR -> "Pause"
                            }
                            timer.hasStarted -> when (lang) {
                                AppLanguage.AR -> "استئناف"
                                AppLanguage.EN -> "Resume"
                                AppLanguage.FR -> "Reprendre"
                            }
                            timer.phase != TimerPhase.FOCUS -> when (lang) {
                                AppLanguage.AR -> "بدء الراحة"
                                AppLanguage.EN -> "Start Break"
                                AppLanguage.FR -> "Démarrer"
                            }
                            else -> when (lang) {
                                AppLanguage.AR -> "بدء التركيز"
                                AppLanguage.EN -> "Start Focus"
                                AppLanguage.FR -> "Démarrer"
                            }
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                // Stop outline pill ("إيقاف")
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (timer.isRunning && timer.phase == TimerPhase.FOCUS) {
                            showAbandonDialog = true
                        } else {
                            onStop()
                        }
                    },
                    enabled = timer.hasStarted,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("timer_stop_or_mode_button"),
                    shape = CircleShape,
                    border = BorderStroke(
                        1.dp,
                        if (timer.hasStarted) CoralPrimary.copy(alpha = 0.45f) else DarkBorderSubtle
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DarkSurface,
                        contentColor = DarkTextPrimary,
                        disabledContainerColor = DarkSurface.copy(alpha = 0.55f),
                        disabledContentColor = DarkTextSecondary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (timer.hasStarted) CoralPrimary else DarkTextSecondary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when (lang) {
                            AppLanguage.AR -> "إيقاف"
                            AppLanguage.EN -> "Stop"
                            AppLanguage.FR -> "Arrêter"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // --- Current Task Card with Live Session Progress Bar ---
            MatteCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("timer_current_task_card"),
                containerColor = DarkSurface,
                borderColor = DarkBorderSubtle,
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp),
                onClick = { showTaskPickerSheet = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when (lang) {
                            AppLanguage.AR -> "المهمة الحالية"
                            AppLanguage.EN -> "Current Task"
                            AppLanguage.FR -> "Tâche en cours"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = DarkTextMuted
                    )
                    Surface(
                        shape = CircleShape,
                        color = DarkSurfaceVariant,
                        border = BorderStroke(1.dp, DarkBorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "+1 🍅",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = SunlightGold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeTask?.title ?: when (lang) {
                                AppLanguage.AR -> "تركيز حر — اضغط لاختيار مهمة"
                                AppLanguage.EN -> "Free Focus — Tap to select a task"
                                AppLanguage.FR -> "Focus libre — Choisir une tâche"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = DarkTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        val progressSubtitle = if (activeTask != null) {
                            val donePoms = activeTask.completedPomodoros
                            val estPoms = activeTask.estimatedPomodoros.coerceAtLeast(1)
                            val subDone = activeTask.subtasks.count { it.isDone }
                            val subTotal = activeTask.subtasks.size
                            if (subTotal > 0) {
                                if (isAr) "$subDone/$subTotal خطوات • $donePoms/$estPoms جلسات 🍅"
                                else "$subDone/$subTotal steps • $donePoms/$estPoms 🍅"
                            } else {
                                if (isAr) "$donePoms / $estPoms جلسات بومودورو مكتملة"
                                else "$donePoms / $estPoms Pomodoro sessions"
                            }
                        } else {
                            if (isAr) "اربط الجلسة بمهمة لتتبع التقدم تلقائياً"
                            else "Link a task to automatically track progress"
                        }
                        Text(
                            text = progressSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (activeTask != null && !activeTask.isCompleted) {
                            IconButton(
                                onClick = { onCompleteActiveTask(activeTask.id) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("timer_complete_task_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = if (isAr) "إكمال المهمة" else "Complete Task",
                                    tint = ForestEmerald,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = if (isAr) "تغيير المهمة" else "Switch Task",
                            tint = DarkTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Isolated live session progress bar (ticks smoothly every second without recomposing parent)
                LiveCurrentTaskProgressBar(
                    timer = timer,
                    timerTickFlow = timerTickFlow,
                    activeTask = activeTask,
                    accentColor = accentColor,
                    language = lang
                )
            }
        }
    }

    // --- Interactive Profile & Levels Modal Bottom Sheet ---
    if (showProfileLevelsSheet) {
        ProfileLevelsModalSheet(
            uiState = uiState,
            onDismiss = { showProfileLevelsSheet = false },
            onOpenAvatarPicker = onOpenAvatarPicker
        )
    }

    // --- Sleek Matte-Dark Session Options Modal Bottom Sheet ---
    if (showSessionOptionsSheet) {
        val sessionSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSessionOptionsSheet = false },
            sheetState = sessionSheetState,
            containerColor = DarkSurface,
            contentColor = DarkTextPrimary,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("timer_session_options_sheet"),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(CoralContainerDark)
                            .border(1.dp, CoralPrimary.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = CoralPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (lang) {
                                AppLanguage.AR -> "خيارات الجلسة"
                                AppLanguage.EN -> "Session Options"
                                AppLanguage.FR -> "Options de session"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = DarkTextPrimary
                        )
                        Text(
                            text = when (lang) {
                                AppLanguage.AR -> "المدة، الوضع الصارم، وأصوات التركيز"
                                AppLanguage.EN -> "Duration, strict mode & focus sounds"
                                AppLanguage.FR -> "Durée, mode strict et sons d'ambiance"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkTextMuted
                        )
                    }
                }

                // 1. Duration Presets + Quick "+5 د" + Mode Switch
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = when (lang) {
                            AppLanguage.AR -> "مدة الجلسة السريعة"
                            AppLanguage.EN -> "Duration Presets"
                            AppLanguage.FR -> "Durées rapides"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = DarkTextPrimary
                    )

                    // 2x2 Grid of Duration Presets
                    QuickTimerPresets.chunked(2).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                val isActive = timer.countMode == TimerCountMode.COUNTDOWN &&
                                    timer.phase == preset.phase &&
                                    timer.totalPhaseSeconds == preset.minutes * 60
                                val label = when (lang) {
                                    AppLanguage.AR -> preset.labelAr
                                    AppLanguage.EN -> preset.labelEn
                                    AppLanguage.FR -> preset.labelFr
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectPreset(preset.phase, preset.minutes)
                                        }
                                        .testTag(preset.testTag),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isActive) CoralContainerDark else DarkSurfaceVariant,
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (isActive) CoralPrimary else DarkBorderSubtle
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isActive) DarkTextPrimary else DarkTextMuted,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Quick +5m & Countdown/Stopwatch Mode Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onAdjustTimeSeconds(5 * 60)
                                }
                                .testTag("timer_add_5min_button"),
                            shape = RoundedCornerShape(12.dp),
                            color = DarkSurfaceVariant,
                            border = BorderStroke(1.dp, DarkBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = null,
                                    tint = SunlightGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isAr) "+5 د إضافية" else "+5 min",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkTextPrimary,
                                    maxLines = 1
                                )
                            }
                        }

                        val isStopwatchMode = timer.countMode == TimerCountMode.STOPWATCH
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val nextMode = if (isStopwatchMode) {
                                        TimerCountMode.COUNTDOWN
                                    } else {
                                        TimerCountMode.STOPWATCH
                                    }
                                    onSetCountMode(nextMode)
                                }
                                .testTag("timer_mode_toggle_button"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isStopwatchMode) CoralContainerDark else DarkSurfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (isStopwatchMode) CoralPrimary else DarkBorderSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isStopwatchMode) Icons.Default.AvTimer else Icons.Default.Timer,
                                    contentDescription = null,
                                    tint = if (isStopwatchMode) CoralPrimary else DarkTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isStopwatchMode) {
                                        if (isAr) "ساعة إيقاف" else "Stopwatch"
                                    } else {
                                        if (isAr) "عد تنازلي" else "Countdown"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DarkTextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // 2. Strict Mode ("الوضع الصارم") Toggle Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timer_strict_mode_card"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (strictActive) CoralContainerDark else DarkSurfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (strictActive) CoralPrimary.copy(alpha = 0.65f) else DarkBorderSubtle
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (strictActive) CoralPrimary.copy(alpha = 0.2f) else DarkSurface)
                                    .border(
                                        1.dp,
                                        if (strictActive) CoralPrimary else DarkBorderSubtle,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = if (strictActive) CoralPrimary else DarkTextMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (lang) {
                                        AppLanguage.AR -> "الوضع الصارم"
                                        AppLanguage.EN -> "Strict Mode"
                                        AppLanguage.FR -> "Mode strict"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkTextPrimary
                                )
                                Text(
                                    text = when (lang) {
                                        AppLanguage.AR -> "يمنع إيقاف الجلسة مؤقتاً ويحمي تركيزك"
                                        AppLanguage.EN -> "Prevents pausing mid-session to protect focus"
                                        AppLanguage.FR -> "Empêche la pause pendant la session"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkTextMuted
                                )
                            }
                            Switch(
                                checked = timer.strictMode,
                                onCheckedChange = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleStrictMode()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = CoralPrimary,
                                    uncheckedThumbColor = DarkTextMuted,
                                    uncheckedTrackColor = DarkSurface
                                ),
                                modifier = Modifier.testTag("timer_strict_mode_switch")
                            )
                        }

                        // Direct link to full Strict App Blocker setup
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    showSessionOptionsSheet = false
                                    onOpenStrictBlockerSetup()
                                }
                                .testTag("timer_strict_mode_button"),
                            shape = RoundedCornerShape(10.dp),
                            color = DarkSurface,
                            border = BorderStroke(1.dp, DarkBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = when (lang) {
                                        AppLanguage.AR -> "إعدادات درع حظر التطبيقات"
                                        AppLanguage.EN -> "Configure App Blocker Shield"
                                        AppLanguage.FR -> "Configurer le bloqueur d'apps"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (settings.strictBlockerEnabled) ForestEmerald else DarkTextMuted,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (settings.strictBlockerEnabled) {
                                        if (isAr) "مفعل" else "Active"
                                    } else {
                                        if (isAr) "تخصيص" else "Setup"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoralPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // 3. Focus Sounds ("أصوات التركيز") Selector + Volume
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (soundActive) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = if (soundActive) ForestEmerald else DarkTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when (lang) {
                                    AppLanguage.AR -> "أصوات التركيز"
                                    AppLanguage.EN -> "Focus Sounds"
                                    AppLanguage.FR -> "Sons de concentration"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = DarkTextPrimary
                            )
                        }
                        if (soundActive) {
                            Surface(
                                shape = CircleShape,
                                color = ForestContainerDark,
                                border = BorderStroke(1.dp, ForestEmerald.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = settings.whiteNoise.label(s),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ForestEmerald,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("timer_white_noise_selector")
                    ) {
                        WhiteNoiseType.entries.forEach { noise ->
                            val selected = settings.whiteNoise == noise
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSetWhiteNoise(noise)
                                    }
                                    .testTag("white_noise_option_${noise.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) CoralContainerDark else DarkSurfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) CoralPrimary else DarkBorderSubtle
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = noise.label(s),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = DarkTextPrimary
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = CoralPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (soundActive) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VolumeUp,
                                contentDescription = null,
                                tint = DarkTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Slider(
                                value = settings.whiteNoiseVolume,
                                onValueChange = onSetWhiteNoiseVolume,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = CoralPrimary,
                                    activeTrackColor = CoralPrimary,
                                    inactiveTrackColor = TrackCharcoal
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Task Picker Modal Bottom Sheet ---
    if (showTaskPickerSheet) {
        val activeTasks = remember(uiState.data.tasks) {
            uiState.data.tasks.filter { !it.isCompleted }
        }
        ModalBottomSheet(
            onDismissRequest = { showTaskPickerSheet = false },
            containerColor = DarkSurface,
            contentColor = DarkTextPrimary,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = if (isAr) "اختر مهمة للتركيز" else "Select Focus Task",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = DarkTextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Free Focus Option
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onSelectTask(null)
                            showTaskPickerSheet = false
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = if (timer.activeTaskId == null) CoralContainerDark else DarkSurfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (timer.activeTaskId == null) CoralPrimary else DarkBorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isAr) "تركيز حر (بدون مهمة محددة)" else "Free Focus (No specific task)",
                            style = MaterialTheme.typography.bodyLarge,
                            color = DarkTextPrimary
                        )
                        if (timer.activeTaskId == null) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = CoralPrimary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(activeTasks, key = { it.id }) { task ->
                        val isSelected = task.id == timer.activeTaskId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectTask(task.id)
                                    showTaskPickerSheet = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) CoralContainerDark else DarkSurfaceVariant,
                            border = BorderStroke(1.dp, if (isSelected) CoralPrimary else DarkBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = DarkTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${task.completedPomodoros}/${task.estimatedPomodoros} 🍅",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DarkTextMuted
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = CoralPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Stop / Abandon Confirmation Dialog ---
    if (showAbandonDialog) {
        AlertDialog(
            onDismissRequest = { showAbandonDialog = false },
            containerColor = DarkSurface,
            titleContentColor = DarkTextPrimary,
            textContentColor = DarkTextMuted,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = if (isAr) "إنهاء جلسة التركيز؟" else "End focus session?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isAr) {
                        "هل تريد إيقاف الجلسة الحالية وإعادة ضبط المؤقت؟"
                    } else {
                        "Stop the current focus session and reset the timer?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAbandonDialog = false
                        onStop()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary)
                ) {
                    Text(if (isAr) "إنهاء" else "Stop", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAbandonDialog = false }) {
                    Text(if (isAr) "متابعة التركيز" else "Keep Focusing", color = DarkTextMuted)
                }
            }
        )
    }
}

/**
 * Compatibility wrapper preserving FullScreenTimerOverlay signature if invoked as overlay on Expanded screens.
 */
@Composable
fun FullScreenTimerOverlay(
    uiState: MainUiState,
    timerTickFlow: StateFlow<TimerTickState> = remember(uiState.timer) {
        MutableStateFlow(
            TimerTickState(
                remainingSeconds = uiState.timer.remainingSeconds,
                stopwatchSeconds = uiState.timer.stopwatchSeconds,
                totalPhaseSeconds = uiState.timer.totalPhaseSeconds
            )
        )
    },
    s: Strings,
    onCollapse: () -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onSkipBreak: () -> Unit,
    onSelectPreset: (TimerPhase, Int) -> Unit = { _, _ -> },
    onSetCountMode: (TimerCountMode) -> Unit,
    onToggleStrictMode: () -> Unit,
    onSelectTask: (String?) -> Unit,
    onCompleteActiveTask: (String) -> Unit,
    onSetWhiteNoise: (WhiteNoiseType) -> Unit,
    onSetWhiteNoiseVolume: (Float) -> Unit,
    onOpenStrictBlockerSetup: () -> Unit,
    onOpenBackgroundPermissions: () -> Unit = {},
    onOpenAvatarPicker: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onDismissStatusBanner: () -> Unit,
    onAdjustTimeSeconds: (Int) -> Unit = {}
) {
    FocusTimerScreen(
        uiState = uiState,
        timerTickFlow = timerTickFlow,
        s = s,
        onStartOrResume = onStartOrResume,
        onPause = onPause,
        onStop = onStop,
        onSkipPhase = onSkipBreak,
        onSelectPreset = onSelectPreset,
        onSetCountMode = onSetCountMode,
        onToggleStrictMode = onToggleStrictMode,
        onSelectTask = onSelectTask,
        onCompleteActiveTask = onCompleteActiveTask,
        onSetWhiteNoise = onSetWhiteNoise,
        onSetWhiteNoiseVolume = onSetWhiteNoiseVolume,
        onOpenStrictBlockerSetup = onOpenStrictBlockerSetup,
        onOpenBackgroundPermissions = onOpenBackgroundPermissions,
        onOpenAvatarPicker = onOpenAvatarPicker,
        onOpenAnalytics = onOpenAnalytics,
        onDismissStatusBanner = onDismissStatusBanner,
        onAdjustTimeSeconds = onAdjustTimeSeconds
    )
}
