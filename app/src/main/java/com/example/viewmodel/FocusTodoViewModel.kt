package com.example.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.DiscoveredGeminiModel
import com.example.ai.EnergyPatternTracker
import com.example.ai.TomatoAiMemoryStore
import com.example.ai.TomatoAiService
import com.example.ai.TomatoChatMessage
import com.example.ai.TomatoGeminiModel
import com.example.ai.TomatoPendingActionStatus
import com.example.ai.TomatoToolExecutionResult
import com.example.ai.TomatoToolExecutor
import com.example.data.UserProfileManager
import com.example.mascot.LivingTomatoController
import com.example.mascot.PowerShortcut
import com.example.mascot.TomatoTipManager
import com.example.model.TomatoTone
import com.example.model.UserProfile
import com.example.ui.components.TomatoTakeoverEvent
import com.example.ui.components.TomatoTakeoverType
import com.example.mascot.LivingTomatoUiState
import com.example.mascot.ReactionCategory
import com.example.mascot.TomatoReactionPool
import com.example.mascot.TomatoState
import com.example.audio.SoundSynthesizer
import com.example.blocker.StrictAppBlockerManager
import com.example.blocker.StrictBlockerPermissionStatus
import com.example.cloud.CloudSyncStatus
import com.example.cloud.CloudSyncUiState
import com.example.cloud.CloudUserProfile
import com.example.cloud.FirebaseAuthHelper
import com.example.cloud.FirebaseCloudSyncManager
import com.example.cloud.GoogleSignInOutcome
import com.example.data.BackupImportMode
import com.example.data.DateUtils
import com.example.data.FocusRepository
import com.example.data.SeedData
import com.example.model.AppBackupState
import com.example.model.AppLanguage
import com.example.model.AppSettings
import com.example.model.FocusRecord
import com.example.model.FolderItem
import com.example.model.ManualBackupExportSummary
import com.example.model.PendingBackupRestorePrompt
import com.example.model.PersistedTimerState
import com.example.model.PlantSpecies
import com.example.model.PlantedTree
import com.example.model.ProjectItem
import com.example.model.RecurrenceRule
import com.example.model.SmartListType
import com.example.model.SubtaskItem
import com.example.model.TagItem
import com.example.model.TaskItem
import com.example.model.TaskPriority
import com.example.model.TaskSortOption
import com.example.model.TimerCountMode
import com.example.model.TimerPhase
import com.example.model.WhiteNoiseType
import com.example.notifications.ExternalNotificationEvent
import com.example.notifications.FocusNotificationBus
import com.example.notifications.FocusNotificationManager
import com.example.notifications.SystemPermissionSnapshot
import com.example.notifications.SystemPermissionsHelper
import com.example.notifications.UnreadBadgeTracker
import com.example.notifications.UnreadBadgesState
import com.example.notifications.UnreadSection
import com.example.data.BackupSmartMerger
import com.example.data.FocusGamification
import com.example.ui.components.MainNavTab
import com.example.ui.components.TaskFilterUtils
import com.example.ui.components.formatSecondsMmSs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.ceil
import kotlin.math.max

sealed class NavDestination {
    data class SmartList(val type: SmartListType) : NavDestination()
    data class Project(val projectId: String) : NavDestination()
    data class Tag(val tagId: String) : NavDestination()
}

data class TimerUiState(
    val activeTaskId: String? = null,
    val phase: TimerPhase = TimerPhase.FOCUS,
    val countMode: TimerCountMode = TimerCountMode.COUNTDOWN,
    val isRunning: Boolean = false,
    val hasStarted: Boolean = false,
    val strictMode: Boolean = false,
    val totalPhaseSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val stopwatchSeconds: Int = 0,
    val timerEndTimeEpochMillis: Long? = null,
    val stopwatchStartTimeEpochMillis: Long? = null,
    val cycleCount: Int = 0
)

data class TimerTickState(
    val remainingSeconds: Int = 25 * 60,
    val stopwatchSeconds: Int = 0,
    val totalPhaseSeconds: Int = 25 * 60
)

data class MainUiState(
    val isLoaded: Boolean = false,
    val data: AppBackupState = SeedData.createInitialState(),
    val activeTab: MainNavTab = MainNavTab.TIMER,
    val destination: NavDestination = NavDestination.SmartList(SmartListType.INBOX),
    val sortOption: TaskSortOption = TaskSortOption.PRIORITY,
    val showCompletedAccordion: Boolean = false,
    val selectedTaskId: String? = null,
    val showHomeScreenOnCompact: Boolean = true,
    val showCalendar: Boolean = false,
    val showFullScreenTimer: Boolean = false,
    val showReports: Boolean = false,
    val showForest: Boolean = false,
    val showSettings: Boolean = false,
    val showBackgroundPermissionsModal: Boolean = false,
    val showStrictBlockerSetup: Boolean = false,
    val showTomatoAi: Boolean = false,
    val showMascotDebugPanel: Boolean = false,
    val mascotState: LivingTomatoUiState = LivingTomatoUiState(),
    val tomatoAiApiKey: String = "",
    val tomatoAiSelectedModel: TomatoGeminiModel = TomatoGeminiModel.FLASH_2_5,
    val tomatoAiSelectedModelId: String = TomatoAiService.ADAPTIVE_MODEL_ID,
    val tomatoAiAvailableModels: List<DiscoveredGeminiModel> = emptyList(),
    val tomatoAiIsRefreshingModels: Boolean = false,
    val tomatoAiLiveStatus: String? = null,
    val tomatoAiSavedRules: List<String> = emptyList(),
    val tomatoAiMessages: List<TomatoChatMessage> = emptyList(),
    val tomatoAiIsLoading: Boolean = false,
    val timer: TimerUiState = TimerUiState(),
    val systemPermissions: SystemPermissionSnapshot = SystemPermissionSnapshot(),
    val strictBlockerPermissions: StrictBlockerPermissionStatus = StrictBlockerPermissionStatus(),
    val permissionRequestTrigger: Int = 0,
    val statusBannerMessage: String? = null,
    val lastAutoBackupTimeMillis: Long = 0L,
    val unreadBadges: UnreadBadgesState = UnreadBadgesState(),
    val showAllFilesAccessPrompt: Boolean = false,
    val pendingAutoRestorePrompt: PendingBackupRestorePrompt? = null,
    val cloudSync: CloudSyncUiState = CloudSyncUiState(),
    val userProfile: UserProfile = UserProfile(),
    val hasCompletedOnboarding: Boolean = true,
    val onboardingAuthWelcomeMessage: String? = null,
    val onboardingIsReturningUser: Boolean? = null,
    val isGreetingBannerDismissedToday: Boolean = false,
    val showAvatarPicker: Boolean = false,
    val isFloatingMascotEnabled: Boolean = true,
    val activeTomatoTakeover: TomatoTakeoverEvent? = null,
    val undoSnackbarMessage: String? = null,
    val undoSnackbarId: Long = 0L
)

class FocusTodoViewModel(application: Application) : AndroidViewModel(application), TomatoToolExecutor {
    private val appContext = application.applicationContext
    private val repository = FocusRepository(appContext)
    private val cloudSyncManager = FirebaseCloudSyncManager(appContext)
    private val soundSynthesizer = SoundSynthesizer()
    private val tomatoController = LivingTomatoController(viewModelScope)
    private val saveMutex = Mutex()
    private val commitGeneration = AtomicLong(0L)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _timerTick = MutableStateFlow(TimerTickState())
    val timerTick: StateFlow<TimerTickState> = _timerTick.asStateFlow()

    private fun syncTimerTickFromUiState() {
        val t = _uiState.value.timer
        _timerTick.value = TimerTickState(
            remainingSeconds = t.remainingSeconds,
            stopwatchSeconds = t.stopwatchSeconds,
            totalPhaseSeconds = t.totalPhaseSeconds
        )
    }

    private var timerJob: Job? = null
    private var cloudPushJob: Job? = null
    private var tomatoAiJob: Job? = null
    private var hasDismissedAllFilesPromptThisSession: Boolean = false
    private var lastDeletedTask: TaskItem? = null
    private val aiUndoSnapshots = mutableMapOf<String, AppBackupState>()

    init {
        FocusNotificationManager.ensureChannelsCreated(appContext)
        UnreadBadgeTracker.ensureInitialized(appContext)

        val initialProfile = UserProfileManager.loadProfile(appContext)
        val greetingDismissed = UserProfileManager.isGreetingDismissedToday(appContext)
        val floatingMascot = appContext.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("floating_mascot_enabled", true)
        val cachedModels = TomatoAiService.getCachedDiscoveredModels(appContext)
        val savedModelId = TomatoAiService.getSavedModelId(appContext)
        val savedRules = TomatoAiMemoryStore.getRules(appContext)
        val savedKey = TomatoAiService.getSavedApiKey(appContext)
        _uiState.update {
            it.copy(
                userProfile = initialProfile,
                hasCompletedOnboarding = initialProfile.hasCompletedOnboarding,
                isGreetingBannerDismissedToday = greetingDismissed,
                isFloatingMascotEnabled = floatingMascot,
                tomatoAiSelectedModelId = savedModelId,
                tomatoAiAvailableModels = cachedModels,
                tomatoAiSavedRules = savedRules
            )
        }
        if (savedKey.isNotBlank()) {
            refreshAvailableGeminiModels()
        }

        viewModelScope.launch {
            UnreadBadgeTracker.state.collect { badges ->
                _uiState.update { it.copy(unreadBadges = badges) }
            }
        }

        viewModelScope.launch {
            tomatoController.uiState.collect { mState ->
                _uiState.update { it.copy(mascotState = mState) }
            }
        }

        // Set night-owl sleepy baseline if late at night, else peek curiously on launch
        val launchHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        if (launchHour >= 23 || launchHour < 5) {
            tomatoController.setBaseLoopState(TomatoState.SLEEPY_DOZE)
        } else {
            tomatoController.trigger(TomatoState.PEEK_EDGE)
        }

        viewModelScope.launch {
            val loaded = repository.loadState()
            val defaultFocusSecs = loaded.settings.pomodoroMinutes * 60
            val restoredTimer = restorePersistedTimer(loaded.persistedTimer, defaultFocusSecs).let { t ->
                t.copy(strictMode = t.strictMode || loaded.settings.strictBlockerEnabled)
            }
            val permSnapshot = SystemPermissionsHelper.getSnapshot(appContext)
            val blockerPerms = StrictAppBlockerManager.getPermissionStatus(appContext)
            val shouldPromptOnLaunch = !permSnapshot.notificationsGranted
            val shouldPromptAllFiles = !permSnapshot.allFilesAccessGranted && !hasDismissedAllFilesPromptThisSession
            val pendingRestore = repository.checkFreshInstallExistingBackup(loaded)

            val lastAutoBackup = repository.getLastAutoBackupTimeMillis()
            val savedGeminiKey = loaded.settings.geminiApiKey.ifBlank {
                TomatoAiService.getSavedApiKey(appContext)
            }
            val savedGeminiModel = if (loaded.settings.geminiModelId.isNotBlank()) {
                TomatoGeminiModel.fromModelId(loaded.settings.geminiModelId)
            } else {
                TomatoAiService.getSavedModel(appContext)
            }

            val reconciledLoaded = run {
                val (curStreak, bestStreak) = FocusGamification.effectiveStreaks(loaded.forestState, loaded.focusRecords)
                val harvested = FocusGamification.effectiveHarvestedTomatoes(loaded.forestState, loaded.focusRecords)
                if (curStreak != loaded.forestState.currentDailyStreak ||
                    bestStreak != loaded.forestState.bestDailyStreak ||
                    harvested != loaded.forestState.harvestedTomatoes
                ) {
                    loaded.copy(
                        forestState = loaded.forestState.copy(
                            currentDailyStreak = curStreak,
                            bestDailyStreak = bestStreak,
                            harvestedTomatoes = harvested
                        )
                    )
                } else loaded
            }

            _uiState.update {
                it.copy(
                    isLoaded = true,
                    data = reconciledLoaded,
                    timer = restoredTimer,
                    systemPermissions = permSnapshot,
                    strictBlockerPermissions = blockerPerms,
                    permissionRequestTrigger = if (shouldPromptOnLaunch) it.permissionRequestTrigger + 1 else it.permissionRequestTrigger,
                    lastAutoBackupTimeMillis = lastAutoBackup,
                    tomatoAiApiKey = savedGeminiKey,
                    tomatoAiSelectedModel = savedGeminiModel,
                    showAllFilesAccessPrompt = shouldPromptAllFiles,
                    pendingAutoRestorePrompt = pendingRestore
                )
            }
            syncTimerTickFromUiState()
            syncStrictBlockerTimerState()
            checkAndRecordOverdueTasks(reconciledLoaded.tasks)

            // Re-verify and schedule all upcoming task reminder alarms on app startup
            FocusNotificationManager.syncAllTaskReminders(
                context = appContext,
                tasks = loaded.tasks,
                settings = loaded.settings
            )

            // If restored timer was running, resume ticker or complete if expired
            if (restoredTimer.isRunning) {
                reconcileRunningTimerWithTimestamp()
                if (_uiState.value.timer.isRunning) {
                    syncRunningTimerNotificationsAndAlarms()
                    startTimerTicker()
                }
            } else if (restoredTimer.hasStarted) {
                updateOngoingNotificationTick()
            }

            // Initialize optional Hybrid Cloud Sync if user is already signed in (Guest Mode untouched if null)
            initializeExistingCloudSessionIfSignedIn()
        }

        // Listen for status-bar notification action button broadcasts
        viewModelScope.launch {
            FocusNotificationBus.events.collect { event ->
                when (event) {
                    is ExternalNotificationEvent.PauseTimer -> pauseTimer()
                    is ExternalNotificationEvent.ResumeTimer -> startOrResumeTimer()
                    is ExternalNotificationEvent.StopTimer -> stopOrAbandonTimer()
                    is ExternalNotificationEvent.TimerCompletedInBackground -> {
                        reconcileRunningTimerWithTimestamp()
                    }
                    is ExternalNotificationEvent.CompleteTaskFromNotification -> {
                        val task = _uiState.value.data.tasks.find { it.id == event.taskId }
                        if (task != null && !task.isCompleted) {
                            toggleTaskCompleted(event.taskId)
                        }
                    }
                }
            }
        }

        // Listen for blocked app enforcement events from FocusBlockerAccessibilityService
        viewModelScope.launch {
            StrictAppBlockerManager.blockedEvents.collect {
                _uiState.update { state ->
                    state.copy(
                        activeTab = MainNavTab.TIMER,
                        showFullScreenTimer = false,
                        statusBannerMessage = StrictAppBlockerManager.STRICT_BLOCK_MESSAGE_AR
                    )
                }
            }
        }
    }

    private fun restorePersistedTimer(
        persisted: PersistedTimerState?,
        defaultFocusSecs: Int
    ): TimerUiState {
        if (persisted == null) {
            return TimerUiState(
                totalPhaseSeconds = defaultFocusSecs,
                remainingSeconds = defaultFocusSecs
            )
        }
        return TimerUiState(
            activeTaskId = persisted.activeTaskId,
            phase = persisted.phase,
            countMode = persisted.countMode,
            isRunning = persisted.isRunning,
            hasStarted = persisted.hasStarted,
            strictMode = persisted.strictMode,
            totalPhaseSeconds = persisted.totalPhaseSeconds,
            remainingSeconds = persisted.remainingSeconds,
            stopwatchSeconds = persisted.stopwatchSeconds,
            timerEndTimeEpochMillis = persisted.timerEndTimeEpochMillis,
            stopwatchStartTimeEpochMillis = persisted.stopwatchStartTimeEpochMillis,
            cycleCount = persisted.cycleCount
        )
    }

    private fun TimerUiState.toPersisted(): PersistedTimerState = PersistedTimerState(
        activeTaskId = activeTaskId,
        phase = phase,
        countMode = countMode,
        isRunning = isRunning,
        hasStarted = hasStarted,
        strictMode = strictMode,
        totalPhaseSeconds = totalPhaseSeconds,
        remainingSeconds = remainingSeconds,
        stopwatchSeconds = stopwatchSeconds,
        timerEndTimeEpochMillis = timerEndTimeEpochMillis,
        stopwatchStartTimeEpochMillis = stopwatchStartTimeEpochMillis,
        cycleCount = cycleCount
    )

    private fun commitData(transform: (AppBackupState) -> AppBackupState) {
        _uiState.update { state ->
            val transformed = transform(state.data)
            val normalizedSettings = if (transformed.settings != state.data.settings) {
                val monotonicTs = maxOf(
                    System.currentTimeMillis(),
                    state.data.settings.settingsUpdatedAt + 1L,
                    transformed.settings.settingsUpdatedAt
                )
                transformed.settings.copy(settingsUpdatedAt = monotonicTs)
            } else {
                transformed.settings
            }
            val nextData = transformed.copy(
                settings = normalizedSettings,
                persistedTimer = state.timer.toPersisted()
            )
            state.copy(data = nextData)
        }
        val myGen = commitGeneration.incrementAndGet()
        viewModelScope.launch {
            saveMutex.withLock {
                val latestToSave = _uiState.value.data
                val saveRes = repository.saveState(latestToSave)
                val updatedBackupTs = repository.getLastAutoBackupTimeMillis()
                if (commitGeneration.get() == myGen) {
                    val mergedFromDisk = saveRes.getOrNull()
                    absorbMergedBackupStateIfExpanded(mergedFromDisk, updatedBackupTs)
                }
            }
            scheduleBackgroundCloudPush()
        }
    }

    private fun absorbMergedBackupStateIfExpanded(
        mergedFromBackup: AppBackupState?,
        updatedBackupTs: Long
    ) {
        if (mergedFromBackup == null) {
            _uiState.update { it.copy(lastAutoBackupTimeMillis = updatedBackupTs) }
            return
        }
        val currentLive = _uiState.value.data
        val hasExternalAdditions = hasExternalMergedChanges(currentLive, mergedFromBackup)
        if (!hasExternalAdditions) {
            _uiState.update { it.copy(lastAutoBackupTimeMillis = updatedBackupTs) }
            return
        }

        val combined = repository.mergeBackupStates(
            current = currentLive,
            imported = mergedFromBackup,
            localDeletedIds = repository.getLocalDeletedIds()
        )
        val resolvedApiKey = combined.settings.geminiApiKey.ifBlank {
            TomatoAiService.getSavedApiKey(appContext)
        }
        val resolvedModel = TomatoGeminiModel.fromModelId(combined.settings.geminiModelId)

        _uiState.update { state ->
            val updatedTimer = if (!state.timer.hasStarted && state.timer.phase == TimerPhase.FOCUS &&
                state.data.settings.pomodoroMinutes != combined.settings.pomodoroMinutes
            ) {
                val secs = getFocusDurationSeconds(state.timer.activeTaskId, combined.settings)
                state.timer.copy(totalPhaseSeconds = secs, remainingSeconds = secs)
            } else {
                state.timer
            }
            state.copy(
                data = combined,
                timer = updatedTimer,
                tomatoAiApiKey = resolvedApiKey,
                tomatoAiSelectedModel = resolvedModel,
                lastAutoBackupTimeMillis = updatedBackupTs
            )
        }
        StrictAppBlockerManager.setStrictBlockerEnabled(appContext, combined.settings.strictBlockerEnabled)
        StrictAppBlockerManager.setWhitelistedPackages(appContext, combined.settings.whitelistedPackages.toSet())
        syncStrictBlockerTimerState()
        FocusNotificationManager.syncAllTaskReminders(appContext, combined.tasks, combined.settings)
    }

    private fun hasExternalMergedChanges(live: AppBackupState, merged: AppBackupState): Boolean {
        if (merged.tasks.size != live.tasks.size ||
            merged.projects.size != live.projects.size ||
            merged.folders.size != live.folders.size ||
            merged.tags.size != live.tags.size ||
            merged.focusRecords.size != live.focusRecords.size ||
            merged.forestState.plantedHistory.size != live.forestState.plantedHistory.size ||
            merged.forestState.sunlightPoints != live.forestState.sunlightPoints ||
            merged.forestState.bestDailyStreak != live.forestState.bestDailyStreak ||
            merged.settings != live.settings
        ) {
            return true
        }
        val liveTaskIds = live.tasks.map { it.id to it.updatedAtEpochMillis }.toSet()
        val mergedTaskIds = merged.tasks.map { it.id to it.updatedAtEpochMillis }.toSet()
        return liveTaskIds != mergedTaskIds
    }

    private fun syncStrictBlockerTimerState() {
        val state = _uiState.value
        val t = state.timer
        val isStrict = t.strictMode || state.data.settings.strictBlockerEnabled
        StrictAppBlockerManager.syncTimerState(
            context = appContext,
            isRunning = t.isRunning,
            phase = t.phase,
            strictMode = isStrict,
            timerEndTimeEpochMillis = t.timerEndTimeEpochMillis,
            countMode = t.countMode,
            activeTaskTitle = activeTaskOrDefaultTitle(),
            stopwatchStartTimeEpochMillis = t.stopwatchStartTimeEpochMillis
        )
    }

    private fun saveCurrentTimerToStorage() {
        val state = _uiState.value
        val nextData = state.data.copy(persistedTimer = state.timer.toPersisted())
        _uiState.update {
            it.copy(data = nextData)
        }
        syncStrictBlockerTimerState()
        val myGen = commitGeneration.incrementAndGet()
        viewModelScope.launch {
            saveMutex.withLock {
                val latestToSave = _uiState.value.data
                val saveRes = repository.saveState(latestToSave)
                val updatedBackupTs = repository.getLastAutoBackupTimeMillis()
                if (commitGeneration.get() == myGen) {
                    absorbMergedBackupStateIfExpanded(saveRes.getOrNull(), updatedBackupTs)
                }
            }
            if (!_uiState.value.timer.isRunning) {
                scheduleBackgroundCloudPush()
            }
        }
    }

    fun refreshSystemPermissions() {
        val snapshot = SystemPermissionsHelper.getSnapshot(appContext)
        val blockerPerms = StrictAppBlockerManager.getPermissionStatus(appContext)
        _uiState.update {
            it.copy(
                systemPermissions = snapshot,
                strictBlockerPermissions = blockerPerms,
                showAllFilesAccessPrompt = if (snapshot.allFilesAccessGranted) false else it.showAllFilesAccessPrompt
            )
        }
    }

    fun dismissAllFilesAccessPrompt() {
        hasDismissedAllFilesPromptThisSession = true
        _uiState.update { it.copy(showAllFilesAccessPrompt = false) }
    }

    fun confirmRestoreFoundBackup() {
        val pending = _uiState.value.pendingAutoRestorePrompt ?: return
        _uiState.update { it.copy(pendingAutoRestorePrompt = null) }
        importBackupState(pending.backupState, BackupImportMode.REPLACE)
    }

    fun dismissFoundBackupAndStartFresh() {
        repository.markStartFreshChosen(true)
        repository.setAutoBackupPaused(false)
        _uiState.update { it.copy(pendingAutoRestorePrompt = null) }
    }

    fun refreshStrictBlockerPermissions() {
        val blockerPerms = StrictAppBlockerManager.getPermissionStatus(appContext)
        _uiState.update { it.copy(strictBlockerPermissions = blockerPerms) }
    }

    fun requestNativePermissionsIfMissing() {
        refreshSystemPermissions()
        val snap = _uiState.value.systemPermissions
        if (!snap.notificationsGranted) {
            _uiState.update { it.copy(permissionRequestTrigger = it.permissionRequestTrigger + 1) }
        }
    }

    fun onAppResumed() {
        refreshSystemPermissions()
        reconcileRunningTimerWithTimestamp()
        checkAndRecordOverdueTasks(_uiState.value.data.tasks)

        // Resume pending cloud sync automatically when connectivity returns
        val activeUser = _uiState.value.cloudSync.user
        if (activeUser != null &&
            _uiState.value.cloudSync.status == CloudSyncStatus.OFFLINE_PENDING &&
            cloudSyncManager.isNetworkOnline()
        ) {
            triggerFullCloudSync(isManual = false)
        }

        // When returning from All Files Access settings on a fresh empty install, immediately check for existing backup
        if (_uiState.value.isLoaded &&
            _uiState.value.pendingAutoRestorePrompt == null &&
            _uiState.value.systemPermissions.allFilesAccessGranted &&
            !repository.wasStartFreshChosen() &&
            repository.isAppStateEffectivelyEmpty(_uiState.value.data)
        ) {
            viewModelScope.launch {
                val found = repository.checkFreshInstallExistingBackup(_uiState.value.data)
                if (found != null) {
                    _uiState.update { it.copy(pendingAutoRestorePrompt = found) }
                }
            }
        }
    }

    private fun checkAndRecordOverdueTasks(tasks: List<TaskItem>) {
        val today = DateUtils.todayEpochDay()
        val now = System.currentTimeMillis()
        val overdueIds = tasks.filter { task ->
            if (task.isCompleted) return@filter false
            val day = task.dueDateEpochDay ?: return@filter false
            if (day < today) return@filter true
            if (day == today && !task.reminderTime.isNullOrBlank()) {
                val reminderMillis = FocusNotificationManager.computeTaskReminderEpochMillis(task)
                if (reminderMillis != null && reminderMillis <= now) return@filter true
            }
            false
        }.map { it.id }.toSet()
        UnreadBadgeTracker.recordOverdueTasks(appContext, overdueIds)
    }

    private fun clearUnreadTasksForDestination(dest: NavDestination) {
        val state = _uiState.value
        val (active, completed) = TaskFilterUtils.filterTasks(state.data.tasks, dest, state.sortOption)
        val matchingIds = (active + completed).map { it.id }.toSet()
        val isInbox = dest is NavDestination.SmartList && dest.type == SmartListType.INBOX
        UnreadBadgeTracker.clearTasksForDestination(
            context = appContext,
            matchingTaskIds = matchingIds,
            clearAllIfPrimary = isInbox
        )
    }

    fun handleNotificationSectionIntent(sectionName: String?) {
        val section = sectionName?.let {
            runCatching { UnreadSection.valueOf(it) }.getOrNull()
        } ?: return
        when (section) {
            UnreadSection.TASKS -> {
                selectDestination(NavDestination.SmartList(SmartListType.TODAY))
            }
            UnreadSection.POMODORO -> {
                setShowFullScreenTimer(true)
            }
            UnreadSection.REPORTS -> {
                setShowReports(true)
            }
            UnreadSection.FOREST -> {
                setShowForest(true)
            }
            UnreadSection.SETTINGS_BACKUP -> {
                setShowSettings(true)
            }
            UnreadSection.BLOCKER -> {
                setShowFullScreenTimer(true)
                setShowStrictBlockerSetup(true)
            }
        }
    }

    fun selectMainTab(tab: MainNavTab) {
        when (tab) {
            MainNavTab.TIMER -> UnreadBadgeTracker.clearSection(appContext, UnreadSection.POMODORO)
            MainNavTab.ANALYTICS -> UnreadBadgeTracker.clearSection(appContext, UnreadSection.REPORTS)
            MainNavTab.SETTINGS -> {
                refreshSystemPermissions()
                UnreadBadgeTracker.clearSection(appContext, UnreadSection.SETTINGS_BACKUP)
            }
            MainNavTab.TOMATO_AI -> {
                val currentKey = TomatoAiService.getSavedApiKey(appContext)
                val currentModel = TomatoAiService.getSavedModel(appContext)
                _uiState.update {
                    it.copy(
                        tomatoAiApiKey = currentKey,
                        tomatoAiSelectedModel = currentModel
                    )
                }
            }
            MainNavTab.TASKS -> Unit
        }
        _uiState.update {
            it.copy(
                activeTab = tab,
                showFullScreenTimer = false,
                showReports = false,
                showSettings = false,
                showTomatoAi = false,
                selectedTaskId = if (tab == MainNavTab.TASKS) it.selectedTaskId else null
            )
        }
    }

    fun selectDestination(dest: NavDestination) {
        _uiState.update {
            it.copy(
                activeTab = MainNavTab.TASKS,
                destination = dest,
                selectedTaskId = null,
                showHomeScreenOnCompact = false
            )
        }
        clearUnreadTasksForDestination(dest)
    }

    fun setShowHomeScreenOnCompact(show: Boolean) {
        _uiState.update {
            it.copy(
                activeTab = MainNavTab.TASKS,
                showHomeScreenOnCompact = show,
                selectedTaskId = null
            )
        }
        if (!show) {
            clearUnreadTasksForDestination(_uiState.value.destination)
        }
    }

    fun setShowCalendar(show: Boolean) {
        _uiState.update { it.copy(showCalendar = show) }
        if (show) {
            clearUnreadTasksForDestination(NavDestination.SmartList(SmartListType.EVENTS))
        }
    }

    fun setSortOption(option: TaskSortOption) {
        _uiState.update { it.copy(sortOption = option) }
    }

    fun toggleShowCompletedAccordion() {
        _uiState.update { it.copy(showCompletedAccordion = !it.showCompletedAccordion) }
    }

    fun openTaskInspector(taskId: String?) {
        if (taskId != null) {
            UnreadBadgeTracker.clearTask(appContext, taskId)
        }
        _uiState.update { it.copy(selectedTaskId = taskId) }
    }

    fun setShowFullScreenTimer(show: Boolean) {
        if (show) {
            selectMainTab(MainNavTab.TIMER)
        } else {
            if (_uiState.value.activeTab == MainNavTab.TIMER) {
                selectMainTab(MainNavTab.TASKS)
            } else {
                _uiState.update { it.copy(showFullScreenTimer = false) }
            }
        }
    }

    fun setShowReports(show: Boolean) {
        if (show) {
            selectMainTab(MainNavTab.ANALYTICS)
        } else {
            if (_uiState.value.activeTab == MainNavTab.ANALYTICS) {
                selectMainTab(MainNavTab.TASKS)
            } else {
                _uiState.update { it.copy(showReports = false) }
            }
        }
    }

    fun setShowForest(show: Boolean) {
        if (show) {
            UnreadBadgeTracker.clearSection(appContext, UnreadSection.FOREST)
        }
        _uiState.update { it.copy(showForest = show) }
    }

    fun setShowSettings(show: Boolean) {
        if (show) {
            selectMainTab(MainNavTab.SETTINGS)
        } else {
            if (_uiState.value.activeTab == MainNavTab.SETTINGS) {
                selectMainTab(MainNavTab.TASKS)
            } else {
                _uiState.update { it.copy(showSettings = false) }
            }
        }
    }

    fun setShowBackgroundPermissionsModal(show: Boolean) {
        if (show) refreshSystemPermissions()
        _uiState.update { it.copy(showBackgroundPermissionsModal = show) }
    }

    fun setShowStrictBlockerSetup(show: Boolean) {
        if (show) {
            refreshStrictBlockerPermissions()
            UnreadBadgeTracker.clearSection(appContext, UnreadSection.BLOCKER)
        }
        _uiState.update { it.copy(showStrictBlockerSetup = show) }
    }

    fun notifyStrictBlockTriggered() {
        _uiState.update {
            it.copy(
                activeTab = MainNavTab.TIMER,
                showFullScreenTimer = false,
                statusBannerMessage = StrictAppBlockerManager.STRICT_BLOCK_MESSAGE_AR
            )
        }
    }

    fun setStrictBlockerEnabled(enabled: Boolean) {
        val t = _uiState.value.timer
        if (!enabled && t.isRunning && t.phase == TimerPhase.FOCUS) {
            _uiState.update {
                it.copy(statusBannerMessage = "🔒 لا يمكن إيقاف الحظر الصارم أثناء جلسة التركيز الجارية!")
            }
            return
        }
        StrictAppBlockerManager.setStrictBlockerEnabled(appContext, enabled)
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            state.copy(
                timer = state.timer.copy(strictMode = enabled),
                data = state.data.copy(
                    settings = state.data.settings.copy(
                        strictBlockerEnabled = enabled,
                        settingsUpdatedAt = now
                    )
                )
            )
        }
        saveCurrentTimerToStorage()
        if (_uiState.value.timer.isRunning) {
            updateOngoingNotificationTick()
        }
    }

    fun toggleWhitelistedApp(packageName: String) {
        val updatedSet = StrictAppBlockerManager.toggleWhitelistedPackage(appContext, packageName)
        val sortedList = updatedSet.sorted()
        updateSettings { it.copy(whitelistedPackages = sortedList) }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    // --- Task CRUD & Exact Reminder Scheduling ---

    fun addTask(
        title: String,
        estimatedPomodoros: Int,
        dueDateEpochDay: Long?,
        isSomeday: Boolean,
        isEvent: Boolean,
        priority: TaskPriority,
        projectId: String?,
        tagIds: List<String>,
        reminderTime: String? = null
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return

        if (reminderTime != null) {
            requestNativePermissionsIfMissing()
        }

        val task = TaskItem(
            title = cleanTitle,
            projectId = projectId,
            tagIds = tagIds,
            priority = priority,
            estimatedPomodoros = estimatedPomodoros.coerceIn(1, 20),
            dueDateEpochDay = dueDateEpochDay,
            isSomeday = isSomeday,
            isEvent = isEvent,
            reminderTime = reminderTime
        )
        commitData { data ->
            data.copy(tasks = listOf(task) + data.tasks)
        }
        FocusNotificationManager.scheduleTaskReminder(appContext, task, _uiState.value.data.settings)
    }

    fun toggleTaskCompleted(taskId: String) {
        val task = _uiState.value.data.tasks.find { it.id == taskId } ?: return
        val newCompleted = !task.isCompleted
        if (newCompleted && _uiState.value.data.settings.alarmSoundAndVibration) {
            soundSynthesizer.playCheckSound()
        }

        var newlyCreatedRecurringTask: TaskItem? = null

        commitData { data ->
            val now = System.currentTimeMillis()
            val updatedList = data.tasks.map { item ->
                if (item.id == taskId) {
                    item.copy(
                        isCompleted = newCompleted,
                        completedAtEpochMillis = if (newCompleted) now else null,
                        updatedAtEpochMillis = now
                    )
                } else item
            }.toMutableList()

            if (newCompleted && task.recurrence != RecurrenceRule.NONE) {
                val baseDay = task.dueDateEpochDay ?: DateUtils.todayEpochDay()
                val nextDay = when (task.recurrence) {
                    RecurrenceRule.DAILY -> baseDay + 1
                    RecurrenceRule.WEEKLY -> baseDay + 7
                    RecurrenceRule.MONTHLY -> baseDay + 30
                    RecurrenceRule.NONE -> baseDay
                }
                val nextTask = task.copy(
                    id = UUID.randomUUID().toString(),
                    dueDateEpochDay = nextDay,
                    completedPomodoros = 0,
                    elapsedFocusMinutes = 0,
                    isCompleted = false,
                    completedAtEpochMillis = null,
                    subtasks = task.subtasks.map { it.copy(id = UUID.randomUUID().toString(), isDone = false) },
                    createdAtEpochMillis = System.currentTimeMillis()
                )
                newlyCreatedRecurringTask = nextTask
                updatedList.add(0, nextTask)
            }

            data.copy(tasks = updatedList)
        }

        val settings = _uiState.value.data.settings
        if (newCompleted) {
            FocusNotificationManager.cancelTaskReminder(appContext, taskId)
            UnreadBadgeTracker.clearTask(appContext, taskId)
            newlyCreatedRecurringTask?.let {
                FocusNotificationManager.scheduleTaskReminder(appContext, it, settings)
            }
            val todayEpoch = DateUtils.todayEpochDay()
            val completedToday = _uiState.value.data.tasks.count {
                it.isCompleted && it.completedAtEpochMillis != null &&
                    DateUtils.epochDayFromMillis(it.completedAtEpochMillis) == todayEpoch
            }
            if (completedToday >= 3) {
                tomatoController.trigger(
                    TomatoState.HYPED_FIRE,
                    speechText = TomatoReactionPool.pick(ReactionCategory.STREAK_HYPE, settings.language)
                )
            } else {
                tomatoController.trigger(
                    TomatoState.CELEBRATE_CLAP,
                    speechText = TomatoReactionPool.pick(ReactionCategory.TASK_DONE, settings.language)
                )
            }
        } else {
            val updatedTask = _uiState.value.data.tasks.find { it.id == taskId }
            if (updatedTask != null) {
                FocusNotificationManager.scheduleTaskReminder(appContext, updatedTask, settings)
            }
        }
    }

    fun updateTask(taskId: String, transform: (TaskItem) -> TaskItem) {
        val previousTask = _uiState.value.data.tasks.find { it.id == taskId }
        val now = System.currentTimeMillis()
        commitData { data ->
            data.copy(
                tasks = data.tasks.map {
                    if (it.id == taskId) transform(it).copy(updatedAtEpochMillis = now) else it
                }
            )
        }
        val updatedTask = _uiState.value.data.tasks.find { it.id == taskId } ?: return
        val settings = _uiState.value.data.settings

        // If user just set or changed a reminder time, prompt for notification/exact alarm permissions if missing
        if (updatedTask.reminderTime != null && updatedTask.reminderTime != previousTask?.reminderTime) {
            requestNativePermissionsIfMissing()
        }
        FocusNotificationManager.scheduleTaskReminder(appContext, updatedTask, settings)
    }

    fun deleteTask(taskId: String) {
        FocusNotificationManager.cancelTaskReminder(appContext, taskId)
        UnreadBadgeTracker.clearTask(appContext, taskId)
        val existingSubtaskIds = _uiState.value.data.tasks
            .find { it.id == taskId }
            ?.subtasks
            ?.map { it.id }
            .orEmpty()
        repository.recordDeletedIds(listOf(taskId) + existingSubtaskIds)
        commitData { data ->
            data.copy(tasks = data.tasks.filterNot { it.id == taskId })
        }
        _uiState.update { state ->
            state.copy(
                selectedTaskId = if (state.selectedTaskId == taskId) null else state.selectedTaskId,
                timer = if (state.timer.activeTaskId == taskId) {
                    state.timer.copy(activeTaskId = null)
                } else state.timer
            )
        }
    }

    fun deleteFocusRecord(recordId: String) {
        repository.recordDeletedIds(listOf(recordId))
        commitData { data ->
            data.copy(
                focusRecords = data.focusRecords.filterNot { it.id == recordId },
                pomodoroSessions = data.pomodoroSessions.filterNot { it.id == recordId }
            )
        }
    }

    fun addSubtask(taskId: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        updateTask(taskId) { task ->
            task.copy(
                subtasks = task.subtasks + SubtaskItem(
                    title = clean,
                    parentTaskId = taskId,
                    sortOrder = task.subtasks.size,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    fun toggleSubtask(taskId: String, subtaskId: String) {
        val now = System.currentTimeMillis()
        updateTask(taskId) { task ->
            task.copy(
                subtasks = task.subtasks.map { sub ->
                    if (sub.id == subtaskId) sub.copy(isDone = !sub.isDone, updatedAt = now) else sub
                }
            )
        }
    }

    fun deleteSubtask(taskId: String, subtaskId: String) {
        repository.recordDeletedIds(listOf(subtaskId))
        updateTask(taskId) { task ->
            task.copy(subtasks = task.subtasks.filterNot { it.id == subtaskId })
        }
    }

    // --- Folders, Projects, Tags CRUD ---

    fun addFolder(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        commitData { data ->
            data.copy(folders = data.folders + FolderItem(name = clean, createdAt = now, updatedAt = now))
        }
    }

    fun toggleFolderExpanded(folderId: String) {
        val now = System.currentTimeMillis()
        commitData { data ->
            data.copy(
                folders = data.folders.map {
                    if (it.id == folderId) it.copy(isExpanded = !it.isExpanded, updatedAt = now) else it
                }
            )
        }
    }

    fun renameFolder(folderId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        commitData { data ->
            data.copy(
                folders = data.folders.map {
                    if (it.id == folderId) it.copy(name = clean, updatedAt = now) else it
                }
            )
        }
    }

    fun deleteFolder(folderId: String) {
        repository.recordDeletedIds(listOf(folderId))
        commitData { data ->
            data.copy(
                folders = data.folders.filterNot { it.id == folderId },
                projects = data.projects.map {
                    if (it.folderId == folderId) it.copy(folderId = null, updatedAt = System.currentTimeMillis()) else it
                }
            )
        }
    }

    fun saveProject(existingId: String?, name: String, colorHex: String, folderId: String?) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        commitData { data ->
            if (existingId == null) {
                data.copy(
                    projects = data.projects + ProjectItem(
                        name = clean,
                        colorHex = colorHex,
                        folderId = folderId,
                        sortOrder = data.projects.size,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            } else {
                data.copy(
                    projects = data.projects.map {
                        if (it.id == existingId) {
                            it.copy(name = clean, colorHex = colorHex, folderId = folderId, updatedAt = now)
                        } else it
                    }
                )
            }
        }
    }

    fun toggleArchiveProject(projectId: String) {
        val now = System.currentTimeMillis()
        commitData { data ->
            data.copy(
                projects = data.projects.map {
                    if (it.id == projectId) it.copy(isArchived = !it.isArchived, updatedAt = now) else it
                }
            )
        }
    }

    fun deleteProject(projectId: String) {
        repository.recordDeletedIds(listOf(projectId))
        commitData { data ->
            data.copy(
                projects = data.projects.filterNot { it.id == projectId },
                tasks = data.tasks.map {
                    if (it.projectId == projectId) it.copy(projectId = null, updatedAtEpochMillis = System.currentTimeMillis()) else it
                }
            )
        }
        val dest = _uiState.value.destination
        if (dest is NavDestination.Project && dest.projectId == projectId) {
            selectDestination(NavDestination.SmartList(SmartListType.TODAY))
        }
    }

    fun addTag(name: String, colorHex: String) {
        val clean = name.trim().removePrefix("#")
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        commitData { data ->
            data.copy(tags = data.tags + TagItem(name = clean, colorHex = colorHex, updatedAt = now))
        }
    }

    fun deleteTag(tagId: String) {
        repository.recordDeletedIds(listOf(tagId))
        commitData { data ->
            data.copy(
                tags = data.tags.filterNot { it.id == tagId },
                tasks = data.tasks.map {
                    it.copy(
                        tagIds = it.tagIds.filterNot { id -> id == tagId },
                        updatedAtEpochMillis = System.currentTimeMillis()
                    )
                }
            )
        }
        val dest = _uiState.value.destination
        if (dest is NavDestination.Tag && dest.tagId == tagId) {
            selectDestination(NavDestination.SmartList(SmartListType.TODAY))
        }
    }

    // --- Drift-Free Pomodoro Timer Engine ---

    private fun getFocusDurationSeconds(taskId: String?, settings: AppSettings): Int {
        val task = _uiState.value.data.tasks.find { it.id == taskId }
        val mins = task?.customPomodoroMinutes ?: settings.pomodoroMinutes
        return mins.coerceIn(1, 120) * 60
    }

    private fun activeTaskOrDefaultTitle(): String {
        val state = _uiState.value
        val task = state.data.tasks.find { it.id == state.timer.activeTaskId }
        if (task != null) return task.title
        return if (state.data.settings.language == AppLanguage.AR) "جلسة تركيز" else "Focus Session"
    }

    fun startFocusForTask(taskId: String?, openFullScreen: Boolean = true) {
        requestNativePermissionsIfMissing()
        val settings = _uiState.value.data.settings
        val focusSecs = getFocusDurationSeconds(taskId, settings)
        val now = System.currentTimeMillis()
        val endTime = now + focusSecs * 1000L

        _uiState.update { state ->
            state.copy(
                activeTab = if (openFullScreen) MainNavTab.TIMER else state.activeTab,
                showFullScreenTimer = false,
                timer = state.timer.copy(
                    activeTaskId = taskId,
                    phase = TimerPhase.FOCUS,
                    totalPhaseSeconds = focusSecs,
                    remainingSeconds = focusSecs,
                    stopwatchSeconds = 0,
                    timerEndTimeEpochMillis = endTime,
                    stopwatchStartTimeEpochMillis = now,
                    isRunning = true,
                    hasStarted = true,
                    strictMode = state.timer.strictMode || state.data.settings.strictBlockerEnabled
                )
            )
        }
        syncTimerTickFromUiState()
        saveCurrentTimerToStorage()
        syncRunningTimerNotificationsAndAlarms()
        startTimerTicker()
    }

    fun selectActiveFocusTask(taskId: String?) {
        val state = _uiState.value
        if (state.timer.isRunning && state.timer.phase == TimerPhase.FOCUS) {
            _uiState.update { it.copy(timer = it.timer.copy(activeTaskId = taskId)) }
            saveCurrentTimerToStorage()
            syncRunningTimerNotificationsAndAlarms()
        } else {
            val focusSecs = getFocusDurationSeconds(taskId, state.data.settings)
            _uiState.update {
                it.copy(
                    timer = it.timer.copy(
                        activeTaskId = taskId,
                        phase = TimerPhase.FOCUS,
                        totalPhaseSeconds = focusSecs,
                        remainingSeconds = if (!it.timer.hasStarted) focusSecs else it.timer.remainingSeconds
                    )
                )
            }
            syncTimerTickFromUiState()
            saveCurrentTimerToStorage()
        }
    }

    fun startOrResumeTimer() {
        requestNativePermissionsIfMissing()
        val now = System.currentTimeMillis()
        val tick = _timerTick.value
        _uiState.update { state ->
            val t = state.timer
            val effectiveRem = if (t.hasStarted) tick.remainingSeconds else t.remainingSeconds
            val effectiveSw = if (t.hasStarted) tick.stopwatchSeconds else t.stopwatchSeconds
            val endTime = now + effectiveRem * 1000L
            val swStart = now - effectiveSw * 1000L
            state.copy(
                timer = t.copy(
                    remainingSeconds = effectiveRem,
                    stopwatchSeconds = effectiveSw,
                    isRunning = true,
                    hasStarted = true,
                    strictMode = t.strictMode || state.data.settings.strictBlockerEnabled,
                    timerEndTimeEpochMillis = endTime,
                    stopwatchStartTimeEpochMillis = swStart
                )
            )
        }
        syncTimerTickFromUiState()
        saveCurrentTimerToStorage()
        syncRunningTimerNotificationsAndAlarms()
        startTimerTicker()
        tomatoController.setBaseLoopState(TomatoState.DEEP_FOCUS)
    }

    fun pauseTimer() {
        if (_uiState.value.timer.strictMode && _uiState.value.timer.phase == TimerPhase.FOCUS) {
            return
        }
        reconcileRunningTimerWithTimestamp()
        timerJob?.cancel()
        val tick = _timerTick.value
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    remainingSeconds = tick.remainingSeconds,
                    stopwatchSeconds = tick.stopwatchSeconds,
                    isRunning = false,
                    timerEndTimeEpochMillis = null,
                    stopwatchStartTimeEpochMillis = null
                )
            )
        }
        syncTimerTickFromUiState()
        saveCurrentTimerToStorage()
        FocusNotificationManager.cancelExactTimerCompletionAlarm(appContext)
        updateOngoingNotificationTick()
        syncWhiteNoise()
        tomatoController.setBaseLoopState(TomatoState.IDLE_BREATHE)
    }

    fun stopOrAbandonTimer() {
        val timer = _uiState.value.timer
        val settings = _uiState.value.data.settings
        val wasRunningFocus = timer.isRunning && timer.phase == TimerPhase.FOCUS
        timerJob?.cancel()

        FocusNotificationManager.cancelOngoingTimerNotification(appContext)
        FocusNotificationManager.cancelExactTimerCompletionAlarm(appContext)

        val currentSwSecs = maxOf(timer.stopwatchSeconds, _timerTick.value.stopwatchSeconds)
        if (timer.countMode == TimerCountMode.STOPWATCH &&
            timer.phase == TimerPhase.FOCUS &&
            currentSwSecs >= 60
        ) {
            val mins = (currentSwSecs / 60).coerceAtLeast(1)
            recordCompletedFocusSession(
                taskId = timer.activeTaskId,
                durationMinutes = mins,
                isStopwatch = true,
                incrementPomodoro = true
            )
        }

        val focusSecs = getFocusDurationSeconds(timer.activeTaskId, settings)
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    phase = TimerPhase.FOCUS,
                    isRunning = false,
                    hasStarted = false,
                    strictMode = false,
                    totalPhaseSeconds = focusSecs,
                    remainingSeconds = focusSecs,
                    stopwatchSeconds = 0,
                    timerEndTimeEpochMillis = null,
                    stopwatchStartTimeEpochMillis = null
                )
            )
        }
        syncTimerTickFromUiState()
        saveCurrentTimerToStorage()
        syncWhiteNoise()
        tomatoController.setBaseLoopState(TomatoState.IDLE_BREATHE)
        if (wasRunningFocus) {
            EnergyPatternTracker.recordAbortedSession(appContext)
            val profile = _uiState.value.userProfile
            val reaction = TomatoReactionPool.pick(ReactionCategory.TIMER_ABORTED, settings.language, profile)
            tomatoController.trigger(
                TomatoState.FURIOUS_SHAKE,
                speechText = reaction
            )
            _uiState.update {
                it.copy(
                    activeTomatoTakeover = TomatoTakeoverEvent(
                        type = TomatoTakeoverType.TIMER_ABORTED,
                        message = reaction,
                        breakMinutes = settings.shortBreakMinutes
                    )
                )
            }
        }
    }

    fun selectTimerPreset(phase: TimerPhase, minutes: Int) {
        val timer = _uiState.value.timer
        if (timer.strictMode && timer.isRunning && timer.phase == TimerPhase.FOCUS) {
            _uiState.update {
                it.copy(statusBannerMessage = "🔒 لا يمكن تغيير الجلسة أثناء الوضع الصارم!")
            }
            return
        }
        timerJob?.cancel()
        FocusNotificationManager.cancelOngoingTimerNotification(appContext)
        FocusNotificationManager.cancelExactTimerCompletionAlarm(appContext)

        val secs = minutes.coerceIn(1, 180) * 60
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    phase = phase,
                    countMode = TimerCountMode.COUNTDOWN,
                    isRunning = false,
                    hasStarted = false,
                    totalPhaseSeconds = secs,
                    remainingSeconds = secs,
                    stopwatchSeconds = 0,
                    timerEndTimeEpochMillis = null,
                    stopwatchStartTimeEpochMillis = null
                )
            )
        }
        syncTimerTickFromUiState()
        saveCurrentTimerToStorage()
        syncWhiteNoise()
        tomatoController.setBaseLoopState(TomatoState.IDLE_BREATHE)
    }

    fun skipCurrentPhase() {
        val timer = _uiState.value.timer
        if (timer.phase != TimerPhase.FOCUS) {
            skipBreak()
            return
        }
        if (timer.strictMode && timer.isRunning) {
            _uiState.update {
                it.copy(statusBannerMessage = "🔒 لا يمكن تخطي الجلسة أثناء الوضع الصارم!")
            }
            return
        }
        val settings = _uiState.value.data.settings
        timerJob?.cancel()
        FocusNotificationManager.cancelOngoingTimerNotification(appContext)
        FocusNotificationManager.cancelExactTimerCompletionAlarm(appContext)

        val breakSecs = settings.shortBreakMinutes.coerceAtLeast(1) * 60
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    phase = TimerPhase.SHORT_BREAK,
                    countMode = TimerCountMode.COUNTDOWN,
                    isRunning = false,
                    hasStarted = false,
                    totalPhaseSeconds = breakSecs,
                    remainingSeconds = breakSecs,
                    stopwatchSeconds = 0,
                    timerEndTimeEpochMillis = null,
                    stopwatchStartTimeEpochMillis = null
                )
            )
        }
        syncTimerTickFromUiState()
        saveCurrentTimerToStorage()
        syncWhiteNoise()
        tomatoController.setBaseLoopState(TomatoState.IDLE_BREATHE)
    }

    fun skipBreak() {
        val timer = _uiState.value.timer
        val settings = _uiState.value.data.settings
        timerJob?.cancel()
        FocusNotificationManager.cancelOngoingTimerNotification(appContext)
        FocusNotificationManager.cancelExactTimerCompletionAlarm(appContext)

        val focusSecs = getFocusDurationSeconds(timer.activeTaskId, settings)
        val autoStart = settings.autoStartNextPomodoro
        val now = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    phase = TimerPhase.FOCUS,
                    totalPhaseSeconds = focusSecs,
                    remainingSeconds = focusSecs,
                    stopwatchSeconds = 0,
                    timerEndTimeEpochMillis = if (autoStart) now + focusSecs * 1000L else null,
                    stopwatchStartTimeEpochMillis = if (autoStart) now else null,
                    isRunning = autoStart,
                    hasStarted = autoStart
                )
            )
        }
        syncTimerTickFromUiState()
        saveCurrentTimerToStorage()
        if (autoStart) {
            syncRunningTimerNotificationsAndAlarms()
            startTimerTicker()
        } else {
            syncWhiteNoise()
        }
    }

    fun setTimerCountMode(mode: TimerCountMode) {
        val settings = _uiState.value.data.settings
        val timer = _uiState.value.timer
        timerJob?.cancel()
        FocusNotificationManager.cancelOngoingTimerNotification(appContext)
        FocusNotificationManager.cancelExactTimerCompletionAlarm(appContext)

        val focusSecs = getFocusDurationSeconds(timer.activeTaskId, settings)
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    countMode = mode,
                    phase = TimerPhase.FOCUS,
                    isRunning = false,
                    hasStarted = false,
                    totalPhaseSeconds = focusSecs,
                    remainingSeconds = focusSecs,
                    stopwatchSeconds = 0,
                    timerEndTimeEpochMillis = null,
                    stopwatchStartTimeEpochMillis = null
                )
            )
        }
        syncTimerTickFromUiState()
        saveCurrentTimerToStorage()
        syncWhiteNoise()
        tomatoController.setBaseLoopState(TomatoState.IDLE_BREATHE)
    }

    fun toggleStrictMode() {
        val current = _uiState.value.timer.strictMode || _uiState.value.data.settings.strictBlockerEnabled
        setStrictBlockerEnabled(!current)
    }

    private fun syncRunningTimerNotificationsAndAlarms() {
        val state = _uiState.value
        val t = state.timer
        val settings = state.data.settings
        if (!t.isRunning) {
            FocusNotificationManager.cancelOngoingTimerNotification(appContext)
            FocusNotificationManager.cancelExactTimerCompletionAlarm(appContext)
            return
        }

        updateOngoingNotificationTick()

        if (t.countMode == TimerCountMode.COUNTDOWN && t.timerEndTimeEpochMillis != null) {
            FocusNotificationManager.scheduleExactTimerCompletionAlarm(
                context = appContext,
                triggerAtMillis = t.timerEndTimeEpochMillis,
                taskTitle = activeTaskOrDefaultTitle(),
                phase = t.phase,
                soundAndVibration = settings.alarmSoundAndVibration && settings.alarmEnabled,
                isArabic = settings.language == AppLanguage.AR
            )
        } else {
            FocusNotificationManager.cancelExactTimerCompletionAlarm(appContext)
        }
    }

    private fun updateOngoingNotificationTick() {
        val state = _uiState.value
        val t = state.timer
        val tick = _timerTick.value
        if (!t.isRunning && !t.hasStarted) return
        val displaySecs = if (t.countMode == TimerCountMode.STOPWATCH && t.phase == TimerPhase.FOCUS) {
            tick.stopwatchSeconds
        } else {
            tick.remainingSeconds
        }
        val elapsedSecs = if (t.countMode == TimerCountMode.STOPWATCH && t.phase == TimerPhase.FOCUS) {
            tick.stopwatchSeconds
        } else {
            (tick.totalPhaseSeconds - tick.remainingSeconds).coerceAtLeast(0)
        }
        val today = DateUtils.todayEpochDay()
        val todayCompletedPomodoros = state.data.focusRecords.count {
            DateUtils.epochDayFromMillis(it.startedAtEpochMillis) == today
        }

        FocusNotificationManager.showOrUpdateOngoingTimerNotification(
            context = appContext,
            taskTitle = activeTaskOrDefaultTitle(),
            phase = t.phase,
            formattedTime = formatSecondsMmSs(displaySecs),
            strictMode = t.strictMode,
            settings = state.data.settings,
            elapsedSeconds = elapsedSecs,
            todayCompletedPomodoros = todayCompletedPomodoros,
            isRunning = t.isRunning
        )
    }

    private fun reconcileRunningTimerWithTimestamp() {
        val state = _uiState.value
        val t = state.timer
        if (!t.isRunning) return

        val now = System.currentTimeMillis()
        if (t.countMode == TimerCountMode.STOPWATCH && t.phase == TimerPhase.FOCUS) {
            val start = t.stopwatchStartTimeEpochMillis ?: now
            val elapsed = max(0, ((now - start) / 1000L).toInt())
            _timerTick.value = TimerTickState(
                remainingSeconds = t.remainingSeconds,
                stopwatchSeconds = elapsed,
                totalPhaseSeconds = t.totalPhaseSeconds
            )
            updateOngoingNotificationTick()
        } else {
            val end = t.timerEndTimeEpochMillis ?: (now + _timerTick.value.remainingSeconds * 1000L)
            val rem = max(0, ceil((end - now) / 1000.0).toInt())
            if (rem <= 0) {
                onCountdownPhaseCompleted()
            } else {
                _timerTick.value = TimerTickState(
                    remainingSeconds = rem,
                    stopwatchSeconds = t.stopwatchSeconds,
                    totalPhaseSeconds = t.totalPhaseSeconds
                )
                updateOngoingNotificationTick()
            }
        }
    }

    private fun startTimerTicker() {
        timerJob?.cancel()
        syncWhiteNoise()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                if (!_uiState.value.timer.isRunning) break
                reconcileRunningTimerWithTimestamp()
            }
        }
    }

    private fun onCountdownPhaseCompleted() {
        val state = _uiState.value
        val settings = state.data.settings
        val t = state.timer
        val taskTitle = activeTaskOrDefaultTitle()

        FocusNotificationManager.cancelOngoingTimerNotification(appContext)
        FocusNotificationManager.cancelExactTimerCompletionAlarm(appContext)

        val playSound = settings.alarmSoundAndVibration && settings.alarmEnabled
        if (playSound) {
            soundSynthesizer.playCompletionChime()
        }

        FocusNotificationManager.showTimerCompletionNotification(
            context = appContext,
            taskTitle = taskTitle,
            phaseName = t.phase.name,
            soundAndVibration = playSound,
            isArabic = settings.language == AppLanguage.AR
        )

        val now = System.currentTimeMillis()
        if (t.phase == TimerPhase.FOCUS) {
            val mins = (t.totalPhaseSeconds / 60).coerceAtLeast(1)
            recordCompletedFocusSession(
                taskId = t.activeTaskId,
                durationMinutes = mins,
                isStopwatch = false,
                incrementPomodoro = true
            )
            EnergyPatternTracker.recordFocusSession(appContext, mins)
            val profile = _uiState.value.userProfile
            val name = profile.name.trim()
            val breakMins = settings.shortBreakMinutes
            val takeoverMsg = when (settings.language) {
                AppLanguage.AR -> if (name.isNotEmpty()) {
                    "عمل رائع يا $name! حان وقت استراحة قصيرة، اشرب الماء وأرح عينيك لـ $breakMins دقائق."
                } else {
                    "عمل رائع! حان وقت استراحة قصيرة، اشرب الماء وأرح عينيك لـ $breakMins دقائق."
                }
                AppLanguage.FR -> if (name.isNotEmpty()) {
                    "Excellent travail, $name ! Il est temps de faire une pause de $breakMins minutes et de boire de l'eau."
                } else {
                    "Excellent travail ! Il est temps de faire une pause de $breakMins minutes."
                }
                AppLanguage.EN -> if (name.isNotEmpty()) {
                    "Awesome work, $name! Time for a short $breakMins-minute break—grab some water and rest your eyes."
                } else {
                    "Awesome work! Time for a short $breakMins-minute break—grab some water and rest your eyes."
                }
            }
            tomatoController.setBaseLoopState(TomatoState.IDLE_BREATHE)
            tomatoController.trigger(
                TomatoState.EPIC_VICTORY,
                speechText = TomatoReactionPool.pick(ReactionCategory.POMODORO_DONE, settings.language, profile)
            )
            _uiState.update {
                it.copy(
                    activeTomatoTakeover = TomatoTakeoverEvent(
                        type = TomatoTakeoverType.POMODORO_FINISHED,
                        message = takeoverMsg,
                        breakMinutes = breakMins
                    )
                )
            }

            val newCycle = t.cycleCount + 1
            if (settings.disableBreaks) {
                val focusSecs = getFocusDurationSeconds(t.activeTaskId, settings)
                val autoNext = settings.autoStartNextPomodoro
                _uiState.update {
                    it.copy(
                        timer = it.timer.copy(
                            phase = TimerPhase.FOCUS,
                            cycleCount = newCycle,
                            totalPhaseSeconds = focusSecs,
                            remainingSeconds = focusSecs,
                            timerEndTimeEpochMillis = if (autoNext) now + focusSecs * 1000L else null,
                            isRunning = autoNext,
                            hasStarted = autoNext,
                            strictMode = false
                        )
                    )
                }
                syncTimerTickFromUiState()
                saveCurrentTimerToStorage()
                if (autoNext) {
                    syncRunningTimerNotificationsAndAlarms()
                } else {
                    timerJob?.cancel()
                    syncWhiteNoise()
                }
            } else {
                val isLong = newCycle % settings.longBreakInterval.coerceAtLeast(1) == 0
                val nextPhase = if (isLong) TimerPhase.LONG_BREAK else TimerPhase.SHORT_BREAK
                val breakSecs = (if (isLong) settings.longBreakMinutes else settings.shortBreakMinutes) * 60
                val autoStartBreak = settings.autoStartBreaks
                _uiState.update {
                    it.copy(
                        timer = it.timer.copy(
                            phase = nextPhase,
                            cycleCount = newCycle,
                            totalPhaseSeconds = breakSecs,
                            remainingSeconds = breakSecs,
                            timerEndTimeEpochMillis = if (autoStartBreak) now + breakSecs * 1000L else null,
                            isRunning = autoStartBreak,
                            hasStarted = autoStartBreak,
                            strictMode = false
                        )
                    )
                }
                syncTimerTickFromUiState()
                saveCurrentTimerToStorage()
                if (autoStartBreak) {
                    syncRunningTimerNotificationsAndAlarms()
                } else {
                    timerJob?.cancel()
                    syncWhiteNoise()
                }
            }
        } else {
            val focusSecs = getFocusDurationSeconds(t.activeTaskId, settings)
            val autoNext = settings.autoStartNextPomodoro
            val name = _uiState.value.userProfile.name.trim()
            val breakFinishedMsg = when (settings.language) {
                AppLanguage.AR -> if (name.isNotEmpty()) "انتهت الاستراحة يا $name! هل أنت مستعد لجولة تركيز جديدة؟" else "انتهت الاستراحة! هل أنت مستعد لجولة تركيز جديدة؟"
                AppLanguage.FR -> if (name.isNotEmpty()) "La pause est terminée, $name ! Prêt pour une nouvelle session ?" else "La pause est terminée ! Prêt pour une nouvelle session ?"
                AppLanguage.EN -> if (name.isNotEmpty()) "Break's over, $name! Ready for another focused round?" else "Break's over! Ready for another focused round?"
            }
            _uiState.update {
                it.copy(
                    activeTomatoTakeover = TomatoTakeoverEvent(
                        type = TomatoTakeoverType.BREAK_FINISHED,
                        message = breakFinishedMsg,
                        breakMinutes = settings.shortBreakMinutes
                    ),
                    timer = it.timer.copy(
                        phase = TimerPhase.FOCUS,
                        totalPhaseSeconds = focusSecs,
                        remainingSeconds = focusSecs,
                        timerEndTimeEpochMillis = if (autoNext) now + focusSecs * 1000L else null,
                        isRunning = autoNext,
                        hasStarted = autoNext
                    )
                )
            }
            syncTimerTickFromUiState()
            saveCurrentTimerToStorage()
            if (autoNext) {
                syncRunningTimerNotificationsAndAlarms()
            } else {
                timerJob?.cancel()
                syncWhiteNoise()
            }
        }
    }

    private fun recordCompletedFocusSession(
        taskId: String?,
        durationMinutes: Int,
        isStopwatch: Boolean,
        incrementPomodoro: Boolean
    ) {
        val now = System.currentTimeMillis()
        commitData { data ->
            val task = data.tasks.find { it.id == taskId }
            val lang = data.settings.language
            val fallbackTitle = if (lang == AppLanguage.AR) "تركيز حر" else "Free Focus"
            val record = FocusRecord(
                taskId = taskId,
                taskTitle = task?.title ?: fallbackTitle,
                projectId = task?.projectId,
                startedAtEpochMillis = now - durationMinutes * 60_000L,
                durationMinutes = durationMinutes,
                isStopwatch = isStopwatch
            )

            val updatedTasks = if (taskId != null) {
                data.tasks.map { item ->
                    if (item.id == taskId) {
                        item.copy(
                            completedPomodoros = if (incrementPomodoro) item.completedPomodoros + 1 else item.completedPomodoros,
                            elapsedFocusMinutes = item.elapsedFocusMinutes + durationMinutes,
                            updatedAtEpochMillis = now
                        )
                    } else item
                }
            } else data.tasks

            val earnedPoints = durationMinutes * 10
            val totalGrowth = data.forestState.currentGrowthMinutes + durationMinutes
            val newTrees = if (durationMinutes >= 5) {
                listOf(
                    PlantedTree(
                        species = data.forestState.activeSpecies,
                        plantedAtEpochMillis = now,
                        durationMinutes = durationMinutes
                    )
                ) + data.forestState.plantedHistory
            } else data.forestState.plantedHistory

            val updatedRecords = listOf(record) + data.focusRecords
            val (computedCurrentStreak, computedBestStreak) = BackupSmartMerger.computeDailyStreaks(updatedRecords)
            val nextHarvested = maxOf(
                data.forestState.harvestedTomatoes + 1,
                updatedRecords.count { it.wasCompleted && it.durationMinutes >= 1 }
            )

            val updatedForest = data.forestState.copy(
                sunlightPoints = data.forestState.sunlightPoints + earnedPoints,
                currentGrowthMinutes = totalGrowth % 120,
                plantedHistory = newTrees,
                currentDailyStreak = computedCurrentStreak,
                bestDailyStreak = maxOf(data.forestState.bestDailyStreak, computedBestStreak, computedCurrentStreak),
                harvestedTomatoes = nextHarvested
            )

            data.copy(
                tasks = updatedTasks,
                focusRecords = updatedRecords,
                forestState = updatedForest
            )
        }
        UnreadBadgeTracker.recordStatsAndForestActivity(
            context = appContext,
            recordReports = true,
            recordForest = durationMinutes >= 5
        )
    }

    fun addManualFocusRecord(
        taskId: String?,
        projectId: String?,
        epochDay: Long,
        hour: Int,
        minute: Int,
        durationMinutes: Int
    ) {
        val mins = durationMinutes.coerceIn(1, 300)
        val startedAt = DateUtils.millisFromEpochDay(epochDay, hour, minute)
        commitData { data ->
            val task = data.tasks.find { it.id == taskId }
            val fallbackTitle = if (data.settings.language == AppLanguage.AR) "جلسة تركيز يدوية" else "Manual Focus Session"
            val record = FocusRecord(
                taskId = taskId,
                taskTitle = task?.title ?: fallbackTitle,
                projectId = task?.projectId ?: projectId,
                startedAtEpochMillis = startedAt,
                durationMinutes = mins
            )
            val updatedTasks = if (taskId != null) {
                val nowMs = System.currentTimeMillis()
                data.tasks.map {
                    if (it.id == taskId) {
                        it.copy(
                            elapsedFocusMinutes = it.elapsedFocusMinutes + mins,
                            completedPomodoros = it.completedPomodoros + (mins / data.settings.pomodoroMinutes.coerceAtLeast(1)),
                            updatedAtEpochMillis = nowMs
                        )
                    } else it
                }
            } else data.tasks

            val updatedRecords = (listOf(record) + data.focusRecords).sortedByDescending { it.startedAtEpochMillis }
            val (computedCurrentStreak, computedBestStreak) = BackupSmartMerger.computeDailyStreaks(updatedRecords)
            val nextHarvested = maxOf(
                data.forestState.harvestedTomatoes + 1,
                updatedRecords.count { it.wasCompleted && it.durationMinutes >= 1 }
            )

            val updatedForest = data.forestState.copy(
                sunlightPoints = data.forestState.sunlightPoints + (mins * 10),
                currentDailyStreak = computedCurrentStreak,
                bestDailyStreak = maxOf(data.forestState.bestDailyStreak, computedBestStreak, computedCurrentStreak),
                harvestedTomatoes = nextHarvested
            )

            data.copy(
                tasks = updatedTasks,
                focusRecords = updatedRecords,
                forestState = updatedForest
            )
        }
        UnreadBadgeTracker.recordStatsAndForestActivity(
            context = appContext,
            recordReports = true,
            recordForest = false
        )
    }

    // --- White Noise ---

    fun setWhiteNoise(type: WhiteNoiseType) {
        updateSettings { it.copy(whiteNoise = type) }
    }

    fun setWhiteNoiseVolume(volume: Float) {
        soundSynthesizer.setVolume(volume)
        updateSettings { it.copy(whiteNoiseVolume = volume.coerceIn(0f, 1f)) }
    }

    private fun syncWhiteNoise() {
        val state = _uiState.value
        val settings = state.data.settings
        val shouldPlay = state.timer.isRunning && state.timer.phase == TimerPhase.FOCUS
        soundSynthesizer.updateWhiteNoise(settings.whiteNoise, shouldPlay, settings.whiteNoiseVolume)
    }

    // --- Forest Gamification ---

    fun unlockOrSelectSpecies(species: PlantSpecies) {
        commitData { data ->
            val forest = data.forestState
            if (forest.unlockedSpecies.contains(species)) {
                data.copy(forestState = forest.copy(activeSpecies = species))
            } else if (forest.sunlightPoints >= species.costPoints) {
                data.copy(
                    forestState = forest.copy(
                        sunlightPoints = forest.sunlightPoints - species.costPoints,
                        unlockedSpecies = forest.unlockedSpecies + species,
                        activeSpecies = species
                    )
                )
            } else {
                data
            }
        }
    }

    // --- Settings & Backup ---

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val prevSettings = _uiState.value.data.settings
        val now = System.currentTimeMillis()
        commitData { data ->
            data.copy(settings = transform(data.settings).copy(settingsUpdatedAt = now))
        }
        val newSettings = _uiState.value.data.settings
        val timer = _uiState.value.timer

        if (!timer.hasStarted && timer.phase == TimerPhase.FOCUS &&
            prevSettings.pomodoroMinutes != newSettings.pomodoroMinutes
        ) {
            val secs = getFocusDurationSeconds(timer.activeTaskId, newSettings)
            _uiState.update {
                it.copy(timer = it.timer.copy(totalPhaseSeconds = secs, remainingSeconds = secs))
            }
        }

        // Handle Task Reminders Toggle
        if (prevSettings.enableTaskReminders != newSettings.enableTaskReminders) {
            if (newSettings.enableTaskReminders) {
                requestNativePermissionsIfMissing()
                FocusNotificationManager.syncAllTaskReminders(
                    context = appContext,
                    tasks = _uiState.value.data.tasks,
                    settings = newSettings
                )
            } else {
                FocusNotificationManager.cancelAllTaskReminders(
                    context = appContext,
                    tasks = _uiState.value.data.tasks
                )
            }
        }

        // Handle Persistent Background Timer Notification Toggle
        if (prevSettings.persistentTimerNotification != newSettings.persistentTimerNotification) {
            if (newSettings.persistentTimerNotification) {
                requestNativePermissionsIfMissing()
                if (timer.isRunning) updateOngoingNotificationTick()
            } else {
                FocusNotificationManager.cancelOngoingTimerNotification(appContext)
            }
        }

        // Handle Alarm Sound & Vibration Toggle
        if (prevSettings.alarmSoundAndVibration != newSettings.alarmSoundAndVibration ||
            prevSettings.alarmEnabled != newSettings.alarmEnabled
        ) {
            if (timer.isRunning && timer.countMode == TimerCountMode.COUNTDOWN) {
                syncRunningTimerNotificationsAndAlarms()
            }
            if (newSettings.enableTaskReminders) {
                FocusNotificationManager.syncAllTaskReminders(
                    context = appContext,
                    tasks = _uiState.value.data.tasks,
                    settings = newSettings
                )
            }
        }

        syncWhiteNoise()
    }

    fun toggleDarkTheme() {
        updateSettings { it.copy(darkTheme = !it.darkTheme) }
    }

    fun toggleLanguage() {
        updateSettings {
            val next = when (it.language) {
                AppLanguage.AR -> AppLanguage.EN
                AppLanguage.EN -> AppLanguage.FR
                AppLanguage.FR -> AppLanguage.AR
            }
            it.copy(language = next)
        }
    }

    fun setLanguage(lang: AppLanguage) {
        updateSettings { it.copy(language = lang) }
    }

    fun exportBackupJson(): String {
        return repository.exportJson(_uiState.value.data)
    }

    fun exportManualBackupToDocuments(onResult: (Result<String>) -> Unit) {
        exportManualBackupWithSummary { res ->
            onResult(res.map { it.fileName })
        }
    }

    fun exportManualBackupWithSummary(onResult: (Result<ManualBackupExportSummary>) -> Unit) {
        viewModelScope.launch {
            val res = try {
                repository.exportManualBackupWithSummary(_uiState.value.data)
            } catch (e: Exception) {
                Result.failure(e)
            }
            val updatedBackupTs = repository.getLastAutoBackupTimeMillis()
            absorbMergedBackupStateIfExpanded(res.getOrNull()?.mergedState, updatedBackupTs)
            onResult(res)
        }
    }

    fun createShareableBackupFile(): java.io.File {
        return repository.createShareableBackupFile(_uiState.value.data)
    }

    fun parseBackupPreview(json: String): AppBackupState? {
        return repository.parseBackupJson(json)
    }

    fun importBackupJson(json: String, mode: BackupImportMode = BackupImportMode.REPLACE): Boolean {
        val parsed = repository.parseBackupJson(json) ?: return false
        importBackupState(parsed, mode)
        return true
    }

    fun importBackupState(parsed: AppBackupState, mode: BackupImportMode) {
        timerJob?.cancel()
        FocusNotificationManager.cancelOngoingTimerNotification(appContext)
        FocusNotificationManager.cancelExactTimerCompletionAlarm(appContext)

        val currentData = _uiState.value.data
        val previewTarget = when (mode) {
            BackupImportMode.MERGE -> repository.mergeBackupStates(currentData, parsed)
            BackupImportMode.REPLACE -> parsed
        }

        val secs = previewTarget.settings.pomodoroMinutes * 60
        _uiState.update {
            it.copy(
                data = previewTarget,
                selectedTaskId = null,
                pendingAutoRestorePrompt = null,
                timer = TimerUiState(
                    totalPhaseSeconds = secs,
                    remainingSeconds = secs
                )
            )
        }
        viewModelScope.launch {
            val restored = repository.restoreFullStateAtomically(
                current = currentData,
                imported = parsed,
                mode = mode
            )
            val updatedBackupTs = repository.getLastAutoBackupTimeMillis()
            val restoredSecs = restored.settings.pomodoroMinutes * 60
            val restoredApiKey = restored.settings.geminiApiKey.ifBlank {
                TomatoAiService.getSavedApiKey(appContext)
            }
            val restoredModel = if (restored.settings.geminiModelId.isNotBlank()) {
                TomatoGeminiModel.fromModelId(restored.settings.geminiModelId)
            } else {
                TomatoAiService.getSavedModel(appContext)
            }
            _uiState.update {
                it.copy(
                    data = restored,
                    selectedTaskId = null,
                    pendingAutoRestorePrompt = null,
                    timer = TimerUiState(
                        totalPhaseSeconds = restoredSecs,
                        remainingSeconds = restoredSecs,
                        strictMode = restored.settings.strictBlockerEnabled
                    ),
                    tomatoAiApiKey = restoredApiKey,
                    tomatoAiSelectedModel = restoredModel,
                    lastAutoBackupTimeMillis = updatedBackupTs
                )
            }
            StrictAppBlockerManager.setStrictBlockerEnabled(appContext, restored.settings.strictBlockerEnabled)
            StrictAppBlockerManager.setWhitelistedPackages(appContext, restored.settings.whitelistedPackages.toSet())
            syncStrictBlockerTimerState()
            FocusNotificationManager.syncAllTaskReminders(appContext, restored.tasks, restored.settings)
            syncWhiteNoise()
            scheduleBackgroundCloudPush()
        }
    }

    fun resetDemoData() {
        timerJob?.cancel()
        FocusNotificationManager.cancelOngoingTimerNotification(appContext)
        FocusNotificationManager.cancelExactTimerCompletionAlarm(appContext)
        UnreadBadgeTracker.resetAll(appContext)
        repository.clearLocalDeletedIds()

        val demo = SeedData.createInitialState()
        val secs = demo.settings.pomodoroMinutes * 60
        _uiState.update {
            it.copy(
                data = demo,
                destination = NavDestination.SmartList(SmartListType.TODAY),
                selectedTaskId = null,
                timer = TimerUiState(
                    totalPhaseSeconds = secs,
                    remainingSeconds = secs
                )
            )
        }
        viewModelScope.launch {
            repository.saveState(demo, bypassExternalBackup = true)
            val updatedBackupTs = repository.getLastAutoBackupTimeMillis()
            _uiState.update { it.copy(lastAutoBackupTimeMillis = updatedBackupTs) }
        }
        FocusNotificationManager.syncAllTaskReminders(appContext, demo.tasks, demo.settings)
        syncWhiteNoise()
    }

    // --- Living Tomato Mascot Controls ---

    fun setShowMascotDebugPanel(show: Boolean) {
        _uiState.update { it.copy(showMascotDebugPanel = show) }
    }

    fun pokeLivingTomato() {
        val lang = _uiState.value.data.settings.language
        tomatoController.trigger(
            TomatoState.SQUASH_POKE,
            speechText = TomatoReactionPool.pick(ReactionCategory.POKE_TAP, lang)
        )
    }

    fun dismissLivingTomatoBubble() {
        tomatoController.dismissSpeechBubble()
    }

    fun setMascotContextBlocked(blocked: Boolean) {
        tomatoController.setContextBlocked(blocked)
    }

    fun triggerMascotDebugState(state: TomatoState) {
        val lang = _uiState.value.data.settings.language
        val sampleBubble = when (state) {
            TomatoState.CELEBRATE_CLAP -> TomatoReactionPool.pick(ReactionCategory.TASK_DONE, lang)
            TomatoState.EPIC_VICTORY -> TomatoReactionPool.pick(ReactionCategory.POMODORO_DONE, lang)
            TomatoState.FURIOUS_SHAKE -> TomatoReactionPool.pick(ReactionCategory.TIMER_ABORTED, lang)
            TomatoState.HYPED_FIRE -> TomatoReactionPool.pick(ReactionCategory.STREAK_HYPE, lang)
            TomatoState.SQUASH_POKE -> TomatoReactionPool.pick(ReactionCategory.POKE_TAP, lang)
            TomatoState.SAD_MELT -> TomatoReactionPool.pick(ReactionCategory.MISSED_DEADLINE, lang)
            TomatoState.SLEEPY_DOZE -> TomatoReactionPool.pick(ReactionCategory.SLEEPY_NIGHT, lang)
            TomatoState.PEEK_EDGE -> TomatoReactionPool.pick(ReactionCategory.PEEK_CURIOUS, lang)
            TomatoState.DEEP_FOCUS -> TomatoReactionPool.pick(ReactionCategory.FOCUS_START, lang)
            else -> null
        }
        tomatoController.trigger(state, speechText = sampleBubble, force = true)
    }

    fun triggerMascotHybridReactionTest() {
        val lang = _uiState.value.data.settings.language
        val category = ReactionCategory.entries.random()
        val state = when (category) {
            ReactionCategory.TASK_DONE -> TomatoState.CELEBRATE_CLAP
            ReactionCategory.POMODORO_DONE -> TomatoState.EPIC_VICTORY
            ReactionCategory.TIMER_ABORTED -> TomatoState.FURIOUS_SHAKE
            ReactionCategory.STREAK_HYPE -> TomatoState.HYPED_FIRE
            ReactionCategory.POKE_TAP -> TomatoState.SQUASH_POKE
            ReactionCategory.MISSED_DEADLINE -> TomatoState.SAD_MELT
            ReactionCategory.SLEEPY_NIGHT -> TomatoState.SLEEPY_DOZE
            ReactionCategory.PEEK_CURIOUS -> TomatoState.PEEK_EDGE
            ReactionCategory.FOCUS_START -> TomatoState.DEEP_FOCUS
        }
        tomatoController.trigger(
            state,
            speechText = TomatoReactionPool.pick(category, lang),
            force = true
        )
    }

    fun forceResetLivingTomato() {
        tomatoController.forceResetToIdle()
    }

    // --- Tomato AI Autonomous Chat & Tool Execution ---

    fun setShowTomatoAi(show: Boolean) {
        if (show) {
            selectMainTab(MainNavTab.TOMATO_AI)
        } else {
            if (_uiState.value.activeTab == MainNavTab.TOMATO_AI) {
                selectMainTab(MainNavTab.TASKS)
            } else {
                _uiState.update { it.copy(showTomatoAi = false) }
            }
        }
    }

    fun saveTomatoAiApiKey(apiKey: String) {
        val clean = apiKey.trim()
        TomatoAiService.saveApiKey(appContext, clean)
        val now = System.currentTimeMillis()
        _uiState.update { it.copy(tomatoAiApiKey = clean) }
        commitData { data ->
            data.copy(
                settings = data.settings.copy(
                    geminiApiKey = clean,
                    settingsUpdatedAt = now
                )
            )
        }
        if (clean.isNotBlank()) {
            refreshAvailableGeminiModels()
        }
    }

    fun refreshAvailableGeminiModels() {
        val key = _uiState.value.tomatoAiApiKey.ifBlank { TomatoAiService.getSavedApiKey(appContext) }
        if (key.isBlank() || _uiState.value.tomatoAiIsRefreshingModels) return
        _uiState.update { it.copy(tomatoAiIsRefreshingModels = true) }
        viewModelScope.launch {
            val result = TomatoAiService.fetchAndCacheAvailableModels(appContext, key)
            val models = result.getOrElse { TomatoAiService.getCachedDiscoveredModels(appContext) }
            _uiState.update {
                it.copy(
                    tomatoAiAvailableModels = models,
                    tomatoAiIsRefreshingModels = false
                )
            }
        }
    }

    fun selectTomatoAiModelId(modelId: String) {
        val clean = modelId.trim().removePrefix("models/").ifBlank { TomatoAiService.ADAPTIVE_MODEL_ID }
        TomatoAiService.saveSelectedModelId(appContext, clean)
        val now = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                tomatoAiSelectedModelId = clean,
                tomatoAiSelectedModel = TomatoGeminiModel.fromModelId(clean)
            )
        }
        commitData { data ->
            data.copy(
                settings = data.settings.copy(
                    geminiModelId = clean,
                    settingsUpdatedAt = now
                )
            )
        }
    }

    fun selectTomatoAiModel(model: TomatoGeminiModel) {
        selectTomatoAiModelId(model.modelId)
    }

    fun clearAllSavedAiRules() {
        TomatoAiMemoryStore.clearRules(appContext)
        _uiState.update { it.copy(tomatoAiSavedRules = emptyList()) }
    }

    fun stopTomatoAiGeneration() {
        tomatoAiJob?.cancel()
        tomatoAiJob = null
        _uiState.update { state ->
            state.copy(
                tomatoAiIsLoading = false,
                tomatoAiLiveStatus = null,
                tomatoAiMessages = state.tomatoAiMessages.map { m ->
                    if (m.isStreaming) {
                        m.copy(
                            isStreaming = false,
                            text = m.text.ifBlank { "تم إيقاف التوليد." }
                        )
                    } else m
                }
            )
        }
    }

    fun regenerateAiMessage(messageId: String) {
        if (_uiState.value.tomatoAiIsLoading) return
        val msgs = _uiState.value.tomatoAiMessages
        val aiIndex = msgs.indexOfFirst { it.id == messageId }
        if (aiIndex <= 0) return
        val prevUserMsg = msgs.subList(0, aiIndex).lastOrNull { it.isUser } ?: return
        val userIdx = msgs.lastIndexOf(prevUserMsg)
        val trimmedHistory = msgs.subList(0, userIdx)
        _uiState.update { it.copy(tomatoAiMessages = trimmedHistory) }
        sendTomatoAiMultimodalMessage(userText = prevUserMsg.text)
    }

    fun clearTomatoAiChat() {
        aiUndoSnapshots.clear()
        _uiState.update { it.copy(tomatoAiMessages = emptyList()) }
    }

    fun sendTomatoAiMessage(userText: String) {
        sendTomatoAiMultimodalMessage(userText = userText, inlineDataBase64 = null, inlineMimeType = null)
    }

    fun sendTomatoAiMultimodalMessage(
        userText: String,
        inlineDataBase64: String? = null,
        inlineMimeType: String? = null
    ) {
        val cleanText = userText.trim()
        if ((cleanText.isEmpty() && inlineDataBase64.isNullOrBlank()) || _uiState.value.tomatoAiIsLoading) return

        val apiKey = _uiState.value.tomatoAiApiKey.ifBlank {
            TomatoAiService.getSavedApiKey(appContext)
        }
        val selectedModelId = _uiState.value.tomatoAiSelectedModelId
        val availableModels = _uiState.value.tomatoAiAvailableModels
        val historyBefore = _uiState.value.tomatoAiMessages
        val snapshotBefore = _uiState.value.data
        val userMsg = TomatoChatMessage(
            isUser = true,
            text = cleanText.ifBlank {
                if (inlineMimeType?.startsWith("audio") == true) "🎤 رسالة صوتية" else "🖼️ جدول / صورة مرفقة"
            }
        )
        val streamingId = java.util.UUID.randomUUID().toString()
        val streamingPlaceholder = TomatoChatMessage(
            id = streamingId,
            isUser = false,
            text = "",
            isStreaming = true
        )

        _uiState.update {
            it.copy(
                tomatoAiMessages = it.tomatoAiMessages + userMsg + streamingPlaceholder,
                tomatoAiIsLoading = true,
                tomatoAiLiveStatus = "جاري التحليل..."
            )
        }
        tomatoController.trigger(TomatoState.THINKING_AI)

        tomatoAiJob?.cancel()
        tomatoAiJob = viewModelScope.launch {
            try {
                val result = TomatoAiService.sendMultimodalMessageWithTools(
                    apiKey = apiKey,
                    selectedModelId = selectedModelId,
                    conversationHistory = historyBefore,
                    userMessage = cleanText,
                    inlineDataBase64 = inlineDataBase64,
                    inlineMimeType = inlineMimeType,
                    executor = this@FocusTodoViewModel,
                    availableModels = availableModels,
                    onStatusUpdate = { statusText ->
                        _uiState.update { it.copy(tomatoAiLiveStatus = statusText) }
                    },
                    onStreamingText = { partialText ->
                        _uiState.update { state ->
                            state.copy(
                                tomatoAiMessages = state.tomatoAiMessages.map { m ->
                                    if (m.id == streamingId) m.copy(text = partialText, isStreaming = true) else m
                                }
                            )
                        }
                    }
                )
                result.fold(
                    onSuccess = { replyMsg ->
                        val finalMsg = replyMsg.copy(id = streamingId, isStreaming = false)
                        if (finalMsg.canUndo) {
                            aiUndoSnapshots[finalMsg.id] = snapshotBefore
                        }
                        val refreshedRules = TomatoAiMemoryStore.getRules(appContext)
                        _uiState.update { state ->
                            state.copy(
                                tomatoAiMessages = state.tomatoAiMessages.map { m ->
                                    if (m.id == streamingId) finalMsg else m
                                },
                                tomatoAiIsLoading = false,
                                tomatoAiLiveStatus = null,
                                tomatoAiSavedRules = refreshedRules
                            )
                        }
                        if (_uiState.value.mascotState.state == TomatoState.THINKING_AI) {
                            val nextState = if (finalMsg.executedActions.isNotEmpty()) {
                                TomatoState.CELEBRATE_CLAP
                            } else {
                                TomatoState.IDLE_BREATHE
                            }
                            tomatoController.trigger(nextState, force = true)
                        }
                    },
                    onFailure = { err ->
                        val errMsg = TomatoChatMessage(
                            id = streamingId,
                            isUser = false,
                            text = err.message ?: "حدث خطأ أثناء الاتصال بخادم Gemini.",
                            isError = true,
                            isStreaming = false
                        )
                        _uiState.update { state ->
                            state.copy(
                                tomatoAiMessages = state.tomatoAiMessages.map { m ->
                                    if (m.id == streamingId) errMsg else m
                                },
                                tomatoAiIsLoading = false,
                                tomatoAiLiveStatus = null
                            )
                        }
                        tomatoController.trigger(TomatoState.SAD_MELT, force = true)
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = TomatoChatMessage(
                    id = streamingId,
                    isUser = false,
                    text = e.message ?: "حدث خطأ غير متوقع.",
                    isError = true,
                    isStreaming = false
                )
                _uiState.update { state ->
                    state.copy(
                        tomatoAiMessages = state.tomatoAiMessages.map { m ->
                            if (m.id == streamingId) errMsg else m
                        },
                        tomatoAiIsLoading = false,
                        tomatoAiLiveStatus = null
                    )
                }
                tomatoController.trigger(TomatoState.SAD_MELT, force = true)
            }
        }
    }

    fun undoAiMessageAction(messageId: String) {
        val snapshot = aiUndoSnapshots.remove(messageId) ?: return
        commitData { snapshot }
        _uiState.update { state ->
            state.copy(
                tomatoAiMessages = state.tomatoAiMessages.map { m ->
                    if (m.id == messageId) m.copy(canUndo = false, undoDone = true) else m
                }
            )
        }
        tomatoController.trigger(TomatoState.IDLE_BREATHE, speechText = "تم التراجع عن التعديلات بنجاح!")
    }

    fun confirmTomatoPreview(messageId: String) {
        val msg = _uiState.value.tomatoAiMessages.find { it.id == messageId } ?: return
        val preview = msg.pendingPreview ?: return
        if (preview.status != TomatoPendingActionStatus.PENDING) return

        val snapshotBefore = _uiState.value.data
        val summaries = TomatoAiService.executePreviewCalls(preview.calls, this)
        aiUndoSnapshots[messageId] = snapshotBefore

        _uiState.update { state ->
            state.copy(
                tomatoAiMessages = state.tomatoAiMessages.map { m ->
                    if (m.id == messageId) {
                        m.copy(
                            executedActions = m.executedActions + summaries,
                            canUndo = true,
                            pendingPreview = preview.copy(status = TomatoPendingActionStatus.CONFIRMED)
                        )
                    } else m
                }
            )
        }
        tomatoController.trigger(TomatoState.CELEBRATE_CLAP)
    }

    fun cancelTomatoPreview(messageId: String) {
        val msg = _uiState.value.tomatoAiMessages.find { it.id == messageId } ?: return
        val preview = msg.pendingPreview ?: return
        if (preview.status != TomatoPendingActionStatus.PENDING) return
        _uiState.update { state ->
            state.copy(
                tomatoAiMessages = state.tomatoAiMessages.map { m ->
                    if (m.id == messageId) {
                        m.copy(pendingPreview = preview.copy(status = TomatoPendingActionStatus.CANCELLED))
                    } else m
                }
            )
        }
    }

    override fun getCurrentStateSnapshot(): Pair<AppBackupState, TimerUiState> {
        val s = _uiState.value
        return s.data to s.timer
    }

    private fun resolveOrCreateProjectId(projectQuery: String?): Pair<String?, String?> {
        val q = projectQuery?.trim().orEmpty()
        if (q.isEmpty() || q.equals("null", ignoreCase = true) || q.equals("inbox", ignoreCase = true)) {
            return null to null
        }

        val currentData = _uiState.value.data
        // 1. Exact ID or Name match
        currentData.projects.find {
            it.id.equals(q, ignoreCase = true) || it.name.equals(q, ignoreCase = true)
        }?.let { return it.id to it.name }

        // 2. Substring / stripped-emoji match on Project Name
        val strippedQ = q.replace(Regex("[^\\p{L}\\p{N}\\s]"), "").trim()
        if (strippedQ.isNotEmpty()) {
            currentData.projects.find { proj ->
                val strippedProj = proj.name.replace(Regex("[^\\p{L}\\p{N}\\s]"), "").trim()
                strippedProj.equals(strippedQ, ignoreCase = true) ||
                    strippedProj.contains(strippedQ, ignoreCase = true) ||
                    strippedQ.contains(strippedProj, ignoreCase = true)
            }?.let { return it.id to it.name }
        }

        // 3. Match on Folder Name or Folder ID -> pick first project in that folder
        val matchedFolder = currentData.folders.find { folder ->
            val strippedFolder = folder.name.replace(Regex("[^\\p{L}\\p{N}\\s]"), "").trim()
            folder.id.equals(q, ignoreCase = true) ||
                folder.name.equals(q, ignoreCase = true) ||
                (strippedQ.isNotEmpty() && (
                    strippedFolder.contains(strippedQ, ignoreCase = true) ||
                        strippedQ.contains(strippedFolder, ignoreCase = true)
                    ))
        }
        if (matchedFolder != null) {
            val childProj = currentData.projects.firstOrNull { it.folderId == matchedFolder.id }
            if (childProj != null) {
                return childProj.id to childProj.name
            }
        }

        // 4. Create new project if not found
        val now = System.currentTimeMillis()
        val newProj = ProjectItem(
            name = q,
            colorHex = "#E05246",
            folderId = matchedFolder?.id,
            sortOrder = currentData.projects.size,
            createdAt = now,
            updatedAt = now
        )
        commitData { data ->
            data.copy(projects = data.projects + newProj)
        }
        return newProj.id to newProj.name
    }

    private fun resolveOrCreateTagIds(tagQuery: String?): List<String> {
        val q = tagQuery?.trim()?.removePrefix("#").orEmpty()
        if (q.isEmpty() || q.equals("null", ignoreCase = true) || q.equals("none", ignoreCase = true)) {
            return emptyList()
        }
        val currentData = _uiState.value.data
        val existing = currentData.tags.find {
            it.id.equals(q, ignoreCase = true) ||
                it.name.equals(q, ignoreCase = true) ||
                it.name.contains(q, ignoreCase = true)
        }
        if (existing != null) {
            return listOf(existing.id)
        }
        val newTag = TagItem(name = q, colorHex = "#3B7BF6")
        commitData { data ->
            data.copy(tags = data.tags + newTag)
        }
        return listOf(newTag.id)
    }

    private fun findTaskByIdOrTitle(taskId: String?, targetTitle: String?): TaskItem? {
        val tasks = _uiState.value.data.tasks
        if (!taskId.isNullOrBlank()) {
            tasks.find { it.id == taskId }?.let { return it }
        }
        if (!targetTitle.isNullOrBlank()) {
            val clean = targetTitle.trim()
            tasks.find { it.title.equals(clean, ignoreCase = true) }?.let { return it }
            tasks.find {
                it.title.contains(clean, ignoreCase = true) ||
                    clean.contains(it.title, ignoreCase = true)
            }?.let { return it }
        }
        return null
    }

    override fun executeAddTask(
        title: String,
        estimatedPomodoros: Int,
        reminderTime: String?,
        projectQuery: String?,
        tagQuery: String?,
        dueDateEpochDay: Long?,
        priority: TaskPriority,
        notes: String,
        repeatDays: List<String>
    ): TomatoToolExecutionResult {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            return TomatoToolExecutionResult(
                functionName = "addTask",
                resultJson = JSONObject().put("status", "error").put("message", "Task title is empty"),
                humanSummary = "⚠️ لم يتم تحديد عنوان المهمة"
            )
        }

        if (reminderTime != null) {
            requestNativePermissionsIfMissing()
        }

        val (resolvedProjId, resolvedProjName) = resolveOrCreateProjectId(projectQuery)
        val resolvedTagIds = resolveOrCreateTagIds(tagQuery)
        val safePoms = estimatedPomodoros.coerceIn(1, 20)

        val task = TaskItem(
            title = cleanTitle,
            projectId = resolvedProjId,
            tagIds = resolvedTagIds,
            priority = priority,
            estimatedPomodoros = safePoms,
            dueDateEpochDay = dueDateEpochDay ?: DateUtils.todayEpochDay(),
            isSomeday = false,
            isEvent = false,
            reminderTime = reminderTime,
            repeatDays = repeatDays,
            notes = notes
        )

        commitData { data ->
            data.copy(tasks = listOf(task) + data.tasks)
        }
        FocusNotificationManager.scheduleTaskReminder(appContext, task, _uiState.value.data.settings)

        val alarmPart = if (reminderTime != null) " • ⏰ $reminderTime" else ""
        val projPart = if (resolvedProjName != null) " • 📁 $resolvedProjName" else ""
        val summary = "✅ تمت إضافة مهمة: \"$cleanTitle\" (🍅 $safePoms$alarmPart$projPart)"

        return TomatoToolExecutionResult(
            functionName = "addTask",
            resultJson = JSONObject().apply {
                put("status", "success")
                put("taskId", task.id)
                put("title", task.title)
                put("estimatedPomodoros", safePoms)
                put("reminderTime", reminderTime ?: "NONE")
                put("project", resolvedProjName ?: "Inbox")
            },
            humanSummary = summary
        )
    }

    override fun executeUpdateTask(
        taskId: String?,
        targetTitle: String?,
        newTitle: String?,
        estimatedPomodoros: Int?,
        reminderTime: String?,
        projectQuery: String?,
        tagQuery: String?,
        dueDateEpochDay: Long?,
        priority: TaskPriority?,
        notes: String?,
        repeatDays: List<String>?
    ): TomatoToolExecutionResult {
        val target = findTaskByIdOrTitle(taskId, targetTitle)
            ?: return TomatoToolExecutionResult(
                functionName = "updateTask",
                resultJson = JSONObject().put("status", "error").put("message", "Task not found"),
                humanSummary = "⚠️ لم يتم العثور على المهمة المطلوبة للتعديل"
            )

        val (resolvedProjId, resolvedProjName) = if (projectQuery != null) {
            resolveOrCreateProjectId(projectQuery)
        } else {
            target.projectId to null
        }
        val resolvedTags = if (tagQuery != null) {
            resolveOrCreateTagIds(tagQuery)
        } else {
            target.tagIds
        }

        val updatedReminder = when (reminderTime) {
            null -> target.reminderTime
            "NONE" -> null
            else -> reminderTime
        }

        updateTask(target.id) { existing ->
            existing.copy(
                title = newTitle?.takeIf { it.isNotBlank() } ?: existing.title,
                estimatedPomodoros = estimatedPomodoros?.coerceIn(1, 20) ?: existing.estimatedPomodoros,
                reminderTime = updatedReminder,
                projectId = resolvedProjId,
                tagIds = resolvedTags,
                dueDateEpochDay = dueDateEpochDay ?: existing.dueDateEpochDay,
                priority = priority ?: existing.priority,
                notes = notes ?: existing.notes,
                repeatDays = repeatDays ?: existing.repeatDays
            )
        }

        val finalTitle = newTitle?.takeIf { it.isNotBlank() } ?: target.title
        val alarmNote = if (updatedReminder != null) " • ⏰ $updatedReminder" else ""
        val projNote = if (resolvedProjName != null) " • 📁 $resolvedProjName" else ""

        return TomatoToolExecutionResult(
            functionName = "updateTask",
            resultJson = JSONObject().apply {
                put("status", "success")
                put("taskId", target.id)
                put("title", finalTitle)
                put("reminderTime", updatedReminder ?: "NONE")
            },
            humanSummary = "✏️ تم تحديث المهمة: \"$finalTitle\"$alarmNote$projNote"
        )
    }

    override fun executeCompleteTask(
        taskId: String?,
        targetTitle: String?,
        completed: Boolean
    ): TomatoToolExecutionResult {
        val target = findTaskByIdOrTitle(taskId, targetTitle)
            ?: return TomatoToolExecutionResult(
                functionName = "completeTask",
                resultJson = JSONObject().put("status", "error").put("message", "Task not found"),
                humanSummary = "⚠️ لم يتم العثور على المهمة"
            )

        if (target.isCompleted != completed) {
            toggleTaskCompleted(target.id)
        }

        return TomatoToolExecutionResult(
            functionName = "completeTask",
            resultJson = JSONObject().apply {
                put("status", "success")
                put("taskId", target.id)
                put("title", target.title)
                put("completed", completed)
            },
            humanSummary = if (completed) {
                "☑️ تم إنجاز المهمة: \"${target.title}\""
            } else {
                "🔄 تمت إعادة فتح المهمة: \"${target.title}\""
            }
        )
    }

    override fun executeDeleteTask(
        taskId: String?,
        targetTitle: String?
    ): TomatoToolExecutionResult {
        val target = findTaskByIdOrTitle(taskId, targetTitle)
            ?: return TomatoToolExecutionResult(
                functionName = "deleteTask",
                resultJson = JSONObject().put("status", "error").put("message", "Task not found"),
                humanSummary = "⚠️ لم يتم العثور على المهمة لحذفها"
            )

        deleteTask(target.id)

        return TomatoToolExecutionResult(
            functionName = "deleteTask",
            resultJson = JSONObject().apply {
                put("status", "success")
                put("deletedTaskId", target.id)
                put("deletedTitle", target.title)
            },
            humanSummary = "🗑️ تم حذف المهمة: \"${target.title}\""
        )
    }

    override fun executeCreateProject(
        name: String,
        colorHex: String?,
        folderName: String?
    ): TomatoToolExecutionResult {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            return TomatoToolExecutionResult(
                functionName = "createProject",
                resultJson = JSONObject().put("status", "error").put("message", "Project name is empty"),
                humanSummary = "⚠️ اسم المشروع فارغ"
            )
        }

        val currentData = _uiState.value.data
        var targetFolderId: String? = null
        if (!folderName.isNullOrBlank()) {
            val existingFolder = currentData.folders.find {
                it.name.equals(folderName.trim(), ignoreCase = true) ||
                    it.name.contains(folderName.trim(), ignoreCase = true)
            }
            if (existingFolder != null) {
                targetFolderId = existingFolder.id
            } else {
                val newFolder = FolderItem(name = folderName.trim())
                targetFolderId = newFolder.id
                commitData { data ->
                    data.copy(folders = data.folders + newFolder)
                }
            }
        }

        val safeColor = if (!colorHex.isNullOrBlank() && colorHex.startsWith("#")) colorHex else "#E05246"
        saveProject(null, cleanName, safeColor, targetFolderId)

        return TomatoToolExecutionResult(
            functionName = "createProject",
            resultJson = JSONObject().apply {
                put("status", "success")
                put("projectName", cleanName)
                put("folderName", folderName ?: "Root")
            },
            humanSummary = "📁 تم إنشاء المشروع: \"$cleanName\""
        )
    }

    override fun executeBreakDownTask(
        taskId: String?,
        targetTitle: String?,
        subtasks: List<String>
    ): TomatoToolExecutionResult {
        val cleanSubs = subtasks.map { it.trim() }.filter { it.isNotEmpty() }.take(6)
        if (cleanSubs.isEmpty()) {
            return TomatoToolExecutionResult(
                functionName = "break_down_task",
                resultJson = JSONObject().put("status", "error").put("message", "No subtasks provided"),
                humanSummary = "⚠️ لم يتم تقديم خطوات فرعية"
            )
        }

        var target = findTaskByIdOrTitle(taskId, targetTitle)
        if (target == null) {
            val newTitle = targetTitle?.trim()?.takeIf { it.isNotEmpty() } ?: "مهمة مقسمة"
            val created = TaskItem(
                title = newTitle,
                estimatedPomodoros = cleanSubs.size.coerceIn(1, 8),
                dueDateEpochDay = DateUtils.todayEpochDay()
            )
            commitData { data -> data.copy(tasks = listOf(created) + data.tasks) }
            target = created
        }

        val now = System.currentTimeMillis()
        val newSubtasks = cleanSubs.mapIndexed { idx, subTitle ->
            SubtaskItem(
                title = subTitle,
                parentTaskId = target.id,
                sortOrder = target.subtasks.size + idx,
                createdAt = now,
                updatedAt = now
            )
        }
        updateTask(target.id) { t ->
            t.copy(
                subtasks = t.subtasks + newSubtasks,
                estimatedPomodoros = max(t.estimatedPomodoros, cleanSubs.size)
            )
        }

        return TomatoToolExecutionResult(
            functionName = "break_down_task",
            resultJson = JSONObject().apply {
                put("status", "success")
                put("taskId", target.id)
                put("title", target.title)
                put("addedSubtasksCount", newSubtasks.size)
            },
            humanSummary = "🧩 تم تقسيم \"${target.title}\" إلى ${newSubtasks.size} خطوات عملية"
        )
    }

    override fun executeStartPomodoro(
        durationMinutes: Int?,
        taskTitle: String?,
        taskId: String?
    ): TomatoToolExecutionResult {
        val matchedTask = when {
            !taskId.isNullOrBlank() -> findTaskByIdOrTitle(taskId, taskTitle)
            !taskTitle.isNullOrBlank() -> findTaskByIdOrTitle(null, taskTitle)
            else -> null
        }

        if (durationMinutes != null && durationMinutes in 1..120) {
            updateSettings { it.copy(pomodoroMinutes = durationMinutes) }
        }

        startFocusForTask(matchedTask?.id, openFullScreen = true)
        setShowTomatoAi(false)

        val label = matchedTask?.title ?: taskTitle ?: "Focus Session"
        val mins = durationMinutes ?: _uiState.value.data.settings.pomodoroMinutes
        return TomatoToolExecutionResult(
            functionName = "start_pomodoro",
            resultJson = JSONObject().apply {
                put("status", "success")
                put("durationMinutes", mins)
                put("taskTitle", label)
            },
            humanSummary = "🍅 تم تشغيل مؤقت البومودورو ($mins دقيقة) لـ \"$label\""
        )
    }

    override fun executeToggleStrictMode(enabled: Boolean): TomatoToolExecutionResult {
        setStrictBlockerEnabled(enabled)
        return TomatoToolExecutionResult(
            functionName = "toggle_strict_mode",
            resultJson = JSONObject().put("status", "success").put("enabled", enabled),
            humanSummary = if (enabled) "🛡️ تم تفعيل الوضع الصارم وحظر المشتتات" else "🔓 تم إيقاف الوضع الصارم"
        )
    }

    override fun executeSaveUserRule(rule: String): TomatoToolExecutionResult {
        TomatoAiMemoryStore.addRule(appContext, rule)
        return TomatoToolExecutionResult(
            functionName = "save_user_rule",
            resultJson = JSONObject().put("status", "success").put("rule", rule),
            humanSummary = "🧠 تم حفظ القاعدة في ذاكرة Tomato AI: $rule"
        )
    }

    override fun getSavedUserRules(): List<String> {
        return TomatoAiMemoryStore.getRules(appContext)
    }

    override fun executeCarryOverUnfinished(): TomatoToolExecutionResult {
        val today = DateUtils.epochDayFromMillis(System.currentTimeMillis())
        val tomorrow = today + 1L
        val unfinishedToday = _uiState.value.data.tasks.filter {
            !it.isCompleted && it.dueDateEpochDay == today && it.estimatedPomodoros > it.completedPomodoros
        }
        if (unfinishedToday.isEmpty()) {
            return TomatoToolExecutionResult(
                functionName = "carry_over_unfinished",
                resultJson = JSONObject().put("status", "success").put("carriedCount", 0),
                humanSummary = "✅ لا توجد بومودوروات متبقية لترحيلها للغد"
            )
        }
        val tomorrowBusyHours = _uiState.value.data.tasks
            .filter { !it.isCompleted && it.dueDateEpochDay == tomorrow }
            .mapNotNull { it.reminderTime?.substringBefore(":")?.toIntOrNull() }
            .toMutableSet()
        var carried = 0
        val now = System.currentTimeMillis()
        val newTasks = mutableListOf<TaskItem>()
        unfinishedToday.forEach { t ->
            val remPoms = (t.estimatedPomodoros - t.completedPomodoros).coerceAtLeast(1)
            val freeHour = (9..20).firstOrNull { it !in tomorrowBusyHours } ?: 10
            tomorrowBusyHours.add(freeHour)
            val freeSlot = String.format(java.util.Locale.ENGLISH, "%02d:00", freeHour)
            newTasks.add(
                TaskItem(
                    title = "${t.title} (تكملة)",
                    projectId = t.projectId,
                    tagIds = t.tagIds,
                    priority = t.priority,
                    estimatedPomodoros = remPoms,
                    dueDateEpochDay = tomorrow,
                    reminderTime = freeSlot,
                    notes = t.notes,
                    createdAtEpochMillis = now,
                    updatedAtEpochMillis = now
                )
            )
            carried++
        }
        commitData { data ->
            data.copy(tasks = newTasks + data.tasks)
        }
        return TomatoToolExecutionResult(
            functionName = "carry_over_unfinished",
            resultJson = JSONObject().put("status", "success").put("carriedCount", carried),
            humanSummary = "🔁 تم ترحيل البومودوروات المتبقية لـ $carried مهام إلى أقرب وقت متاح غداً"
        )
    }

    override fun executeRescheduleMissedTasks(): TomatoToolExecutionResult {
        val today = DateUtils.todayEpochDay()
        val overdue = _uiState.value.data.tasks.filter {
            !it.isCompleted && it.dueDateEpochDay != null && it.dueDateEpochDay < today
        }
        if (overdue.isEmpty()) {
            return TomatoToolExecutionResult(
                functionName = "reschedule_missed_tasks",
                resultJson = JSONObject().put("status", "success").put("rescheduledCount", 0),
                humanSummary = "✅ لا توجد مهام متأخرة لإعادة جدولتها"
            )
        }

        val now = System.currentTimeMillis()
        val overdueIds = overdue.map { it.id }.toSet()
        // Spread first 3 into Today, remaining into Tomorrow to prevent overwhelm
        val idToNewDay = overdue.mapIndexed { idx, task ->
            task.id to (if (idx < 3) today else today + 1)
        }.toMap()

        commitData { data ->
            data.copy(
                tasks = data.tasks.map { task ->
                    if (task.id in overdueIds) {
                        task.copy(
                            dueDateEpochDay = idToNewDay[task.id] ?: today,
                            updatedAtEpochMillis = now
                        )
                    } else task
                }
            )
        }

        return TomatoToolExecutionResult(
            functionName = "reschedule_missed_tasks",
            resultJson = JSONObject().apply {
                put("status", "success")
                put("rescheduledCount", overdue.size)
            },
            humanSummary = "📅 تمت إعادة جدولة ${overdue.size} مهام متأخرة بواقعية بين اليوم وغداً"
        )
    }

    override fun executeTriggerMascotState(
        stateName: String,
        reactionText: String?
    ): TomatoToolExecutionResult {
        val resolved = TomatoState.fromNameOrNull(stateName) ?: TomatoState.IDLE_BREATHE
        tomatoController.trigger(resolved, speechText = reactionText, force = true)
        return TomatoToolExecutionResult(
            functionName = "trigger_mascot_state",
            resultJson = JSONObject().apply {
                put("status", "success")
                put("state", resolved.name)
            },
            humanSummary = "🍅 تفاعل طماطم: ${resolved.name}"
        )
    }

    override fun getEnergyPatternSummary(): JSONObject {
        return EnergyPatternTracker.getSummaryJson(appContext, _uiState.value.data)
    }

    override fun getUserProfile(): UserProfile {
        return _uiState.value.userProfile
    }

    // --- Optional Hybrid Cloud Sync & Google Authentication ---

    private fun initializeExistingCloudSessionIfSignedIn() {
        val existingUser = FirebaseAuthHelper.getCurrentUserProfile(appContext) ?: return
        _uiState.update { state ->
            state.copy(
                cloudSync = state.cloudSync.copy(
                    user = existingUser,
                    status = if (cloudSyncManager.isNetworkOnline()) {
                        CloudSyncStatus.SYNCING
                    } else {
                        CloudSyncStatus.OFFLINE_PENDING
                    },
                    statusMessage = null
                )
            )
        }
        cloudSyncManager.attachRemoteChangeListener(existingUser.uid) {
            triggerFullCloudSync(isManual = false)
        }
        triggerFullCloudSync(isManual = false)
    }

    fun startGoogleSignIn(
        activity: Activity,
        onFallbackIntentRequired: (Intent) -> Unit
    ) {
        if (_uiState.value.cloudSync.isAuthInProgress) return
        _uiState.update {
            it.copy(
                cloudSync = it.cloudSync.copy(
                    isAuthInProgress = true,
                    statusMessage = null,
                    isErrorMessage = false
                )
            )
        }
        viewModelScope.launch {
            when (val outcome = FirebaseAuthHelper.signInWithCredentialManagerOrFallback(activity)) {
                is GoogleSignInOutcome.Success -> onCloudUserAuthenticated(outcome.profile)
                is GoogleSignInOutcome.FallbackIntentRequired -> {
                    onFallbackIntentRequired(outcome.signInIntent)
                }
                is GoogleSignInOutcome.Cancelled -> {
                    _uiState.update {
                        it.copy(cloudSync = it.cloudSync.copy(isAuthInProgress = false, isErrorMessage = false))
                    }
                }
                is GoogleSignInOutcome.Failure -> {
                    val isAr = _uiState.value.data.settings.language == AppLanguage.AR
                    _uiState.update {
                        it.copy(
                            cloudSync = it.cloudSync.copy(
                                isAuthInProgress = false,
                                status = if (it.cloudSync.user != null) CloudSyncStatus.ERROR else CloudSyncStatus.SIGNED_OUT,
                                statusMessage = if (isAr) outcome.messageAr else outcome.messageEn,
                                isErrorMessage = true
                            )
                        )
                    }
                }
            }
        }
    }

    fun handleLegacyGoogleSignInResult(data: Intent?) {
        viewModelScope.launch {
            when (val outcome = FirebaseAuthHelper.handleLegacyGoogleSignInResult(appContext, data)) {
                is GoogleSignInOutcome.Success -> onCloudUserAuthenticated(outcome.profile)
                is GoogleSignInOutcome.Cancelled -> {
                    _uiState.update {
                        it.copy(cloudSync = it.cloudSync.copy(isAuthInProgress = false, isErrorMessage = false))
                    }
                }
                is GoogleSignInOutcome.FallbackIntentRequired -> {
                    _uiState.update {
                        it.copy(cloudSync = it.cloudSync.copy(isAuthInProgress = false, isErrorMessage = false))
                    }
                }
                is GoogleSignInOutcome.Failure -> {
                    val isAr = _uiState.value.data.settings.language == AppLanguage.AR
                    _uiState.update {
                        it.copy(
                            cloudSync = it.cloudSync.copy(
                                isAuthInProgress = false,
                                status = if (it.cloudSync.user != null) CloudSyncStatus.ERROR else CloudSyncStatus.SIGNED_OUT,
                                statusMessage = if (isAr) outcome.messageAr else outcome.messageEn,
                                isErrorMessage = true
                            )
                        )
                    }
                }
            }
        }
    }

    private fun onCloudUserAuthenticated(profile: CloudUserProfile) {
        _uiState.update {
            it.copy(
                cloudSync = CloudSyncUiState(
                    user = profile,
                    status = CloudSyncStatus.SYNCING,
                    lastSyncedAtMillis = it.cloudSync.lastSyncedAtMillis,
                    statusMessage = null,
                    isAuthInProgress = false,
                    isErrorMessage = false
                )
            )
        }
        cloudSyncManager.attachRemoteChangeListener(profile.uid) {
            triggerFullCloudSync(isManual = false)
        }
        triggerFullCloudSync(isManual = true)
    }

    fun triggerFullCloudSync(isManual: Boolean = true) {
        val profile = _uiState.value.cloudSync.user
            ?: FirebaseAuthHelper.getCurrentUserProfile(appContext)
            ?: return

        if (!cloudSyncManager.isNetworkOnline()) {
            val isAr = _uiState.value.data.settings.language == AppLanguage.AR
            _uiState.update {
                it.copy(
                    cloudSync = it.cloudSync.copy(
                        user = profile,
                        status = CloudSyncStatus.OFFLINE_PENDING,
                        statusMessage = if (isManual) {
                            if (isAr) "محفوظ محلياً — ستتم المزامنة السحابية تلقائياً عند توفر الإنترنت"
                            else "Saved locally — cloud sync will resume when online"
                        } else it.cloudSync.statusMessage
                    )
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                cloudSync = it.cloudSync.copy(
                    user = profile,
                    status = CloudSyncStatus.SYNCING,
                    statusMessage = if (isManual) null else it.cloudSync.statusMessage
                )
            )
        }

        viewModelScope.launch {
            val snapshotLocal = _uiState.value.data
            val localDeleted = repository.getLocalDeletedIds()
            val syncRes = cloudSyncManager.performFullBidirectionalSync(
                profile = profile,
                localState = snapshotLocal,
                localDeletedIds = localDeleted
            )

            syncRes.fold(
                onSuccess = { mergeResult ->
                    if (mergeResult.effectiveDeletedIds.isNotEmpty()) {
                        repository.recordDeletedIds(mergeResult.effectiveDeletedIds)
                    }
                    // If local was fresh-empty and cloud restored non-empty data, unpause auto-backup cleanly
                    if (!repository.isAppStateEffectivelyEmpty(mergeResult.mergedState)) {
                        repository.setAutoBackupPaused(false)
                    }

                    saveMutex.withLock {
                        val latestLive = _uiState.value.data
                        val reconciled = repository.mergeBackupStates(
                            current = latestLive,
                            imported = mergeResult.mergedState,
                            localDeletedIds = repository.getLocalDeletedIds()
                        )
                        val savedRes = repository.saveState(reconciled)
                        val persisted = savedRes.getOrDefault(reconciled)
                        val updatedBackupTs = repository.getLastAutoBackupTimeMillis()
                        val resolvedApiKey = persisted.settings.geminiApiKey.ifBlank {
                            TomatoAiService.getSavedApiKey(appContext)
                        }
                        val resolvedModel = TomatoGeminiModel.fromModelId(persisted.settings.geminiModelId)
                        val now = System.currentTimeMillis()
                        val isAr = persisted.settings.language == AppLanguage.AR

                        _uiState.update { state ->
                            val updatedTimer = if (!state.timer.hasStarted && state.timer.phase == TimerPhase.FOCUS &&
                                state.data.settings.pomodoroMinutes != persisted.settings.pomodoroMinutes
                            ) {
                                val secs = getFocusDurationSeconds(state.timer.activeTaskId, persisted.settings)
                                state.timer.copy(totalPhaseSeconds = secs, remainingSeconds = secs)
                            } else {
                                state.timer
                            }
                            state.copy(
                                data = persisted,
                                timer = updatedTimer,
                                tomatoAiApiKey = resolvedApiKey,
                                tomatoAiSelectedModel = resolvedModel,
                                lastAutoBackupTimeMillis = updatedBackupTs,
                                pendingAutoRestorePrompt = if (!repository.isAppStateEffectivelyEmpty(persisted)) {
                                    null
                                } else {
                                    state.pendingAutoRestorePrompt
                                },
                                cloudSync = state.cloudSync.copy(
                                    user = profile,
                                    status = CloudSyncStatus.SYNCED,
                                    lastSyncedAtMillis = now,
                                    statusMessage = if (isManual) {
                                        if (isAr) "تمت المزامنة والدمج الذكي مع السحابة بنجاح"
                                        else "Cloud smart merge & sync completed"
                                    } else null,
                                    isErrorMessage = false
                                )
                            )
                        }
                        StrictAppBlockerManager.setStrictBlockerEnabled(appContext, persisted.settings.strictBlockerEnabled)
                        StrictAppBlockerManager.setWhitelistedPackages(appContext, persisted.settings.whitelistedPackages.toSet())
                        syncStrictBlockerTimerState()
                        FocusNotificationManager.syncAllTaskReminders(appContext, persisted.tasks, persisted.settings)
                    }
                },
                onFailure = { err ->
                    val isAr = _uiState.value.data.settings.language == AppLanguage.AR
                    val online = cloudSyncManager.isNetworkOnline()
                    _uiState.update { state ->
                        state.copy(
                            cloudSync = state.cloudSync.copy(
                                user = profile,
                                status = if (online) CloudSyncStatus.ERROR else CloudSyncStatus.OFFLINE_PENDING,
                                statusMessage = if (!online) {
                                    if (isAr) "لا يوجد اتصال — بياناتك محفوظة محلياً وستتم المزامنة تلقائياً"
                                    else "Offline — saved locally and queued for sync"
                                } else {
                                    err.localizedMessage ?: if (isAr) "تعذّرت المزامنة السحابية مؤقتاً" else "Cloud sync failed temporarily"
                                },
                                isErrorMessage = online
                            )
                        )
                    }
                }
            )
        }
    }

    private fun scheduleBackgroundCloudPush() {
        val profile = _uiState.value.cloudSync.user ?: return
        cloudPushJob?.cancel()
        cloudPushJob = viewModelScope.launch {
            delay(650L)
            val activeProfile = _uiState.value.cloudSync.user ?: return@launch
            if (activeProfile.uid != profile.uid) return@launch

            val onlineBefore = cloudSyncManager.isNetworkOnline()
            if (onlineBefore) {
                _uiState.update {
                    it.copy(cloudSync = it.cloudSync.copy(status = CloudSyncStatus.SYNCING))
                }
            }

            val snapshot = _uiState.value.data
            val deleted = repository.getLocalDeletedIds()
            val pushRes = cloudSyncManager.pushStateSnapshotIncremental(
                profile = activeProfile,
                state = snapshot,
                localDeletedIds = deleted
            )

            pushRes.fold(
                onSuccess = {
                    val now = System.currentTimeMillis()
                    val stillOnline = cloudSyncManager.isNetworkOnline()
                    _uiState.update { state ->
                        state.copy(
                            cloudSync = state.cloudSync.copy(
                                status = if (stillOnline) CloudSyncStatus.SYNCED else CloudSyncStatus.OFFLINE_PENDING,
                                lastSyncedAtMillis = if (stillOnline) now else state.cloudSync.lastSyncedAtMillis,
                                statusMessage = null
                            )
                        )
                    }
                },
                onFailure = {
                    _uiState.update { state ->
                        state.copy(
                            cloudSync = state.cloudSync.copy(
                                status = if (cloudSyncManager.isNetworkOnline()) {
                                    CloudSyncStatus.ERROR
                                } else {
                                    CloudSyncStatus.OFFLINE_PENDING
                                }
                            )
                        )
                    }
                }
            )
        }
    }

    fun signOutFromCloud() {
        cloudPushJob?.cancel()
        cloudSyncManager.clearSessionCache()
        viewModelScope.launch {
            FirebaseAuthHelper.signOut(appContext)
            _uiState.update {
                it.copy(cloudSync = CloudSyncUiState(status = CloudSyncStatus.SIGNED_OUT))
            }
        }
    }

    // --- Onboarding, User Profile, Takeovers & Power-User Shortcuts ---

    fun completeOnboarding(profile: UserProfile) {
        val finalized = profile.copy(hasCompletedOnboarding = true)
        UserProfileManager.saveProfile(appContext, finalized)
        _uiState.update {
            it.copy(
                userProfile = finalized,
                hasCompletedOnboarding = true,
                onboardingAuthWelcomeMessage = null,
                onboardingIsReturningUser = null
            )
        }
        val uid = _uiState.value.cloudSync.user?.uid
        if (!uid.isNullOrBlank()) {
            viewModelScope.launch {
                UserProfileManager.saveProfileToFirestore(uid, finalized)
            }
        }
    }

    fun startOnboardingGoogleSignIn(
        activity: Activity,
        draftProfile: UserProfile,
        onFallbackIntent: (Intent) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(cloudSync = it.cloudSync.copy(isAuthInProgress = true)) }
            when (val outcome = FirebaseAuthHelper.signInWithCredentialManagerOrFallback(activity)) {
                is GoogleSignInOutcome.Success -> {
                    onOnboardingSignedIn(outcome.profile, draftProfile)
                }
                is GoogleSignInOutcome.FallbackIntentRequired -> {
                    _uiState.update { it.copy(cloudSync = it.cloudSync.copy(isAuthInProgress = false)) }
                    onFallbackIntent(outcome.signInIntent)
                }
                is GoogleSignInOutcome.Cancelled, is GoogleSignInOutcome.Failure -> {
                    _uiState.update { it.copy(cloudSync = it.cloudSync.copy(isAuthInProgress = false)) }
                }
            }
        }
    }

    fun handleOnboardingLegacyGoogleSignInResult(data: Intent?, draftProfile: UserProfile) {
        viewModelScope.launch {
            _uiState.update { it.copy(cloudSync = it.cloudSync.copy(isAuthInProgress = true)) }
            when (val outcome = FirebaseAuthHelper.handleLegacyGoogleSignInResult(appContext, data)) {
                is GoogleSignInOutcome.Success -> {
                    onOnboardingSignedIn(outcome.profile, draftProfile)
                }
                else -> {
                    _uiState.update { it.copy(cloudSync = it.cloudSync.copy(isAuthInProgress = false)) }
                }
            }
        }
    }

    private suspend fun onOnboardingSignedIn(
        cloudUser: CloudUserProfile,
        draftProfile: UserProfile
    ) {
        val (isReturning, restored) = UserProfileManager.checkAndRestoreProfileFromFirestore(
            uid = cloudUser.uid,
            fallbackDisplayName = cloudUser.displayName
        )
        val mergedProfile = if (isReturning && restored != null) {
            restored.copy(
                name = restored.name.ifBlank { draftProfile.name },
                avatarEmoji = restored.avatarEmoji.ifBlank { draftProfile.avatarEmoji },
                role = restored.role.ifBlank { draftProfile.role },
                field = restored.field.ifBlank { draftProfile.field },
                peakTime = restored.peakTime.ifBlank { draftProfile.peakTime },
                goal = restored.goal.ifBlank { draftProfile.goal },
                hasCompletedOnboarding = false
            )
        } else {
            draftProfile.copy(
                name = draftProfile.name.ifBlank { cloudUser.displayName.orEmpty() },
                hasCompletedOnboarding = false
            )
        }
        UserProfileManager.saveProfile(appContext, mergedProfile)
        if (!isReturning) {
            UserProfileManager.saveProfileToFirestore(cloudUser.uid, mergedProfile)
        }
        val lang = _uiState.value.data.settings.language
        val displayName = mergedProfile.name.ifBlank { cloudUser.displayName ?: "TOFO" }
        val welcomeMsg = if (isReturning) {
            when (lang) {
                AppLanguage.AR -> "مرحباً بك من جديد يا $displayName! لقد اشتقنا إليك، تمت استعادة بياناتك بنجاح. لنواصل الإنجاز!"
                AppLanguage.FR -> "Bon retour, $displayName ! Vos données ont été restaurées avec succès. Continuons !"
                AppLanguage.EN -> "Welcome back, $displayName! We missed you—your data has been restored. Let's keep achieving!"
            }
        } else {
            when (lang) {
                AppLanguage.AR -> "أهلاً بك يا $displayName! يسعدني التعرف عليك، من اليوم سنحقق أهدافك معاً!"
                AppLanguage.FR -> "Bienvenue, $displayName ! Ravi de vous rencontrer, atteignons vos objectifs ensemble !"
                AppLanguage.EN -> "Welcome, $displayName! Great to meet you—starting today, we'll crush your goals together!"
            }
        }
        _uiState.update {
            it.copy(
                userProfile = mergedProfile,
                onboardingAuthWelcomeMessage = welcomeMsg,
                onboardingIsReturningUser = isReturning,
                cloudSync = it.cloudSync.copy(
                    isAuthInProgress = false,
                    user = cloudUser,
                    status = CloudSyncStatus.SYNCED
                )
            )
        }
        if (isReturning) {
            triggerFullCloudSync(isManual = false)
        }
    }

    fun updateUserProfile(transform: (UserProfile) -> UserProfile) {
        val updated = transform(_uiState.value.userProfile)
        UserProfileManager.saveProfile(appContext, updated)
        _uiState.update { it.copy(userProfile = updated) }
        val uid = _uiState.value.cloudSync.user?.uid
        if (!uid.isNullOrBlank()) {
            viewModelScope.launch {
                UserProfileManager.saveProfileToFirestore(uid, updated)
            }
        }
    }

    fun setShowAvatarPicker(show: Boolean) {
        _uiState.update { it.copy(showAvatarPicker = show) }
    }

    fun dismissGreetingBannerToday() {
        UserProfileManager.dismissGreetingToday(appContext)
        _uiState.update { it.copy(isGreetingBannerDismissedToday = true) }
    }

    fun setFloatingMascotEnabled(enabled: Boolean) {
        appContext.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean("floating_mascot_enabled", enabled).apply()
        _uiState.update { it.copy(isFloatingMascotEnabled = enabled) }
    }

    fun dismissTomatoTakeover() {
        _uiState.update { it.copy(activeTomatoTakeover = null) }
    }

    fun takeoverStartBreak() {
        val settings = _uiState.value.data.settings
        val breakSecs = settings.shortBreakMinutes.coerceAtLeast(1) * 60
        val now = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                activeTomatoTakeover = null,
                activeTab = MainNavTab.TIMER,
                showFullScreenTimer = false,
                timer = it.timer.copy(
                    phase = TimerPhase.SHORT_BREAK,
                    countMode = TimerCountMode.COUNTDOWN,
                    totalPhaseSeconds = breakSecs,
                    remainingSeconds = breakSecs,
                    isRunning = true,
                    hasStarted = true,
                    timerEndTimeEpochMillis = now + breakSecs * 1000L
                )
            )
        }
        syncTimerTickFromUiState()
        startOrResumeTimer()
    }

    fun takeoverAddFiveMinutes() {
        val delta = 5 * 60
        val now = System.currentTimeMillis()
        val currentRem = _timerTick.value.remainingSeconds
        _uiState.update {
            val newRemaining = (currentRem + delta).coerceAtLeast(60)
            val newTotal = maxOf(it.timer.totalPhaseSeconds, newRemaining)
            it.copy(
                activeTomatoTakeover = null,
                activeTab = MainNavTab.TIMER,
                showFullScreenTimer = false,
                timer = it.timer.copy(
                    totalPhaseSeconds = newTotal,
                    remainingSeconds = newRemaining,
                    isRunning = true,
                    hasStarted = true,
                    timerEndTimeEpochMillis = now + newRemaining * 1000L
                )
            )
        }
        syncTimerTickFromUiState()
        startOrResumeTimer()
    }

    fun takeoverReturnToFocus() {
        val settings = _uiState.value.data.settings
        val focusSecs = getFocusDurationSeconds(_uiState.value.timer.activeTaskId, settings)
        val now = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                activeTomatoTakeover = null,
                activeTab = MainNavTab.TIMER,
                showFullScreenTimer = false,
                timer = it.timer.copy(
                    phase = TimerPhase.FOCUS,
                    countMode = TimerCountMode.COUNTDOWN,
                    totalPhaseSeconds = focusSecs,
                    remainingSeconds = focusSecs,
                    isRunning = true,
                    hasStarted = true,
                    timerEndTimeEpochMillis = now + focusSecs * 1000L
                )
            )
        }
        syncTimerTickFromUiState()
        startOrResumeTimer()
    }

    fun adjustTimerSeconds(deltaSeconds: Int) {
        val t = _uiState.value.timer
        if (t.countMode == TimerCountMode.STOPWATCH && t.phase == TimerPhase.FOCUS) return
        val baseRem = if (t.hasStarted) _timerTick.value.remainingSeconds else t.remainingSeconds
        val newRemaining = (baseRem + deltaSeconds).coerceIn(60, 180 * 60)
        val newTotal = maxOf(t.totalPhaseSeconds, newRemaining)
        val now = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                timer = it.timer.copy(
                    totalPhaseSeconds = newTotal,
                    remainingSeconds = newRemaining,
                    timerEndTimeEpochMillis = if (t.isRunning) now + newRemaining * 1000L else null
                )
            )
        }
        syncTimerTickFromUiState()
        saveCurrentTimerToStorage()
        syncRunningTimerNotificationsAndAlarms()
    }

    fun startQuickFocus25Min() {
        val focusSecs = 25 * 60
        val now = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                activeTab = MainNavTab.TIMER,
                showFullScreenTimer = false,
                timer = it.timer.copy(
                    activeTaskId = null,
                    phase = TimerPhase.FOCUS,
                    countMode = TimerCountMode.COUNTDOWN,
                    totalPhaseSeconds = focusSecs,
                    remainingSeconds = focusSecs,
                    isRunning = true,
                    hasStarted = true,
                    timerEndTimeEpochMillis = now + focusSecs * 1000L
                )
            )
        }
        syncTimerTickFromUiState()
        startOrResumeTimer()
    }

    fun deleteTaskWithUndo(taskId: String) {
        val target = _uiState.value.data.tasks.find { it.id == taskId } ?: return
        lastDeletedTask = target
        deleteTask(taskId)
        val lang = _uiState.value.data.settings.language
        val msg = when (lang) {
            AppLanguage.AR -> "تم حذف «${target.title}»"
            AppLanguage.FR -> "« ${target.title} » supprimée"
            AppLanguage.EN -> "Deleted \"${target.title}\""
        }
        _uiState.update {
            it.copy(
                undoSnackbarMessage = msg,
                undoSnackbarId = System.currentTimeMillis()
            )
        }
    }

    fun undoLastDeletedTask() {
        val taskToRestore = lastDeletedTask ?: return
        lastDeletedTask = null
        val current = _uiState.value.data.tasks
        if (current.none { it.id == taskToRestore.id }) {
            commitData { data ->
                data.copy(tasks = listOf(taskToRestore) + data.tasks)
            }
        }
        _uiState.update { it.copy(undoSnackbarMessage = null) }
    }

    fun clearUndoSnackbar() {
        _uiState.update { it.copy(undoSnackbarMessage = null) }
    }

    fun cycleTaskPriority(taskId: String) {
        updateTask(taskId) { task ->
            val next = when (task.priority) {
                TaskPriority.NONE -> TaskPriority.LOW
                TaskPriority.LOW -> TaskPriority.MEDIUM
                TaskPriority.MEDIUM -> TaskPriority.HIGH
                TaskPriority.HIGH -> TaskPriority.NONE
            }
            task.copy(priority = next, updatedAtEpochMillis = System.currentTimeMillis())
        }
    }

    fun postponeTaskToTomorrow(taskId: String) {
        val tomorrow = DateUtils.todayEpochDay() + 1L
        updateTask(taskId) { task ->
            task.copy(
                dueDateEpochDay = tomorrow,
                isSomeday = false,
                updatedAtEpochMillis = System.currentTimeMillis()
            )
        }
    }

    fun duplicateTask(taskId: String) {
        val orig = _uiState.value.data.tasks.find { it.id == taskId } ?: return
        val now = System.currentTimeMillis()
        val copy = orig.copy(
            id = java.util.UUID.randomUUID().toString(),
            isCompleted = false,
            completedPomodoros = 0,
            completedAtEpochMillis = null,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now
        )
        commitData { data ->
            data.copy(tasks = listOf(copy) + data.tasks)
        }
    }

    fun breakDownTaskWithAi(taskId: String) {
        val task = _uiState.value.data.tasks.find { it.id == taskId } ?: return
        val apiKey = _uiState.value.tomatoAiApiKey.trim()
        val lang = _uiState.value.data.settings.language
        if (apiKey.isNotEmpty()) {
            _uiState.update { it.copy(showTomatoAi = true) }
            val prompt = when (lang) {
                AppLanguage.AR -> "قسّم هذه المهمة إلى 3 إلى 5 مهام فرعية عملية وواضحة باستخدام أداة break_down_task: \"${task.title}\""
                AppLanguage.FR -> "Divisez cette tâche en 3 à 5 sous-tâches concrètes avec break_down_task : \"${task.title}\""
                AppLanguage.EN -> "Break down this task into 3 to 5 concrete subtasks using break_down_task: \"${task.title}\""
            }
            sendTomatoAiMessage(prompt)
        } else {
            val steps = when (lang) {
                AppLanguage.AR -> listOf(
                    "تحديد المتطلبات والهدف من: ${task.title}",
                    "البدء بالجزء الأساسي (جلسة بومودورو أولى)",
                    "المراجعة النهائية وإتمام المهمة"
                )
                AppLanguage.FR -> listOf(
                    "Définir l'objectif de : ${task.title}",
                    "Réaliser la partie principale (1er Pomodoro)",
                    "Relire et finaliser la tâche"
                )
                AppLanguage.EN -> listOf(
                    "Outline scope for: ${task.title}",
                    "Complete core work (first Pomodoro)",
                    "Review and finalize"
                )
            }
            executeBreakDownTask(taskId = task.id, targetTitle = task.title, subtasks = steps)
            tomatoController.trigger(
                TomatoState.CELEBRATE_CLAP,
                speechText = when (lang) {
                    AppLanguage.AR -> "تم تقسيم المهمة إلى 3 خطوات واضحة!"
                    AppLanguage.FR -> "Tâche divisée en 3 étapes claires !"
                    AppLanguage.EN -> "Task split into 3 clear steps!"
                }
            )
        }
    }

    fun markShortcutUsed(shortcut: PowerShortcut) {
        TomatoTipManager.markShortcutUsed(appContext, shortcut)
    }

    fun maybeShowTomatoCoachTip() {
        if (!_uiState.value.hasCompletedOnboarding) return
        val lang = _uiState.value.data.settings.language
        val tip = TomatoTipManager.pickNextTipIfAllowed(appContext, lang) ?: return
        tomatoController.trigger(TomatoState.PEEK_EDGE, speechText = tip)
    }

    fun handleLauncherShortcutAction(action: String?) {
        when (action) {
            "com.example.focustodo.SHORTCUT_ADD_TASK" -> {
                _uiState.update {
                    it.copy(
                        showHomeScreenOnCompact = false,
                        destination = NavDestination.SmartList(SmartListType.INBOX)
                    )
                }
            }
            "com.example.focustodo.SHORTCUT_START_FOCUS" -> {
                startQuickFocus25Min()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        cloudPushJob?.cancel()
        cloudSyncManager.clearSessionCache()
        soundSynthesizer.release()
    }
}
