package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.blocker.StrictAppBlockerManager
import com.example.i18n.AppStrings
import com.example.model.AppLanguage
import com.example.model.TaskPriority
import com.example.mascot.LivingTomatoOverlay
import com.example.mascot.TomatoDebugPanel
import com.example.notifications.FocusNotificationManager
import com.example.notifications.SystemPermissionsHelper
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import com.example.ui.components.AvatarPickerDialog
import com.example.ui.components.TomatoOnboardingScreen
import com.example.ui.components.TomatoTakeoverModal
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.ForestEmerald
import kotlinx.coroutines.delay
import com.example.ui.components.AllFilesAccessPermissionDialog
import com.example.ui.components.BackgroundTimerPermissionsDialog
import com.example.ui.components.CalendarDialog
import com.example.ui.components.FloatingMiniTimerBar
import com.example.ui.components.ForestDialog
import com.example.ui.components.FreshInstallAutoRestoreDialog
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.ui.components.IntroVideoSplashScreen
import com.example.ui.components.FullScreenTimerOverlay
import com.example.ui.components.MainTaskWorkspace
import com.example.ui.components.ReportsDialog
import com.example.ui.components.SettingsDialog
import com.example.ui.components.SidebarPanel
import com.example.ui.components.StrictBlockerSetupDialog
import com.example.ui.components.TaskInspectorPanel
import com.example.ui.components.TomatoAiDialog
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.FocusTodoTheme
import com.example.viewmodel.FocusTodoViewModel
import com.example.viewmodel.MainUiState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val isDirectLaunchAction =
            intent?.getBooleanExtra(StrictAppBlockerManager.EXTRA_STRICT_BLOCK_TRIGGERED, false) == true ||
                intent?.getBooleanExtra(FocusNotificationManager.EXTRA_OPEN_FULLSCREEN_TIMER, false) == true ||
                intent?.getStringExtra(FocusNotificationManager.EXTRA_OPEN_SECTION) != null ||
                intent?.action == "com.example.focustodo.SHORTCUT_ADD_TASK" ||
                intent?.action == "com.example.focustodo.SHORTCUT_START_FOCUS"

        setContent {
            var showIntroSplash by rememberSaveable { mutableStateOf(!isDirectLaunchAction) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF121212))
            ) {
                if (showIntroSplash) {
                    // Render ONLY the lightweight Intro on initial startup; defer ViewModel & Dashboard until finished
                    IntroVideoSplashScreen(
                        onFinished = { showIntroSplash = false }
                    )
                } else {
                    MainAppSession(activity = this@MainActivity)
                }
            }
        }
    }
}

@Composable
private fun MainAppSession(activity: ComponentActivity) {
    val viewModel: FocusTodoViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        val intent = activity.intent
        if (intent?.getBooleanExtra(StrictAppBlockerManager.EXTRA_STRICT_BLOCK_TRIGGERED, false) == true) {
            viewModel.notifyStrictBlockTriggered()
            intent.removeExtra(StrictAppBlockerManager.EXTRA_STRICT_BLOCK_TRIGGERED)
        }
        if (intent?.getBooleanExtra(FocusNotificationManager.EXTRA_OPEN_FULLSCREEN_TIMER, false) == true) {
            viewModel.setShowFullScreenTimer(true)
            intent.removeExtra(FocusNotificationManager.EXTRA_OPEN_FULLSCREEN_TIMER)
        }
        intent?.getStringExtra(FocusNotificationManager.EXTRA_OPEN_SECTION)?.let { section ->
            viewModel.handleNotificationSectionIntent(section)
            intent.removeExtra(FocusNotificationManager.EXTRA_OPEN_SECTION)
        }
        viewModel.handleLauncherShortcutAction(intent?.action)
    }

    DisposableEffect(Unit) {
        val listener = androidx.core.util.Consumer<android.content.Intent> { newIntent ->
            if (newIntent.getBooleanExtra(StrictAppBlockerManager.EXTRA_STRICT_BLOCK_TRIGGERED, false)) {
                viewModel.notifyStrictBlockTriggered()
                newIntent.removeExtra(StrictAppBlockerManager.EXTRA_STRICT_BLOCK_TRIGGERED)
            }
            if (newIntent.getBooleanExtra(FocusNotificationManager.EXTRA_OPEN_FULLSCREEN_TIMER, false)) {
                viewModel.setShowFullScreenTimer(true)
                newIntent.removeExtra(FocusNotificationManager.EXTRA_OPEN_FULLSCREEN_TIMER)
            }
            newIntent.getStringExtra(FocusNotificationManager.EXTRA_OPEN_SECTION)?.let { section ->
                viewModel.handleNotificationSectionIntent(section)
                newIntent.removeExtra(FocusNotificationManager.EXTRA_OPEN_SECTION)
            }
            viewModel.handleLauncherShortcutAction(newIntent.action)
        }
        activity.addOnNewIntentListener(listener)
        onDispose {
            activity.removeOnNewIntentListener(listener)
        }
    }

    FocusTodoAppRoot(
        uiState = uiState,
        viewModel = viewModel
    )
}

@Composable
fun FocusTodoAppRoot(
    uiState: MainUiState,
    viewModel: FocusTodoViewModel
) {
    val settings = uiState.data.settings
    val isArabic = settings.language == AppLanguage.AR
    val s = AppStrings.get(settings.language)
    val layoutDir = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refreshSystemPermissions()
    }

    val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.onAppResumed()
    }

    LaunchedEffect(uiState.permissionRequestTrigger) {
        if (uiState.permissionRequestTrigger > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!uiState.systemPermissions.notificationsGranted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        FocusTodoTheme(darkTheme = settings.darkTheme) {
            if (!uiState.isLoaded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = CoralPrimary)
                }
                return@FocusTodoTheme
            }

            if (!uiState.hasCompletedOnboarding) {
                TomatoOnboardingScreen(
                    currentLanguage = settings.language,
                    initialProfile = uiState.userProfile,
                    isSigningIn = uiState.cloudSync.isAuthInProgress,
                    authWelcomeMessage = uiState.onboardingAuthWelcomeMessage,
                    isReturningUser = uiState.onboardingIsReturningUser,
                    onSelectLanguage = { viewModel.setLanguage(it) },
                    onStartGoogleSignIn = { act, draft, onFallback ->
                        viewModel.startOnboardingGoogleSignIn(act, draft, onFallback)
                    },
                    onLegacyGoogleSignInResult = { data, draft ->
                        viewModel.handleOnboardingLegacyGoogleSignInResult(data, draft)
                    },
                    onCompleteOnboarding = { viewModel.completeOnboarding(it) }
                )
                return@FocusTodoTheme
            }

            LaunchedEffect(uiState.isLoaded, uiState.hasCompletedOnboarding) {
                if (uiState.isLoaded && uiState.hasCompletedOnboarding) {
                    delay(1200L)
                    viewModel.maybeShowTomatoCoachTip()
                }
            }

            val selectedTask = uiState.data.tasks.find { it.id == uiState.selectedTaskId }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isExpanded = maxWidth >= 900.dp

                if (isExpanded) {
                    // 3-Pane Desktop / Tablet Layout
                    Box(modifier = Modifier.fillMaxSize()) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            SidebarPanel(
                                uiState = uiState,
                                s = s,
                                onSelectDestination = { viewModel.selectDestination(it) },
                                onOpenReports = { viewModel.setShowReports(true) },
                                onOpenForest = { viewModel.setShowForest(true) },
                                onOpenSettings = { viewModel.setShowSettings(true) },
                                onAddFolder = { viewModel.addFolder(it) },
                                onRenameFolder = { id, name -> viewModel.renameFolder(id, name) },
                                onDeleteFolder = { viewModel.deleteFolder(it) },
                                onToggleFolderExpanded = { viewModel.toggleFolderExpanded(it) },
                                onSaveProject = { id, name, color, folderId ->
                                    viewModel.saveProject(id, name, color, folderId)
                                },
                                onToggleArchiveProject = { viewModel.toggleArchiveProject(it) },
                                onDeleteProject = { viewModel.deleteProject(it) },
                                onAddTag = { name, color -> viewModel.addTag(name, color) },
                                onDeleteTag = { viewModel.deleteTag(it) },
                                onOpenCalendar = { viewModel.setShowCalendar(true) },
                                onOpenTomatoAi = { viewModel.setShowTomatoAi(true) },
                                onOpenAvatarPicker = { viewModel.setShowAvatarPicker(true) },
                                onDismissGreetingBanner = { viewModel.dismissGreetingBannerToday() },
                                modifier = Modifier.width(290.dp)
                            )

                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                MainTaskWorkspace(
                                    uiState = uiState,
                                    s = s,
                                    isCompact = false,
                                    onOpenDrawer = {},
                                    onOpenReports = { viewModel.setShowReports(true) },
                                    onOpenForest = { viewModel.setShowForest(true) },
                                    onToggleLanguage = { viewModel.toggleLanguage() },
                                    onToggleTheme = { viewModel.toggleDarkTheme() },
                                    onSortChange = { viewModel.setSortOption(it) },
                                    onToggleShowCompleted = { viewModel.toggleShowCompletedAccordion() },
                                    onAddTask = { title, poms, due, someday, event, prio, projId, tags, reminderTime ->
                                        viewModel.addTask(title, poms, due, someday, event, prio, projId, tags, reminderTime)
                                    },
                                    onToggleTaskCompleted = { viewModel.toggleTaskCompleted(it) },
                                    onInspectTask = { viewModel.openTaskInspector(it) },
                                    onStartFocusForTask = { viewModel.startFocusForTask(it, openFullScreen = true) },
                                    onDeleteTaskWithUndo = { viewModel.deleteTaskWithUndo(it) },
                                    onCycleTaskPriority = { viewModel.cycleTaskPriority(it) },
                                    onBreakDownTaskWithAi = { viewModel.breakDownTaskWithAi(it) },
                                    onPostponeTaskToTomorrow = { viewModel.postponeTaskToTomorrow(it) },
                                    onDuplicateTask = { viewModel.duplicateTask(it) },
                                    onQuickFocus25Min = { viewModel.startQuickFocus25Min() },
                                    onOpenTomatoAi = { viewModel.setShowTomatoAi(true) },
                                    onShortcutUsed = { viewModel.markShortcutUsed(it) }
                                )

                                FloatingMiniTimerBar(
                                    uiState = uiState,
                                    s = s,
                                    onExpand = { viewModel.setShowFullScreenTimer(true) },
                                    onStartOrResume = { viewModel.startOrResumeTimer() },
                                    onPause = { viewModel.pauseTimer() },
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }

                            if (selectedTask != null) {
                                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                TaskInspectorPanel(
                                    task = selectedTask,
                                    projects = uiState.data.projects,
                                    tags = uiState.data.tags,
                                    defaultPomodoroMinutes = settings.pomodoroMinutes,
                                    language = settings.language,
                                    s = s,
                                    onClose = { viewModel.openTaskInspector(null) },
                                    onToggleComplete = { viewModel.toggleTaskCompleted(selectedTask.id) },
                                    onUpdateTask = { transform -> viewModel.updateTask(selectedTask.id, transform) },
                                    onAddSubtask = { viewModel.addSubtask(selectedTask.id, it) },
                                    onToggleSubtask = { viewModel.toggleSubtask(selectedTask.id, it) },
                                    onDeleteSubtask = { viewModel.deleteSubtask(selectedTask.id, it) },
                                    onStartFocus = { viewModel.startFocusForTask(selectedTask.id, openFullScreen = true) },
                                    onDeleteTask = { viewModel.deleteTask(selectedTask.id) },
                                    onBreakDownWithAi = { viewModel.breakDownTaskWithAi(it) },
                                    modifier = Modifier.width(340.dp)
                                )
                            }
                        }
                    }
                } else {
                    // Compact / Medium Phone Layout:
                    // Main Home Screen (الرئيسية) <-> Task List Screen (المهام) + Slide-over Task Detail (تفاصيل المهمة)
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (uiState.showHomeScreenOnCompact) {
                                SidebarPanel(
                                    uiState = uiState,
                                    s = s,
                                    onSelectDestination = { dest ->
                                        viewModel.selectDestination(dest)
                                    },
                                    onOpenReports = { viewModel.setShowReports(true) },
                                    onOpenForest = { viewModel.setShowForest(true) },
                                    onOpenSettings = { viewModel.setShowSettings(true) },
                                    onAddFolder = { viewModel.addFolder(it) },
                                    onRenameFolder = { id, name -> viewModel.renameFolder(id, name) },
                                    onDeleteFolder = { viewModel.deleteFolder(it) },
                                    onToggleFolderExpanded = { viewModel.toggleFolderExpanded(it) },
                                    onSaveProject = { id, name, color, folderId ->
                                        viewModel.saveProject(id, name, color, folderId)
                                    },
                                    onToggleArchiveProject = { viewModel.toggleArchiveProject(it) },
                                    onDeleteProject = { viewModel.deleteProject(it) },
                                    onAddTag = { name, color -> viewModel.addTag(name, color) },
                                    onDeleteTag = { viewModel.deleteTag(it) },
                                    onOpenCalendar = { viewModel.setShowCalendar(true) },
                                    onOpenTomatoAi = { viewModel.setShowTomatoAi(true) },
                                    onOpenAvatarPicker = { viewModel.setShowAvatarPicker(true) },
                                    onDismissGreetingBanner = { viewModel.dismissGreetingBannerToday() },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                BackHandler {
                                    viewModel.setShowHomeScreenOnCompact(true)
                                }
                                MainTaskWorkspace(
                                    uiState = uiState,
                                    s = s,
                                    isCompact = true,
                                    onOpenDrawer = { viewModel.setShowHomeScreenOnCompact(true) },
                                    onOpenReports = { viewModel.setShowReports(true) },
                                    onOpenForest = { viewModel.setShowForest(true) },
                                    onToggleLanguage = { viewModel.toggleLanguage() },
                                    onToggleTheme = { viewModel.toggleDarkTheme() },
                                    onSortChange = { viewModel.setSortOption(it) },
                                    onToggleShowCompleted = { viewModel.toggleShowCompletedAccordion() },
                                    onAddTask = { title, poms, due, someday, event, prio, projId, tags, reminderTime ->
                                        viewModel.addTask(title, poms, due, someday, event, prio, projId, tags, reminderTime)
                                    },
                                    onToggleTaskCompleted = { viewModel.toggleTaskCompleted(it) },
                                    onInspectTask = { viewModel.openTaskInspector(it) },
                                    onStartFocusForTask = { viewModel.startFocusForTask(it, openFullScreen = true) },
                                    onDeleteTaskWithUndo = { viewModel.deleteTaskWithUndo(it) },
                                    onCycleTaskPriority = { viewModel.cycleTaskPriority(it) },
                                    onBreakDownTaskWithAi = { viewModel.breakDownTaskWithAi(it) },
                                    onPostponeTaskToTomorrow = { viewModel.postponeTaskToTomorrow(it) },
                                    onDuplicateTask = { viewModel.duplicateTask(it) },
                                    onQuickFocus25Min = { viewModel.startQuickFocus25Min() },
                                    onOpenTomatoAi = { viewModel.setShowTomatoAi(true) },
                                    onShortcutUsed = { viewModel.markShortcutUsed(it) }
                                )
                            }

                            FloatingMiniTimerBar(
                                uiState = uiState,
                                s = s,
                                onExpand = { viewModel.setShowFullScreenTimer(true) },
                                onStartOrResume = { viewModel.startOrResumeTimer() },
                                onPause = { viewModel.pauseTimer() },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }

                    // Slide-Over Task Detail Screen (تفاصيل المهمة) for Compact Screens
                    AnimatedVisibility(
                        visible = selectedTask != null,
                        enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                        exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
                    ) {
                        selectedTask?.let { task ->
                            BackHandler { viewModel.openTaskInspector(null) }
                            Surface(
                                modifier = Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.background
                            ) {
                                TaskInspectorPanel(
                                    task = task,
                                    projects = uiState.data.projects,
                                    tags = uiState.data.tags,
                                    defaultPomodoroMinutes = settings.pomodoroMinutes,
                                    language = settings.language,
                                    s = s,
                                    onClose = { viewModel.openTaskInspector(null) },
                                    onToggleComplete = { viewModel.toggleTaskCompleted(task.id) },
                                    onUpdateTask = { transform -> viewModel.updateTask(task.id, transform) },
                                    onAddSubtask = { viewModel.addSubtask(task.id, it) },
                                    onToggleSubtask = { viewModel.toggleSubtask(task.id, it) },
                                    onDeleteSubtask = { viewModel.deleteSubtask(task.id, it) },
                                    onStartFocus = { viewModel.startFocusForTask(task.id, openFullScreen = true) },
                                    onDeleteTask = { viewModel.deleteTask(task.id) },
                                    onBreakDownWithAi = { viewModel.breakDownTaskWithAi(it) },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                // Calendar Screen (التقويم)
                if (uiState.showCalendar) {
                    CalendarDialog(
                        uiState = uiState,
                        s = s,
                        onDismiss = { viewModel.setShowCalendar(false) },
                        onAddTaskOnDate = { title, epochDay, reminderTime ->
                            viewModel.addTask(
                                title = title,
                                estimatedPomodoros = 1,
                                dueDateEpochDay = epochDay,
                                isSomeday = false,
                                isEvent = true,
                                priority = TaskPriority.NONE,
                                projectId = null,
                                tagIds = emptyList(),
                                reminderTime = reminderTime
                            )
                        },
                        onInspectTask = { taskId -> viewModel.openTaskInspector(taskId) },
                        onToggleTaskCompleted = { taskId -> viewModel.toggleTaskCompleted(taskId) }
                    )
                }

                // Full-Screen Pomodoro Timer Overlay
                AnimatedVisibility(
                    visible = uiState.showFullScreenTimer,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                ) {
                    FullScreenTimerOverlay(
                        uiState = uiState,
                        s = s,
                        onCollapse = { viewModel.setShowFullScreenTimer(false) },
                        onStartOrResume = { viewModel.startOrResumeTimer() },
                        onPause = { viewModel.pauseTimer() },
                        onStop = { viewModel.stopOrAbandonTimer() },
                        onSkipBreak = { viewModel.skipBreak() },
                        onSetCountMode = { viewModel.setTimerCountMode(it) },
                        onToggleStrictMode = { viewModel.toggleStrictMode() },
                        onSelectTask = { viewModel.selectActiveFocusTask(it) },
                        onCompleteActiveTask = { viewModel.toggleTaskCompleted(it) },
                        onSetWhiteNoise = { viewModel.setWhiteNoise(it) },
                        onSetWhiteNoiseVolume = { viewModel.setWhiteNoiseVolume(it) },
                        onOpenStrictBlockerSetup = { viewModel.setShowStrictBlockerSetup(true) },
                        onDismissStatusBanner = { viewModel.clearStatusBanner() },
                        onAdjustTimeSeconds = { viewModel.adjustTimerSeconds(it) }
                    )
                }

                // Strict App Blocker Setup & Whitelist Screen (🛡️ الحظر الصارم)
                AnimatedVisibility(
                    visible = uiState.showStrictBlockerSetup,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 6 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 6 })
                ) {
                    StrictBlockerSetupDialog(
                        uiState = uiState,
                        onDismiss = { viewModel.setShowStrictBlockerSetup(false) },
                        onSetStrictBlockerEnabled = { viewModel.setStrictBlockerEnabled(it) },
                        onToggleWhitelistedApp = { viewModel.toggleWhitelistedApp(it) },
                        onRefreshBlockerPermissions = { viewModel.refreshStrictBlockerPermissions() }
                    )
                }

                // Statistics Screen (الإحصائيات)
                AnimatedVisibility(
                    visible = uiState.showReports,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 6 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 6 })
                ) {
                    ReportsDialog(
                        uiState = uiState,
                        s = s,
                        onDismiss = { viewModel.setShowReports(false) },
                        onAddManualRecord = { taskId, projectId, day, hr, min, dur ->
                            viewModel.addManualFocusRecord(taskId, projectId, day, hr, min, dur)
                        }
                    )
                }

                // Forest Gamification Modal
                AnimatedVisibility(
                    visible = uiState.showForest,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 6 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 6 })
                ) {
                    ForestDialog(
                        uiState = uiState,
                        s = s,
                        onDismiss = { viewModel.setShowForest(false) },
                        onUnlockOrSelectSpecies = { viewModel.unlockOrSelectSpecies(it) }
                    )
                }

                // Settings Screen (الإعدادات)
                AnimatedVisibility(
                    visible = uiState.showSettings,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 6 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 6 })
                ) {
                    SettingsDialog(
                        uiState = uiState,
                        s = s,
                        onDismiss = { viewModel.setShowSettings(false) },
                        onUpdateSettings = { viewModel.updateSettings(it) },
                        onRequestPermissions = { viewModel.requestNativePermissionsIfMissing() },
                        onOpenBackgroundPermissionsModal = { viewModel.setShowBackgroundPermissionsModal(true) },
                        onExportJson = { viewModel.exportBackupJson() },
                        onExportManualBackupToDocuments = { onResult ->
                            viewModel.exportManualBackupToDocuments(onResult)
                        },
                        onExportManualBackupWithSummary = { onResult ->
                            viewModel.exportManualBackupWithSummary(onResult)
                        },
                        onCreateShareableBackupFile = { viewModel.createShareableBackupFile() },
                        onParseBackupPreview = { viewModel.parseBackupPreview(it) },
                        onImportBackupState = { parsed, mode -> viewModel.importBackupState(parsed, mode) },
                        onResetDemoData = { viewModel.resetDemoData() },
                        onStartGoogleSignIn = { act, onFallback -> viewModel.startGoogleSignIn(act, onFallback) },
                        onLegacyGoogleSignInResult = { data -> viewModel.handleLegacyGoogleSignInResult(data) },
                        onSyncCloudNow = { viewModel.triggerFullCloudSync(isManual = true) },
                        onSignOutCloud = { viewModel.signOutFromCloud() },
                        onUpdateUserProfile = { viewModel.updateUserProfile(it) },
                        onOpenAvatarPicker = { viewModel.setShowAvatarPicker(true) },
                        onOpenStrictBlockerSetup = { viewModel.setShowStrictBlockerSetup(true) },
                        onOpenMascotDebugPanel = { viewModel.setShowMascotDebugPanel(true) },
                        isFloatingMascotEnabled = uiState.isFloatingMascotEnabled,
                        onToggleFloatingMascot = { viewModel.setFloatingMascotEnabled(it) }
                    )
                }

                // Background Timer Permissions Modal (أذونات المؤقت في الخلفية)
                AnimatedVisibility(
                    visible = uiState.showBackgroundPermissionsModal,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 6 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 6 })
                ) {
                    BackgroundTimerPermissionsDialog(
                        uiState = uiState,
                        s = s,
                        onDismiss = { viewModel.setShowBackgroundPermissionsModal(false) },
                        onToggleLockedInRecents = { confirmed ->
                            viewModel.updateSettings { it.copy(lockedInRecentsConfirmed = confirmed) }
                        }
                    )
                }

                // Tomato AI Chat Assistant Screen (Tomato AI 🍅)
                AnimatedVisibility(
                    visible = uiState.showTomatoAi,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 6 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 6 })
                ) {
                    val todayEpoch = com.example.data.DateUtils.epochDayFromMillis(System.currentTimeMillis())
                    val pendingTasksCount = uiState.data.tasks.count { !it.isCompleted }
                    val overdueTasksCount = uiState.data.tasks.count { !it.isCompleted && it.dueDateEpochDay != null && it.dueDateEpochDay < todayEpoch }
                    TomatoAiDialog(
                        apiKey = uiState.tomatoAiApiKey,
                        selectedModel = uiState.tomatoAiSelectedModel,
                        selectedModelId = uiState.tomatoAiSelectedModelId,
                        availableModels = uiState.tomatoAiAvailableModels,
                        isRefreshingModels = uiState.tomatoAiIsRefreshingModels,
                        liveStatus = uiState.tomatoAiLiveStatus,
                        savedRules = uiState.tomatoAiSavedRules,
                        messages = uiState.tomatoAiMessages,
                        isLoading = uiState.tomatoAiIsLoading,
                        language = settings.language,
                        mascotState = uiState.mascotState.state,
                        onSaveApiKey = { viewModel.saveTomatoAiApiKey(it) },
                        onSelectModel = { viewModel.selectTomatoAiModel(it) },
                        onSelectModelId = { viewModel.selectTomatoAiModelId(it) },
                        onRefreshModels = { viewModel.refreshAvailableGeminiModels() },
                        onSendMessage = { viewModel.sendTomatoAiMessage(it) },
                        onSendMultimodalMessage = { text, b64, mime ->
                            viewModel.sendTomatoAiMultimodalMessage(text, b64, mime)
                        },
                        onStopGenerating = { viewModel.stopTomatoAiGeneration() },
                        onRegenerateMessage = { viewModel.regenerateAiMessage(it) },
                        onUndoMessageAction = { viewModel.undoAiMessageAction(it) },
                        onConfirmPreview = { viewModel.confirmTomatoPreview(it) },
                        onCancelPreview = { viewModel.cancelTomatoPreview(it) },
                        onClearSavedRules = { viewModel.clearAllSavedAiRules() },
                        pendingTasksCount = pendingTasksCount,
                        overdueTasksCount = overdueTasksCount,
                        onClearChat = { viewModel.clearTomatoAiChat() },
                        onOpenMascotDebug = { viewModel.setShowMascotDebugPanel(true) },
                        onDismiss = { viewModel.setShowTomatoAi(false) }
                    )
                }

                // Global Living Tomato Mascot Overlay (Single Tomato Rule: hide whenever any contextual tomato is visible)
                val hasContextualTomatoVisible = !uiState.isFloatingMascotEnabled ||
                    uiState.selectedTaskId != null ||
                    uiState.activeTomatoTakeover != null ||
                    ((isExpanded || uiState.showHomeScreenOnCompact) && !uiState.isGreetingBannerDismissedToday) ||
                    (!uiState.showHomeScreenOnCompact && uiState.data.tasks.isEmpty())

                val isAnyModalOpen = hasContextualTomatoVisible ||
                    uiState.showFullScreenTimer ||
                    uiState.showStrictBlockerSetup ||
                    uiState.showSettings ||
                    uiState.showReports ||
                    uiState.showForest ||
                    uiState.showCalendar ||
                    uiState.showTomatoAi ||
                    uiState.showBackgroundPermissionsModal ||
                    uiState.showMascotDebugPanel ||
                    uiState.showAvatarPicker ||
                    uiState.pendingAutoRestorePrompt != null

                LivingTomatoOverlay(
                    mascotUiState = uiState.mascotState,
                    language = settings.language,
                    isModalOrTimerOpen = isAnyModalOpen,
                    onPokeMascot = { viewModel.pokeLivingTomato() },
                    onOpenTomatoAi = { viewModel.setShowTomatoAi(true) },
                    onOpenDebugPanel = { viewModel.setShowMascotDebugPanel(true) },
                    onDismissBubble = { viewModel.dismissLivingTomatoBubble() },
                    onContextBlockedChanged = { blocked -> viewModel.setMascotContextBlocked(blocked) }
                )

                // 4-Category Avatar Picker Dialog
                if (uiState.showAvatarPicker) {
                    AvatarPickerDialog(
                        currentAvatar = uiState.userProfile.avatarEmoji,
                        language = settings.language,
                        onSelectAvatar = { emoji ->
                            viewModel.updateUserProfile { it.copy(avatarEmoji = emoji) }
                        },
                        onDismiss = { viewModel.setShowAvatarPicker(false) }
                    )
                }

                // Living Pomodoro Complete / Break / Abort Takeover Modal
                val takeoverEvent = uiState.activeTomatoTakeover
                if (takeoverEvent != null) {
                    TomatoTakeoverModal(
                        event = takeoverEvent,
                        language = settings.language,
                        onStartBreak = { viewModel.takeoverStartBreak() },
                        onAddFiveMinutes = { viewModel.takeoverAddFiveMinutes() },
                        onReturnToFocus = { viewModel.takeoverReturnToFocus() },
                        onOpenTomatoAi = {
                            viewModel.dismissTomatoTakeover()
                            viewModel.setShowTomatoAi(true)
                        },
                        onDismiss = { viewModel.dismissTomatoTakeover() }
                    )
                }

                // 4-second Undo Snackbar for Swipe-Left / Context-Menu Delete
                val undoMsg = uiState.undoSnackbarMessage
                if (undoMsg != null) {
                    LaunchedEffect(uiState.undoSnackbarId) {
                        delay(4000L)
                        viewModel.clearUndoSnackbar()
                    }
                    Snackbar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 84.dp),
                        containerColor = DarkSurface,
                        contentColor = DarkTextPrimary,
                        action = {
                            TextButton(onClick = { viewModel.undoLastDeletedTask() }) {
                                Text(
                                    text = when (settings.language) {
                                        AppLanguage.AR -> "تراجع"
                                        AppLanguage.FR -> "Annuler"
                                        AppLanguage.EN -> "Undo"
                                    },
                                    color = CoralPrimary
                                )
                            }
                        }
                    ) {
                        Text(text = undoMsg)
                    }
                }

                // Living Tomato Mascot Debug Panel (12 test buttons)
                AnimatedVisibility(
                    visible = uiState.showMascotDebugPanel,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 6 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 6 })
                ) {
                    TomatoDebugPanel(
                        mascotUiState = uiState.mascotState,
                        language = settings.language,
                        onTriggerState = { viewModel.triggerMascotDebugState(it) },
                        onTestHybridReaction = { viewModel.triggerMascotHybridReactionTest() },
                        onForceReset = { viewModel.forceResetLivingTomato() },
                        onDismiss = { viewModel.setShowMascotDebugPanel(false) }
                    )
                }

                // Fresh Install Existing Backup Auto-Restore Prompt
                val pendingRestore = uiState.pendingAutoRestorePrompt
                if (pendingRestore != null) {
                    FreshInstallAutoRestoreDialog(
                        prompt = pendingRestore,
                        isArabic = isArabic,
                        onRestoreAll = { viewModel.confirmRestoreFoundBackup() },
                        onStartFresh = { viewModel.dismissFoundBackupAndStartFresh() }
                    )
                } else if (uiState.showAllFilesAccessPrompt && !uiState.systemPermissions.allFilesAccessGranted) {
                    AllFilesAccessPermissionDialog(
                        isArabic = isArabic,
                        onGrantAccess = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                SystemPermissionsHelper.openAllFilesAccessSettings(context)
                            } else {
                                legacyStoragePermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_EXTERNAL_STORAGE,
                                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                                    )
                                )
                            }
                        },
                        onDismiss = { viewModel.dismissAllFilesAccessPrompt() }
                    )
                }
            }
        }
    }
}
