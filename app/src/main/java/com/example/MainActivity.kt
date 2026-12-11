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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.DateUtils
import com.example.i18n.AppStrings
import com.example.mascot.LivingTomatoOverlay
import com.example.mascot.TomatoDebugPanel
import com.example.model.AppLanguage
import com.example.model.TaskPriority
import com.example.notifications.FocusNotificationManager
import com.example.notifications.SystemPermissionsHelper
import com.example.ui.components.AllFilesAccessPermissionDialog
import com.example.ui.components.AvatarPickerDialog
import com.example.ui.components.BackgroundTimerPermissionsDialog
import com.example.ui.components.CalendarDialog
import com.example.ui.components.FloatingBottomNavDock
import com.example.ui.components.FocusTimerScreen
import com.example.ui.components.ForestDialog
import com.example.ui.components.FreshInstallAutoRestoreDialog
import com.example.ui.components.MainNavTab
import com.example.ui.components.MainTaskWorkspace
import com.example.ui.components.MatteDockBottomClearance
import com.example.ui.components.ReportsDialog
import com.example.ui.components.SettingsDialog
import com.example.ui.components.SidebarPanel
import com.example.ui.components.StrictBlockerSetupDialog
import com.example.ui.components.TaskInspectorPanel
import com.example.ui.components.TomatoAiDialog
import com.example.ui.components.TomatoOnboardingScreen
import com.example.ui.components.TomatoTakeoverModal
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.FocusTodoTheme
import com.example.viewmodel.FocusTodoViewModel
import com.example.viewmodel.MainUiState
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: FocusTodoViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                if (intent?.getBooleanExtra(StrictAppBlockerManager.EXTRA_STRICT_BLOCK_TRIGGERED, false) == true) {
                    viewModel.notifyStrictBlockTriggered()
                    intent?.removeExtra(StrictAppBlockerManager.EXTRA_STRICT_BLOCK_TRIGGERED)
                }
                if (intent?.getBooleanExtra(FocusNotificationManager.EXTRA_OPEN_FULLSCREEN_TIMER, false) == true) {
                    viewModel.setShowFullScreenTimer(true)
                    intent?.removeExtra(FocusNotificationManager.EXTRA_OPEN_FULLSCREEN_TIMER)
                }
                intent?.getStringExtra(FocusNotificationManager.EXTRA_OPEN_SECTION)?.let { section ->
                    viewModel.handleNotificationSectionIntent(section)
                    intent?.removeExtra(FocusNotificationManager.EXTRA_OPEN_SECTION)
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
                addOnNewIntentListener(listener)
                onDispose {
                    removeOnNewIntentListener(listener)
                }
            }

            FocusTodoAppRoot(
                uiState = uiState,
                viewModel = viewModel
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
            val activeTab = uiState.activeTab

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isExpanded = maxWidth >= 900.dp

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Primary 5-Tab Main Shell
                        when (activeTab) {
                            MainNavTab.TIMER -> {
                                FocusTimerScreen(
                                    uiState = uiState,
                                    timerTickFlow = viewModel.timerTick,
                                    s = s,
                                    onStartOrResume = { viewModel.startOrResumeTimer() },
                                    onPause = { viewModel.pauseTimer() },
                                    onStop = { viewModel.stopOrAbandonTimer() },
                                    onSkipPhase = { viewModel.skipCurrentPhase() },
                                    onSelectPreset = { phase, mins -> viewModel.selectTimerPreset(phase, mins) },
                                    onSetCountMode = { viewModel.setTimerCountMode(it) },
                                    onToggleStrictMode = { viewModel.toggleStrictMode() },
                                    onSelectTask = { viewModel.selectActiveFocusTask(it) },
                                    onCompleteActiveTask = { viewModel.toggleTaskCompleted(it) },
                                    onSetWhiteNoise = { viewModel.setWhiteNoise(it) },
                                    onSetWhiteNoiseVolume = { viewModel.setWhiteNoiseVolume(it) },
                                    onOpenStrictBlockerSetup = { viewModel.setShowStrictBlockerSetup(true) },
                                    onOpenBackgroundPermissions = { viewModel.setShowBackgroundPermissionsModal(true) },
                                    onOpenAvatarPicker = { viewModel.setShowAvatarPicker(true) },
                                    onOpenAnalytics = { viewModel.selectMainTab(MainNavTab.ANALYTICS) },
                                    onDismissStatusBanner = { viewModel.clearStatusBanner() },
                                    onAdjustTimeSeconds = { viewModel.adjustTimerSeconds(it) },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            MainNavTab.TASKS -> {
                                if (isExpanded) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        SidebarPanel(
                                            uiState = uiState,
                                            s = s,
                                            onSelectDestination = { viewModel.selectDestination(it) },
                                            onOpenReports = { viewModel.selectMainTab(MainNavTab.ANALYTICS) },
                                            onOpenForest = { viewModel.setShowForest(true) },
                                            onOpenSettings = { viewModel.selectMainTab(MainNavTab.SETTINGS) },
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
                                            onOpenTomatoAi = { viewModel.selectMainTab(MainNavTab.TOMATO_AI) },
                                            onOpenAvatarPicker = { viewModel.setShowAvatarPicker(true) },
                                            onDismissGreetingBanner = { viewModel.dismissGreetingBannerToday() },
                                            modifier = Modifier.width(300.dp)
                                        )

                                        VerticalDivider(color = MaterialTheme.colorScheme.outline)

                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            MainTaskWorkspace(
                                                uiState = uiState,
                                                s = s,
                                                isCompact = false,
                                                onOpenDrawer = {},
                                                onOpenReports = { viewModel.selectMainTab(MainNavTab.ANALYTICS) },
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
                                                onOpenTomatoAi = { viewModel.selectMainTab(MainNavTab.TOMATO_AI) },
                                                onShortcutUsed = { viewModel.markShortcutUsed(it) }
                                            )
                                        }

                                        if (selectedTask != null) {
                                            VerticalDivider(color = MaterialTheme.colorScheme.outline)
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
                                } else {
                                    if (uiState.showHomeScreenOnCompact) {
                                        BackHandler { viewModel.selectMainTab(MainNavTab.TIMER) }
                                        SidebarPanel(
                                            uiState = uiState,
                                            s = s,
                                            onSelectDestination = { dest -> viewModel.selectDestination(dest) },
                                            onOpenReports = { viewModel.selectMainTab(MainNavTab.ANALYTICS) },
                                            onOpenForest = { viewModel.setShowForest(true) },
                                            onOpenSettings = { viewModel.selectMainTab(MainNavTab.SETTINGS) },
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
                                            onOpenTomatoAi = { viewModel.selectMainTab(MainNavTab.TOMATO_AI) },
                                            onOpenAvatarPicker = { viewModel.setShowAvatarPicker(true) },
                                            onDismissGreetingBanner = { viewModel.dismissGreetingBannerToday() },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        BackHandler { viewModel.setShowHomeScreenOnCompact(true) }
                                        MainTaskWorkspace(
                                            uiState = uiState,
                                            s = s,
                                            isCompact = true,
                                            onOpenDrawer = { viewModel.setShowHomeScreenOnCompact(true) },
                                            onOpenReports = { viewModel.selectMainTab(MainNavTab.ANALYTICS) },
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
                                            onOpenTomatoAi = { viewModel.selectMainTab(MainNavTab.TOMATO_AI) },
                                            onShortcutUsed = { viewModel.markShortcutUsed(it) }
                                        )
                                    }
                                }
                            }

                            MainNavTab.ANALYTICS -> {
                                BackHandler { viewModel.selectMainTab(MainNavTab.TIMER) }
                                ReportsDialog(
                                    uiState = uiState,
                                    s = s,
                                    onDismiss = { viewModel.selectMainTab(MainNavTab.TIMER) },
                                    onAddManualRecord = { taskId, projectId, day, hr, min, dur ->
                                        viewModel.addManualFocusRecord(taskId, projectId, day, hr, min, dur)
                                    },
                                    isEmbeddedTab = true
                                )
                            }

                            MainNavTab.TOMATO_AI -> {
                                BackHandler { viewModel.selectMainTab(MainNavTab.TIMER) }
                                val todayEpoch = DateUtils.epochDayFromMillis(System.currentTimeMillis())
                                val pendingTasksCount = uiState.data.tasks.count { !it.isCompleted }
                                val overdueTasksCount = uiState.data.tasks.count {
                                    !it.isCompleted && it.dueDateEpochDay != null && it.dueDateEpochDay < todayEpoch
                                }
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
                                    onDismiss = { viewModel.selectMainTab(MainNavTab.TIMER) },
                                    isEmbeddedTab = true
                                )
                            }

                            MainNavTab.SETTINGS -> {
                                BackHandler { viewModel.selectMainTab(MainNavTab.TIMER) }
                                SettingsDialog(
                                    uiState = uiState,
                                    s = s,
                                    onDismiss = { viewModel.selectMainTab(MainNavTab.TIMER) },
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
                                    onToggleFloatingMascot = { viewModel.setFloatingMascotEnabled(it) },
                                    isEmbeddedTab = true
                                )
                            }
                        }

                        // Persistent Floating Bottom Navigation Dock (Matte Charcoal, 22.dp radius)
                        val isImeVisible = WindowInsets.isImeVisible
                        val showDock = !isImeVisible &&
                            (selectedTask == null || isExpanded) &&
                            !uiState.showForest &&
                            !uiState.showCalendar &&
                            !uiState.showStrictBlockerSetup &&
                            !uiState.showBackgroundPermissionsModal &&
                            !uiState.showMascotDebugPanel
                        if (showDock) {
                            FloatingBottomNavDock(
                                activeTab = activeTab,
                                language = settings.language,
                                isTimerRunning = uiState.timer.isRunning,
                                onSelectTab = { viewModel.selectMainTab(it) },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }

                // Slide-Over Task Detail Screen (تفاصيل المهمة) for Compact Screens
                if (!isExpanded) {
                    AnimatedVisibility(
                        visible = selectedTask != null && activeTab == MainNavTab.TASKS,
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

                // Strict App Blocker Setup & Whitelist Screen (الحظر الصارم)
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

                // Forest Gamification Modal (غابتي الهادئة)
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

                // Background Timer Permissions Modal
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

                // Global Living Tomato Mascot Overlay: strictly hidden on Timer/Analytics/AI/Settings & modals
                val hideFloatingMascot = !uiState.isFloatingMascotEnabled ||
                    activeTab != MainNavTab.TASKS ||
                    uiState.selectedTaskId != null ||
                    uiState.activeTomatoTakeover != null ||
                    ((isExpanded || uiState.showHomeScreenOnCompact) && !uiState.isGreetingBannerDismissedToday) ||
                    (!uiState.showHomeScreenOnCompact && uiState.data.tasks.isEmpty()) ||
                    uiState.showStrictBlockerSetup ||
                    uiState.showForest ||
                    uiState.showCalendar ||
                    uiState.showBackgroundPermissionsModal ||
                    uiState.showMascotDebugPanel ||
                    uiState.showAvatarPicker ||
                    uiState.pendingAutoRestorePrompt != null

                LivingTomatoOverlay(
                    mascotUiState = uiState.mascotState,
                    language = settings.language,
                    isModalOrTimerOpen = hideFloatingMascot,
                    onPokeMascot = { viewModel.pokeLivingTomato() },
                    onOpenTomatoAi = { viewModel.selectMainTab(MainNavTab.TOMATO_AI) },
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
                            viewModel.selectMainTab(MainNavTab.TOMATO_AI)
                        },
                        onDismiss = { viewModel.dismissTomatoTakeover() }
                    )
                }

                // 4-second Undo Snackbar positioned cleanly above Floating Bottom Dock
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
                            .padding(horizontal = 16.dp)
                            .padding(bottom = MatteDockBottomClearance + 4.dp),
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

                // Living Tomato Mascot Debug Panel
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
