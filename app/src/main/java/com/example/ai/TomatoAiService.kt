package com.example.ai

import android.content.Context
import com.example.data.DateUtils
import com.example.data.FocusRepository
import com.example.data.UserProfileManager
import com.example.model.AppBackupState
import com.example.model.TaskPriority
import com.example.viewmodel.TimerUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.net.ssl.HttpsURLConnection

enum class TomatoPendingActionStatus {
    PENDING,
    CONFIRMED,
    CANCELLED
}

data class TomatoPendingActionPreview(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val items: List<String>,
    val calls: List<TomatoFunctionCall>,
    val status: TomatoPendingActionStatus = TomatoPendingActionStatus.PENDING
)

data class TomatoChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val executedActions: List<String> = emptyList(),
    val isError: Boolean = false,
    val isStreaming: Boolean = false,
    val canUndo: Boolean = false,
    val undoDone: Boolean = false,
    val answeredByModel: String? = null,
    val pendingPreview: TomatoPendingActionPreview? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class TomatoFunctionCall(
    val name: String,
    val args: JSONObject
)

data class TomatoToolExecutionResult(
    val functionName: String,
    val resultJson: JSONObject,
    val humanSummary: String
)

interface TomatoToolExecutor {
    fun executeAddTask(
        title: String,
        estimatedPomodoros: Int,
        reminderTime: String?,
        projectQuery: String?,
        tagQuery: String?,
        dueDateEpochDay: Long?,
        priority: TaskPriority,
        notes: String,
        repeatDays: List<String> = emptyList()
    ): TomatoToolExecutionResult

    fun executeUpdateTask(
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
        repeatDays: List<String>? = null
    ): TomatoToolExecutionResult

    fun executeCompleteTask(
        taskId: String?,
        targetTitle: String?,
        completed: Boolean
    ): TomatoToolExecutionResult

    fun executeDeleteTask(
        taskId: String?,
        targetTitle: String?
    ): TomatoToolExecutionResult

    fun executeCreateProject(
        name: String,
        colorHex: String?,
        folderName: String?
    ): TomatoToolExecutionResult

    fun executeBreakDownTask(
        taskId: String?,
        targetTitle: String?,
        subtasks: List<String>
    ): TomatoToolExecutionResult

    fun executeStartPomodoro(
        durationMinutes: Int?,
        taskTitle: String?,
        taskId: String? = null
    ): TomatoToolExecutionResult

    fun executeRescheduleMissedTasks(): TomatoToolExecutionResult

    fun executeToggleStrictMode(enabled: Boolean): TomatoToolExecutionResult = TomatoToolExecutionResult(
        functionName = "toggle_strict_mode",
        resultJson = JSONObject().put("status", "success").put("enabled", enabled),
        humanSummary = if (enabled) "🛡️ تم تفعيل الوضع الصارم" else "🔓 تم إيقاف الوضع الصارم"
    )

    fun executeSaveUserRule(rule: String): TomatoToolExecutionResult = TomatoToolExecutionResult(
        functionName = "save_user_rule",
        resultJson = JSONObject().put("status", "success").put("rule", rule),
        humanSummary = "🧠 تم حفظ القاعدة في الذاكرة: $rule"
    )

    fun getSavedUserRules(): List<String> = emptyList()

    fun executeCarryOverUnfinished(): TomatoToolExecutionResult = TomatoToolExecutionResult(
        functionName = "carry_over_unfinished",
        resultJson = JSONObject().put("status", "success").put("carriedCount", 0),
        humanSummary = "🔁 لا توجد بومودوروات غير مكتملة لترحيلها"
    )

    fun executeTriggerMascotState(
        stateName: String,
        reactionText: String?
    ): TomatoToolExecutionResult

    fun getEnergyPatternSummary(): JSONObject

    fun getCurrentStateSnapshot(): Pair<AppBackupState, TimerUiState>

    fun getUserProfile(): com.example.model.UserProfile = com.example.model.UserProfile()
}

/**
 * Persistent AI Memory for user preferences and rules (saved in SharedPreferences).
 */
object TomatoAiMemoryStore {
    private const val PREF_USER_RULES = "tomato_ai_user_rules_json"

    fun getRules(context: Context): List<String> {
        return try {
            val prefs = context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(PREF_USER_RULES, "[]") ?: "[]"
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                arr.optString(idx, "").trim().takeIf { it.isNotEmpty() }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addRule(context: Context, rule: String): List<String> {
        val clean = rule.trim()
        if (clean.isEmpty()) return getRules(context)
        val current = getRules(context).toMutableList()
        if (current.none { it.equals(clean, ignoreCase = true) }) {
            current.add(clean)
            if (current.size > 20) current.removeAt(0)
            val arr = JSONArray().apply { current.forEach { put(it) } }
            context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(PREF_USER_RULES, arr.toString()).apply()
        }
        return current
    }

    fun clearRules(context: Context) {
        context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().remove(PREF_USER_RULES).apply()
    }
}

/**
 * Lightweight Habit & Energy Pattern Memory persisted locally in SharedPreferences.
 * Tracks focus sessions by hour-of-day and procrastination patterns over a 7-day rolling window.
 */
object EnergyPatternTracker {
    private const val PREF_ENERGY_PATTERNS = "tomato_ai_energy_patterns_json"

    fun recordFocusSession(context: Context, durationMinutes: Int) {
        try {
            val prefs = context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(PREF_ENERGY_PATTERNS, "{}") ?: "{}"
            val root = JSONObject(raw)
            val hoursObj = root.optJSONObject("focusByHour") ?: JSONObject()
            val cal = java.util.Calendar.getInstance()
            val hourKey = String.format(Locale.ENGLISH, "%02d", cal.get(java.util.Calendar.HOUR_OF_DAY))
            hoursObj.put(hourKey, hoursObj.optInt(hourKey, 0) + durationMinutes.coerceAtLeast(1))
            root.put("focusByHour", hoursObj)
            root.put("totalSessionsTracked", root.optInt("totalSessionsTracked", 0) + 1)
            root.put("lastUpdatedMillis", System.currentTimeMillis())
            prefs.edit().putString(PREF_ENERGY_PATTERNS, root.toString()).apply()
        } catch (_: Exception) {
        }
    }

    fun recordAbortedSession(context: Context) {
        try {
            val prefs = context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(PREF_ENERGY_PATTERNS, "{}") ?: "{}"
            val root = JSONObject(raw)
            root.put("abortedSessions", root.optInt("abortedSessions", 0) + 1)
            root.put("lastUpdatedMillis", System.currentTimeMillis())
            prefs.edit().putString(PREF_ENERGY_PATTERNS, root.toString()).apply()
        } catch (_: Exception) {
        }
    }

    fun getSummaryJson(context: Context, state: AppBackupState): JSONObject {
        return try {
            val prefs = context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(PREF_ENERGY_PATTERNS, "{}") ?: "{}"
            val root = JSONObject(raw)
            val hoursObj = root.optJSONObject("focusByHour") ?: JSONObject()

            // Find top 2 best focus hours
            val hourPairs = mutableListOf<Pair<String, Int>>()
            val keys = hoursObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                hourPairs.add(k to hoursObj.optInt(k, 0))
            }
            val bestHours = hourPairs.sortedByDescending { it.second }.take(2).map { "${it.first}:00 (${it.second}m)" }

            val todayEpoch = DateUtils.todayEpochDay()
            val overdueCount = state.tasks.count { !it.isCompleted && it.dueDateEpochDay != null && it.dueDateEpochDay < todayEpoch }

            JSONObject().apply {
                put("bestFocusHours", if (bestHours.isEmpty()) "Insufficient data yet" else bestHours.joinToString(", "))
                put("totalSessionsTracked", root.optInt("totalSessionsTracked", state.focusRecords.size))
                put("abortedSessions", root.optInt("abortedSessions", 0))
                put("currentOverdueTasks", overdueCount)
            }
        } catch (_: Exception) {
            JSONObject().put("bestFocusHours", "Unknown")
        }
    }
}

enum class TomatoModelTier(val badgePrefix: String, val labelAr: String, val labelEn: String) {
    LITE("🪶", "خفيف وسريع (Lite)", "Fast & Lite"),
    FLASH("⚡", "متوازن (Flash)", "Balanced Flash"),
    PRO("🧠", "عميق (Pro)", "Deep Pro")
}

data class DiscoveredGeminiModel(
    val modelId: String,
    val displayName: String,
    val tier: TomatoModelTier,
    val shortBadge: String
)

enum class TomatoGeminiModel(
    val modelId: String,
    val shortBadge: String,
    val displayLabel: String
) {
    FLASH_2_5(
        modelId = "gemini-2.5-flash",
        shortBadge = "2.5 Flash",
        displayLabel = "2.5 Flash — متوازن وذكي"
    ),
    FLASH_LITE_2_5(
        modelId = "gemini-2.5-flash-lite",
        shortBadge = "2.5 Flash-Lite",
        displayLabel = "2.5 Flash-Lite — سريع واحتياطي"
    ),
    PRO_2_5(
        modelId = "gemini-2.5-pro",
        shortBadge = "2.5 Pro",
        displayLabel = "2.5 Pro — تخطيط عميق"
    );

    companion object {
        fun fromModelId(id: String?): TomatoGeminiModel {
            val clean = id?.trim()?.removePrefix("models/") ?: return FLASH_2_5
            if (clean.contains("flash-lite", ignoreCase = true)) {
                return FLASH_LITE_2_5
            }
            return entries.find { it.modelId.equals(clean, ignoreCase = true) } ?: FLASH_2_5
        }
    }
}

object TomatoAiService {
    const val PREF_GEMINI_API_KEY = "tomato_ai_gemini_api_key"
    const val PREF_GEMINI_MODEL = "tomato_ai_selected_model"
    const val PREF_DISCOVERED_MODELS = "tomato_ai_discovered_models_json"
    const val ADAPTIVE_MODEL_ID = "adaptive"
    const val MODEL_NAME = "gemini-2.5-flash"

    fun getSavedApiKey(context: Context): String {
        val prefs = context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(PREF_GEMINI_API_KEY, "")?.trim().orEmpty()
    }

    fun saveApiKey(context: Context, apiKey: String) {
        val prefs = context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(PREF_GEMINI_API_KEY, apiKey.trim()).commit()
    }

    fun getSavedModelId(context: Context): String {
        val prefs = context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(PREF_GEMINI_MODEL, ADAPTIVE_MODEL_ID)?.trim().orEmpty()
        return raw.ifBlank { ADAPTIVE_MODEL_ID }.removePrefix("models/")
    }

    fun saveSelectedModelId(context: Context, modelId: String) {
        val clean = modelId.trim().removePrefix("models/").ifBlank { ADAPTIVE_MODEL_ID }
        val prefs = context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(PREF_GEMINI_MODEL, clean).commit()
    }

    fun getSavedModel(context: Context): TomatoGeminiModel {
        val prefs = context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(PREF_GEMINI_MODEL, TomatoGeminiModel.FLASH_2_5.modelId)
        val resolved = TomatoGeminiModel.fromModelId(raw)
        if (raw != resolved.modelId && raw != ADAPTIVE_MODEL_ID) {
            prefs.edit().putString(PREF_GEMINI_MODEL, resolved.modelId).commit()
        }
        return resolved
    }

    fun saveSelectedModel(context: Context, model: TomatoGeminiModel) {
        saveSelectedModelId(context, model.modelId)
    }

    fun getCachedDiscoveredModels(context: Context): List<DiscoveredGeminiModel> {
        return try {
            val prefs = context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(PREF_DISCOVERED_MODELS, null)
            if (raw.isNullOrBlank()) return defaultFallbackModels()
            val arr = JSONArray(raw)
            val list = (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val id = obj.optString("modelId", "").trim().removePrefix("models/")
                if (id.isEmpty()) return@mapNotNull null
                val displayName = obj.optString("displayName", id)
                val tier = runCatching {
                    TomatoModelTier.valueOf(obj.optString("tier", TomatoModelTier.FLASH.name))
                }.getOrDefault(classifyTier(id))
                val shortBadge = obj.optString("shortBadge", "${tier.badgePrefix} ${id.removePrefix("gemini-")}")
                DiscoveredGeminiModel(id, displayName, tier, shortBadge)
            }
            list.ifEmpty { defaultFallbackModels() }
        } catch (_: Exception) {
            defaultFallbackModels()
        }
    }

    private fun defaultFallbackModels(): List<DiscoveredGeminiModel> = listOf(
        DiscoveredGeminiModel("gemini-2.5-flash", "Gemini 2.5 Flash", TomatoModelTier.FLASH, "⚡ 2.5 Flash"),
        DiscoveredGeminiModel("gemini-2.5-flash-lite", "Gemini 2.5 Flash-Lite", TomatoModelTier.LITE, "🪶 2.5 Flash-Lite"),
        DiscoveredGeminiModel("gemini-2.5-pro", "Gemini 2.5 Pro", TomatoModelTier.PRO, "🧠 2.5 Pro")
    )

    private fun classifyTier(cleanId: String): TomatoModelTier = when {
        cleanId.contains("lite", ignoreCase = true) -> TomatoModelTier.LITE
        cleanId.contains("pro", ignoreCase = true) -> TomatoModelTier.PRO
        else -> TomatoModelTier.FLASH
    }

    suspend fun fetchAndCacheAvailableModels(
        context: Context,
        apiKey: String
    ): Result<List<DiscoveredGeminiModel>> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.success(getCachedDiscoveredModels(context))
        }
        try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models?key=$cleanKey")
            val conn = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext Result.success(getCachedDiscoveredModels(context))
                }
                val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                val root = JSONObject(body)
                val arr = root.optJSONArray("models") ?: JSONArray()
                val discovered = mutableListOf<DiscoveredGeminiModel>()
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val rawName = m.optString("name", "")
                    val cleanId = rawName.removePrefix("models/").trim()
                    if (!cleanId.contains("gemini", ignoreCase = true)) continue
                    // Skip non-text-chat specialized models
                    if (cleanId.contains("embedding", ignoreCase = true) ||
                        cleanId.contains("tts", ignoreCase = true) ||
                        cleanId.contains("image", ignoreCase = true) ||
                        cleanId.contains("robotics", ignoreCase = true)
                    ) continue
                    val methods = m.optJSONArray("supportedGenerationMethods") ?: continue
                    val supportsGen = (0 until methods.length()).any {
                        methods.optString(it).equals("generateContent", ignoreCase = true)
                    }
                    if (!supportsGen) continue

                    val tier = classifyTier(cleanId)
                    val displayName = m.optString("displayName", cleanId).ifBlank { cleanId }
                    val shortName = cleanId.removePrefix("gemini-").take(22)
                    discovered.add(
                        DiscoveredGeminiModel(
                            modelId = cleanId,
                            displayName = displayName,
                            tier = tier,
                            shortBadge = "${tier.badgePrefix} $shortName"
                        )
                    )
                }
                val sorted = discovered
                    .distinctBy { it.modelId }
                    .sortedWith(compareBy<DiscoveredGeminiModel> { it.tier.ordinal }.thenByDescending { it.modelId })
                if (sorted.isNotEmpty()) {
                    val jsonArr = JSONArray().apply {
                        sorted.forEach { item ->
                            put(
                                JSONObject()
                                    .put("modelId", item.modelId)
                                    .put("displayName", item.displayName)
                                    .put("tier", item.tier.name)
                                    .put("shortBadge", item.shortBadge)
                            )
                        }
                    }
                    context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)
                        .edit().putString(PREF_DISCOVERED_MODELS, jsonArr.toString()).apply()
                    Result.success(sorted)
                } else {
                    Result.success(getCachedDiscoveredModels(context))
                }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            Result.success(getCachedDiscoveredModels(context))
        }
    }

    fun buildEndpointUrl(modelId: String, apiKey: String): String {
        val cleanModelId = modelId.trim().removePrefix("models/").ifBlank { MODEL_NAME }
        return "https://generativelanguage.googleapis.com/v1beta/models/$cleanModelId:generateContent?key=${apiKey.trim()}"
    }

    fun buildStreamEndpointUrl(modelId: String, apiKey: String): String {
        val cleanModelId = modelId.trim().removePrefix("models/").ifBlank { MODEL_NAME }
        return "https://generativelanguage.googleapis.com/v1beta/models/$cleanModelId:streamGenerateContent?alt=sse&key=${apiKey.trim()}"
    }

    fun buildLiveAppContextPrompt(
        state: AppBackupState,
        timer: TimerUiState,
        energyPattern: JSONObject = JSONObject(),
        userProfile: com.example.model.UserProfile = com.example.model.UserProfile(),
        savedRules: List<String> = emptyList()
    ): String {
        val utcTz = TimeZone.getTimeZone("UTC")
        val nowMillis = System.currentTimeMillis()
        val nowDate = Date(nowMillis)
        val todayEpoch = DateUtils.epochDayFromMillis(nowMillis)
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply { timeZone = utcTz }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.ENGLISH).apply { timeZone = utcTz }
        val dayArFmt = SimpleDateFormat("EEEE", Locale("ar")).apply { timeZone = utcTz }
        val dayEnFmt = SimpleDateFormat("EEEE", Locale.ENGLISH).apply { timeZone = utcTz }
        val dateStr = dateFmt.format(nowDate)
        val timeStr = timeFmt.format(nowDate)
        val dayNameAr = dayArFmt.format(nowDate)
        val dayNameEn = dayEnFmt.format(nowDate)

        val foldersById = state.folders.associateBy { it.id }
        val projectsById = state.projects.associateBy { it.id }
        val tagsById = state.tags.associateBy { it.id }

        val todayRecords = state.focusRecords.filter { rec ->
            rec.dateKey == dateStr || DateUtils.epochDayFromMillis(rec.startedAtEpochMillis) == todayEpoch
        }
        val todayFocusMinutes = todayRecords.sumOf { it.durationMinutes }
        val todaySessionsCount = todayRecords.size
        val pendingCount = state.tasks.count { !it.isCompleted }
        val completedTodayCount = state.tasks.count {
            it.isCompleted && it.completedAtEpochMillis != null && DateUtils.epochDayFromMillis(it.completedAtEpochMillis) == todayEpoch
        }
        val missedCount = state.tasks.count {
            !it.isCompleted && it.dueDateEpochDay != null && it.dueDateEpochDay < todayEpoch
        }

        // Compute current consecutive day streak
        val activeDays = state.focusRecords.map { DateUtils.epochDayFromMillis(it.startedAtEpochMillis) }.toSet()
        var currentStreak = 0
        var checkDay = todayEpoch
        if (!activeDays.contains(checkDay)) checkDay -= 1
        while (activeDays.contains(checkDay)) {
            currentStreak++
            checkDay--
        }

        val compactLiveJson = JSONObject().apply {
            put("currentTime", "$dateStr $timeStr")
            put("pendingTasks", pendingCount)
            put("completedToday", completedTodayCount)
            put("missedTasks", missedCount)
            put("currentStreak", currentStreak)
            put("focusMinutesToday", todayFocusMinutes)
            put("userEnergyPattern", energyPattern)
        }

        val abortedCount = energyPattern.optInt("abortedSessions", 0)

        return buildString {
            appendLine("You are 'Tomato AI' (طماطم الذكي 🍅), an intelligent, warm, witty, proactive, and autonomous productivity co-pilot inside 'TOFO — BY ZOHAYR' (Focus_zohayr).")
            appendLine("LANGUAGE & FORMATTING RULES (STRICT):")
            appendLine("- Always reply in clean, natural Modern Standard Arabic (العربية الفصحى) or natural Moroccan Darija if the user writes/speaks in Darija—with zero spelling typos.")
            appendLine("- NEVER wrap quoted words or phrases in `**` asterisks (e.g., write «مهمة» or \"مهمة\", NEVER **\"مهمة\"**). Use clean plain text or simple bullet lists (`- `).")
            if (savedRules.isNotEmpty()) {
                appendLine()
                appendLine("=== PERSISTENT USER MEMORY RULES (ALWAYS OBEY) ===")
                savedRules.forEach { rule -> appendLine("- $rule") }
            }
            if (abortedCount >= 2 || missedCount >= 3) {
                appendLine()
                appendLine("=== ANTI-PROCRASTINATION ALERT ===")
                appendLine("The user has $abortedCount aborted Pomodoro sessions and $missedCount overdue tasks. Use witty, tough-love Moroccan Darija encouragement when appropriate to push them back into focus!")
            }
            if (userProfile.name.isNotBlank() || userProfile.role.isNotBlank() || userProfile.field.isNotBlank()) {
                appendLine()
                appendLine("=== USER PROFILE & COACHING TONE ===")
                appendLine("- Name: ${userProfile.name.ifBlank { "Friend" }} | Role: ${userProfile.role.ifBlank { "N/A" }} | Field: ${userProfile.field.ifBlank { "N/A" }}")
                appendLine("- Peak Focus Time: ${userProfile.peakTime.ifBlank { "FLEXIBLE" }} | Main Goal: ${userProfile.goal.ifBlank { "DEEP_FOCUS" }}")
                appendLine("- Preferred Tomato Tone: ${userProfile.tone.name} (FRIENDLY = encouraging & warm; STRICT = strict, witty, no-excuses)")
            }
            appendLine()
            appendLine("=== TOFO POWER-USER SHORTCUTS & GESTURES (TEACH WHEN ASKED) ===")
            appendLine("- Swipe Right on a task card: Instantly marks the task Completed.")
            appendLine("- Swipe Left on a task card: Deletes the task with a 4-second Undo snackbar.")
            appendLine("- Double-Tap any task card: Immediately launches a Pomodoro session for that task.")
            appendLine("- Long-Press any task card: Opens the Quick-Action Menu (Start Focus, Edit, Cycle Priority, Split with Tomato AI, Postpone to Tomorrow, Duplicate, Delete).")
            appendLine("- Long-Press the (+) FAB button: Opens the mini speed-dial (Quick Focus 25m, Ask Tomato AI, Quick Task).")
            appendLine("- Timer Screen: Tap the timer circle to Play/Pause, or use +5m / -5m chips to adjust time on the fly.")
            appendLine("- Android Home Screen App Icon Long-Press: Launcher shortcuts for 'إضافة مهمة جديدة' (Add Task) and 'بدء التركيز الآن' (Start Focus Now).")
            appendLine()
            appendLine("CRITICAL AUTONOMOUS EXECUTION & SAFETY RULES:")
            appendLine("- Current Timezone is STRICTLY GMT+0 / UTC+0. All dates (YYYY-MM-DD) and times (HH:mm) are GMT+0.")
            appendLine("- STRICT ID-BASED EDITING: Always use the exact `task_id` when updating, completing, deleting, breaking down, or starting Pomodoro on a task. Use `search_tasks` first if you need a `task_id` not shown below.")
            appendLine("- ON-DEMAND SEARCH: Do not guess task IDs. Call `search_tasks(project, date_range, status)` whenever you need to inspect tasks beyond Today's summary.")
            appendLine("- PERSISTENT MEMORY: When the user states a lasting preference (e.g. 'Always give me 3 Pomodoros for Math' or 'I study 18:00-22:00'), call `save_user_rule` immediately.")
            appendLine("- BATCH & RECURRENCE: Use `addTasks`, `updateTasks`, `deleteTasks` for multiple tasks in one turn. For recurring habits/classes, use `repeat: [\"MON\", \"THU\"]` on a single task instead of creating duplicate tasks.")
            appendLine("- TIME CONFLICT CHECK: If a tool returns a time conflict warning, inform the user clearly and suggest the free slots provided.")
            appendLine("- When calculating `estimatedPomodoros` from hours/minutes, divide by ${state.settings.pomodoroMinutes} min/Pomodoro.")
            appendLine("- Strict formats: `dueDateIso` MUST be `YYYY-MM-DD`, `reminderTime` MUST be `HH:mm` (24h), `estimatedPomodoros` MUST be integer 1..20.")
            appendLine()
            appendLine("=== COMPACT TELEMETRY SNAPSHOT (JSON, GMT+0) ===")
            appendLine(compactLiveJson.toString())
            appendLine()
            appendLine("=== LIVE APP STATE SNAPSHOT (GMT+0 / UTC+0) ===")
            appendLine("Current Date (GMT+0): $dateStr ($dayNameAr / $dayNameEn) | Today EpochDay: $todayEpoch")
            appendLine("Current Time (GMT+0, 24h): $timeStr")
            appendLine()
            appendLine("--- Focus Timer Settings & Today's Stats ---")
            appendLine("- Pomodoro Duration: ${state.settings.pomodoroMinutes} min | Short Break: ${state.settings.shortBreakMinutes} min | Long Break: ${state.settings.longBreakMinutes} min (every ${state.settings.longBreakInterval} sessions)")
            appendLine("- Task Reminders Enabled: ${state.settings.enableTaskReminders} | Strict App Blocker Enabled: ${state.settings.strictBlockerEnabled}")
            appendLine("- Timer Currently Running: ${timer.isRunning} (Phase: ${timer.phase}, Remaining: ${timer.remainingSeconds / 60}m ${timer.remainingSeconds % 60}s)")
            appendLine("- Today's Completed Focus Sessions: $todaySessionsCount sessions ($todayFocusMinutes minutes focused today) | Streak: $currentStreak days")
            appendLine("- Total Pending Tasks: $pendingCount | Completed Today: $completedTodayCount | Missed/Overdue Tasks: $missedCount")
            appendLine()
            appendLine("--- Existing Folders (${state.folders.size}) ---")
            if (state.folders.isEmpty()) {
                appendLine("(None)")
            } else {
                state.folders.forEach { folder ->
                    appendLine("- Folder ID: ${folder.id} | Name: \"${folder.name}\"")
                }
            }
            appendLine()
            appendLine("--- Existing Projects / Lists (${state.projects.size}) ---")
            if (state.projects.isEmpty()) {
                appendLine("(None)")
            } else {
                state.projects.forEach { proj ->
                    val folderName = proj.folderId?.let { foldersById[it]?.name } ?: "Root (No Folder)"
                    appendLine("- Project ID: ${proj.id} | Name: \"${proj.name}\" | Folder: \"$folderName\" | Archived: ${proj.isArchived}")
                }
            }
            appendLine()
            appendLine("--- Existing Tags (${state.tags.size}) ---")
            if (state.tags.isEmpty()) {
                appendLine("(None)")
            } else {
                state.tags.forEach { tag ->
                    appendLine("- Tag ID: ${tag.id} | Name: \"#${tag.name}\"")
                }
            }
            appendLine()
            val activeSummaryTasks = state.tasks.filter {
                !it.isCompleted && (it.dueDateEpochDay == null || it.dueDateEpochDay <= todayEpoch)
            }.take(10)
            appendLine("--- Active Today & Overdue Tasks (Top ${activeSummaryTasks.size} of $pendingCount pending; call `search_tasks` for full list) ---")
            if (activeSummaryTasks.isEmpty()) {
                appendLine("(No active tasks for today/overdue; call `search_tasks` to check upcoming/completed tasks)")
            } else {
                activeSummaryTasks.forEach { task ->
                    val projName = task.projectId?.let { projectsById[it]?.name } ?: "Inbox"
                    val dueDisplay = when {
                        task.dueDateEpochDay == null -> "No Due Date"
                        task.dueDateEpochDay == todayEpoch -> "Today ($dateStr)"
                        else -> dateFmt.format(Date(DateUtils.millisFromEpochDay(task.dueDateEpochDay)))
                    }
                    val alarmDisplay = task.reminderTime ?: "None"
                    val repeatDisplay = if (task.repeatDays.isNotEmpty()) " | Repeat: ${task.repeatDays.joinToString(",")}" else ""
                    appendLine("- task_id: \"${task.id}\" | Title: \"${task.title}\" | Pomodoros: ${task.completedPomodoros}/${task.estimatedPomodoros} | Due: $dueDisplay | Alarm: $alarmDisplay | Priority: ${task.priority} | Project: \"$projName\"$repeatDisplay")
                }
            }
            appendLine("=== END OF LIVE APP STATE SNAPSHOT ===")
        }
    }

    fun buildToolsJson(): JSONArray {
        val declarations = JSONArray()

        // 1. addTask
        declarations.put(
            JSONObject().apply {
                put("name", "addTask")
                put(
                    "description",
                    "Creates and saves a new task directly into the app's task list, assigns it to the matching project/folder and tag, sets its Pomodoro estimate, and schedules its alarm/reminder if reminderTime is provided."
                )
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put(
                                    "title",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "The task title (required).")
                                )
                                put(
                                    "estimatedPomodoros",
                                    JSONObject()
                                        .put("type", "INTEGER")
                                        .put("description", "Estimated number of Pomodoro focus sessions (1 to 20). Default is 1.")
                                )
                                put(
                                    "reminderTime",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional 24-hour alarm/reminder time in HH:mm format, e.g. '08:30', '14:00', '19:45'.")
                                )
                                put(
                                    "project",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional project or folder name/ID to assign the task to (e.g. 'الدراسة الجامعية 📚', 'تطوير المهارات 💻', 'الروتين اليومي ⚡', 'مشاريع جانبية 🚀', 'التعليم والتطوير', 'الحياة والروتين').")
                                )
                                put(
                                    "tag",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional tag name (e.g. 'مهم', 'مراجعة', 'قراءة', 'برمجة') or tag ID.")
                                )
                                put(
                                    "dueDateOffsetDays",
                                    JSONObject()
                                        .put("type", "INTEGER")
                                        .put("description", "Days offset from today: 0 for Today (default), 1 for Tomorrow, 2 for in two days, etc.")
                                )
                                put(
                                    "dueDateIso",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional explicit due date in YYYY-MM-DD format.")
                                )
                                put(
                                    "priority",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional task priority: 'HIGH', 'MEDIUM', 'LOW', or 'NONE'.")
                                )
                                put(
                                    "notes",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional additional notes or description for the task.")
                                )
                            }
                        )
                        put("required", JSONArray().put("title"))
                    }
                )
            }
        )

        // 2. updateTask
        declarations.put(
            JSONObject().apply {
                put("name", "updateTask")
                put(
                    "description",
                    "Updates an existing task (title, estimatedPomodoros, reminderTime alarm, due date, project, tag, priority, or notes) by its taskId or current title."
                )
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put(
                                    "taskId",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "The exact TaskID from the live context snapshot.")
                                )
                                put(
                                    "targetTitle",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Current title of the task to match if taskId is omitted.")
                                )
                                put(
                                    "newTitle",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional new title for the task.")
                                )
                                put(
                                    "estimatedPomodoros",
                                    JSONObject()
                                        .put("type", "INTEGER")
                                        .put("description", "Optional new Pomodoro estimate (1 to 20).")
                                )
                                put(
                                    "reminderTime",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional new 24-hour alarm time in HH:mm format (or 'NONE' to remove alarm).")
                                )
                                put(
                                    "project",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional project/folder name or ID to move the task to.")
                                )
                                put(
                                    "tag",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional tag name or ID.")
                                )
                                put(
                                    "dueDateOffsetDays",
                                    JSONObject()
                                        .put("type", "INTEGER")
                                        .put("description", "Optional new due date offset from today (0 = Today, 1 = Tomorrow).")
                                )
                                put(
                                    "dueDateIso",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional new due date in YYYY-MM-DD format.")
                                )
                                put(
                                    "priority",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional new priority: 'HIGH', 'MEDIUM', 'LOW', or 'NONE'.")
                                )
                                put(
                                    "notes",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional updated notes.")
                                )
                            }
                        )
                    }
                )
            }
        )

        // 3. completeTask
        declarations.put(
            JSONObject().apply {
                put("name", "completeTask")
                put(
                    "description",
                    "Marks an existing task as completed (or uncompleted) by its taskId or title."
                )
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put(
                                    "task_id",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "The exact task_id of the task to complete (required).")
                                )
                                put(
                                    "taskId",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Alias for task_id.")
                                )
                                put(
                                    "completed",
                                    JSONObject()
                                        .put("type", "BOOLEAN")
                                        .put("description", "True to mark completed (default), false to mark pending.")
                                )
                            }
                        )
                        put("required", JSONArray().put("task_id"))
                    }
                )
            }
        )

        // 4. deleteTask
        declarations.put(
            JSONObject().apply {
                put("name", "deleteTask")
                put(
                    "description",
                    "Deletes an existing task from the app database and cancels any scheduled alarm."
                )
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put(
                                    "task_id",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "The exact task_id of the task to delete (required).")
                                )
                                put(
                                    "taskId",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Alias for task_id.")
                                )
                            }
                        )
                        put("required", JSONArray().put("task_id"))
                    }
                )
            }
        )

        // 5. createProject
        declarations.put(
            JSONObject().apply {
                put("name", "createProject")
                put(
                    "description",
                    "Creates a new project/list in the app, optionally inside an existing or new folder."
                )
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put(
                                    "name",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Name of the new project.")
                                )
                                put(
                                    "colorHex",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional hex color such as '#E05246', '#3B7BF6', '#10B981', '#F59E0B', '#8B5CF6'.")
                                )
                                put(
                                    "folderName",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional folder name to place the project under (e.g. 'التعليم والتطوير', 'الحياة والروتين').")
                                )
                            }
                        )
                        put("required", JSONArray().put("name"))
                    }
                )
            }
        )

        // 6. break_down_task
        declarations.put(
            JSONObject().apply {
                put("name", "break_down_task")
                put(
                    "description",
                    "Splits an overwhelming task into 3 to 5 concrete, actionable micro-tasks (saved as subtasks on the target task)."
                )
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put(
                                    "taskId",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional TaskID from live context.")
                                )
                                put(
                                    "targetTitle",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Title of the task to break down (if taskId is omitted, or to create it if not found).")
                                )
                                put(
                                    "subtasks",
                                    JSONObject()
                                        .put("type", "ARRAY")
                                        .put("items", JSONObject().put("type", "STRING"))
                                        .put("description", "3 to 5 concrete micro-task titles.")
                                )
                            }
                        )
                        put("required", JSONArray().put("subtasks"))
                    }
                )
            }
        )

        // 7. start_pomodoro
        declarations.put(
            JSONObject().apply {
                put("name", "start_pomodoro")
                put(
                    "description",
                    "Launches the Pomodoro focus timer directly in the app for a specific task or duration."
                )
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put(
                                    "task_id",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional exact task_id to focus on.")
                                )
                                put(
                                    "durationMinutes",
                                    JSONObject()
                                        .put("type", "INTEGER")
                                        .put("description", "Optional custom duration in minutes (e.g. 25, 45, 15). Uses app default if omitted.")
                                )
                                put(
                                    "taskTitle",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional task title to focus on.")
                                )
                            }
                        )
                    }
                )
            }
        )

        // 8. reschedule_missed_tasks
        declarations.put(
            JSONObject().apply {
                put("name", "reschedule_missed_tasks")
                put(
                    "description",
                    "Smartly moves all overdue/missed pending tasks to realistic slots (Today & Tomorrow) so the user can catch up without overwhelm."
                )
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put("properties", JSONObject())
                    }
                )
            }
        )

        // 9. trigger_mascot_state
        declarations.put(
            JSONObject().apply {
                put("name", "trigger_mascot_state")
                put(
                    "description",
                    "Triggers an expressive animation on the Living Tomato Mascot to match your emotional reply."
                )
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put(
                                    "stateName",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "One of: IDLE_BREATHE, PEEK_EDGE, CELEBRATE_CLAP, EPIC_VICTORY, FURIOUS_SHAKE, DEEP_FOCUS, SQUASH_POKE, SLEEPY_DOZE, SAD_MELT, HYPED_FIRE.")
                                )
                                put(
                                    "reactionText",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("description", "Optional short speech-bubble text (under 80 chars).")
                                )
                            }
                        )
                        put("required", JSONArray().put("stateName"))
                    }
                )
            }
        )

        // 10. addTasks (Batch)
        val taskSchemaProps = JSONObject().apply {
            put("title", JSONObject().put("type", "STRING").put("description", "Task title (required)."))
            put("estimatedPomodoros", JSONObject().put("type", "INTEGER").put("description", "Integer 1..20."))
            put("dueDateIso", JSONObject().put("type", "STRING").put("description", "Strict YYYY-MM-DD (GMT+0)."))
            put("reminderTime", JSONObject().put("type", "STRING").put("description", "Strict 24h HH:mm (GMT+0)."))
            put("priority", JSONObject().put("type", "STRING").put("enum", JSONArray().put("HIGH").put("MEDIUM").put("LOW").put("NONE")))
            put("project", JSONObject().put("type", "STRING").put("description", "Optional project name."))
            put("notes", JSONObject().put("type", "STRING").put("description", "Optional notes."))
            put(
                "repeat",
                JSONObject()
                    .put("type", "ARRAY")
                    .put("items", JSONObject().put("type", "STRING").put("enum", JSONArray().put("MON").put("TUE").put("WED").put("THU").put("FRI").put("SAT").put("SUN")))
                    .put("description", "Native recurrence days e.g. [\"MON\", \"THU\"].")
            )
        }
        declarations.put(
            JSONObject().apply {
                put("name", "addTasks")
                put("description", "Batch-creates multiple tasks in a single request.")
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put(
                                    "tasks",
                                    JSONObject()
                                        .put("type", "ARRAY")
                                        .put("items", JSONObject().put("type", "OBJECT").put("properties", taskSchemaProps).put("required", JSONArray().put("title")))
                                )
                            }
                        )
                        put("required", JSONArray().put("tasks"))
                    }
                )
            }
        )

        // 11. updateTasks (Batch, strict task_id)
        val updateSchemaProps = JSONObject().apply {
            put("task_id", JSONObject().put("type", "STRING").put("description", "Exact task_id (required)."))
            put("newTitle", JSONObject().put("type", "STRING"))
            put("estimatedPomodoros", JSONObject().put("type", "INTEGER"))
            put("dueDateIso", JSONObject().put("type", "STRING").put("description", "Strict YYYY-MM-DD (GMT+0)."))
            put("reminderTime", JSONObject().put("type", "STRING").put("description", "Strict 24h HH:mm or NONE."))
            put("priority", JSONObject().put("type", "STRING").put("enum", JSONArray().put("HIGH").put("MEDIUM").put("LOW").put("NONE")))
            put("project", JSONObject().put("type", "STRING"))
            put(
                "repeat",
                JSONObject()
                    .put("type", "ARRAY")
                    .put("items", JSONObject().put("type", "STRING").put("enum", JSONArray().put("MON").put("TUE").put("WED").put("THU").put("FRI").put("SAT").put("SUN")))
            )
        }
        declarations.put(
            JSONObject().apply {
                put("name", "updateTasks")
                put("description", "Batch-updates multiple tasks strictly by their task_id.")
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put(
                                    "updates",
                                    JSONObject()
                                        .put("type", "ARRAY")
                                        .put("items", JSONObject().put("type", "OBJECT").put("properties", updateSchemaProps).put("required", JSONArray().put("task_id")))
                                )
                            }
                        )
                        put("required", JSONArray().put("updates"))
                    }
                )
            }
        )

        // 12. deleteTasks (Batch, strict task_id)
        declarations.put(
            JSONObject().apply {
                put("name", "deleteTasks")
                put("description", "Batch-deletes multiple tasks strictly by their task_id.")
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put(
                                    "task_ids",
                                    JSONObject()
                                        .put("type", "ARRAY")
                                        .put("items", JSONObject().put("type", "STRING"))
                                )
                            }
                        )
                        put("required", JSONArray().put("task_ids"))
                    }
                )
            }
        )

        // 13. save_user_rule
        declarations.put(
            JSONObject().apply {
                put("name", "save_user_rule")
                put("description", "Saves a persistent user rule or preference to AI memory so it is obeyed in all future sessions.")
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put("rule", JSONObject().put("type", "STRING").put("description", "Concise rule text (e.g. 'Default 3 Pomodoros for Math')."))
                            }
                        )
                        put("required", JSONArray().put("rule"))
                    }
                )
            }
        )

        // 14. search_tasks
        declarations.put(
            JSONObject().apply {
                put("name", "search_tasks")
                put("description", "Searches tasks on-demand by project, date_range, and status, returning exact task_id values.")
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put("project", JSONObject().put("type", "STRING").put("description", "Optional project name filter."))
                                put(
                                    "date_range",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("enum", JSONArray().put("TODAY").put("TOMORROW").put("UPCOMING").put("OVERDUE").put("ALL"))
                                )
                                put(
                                    "status",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put("enum", JSONArray().put("ACTIVE").put("COMPLETED").put("ALL"))
                                )
                            }
                        )
                    }
                )
            }
        )

        // 15. toggle_strict_mode
        declarations.put(
            JSONObject().apply {
                put("name", "toggle_strict_mode")
                put("description", "Enables or disables Strict Mode / App Blocker directly from chat.")
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put(
                            "properties",
                            JSONObject().apply {
                                put("enabled", JSONObject().put("type", "BOOLEAN").put("description", "True to enable strict mode, false to disable."))
                            }
                        )
                        put("required", JSONArray().put("enabled"))
                    }
                )
            }
        )

        // 16. carry_over_unfinished
        declarations.put(
            JSONObject().apply {
                put("name", "carry_over_unfinished")
                put("description", "Detects unfinished Pomodoros from today and carries over only the remaining Pomodoros to the nearest free slot tomorrow.")
                put("parameters", JSONObject().apply { put("type", "OBJECT"); put("properties", JSONObject()) })
            }
        )

        // 17. get_weekly_audit_data
        declarations.put(
            JSONObject().apply {
                put("name", "get_weekly_audit_data")
                put("description", "Returns the user's 7-day focus summary: completed Pomodoros, peak focus hours, and most-postponed tasks.")
                put("parameters", JSONObject().apply { put("type", "OBJECT"); put("properties", JSONObject()) })
            }
        )

        return JSONArray().put(JSONObject().put("functionDeclarations", declarations))
    }

    fun buildDailyBriefingPrompt(isArabic: Boolean): String {
        return if (isArabic) {
            "قدّم لي 'خطة الصباح' اليوم: استعرض مهامي المعلقة والمتأخرة وساعات تركيزي المثالية، واقترح أهم 3 أولويات لليوم مع عدد جلسات البومودورو المناسبة، وأعد جدولة أي مهام متأخرة بواقعية."
        } else {
            "Give me my Morning Focus Briefing: review my pending/missed tasks and best focus hours, propose my top 3 priorities for today with Pomodoro estimates, and smartly reschedule any overdue tasks."
        }
    }

    fun buildNightlyReviewPrompt(isArabic: Boolean): String {
        return if (isArabic) {
            "قدّم لي 'مراجعة المساء': قيّم إنجازاتي ودقائق التركيز اليوم بأسلوب طماطم الذكي المرح والصريح (إشادة بالإنجازات أو تحفيز ساخر لطيف على التأجيل)، واقترح خطوة سريعة للغد."
        } else {
            "Give me my Nightly Review: evaluate my completed tasks and focus minutes today in Tomato's witty, honest style (celebrate wins or playfully roast procrastination), and suggest one quick win for tomorrow."
        }
    }

    suspend fun sendMessageWithAutonomousTools(
        apiKey: String,
        selectedModelId: String = ADAPTIVE_MODEL_ID,
        conversationHistory: List<TomatoChatMessage>,
        userMessage: String,
        executor: TomatoToolExecutor,
        availableModels: List<DiscoveredGeminiModel> = defaultFallbackModels(),
        onStatusUpdate: (String) -> Unit = {},
        onStreamingText: (String) -> Unit = {}
    ): Result<TomatoChatMessage> = sendMultimodalMessageWithTools(
        apiKey = apiKey,
        selectedModelId = selectedModelId,
        conversationHistory = conversationHistory,
        userMessage = userMessage,
        inlineDataBase64 = null,
        inlineMimeType = null,
        executor = executor,
        availableModels = availableModels,
        onStatusUpdate = onStatusUpdate,
        onStreamingText = onStreamingText
    )

    fun resolveModelFallbackChain(
        selectedModelId: String,
        userMessage: String,
        inlineMimeType: String?,
        availableModels: List<DiscoveredGeminiModel>
    ): List<DiscoveredGeminiModel> {
        val pool = availableModels.ifEmpty { defaultFallbackModels() }
        val cleanSelected = selectedModelId.trim().removePrefix("models/")

        val proModels = pool.filter { it.tier == TomatoModelTier.PRO }
        val flashModels = pool.filter { it.tier == TomatoModelTier.FLASH }
        val liteModels = pool.filter { it.tier == TomatoModelTier.LITE }

        if (cleanSelected.equals(ADAPTIVE_MODEL_ID, ignoreCase = true) || cleanSelected.isBlank()) {
            val lower = userMessage.lowercase(Locale.ENGLISH)
            val isDeep = lower.contains("تخربق") ||
                lower.contains("تقرير") ||
                lower.contains("weekly") ||
                lower.contains("audit") ||
                lower.contains("خطة") ||
                lower.contains("نظم") ||
                lower.contains("قسّم") ||
                lower.contains("break") ||
                userMessage.length >= 160
            val isFast = inlineMimeType == null &&
                !isDeep &&
                userMessage.length <= 45 &&
                !lower.contains("جدول") &&
                !lower.contains("موعد") &&
                !lower.contains("schedule")

            return when {
                isDeep -> (proModels + flashModels + liteModels).distinctBy { it.modelId }
                isFast -> (liteModels + flashModels + proModels).distinctBy { it.modelId }
                else -> (flashModels + proModels + liteModels).distinctBy { it.modelId }
            }
        }

        val chosen = pool.find { it.modelId.equals(cleanSelected, ignoreCase = true) }
            ?: DiscoveredGeminiModel(
                modelId = cleanSelected,
                displayName = cleanSelected,
                tier = classifyTier(cleanSelected),
                shortBadge = "${classifyTier(cleanSelected).badgePrefix} ${cleanSelected.removePrefix("gemini-").take(22)}"
            )
        val fallbackRest = (proModels + flashModels + liteModels).filterNot {
            it.modelId.equals(chosen.modelId, ignoreCase = true)
        }
        return listOf(chosen) + fallbackRest
    }

    suspend fun sendMultimodalMessageWithTools(
        apiKey: String,
        selectedModelId: String = ADAPTIVE_MODEL_ID,
        conversationHistory: List<TomatoChatMessage>,
        userMessage: String,
        inlineDataBase64: String? = null,
        inlineMimeType: String? = null,
        executor: TomatoToolExecutor,
        availableModels: List<DiscoveredGeminiModel> = defaultFallbackModels(),
        onStatusUpdate: (String) -> Unit = {},
        onStreamingText: (String) -> Unit = {}
    ): Result<TomatoChatMessage> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("يرجى إدخال مفتاح Gemini API أولاً."))
        }
        val modelChain = resolveModelFallbackChain(selectedModelId, userMessage, inlineMimeType, availableModels)

        try {
            val contents = JSONArray()
            // Sliding Window: only last 12 chat messages for speed and lightweight context
            val recentHistory = conversationHistory.filter { !it.isError && it.text.isNotBlank() }.takeLast(12)
            for (msg in recentHistory) {
                contents.put(
                    JSONObject().apply {
                        put("role", if (msg.isUser) "user" else "model")
                        put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                    }
                )
            }
            // Add current user message (with optional audio/image inlineData)
            val userParts = JSONArray().apply {
                if (userMessage.isNotBlank()) {
                    put(JSONObject().put("text", userMessage))
                }
                if (!inlineDataBase64.isNullOrBlank() && !inlineMimeType.isNullOrBlank()) {
                    put(
                        JSONObject().put(
                            "inlineData",
                            JSONObject()
                                .put("mimeType", inlineMimeType)
                                .put("data", inlineDataBase64)
                        )
                    )
                }
            }
            contents.put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", userParts)
                }
            )

            val allExecutedSummaries = mutableListOf<String>()
            var pendingPreview: TomatoPendingActionPreview? = null
            var hasMutatedDb = false
            var answeredByModelBadge: String? = null
            var finalReplyText = ""
            var loopCount = 0
            val maxToolLoops = 5

            while (loopCount < maxToolLoops) {
                loopCount++
                onStatusUpdate(if (loopCount == 1) "جاري التحليل..." else "جاري إعداد الرد...")
                val (currentState, currentTimer) = executor.getCurrentStateSnapshot()
                val energyPattern = executor.getEnergyPatternSummary()
                val systemPrompt = buildLiveAppContextPrompt(
                    state = currentState,
                    timer = currentTimer,
                    energyPattern = energyPattern,
                    userProfile = executor.getUserProfile(),
                    savedRules = executor.getSavedUserRules()
                )

                val requestPayload = JSONObject().apply {
                    put(
                        "systemInstruction",
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", systemPrompt))
                        )
                    )
                    put("contents", contents)
                    put("tools", buildToolsJson())
                    put(
                        "generationConfig",
                        JSONObject().apply {
                            put("temperature", 0.3)
                        }
                    )
                }

                val streamedAccum = StringBuilder()
                val (responseJson, usedModel) = executeStreamRequestWithRetry(
                    apiKey = cleanKey,
                    modelChain = modelChain,
                    payload = requestPayload,
                    onTextDelta = { delta ->
                        streamedAccum.append(delta)
                        onStreamingText(streamedAccum.toString())
                    }
                )
                answeredByModelBadge = usedModel.shortBadge

                val candidates = responseJson.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    break
                }

                val firstCandidate = candidates.getJSONObject(0)
                val modelContent = firstCandidate.optJSONObject("content") ?: break
                val parts = modelContent.optJSONArray("parts") ?: break

                val functionCalls = mutableListOf<TomatoFunctionCall>()
                val textChunks = mutableListOf<String>()

                for (i in 0 until parts.length()) {
                    val part = parts.getJSONObject(i)
                    if (part.has("text") && !part.isNull("text")) {
                        val t = part.optString("text", "")
                        if (t.isNotEmpty()) {
                            textChunks.add(t)
                        }
                    }
                    if (part.has("functionCall") && !part.isNull("functionCall")) {
                        val fc = part.getJSONObject("functionCall")
                        val fnName = fc.optString("name", "")
                        val fnArgs = fc.optJSONObject("args") ?: JSONObject()
                        if (fnName.isNotEmpty()) {
                            functionCalls.add(TomatoFunctionCall(name = fnName, args = fnArgs))
                        }
                    }
                }

                if (textChunks.isNotEmpty()) {
                    finalReplyText = textChunks.joinToString("").trim()
                }

                if (functionCalls.isEmpty()) {
                    break
                }

                // Append the model's content (with its functionCall parts) to contents
                contents.put(modelContent)

                // Check if any calls require Action Preview Card (bulk/destructive)
                val requiresPreview = shouldRequireActionPreview(functionCalls)
                if (requiresPreview && pendingPreview == null) {
                    val previewItems = buildPreviewDescriptions(functionCalls, currentState)
                    pendingPreview = TomatoPendingActionPreview(
                        title = "معاينة التعديلات المطلوبة (${functionCalls.size})",
                        items = previewItems,
                        calls = functionCalls
                    )
                    val responseParts = JSONArray()
                    for (call in functionCalls) {
                        responseParts.put(
                            JSONObject().put(
                                "functionResponse",
                                JSONObject().apply {
                                    put("name", call.name)
                                    put(
                                        "response",
                                        JSONObject().put(
                                            "result",
                                            JSONObject()
                                                .put("status", "awaiting_user_confirmation")
                                                .put("message", "Action preview card shown to user with Confirm/Cancel buttons.")
                                        )
                                    )
                                }
                            )
                        )
                    }
                    contents.put(
                        JSONObject().apply {
                            put("role", "user")
                            put("parts", responseParts)
                        }
                    )
                    continue
                }

                // Execute tool calls immediately (with self-correction validation)
                val responseParts = JSONArray()
                for (call in functionCalls) {
                    onStatusUpdate(
                        when (call.name) {
                            "search_tasks" -> "جاري فحص جدولك..."
                            "addTask", "addTasks" -> "جاري إضافة المهام..."
                            "updateTask", "updateTasks" -> "جاري تحديث المهام..."
                            "save_user_rule" -> "جاري حفظ القاعدة..."
                            "get_weekly_audit_data" -> "جاري إعداد التقرير الأسبوعي..."
                            "carry_over_unfinished" -> "جاري ترحيل البومودوروات المتبقية..."
                            else -> "جاري تنفيذ الإجراء..."
                        }
                    )
                    val execResult = dispatchToolCall(call, executor)
                    val isMutating = call.name in MUTATING_TOOL_NAMES &&
                        execResult.resultJson.optString("status") != "validation_error" &&
                        execResult.resultJson.optString("status") != "error"
                    if (isMutating) {
                        hasMutatedDb = true
                        allExecutedSummaries.add(execResult.humanSummary)
                    } else if (call.name !in READ_ONLY_TOOL_NAMES && execResult.resultJson.optString("status") == "success") {
                        allExecutedSummaries.add(execResult.humanSummary)
                    }
                    responseParts.put(
                        JSONObject().put(
                            "functionResponse",
                            JSONObject().apply {
                                put("name", call.name)
                                put("response", JSONObject().put("result", execResult.resultJson))
                            }
                        )
                    )
                }

                contents.put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", responseParts)
                    }
                )
            }

            if (finalReplyText.isBlank()) {
                finalReplyText = when {
                    pendingPreview != null -> "يرجى مراجعة التعديلات التالية والضغط على تأكيد للتنفيذ أو إلغاء للتراجع:"
                    allExecutedSummaries.isNotEmpty() -> "تم تنفيذ طلبك بنجاح:\n" + allExecutedSummaries.joinToString("\n") { "- $it" }
                    else -> "تمت معالجة طلبك بنجاح."
                }
            }

            Result.success(
                TomatoChatMessage(
                    isUser = false,
                    text = finalReplyText,
                    executedActions = allExecutedSummaries,
                    canUndo = hasMutatedDb,
                    answeredByModel = answeredByModelBadge,
                    pendingPreview = pendingPreview
                )
            )
        } catch (e: UnknownHostException) {
            Result.failure(Exception("لا يوجد اتصال بالإنترنت حالياً. تحقق من الشبكة وحاول مرة أخرى."))
        } catch (e: SocketTimeoutException) {
            Result.failure(Exception("استغرق الاتصال بخادم Gemini وقتاً طويلاً. يرجى المحاولة مرة أخرى."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun executePreviewCalls(
        calls: List<TomatoFunctionCall>,
        executor: TomatoToolExecutor
    ): List<String> {
        return calls.map { call ->
            dispatchToolCall(call, executor).humanSummary
        }
    }

    private val MUTATING_TOOL_NAMES = setOf(
        "addTask", "addTasks", "updateTask", "updateTasks",
        "completeTask", "deleteTask", "deleteTasks",
        "createProject", "break_down_task", "reschedule_missed_tasks",
        "carry_over_unfinished"
    )

    private val READ_ONLY_TOOL_NAMES = setOf("search_tasks", "get_weekly_audit_data")

    private fun shouldRequireActionPreview(calls: List<TomatoFunctionCall>): Boolean {
        for (c in calls) {
            when (c.name) {
                "deleteTask", "deleteTasks", "reschedule_missed_tasks" -> return true
                "updateTasks" -> if ((c.args.optJSONArray("updates")?.length() ?: 0) > 1) return true
                "addTasks" -> if ((c.args.optJSONArray("tasks")?.length() ?: 0) > 2) return true
            }
        }
        return false
    }

    private fun buildPreviewDescriptions(calls: List<TomatoFunctionCall>, state: AppBackupState): List<String> {
        val tasksById = state.tasks.associateBy { it.id }
        val out = mutableListOf<String>()
        for (c in calls) {
            when (c.name) {
                "deleteTask" -> {
                    val id = c.args.optString("task_id").ifBlank { c.args.optString("taskId") }
                    val task = tasksById[id]
                    val title = task?.title ?: id
                    val timePart = task?.reminderTime?.let { " • ⏰ $it" }.orEmpty()
                    val pomPart = task?.estimatedPomodoros?.let { " • 🍅 $it" }.orEmpty()
                    out.add("🗑️ حذف: $title$timePart$pomPart")
                }
                "deleteTasks" -> {
                    val ids = c.args.optJSONArray("task_ids")
                    val len = ids?.length() ?: 0
                    for (i in 0 until len) {
                        val id = ids?.optString(i).orEmpty()
                        val task = tasksById[id]
                        if (task != null) {
                            val timePart = task.reminderTime?.let { " • ⏰ $it" }.orEmpty()
                            out.add("🗑️ حذف: ${task.title}$timePart • 🍅 ${task.estimatedPomodoros}")
                        }
                    }
                    if (out.isEmpty()) out.add("🗑️ حذف $len مهام محددة")
                }
                "updateTasks" -> {
                    val updates = c.args.optJSONArray("updates")
                    val len = updates?.length() ?: 0
                    for (i in 0 until len) {
                        val u = updates?.optJSONObject(i) ?: continue
                        val id = u.optString("task_id").ifBlank { u.optString("taskId") }
                        val title = u.optString("newTitle").ifBlank { tasksById[id]?.title ?: id }
                        val timePart = u.optString("reminderTime").takeIf { it.isNotBlank() && it != "null" }?.let { " • ⏰ $it" }.orEmpty()
                        val pomPart = if (u.has("estimatedPomodoros") && !u.isNull("estimatedPomodoros")) " • 🍅 ${u.optInt("estimatedPomodoros")}" else ""
                        out.add("✏️ تعديل: $title$timePart$pomPart")
                    }
                }
                "addTasks" -> {
                    val tasks = c.args.optJSONArray("tasks")
                    val len = tasks?.length() ?: 0
                    for (i in 0 until len) {
                        val t = tasks?.optJSONObject(i) ?: continue
                        val title = t.optString("title", "مهمة")
                        val timePart = t.optString("reminderTime").takeIf { it.isNotBlank() && it != "null" }?.let { " • ⏰ $it" }.orEmpty()
                        val poms = t.optInt("estimatedPomodoros", 1).coerceIn(1, 20)
                        out.add("➕ $title$timePart • 🍅 $poms")
                    }
                }
                "reschedule_missed_tasks" -> {
                    val today = DateUtils.epochDayFromMillis(System.currentTimeMillis())
                    val overdue = state.tasks.filter { !it.isCompleted && it.dueDateEpochDay != null && it.dueDateEpochDay < today }
                    overdue.take(6).forEach { t ->
                        out.add("📅 إعادة جدولة: ${t.title} • 🍅 ${t.estimatedPomodoros}")
                    }
                    if (overdue.size > 6) out.add("... و${overdue.size - 6} مهام أخرى")
                    if (overdue.isEmpty()) out.add("📅 إعادة جدولة جميع المهام المتأخرة")
                }
                else -> out.add("⚡ تنفيذ: ${c.name}")
            }
        }
        return out
    }

    internal fun dispatchToolCall(
        call: TomatoFunctionCall,
        executor: TomatoToolExecutor
    ): TomatoToolExecutionResult {
        val args = call.args
        val (snapshotState, _) = executor.getCurrentStateSnapshot()

        fun validationError(msg: String): TomatoToolExecutionResult = TomatoToolExecutionResult(
            functionName = call.name,
            resultJson = JSONObject().put("status", "validation_error").put("error", msg),
            humanSummary = "⚠️ $msg"
        )

        fun resolveStrictTaskId(obj: JSONObject): String? {
            return obj.optString("task_id", "").trim()
                .ifBlank { obj.optString("taskId", "").trim() }
                .takeIf { it.isNotEmpty() && it != "null" }
        }

        fun parseRepeatDays(obj: JSONObject): List<String> {
            val arr = obj.optJSONArray("repeat") ?: return emptyList()
            val valid = setOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
            return (0 until arr.length()).mapNotNull { idx ->
                arr.optString(idx, "").trim().uppercase(Locale.ENGLISH).takeIf { it in valid }
            }.distinct()
        }

        fun validateDateAndTime(obj: JSONObject): String? {
            if (obj.has("dueDateIso") && !obj.isNull("dueDateIso")) {
                val iso = obj.optString("dueDateIso", "").trim()
                if (iso.isNotEmpty() && iso != "null" && !iso.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                    return "Invalid dueDateIso '$iso'. Must strictly match YYYY-MM-DD."
                }
            }
            if (obj.has("reminderTime") && !obj.isNull("reminderTime")) {
                val rt = obj.optString("reminderTime", "").trim()
                if (rt.isNotEmpty() && rt != "null" && !rt.equals("NONE", ignoreCase = true)) {
                    val m = Regex("^(\\d{1,2}):(\\d{2})$").find(rt)
                    val hh = m?.groupValues?.get(1)?.toIntOrNull()
                    val mm = m?.groupValues?.get(2)?.toIntOrNull()
                    if (hh == null || mm == null || hh !in 0..23 || mm !in 0..59) {
                        return "Invalid reminderTime '$rt'. Must strictly match 24h HH:mm (00:00..23:59)."
                    }
                }
            }
            if (obj.has("estimatedPomodoros") && !obj.isNull("estimatedPomodoros")) {
                val p = obj.optInt("estimatedPomodoros", -1)
                if (p !in 1..20) {
                    return "Invalid estimatedPomodoros '$p'. Must be an integer between 1 and 20."
                }
            }
            return null
        }

        fun checkTimeConflict(dueEpochDay: Long?, reminderHhMm: String?, ignoreTaskId: String? = null): String? {
            if (dueEpochDay == null || reminderHhMm.isNullOrBlank() || reminderHhMm == "NONE") return null
            val parts = reminderHhMm.split(":")
            val targetMins = (parts.getOrNull(0)?.toIntOrNull() ?: return null) * 60 +
                (parts.getOrNull(1)?.toIntOrNull() ?: return null)

            val sameDayTasks = snapshotState.tasks.filter {
                !it.isCompleted && it.id != ignoreTaskId && it.dueDateEpochDay == dueEpochDay && !it.reminderTime.isNullOrBlank()
            }
            val conflicting = sameDayTasks.firstOrNull { t ->
                val tp = t.reminderTime!!.split(":")
                val m = (tp.getOrNull(0)?.toIntOrNull() ?: -999) * 60 + (tp.getOrNull(1)?.toIntOrNull() ?: 0)
                kotlin.math.abs(m - targetMins) < 30
            } ?: return null

            // Suggest 2 free 1-hour slots
            val busyHours = sameDayTasks.mapNotNull { it.reminderTime?.substringBefore(":")?.toIntOrNull() }.toSet()
            val freeSlots = (8..21).filter { it !in busyHours }.take(2).map { String.format(Locale.ENGLISH, "%02d:00", it) }
            return "Time conflict at $reminderHhMm with '${conflicting.title}'. Free slots: ${freeSlots.joinToString(", ")}."
        }

        return when (call.name) {
            "addTask" -> {
                validateDateAndTime(args)?.let { return validationError(it) }
                val title = args.optString("title", "").trim()
                if (title.isEmpty()) return validationError("Task title cannot be empty.")
                val estPoms = args.optInt("estimatedPomodoros", 1).coerceIn(1, 20)
                val reminder = args.optString("reminderTime", "").trim().takeIf { it.isNotEmpty() && it != "null" && it != "NONE" }
                val normalizedRem = normalizeReminderTime(reminder)
                val project = args.optString("project", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                val tag = args.optString("tag", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                val dueEpochDay = resolveDueDateEpochDay(args) ?: DateUtils.epochDayFromMillis(System.currentTimeMillis())
                val priority = parsePriority(args.optString("priority", "NONE"))
                val notes = args.optString("notes", "").trim().takeIf { it != "null" }.orEmpty()
                val repeatDays = parseRepeatDays(args)
                val conflict = checkTimeConflict(dueEpochDay, normalizedRem)

                val res = executor.executeAddTask(
                    title = title,
                    estimatedPomodoros = estPoms,
                    reminderTime = normalizedRem,
                    projectQuery = project,
                    tagQuery = tag,
                    dueDateEpochDay = dueEpochDay,
                    priority = priority,
                    notes = notes,
                    repeatDays = repeatDays
                )
                if (conflict != null) {
                    res.resultJson.put("timeConflictWarning", conflict)
                }
                res
            }

            "addTasks" -> {
                val arr = args.optJSONArray("tasks") ?: return validationError("Missing 'tasks' array.")
                val summaries = mutableListOf<String>()
                val warnings = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    validateDateAndTime(item)?.let { return validationError("tasks[$i]: $it") }
                    val title = item.optString("title", "").trim()
                    if (title.isEmpty()) return validationError("tasks[$i]: title cannot be empty.")
                    val estPoms = item.optInt("estimatedPomodoros", 1).coerceIn(1, 20)
                    val rem = normalizeReminderTime(item.optString("reminderTime", "").trim().takeIf { it.isNotEmpty() && it != "null" && it != "NONE" })
                    val due = resolveDueDateEpochDay(item) ?: DateUtils.epochDayFromMillis(System.currentTimeMillis())
                    val prio = parsePriority(item.optString("priority", "NONE"))
                    val proj = item.optString("project", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                    val notes = item.optString("notes", "").trim().takeIf { it != "null" }.orEmpty()
                    val repeatDays = parseRepeatDays(item)
                    checkTimeConflict(due, rem)?.let { warnings.add(it) }
                    val r = executor.executeAddTask(title, estPoms, rem, proj, null, due, prio, notes, repeatDays)
                    summaries.add(r.humanSummary)
                }
                TomatoToolExecutionResult(
                    functionName = "addTasks",
                    resultJson = JSONObject().put("status", "success").put("count", summaries.size).apply {
                        if (warnings.isNotEmpty()) put("timeConflictWarnings", JSONArray(warnings))
                    },
                    humanSummary = "➕ تمت إضافة ${summaries.size} مهام بنجاح"
                )
            }

            "updateTask" -> {
                validateDateAndTime(args)?.let { return validationError(it) }
                val taskId = resolveStrictTaskId(args)
                val targetTitle = args.optString("targetTitle", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                if (taskId != null && snapshotState.tasks.none { it.id == taskId }) {
                    return validationError("task_id '$taskId' not found. Call search_tasks to get a valid task_id.")
                }
                val newTitle = args.optString("newTitle", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                val estPoms = if (args.has("estimatedPomodoros") && !args.isNull("estimatedPomodoros")) {
                    args.optInt("estimatedPomodoros", 1).coerceIn(1, 20)
                } else null
                val rawReminder = if (args.has("reminderTime") && !args.isNull("reminderTime")) {
                    args.optString("reminderTime", "").trim()
                } else null
                val normalizedReminder = when {
                    rawReminder == null -> null
                    rawReminder.equals("NONE", ignoreCase = true) || rawReminder.isEmpty() -> "NONE"
                    else -> normalizeReminderTime(rawReminder)
                }
                val project = args.optString("project", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                val tag = args.optString("tag", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                val dueEpochDay = resolveDueDateEpochDay(args)
                val priority = if (args.has("priority") && !args.isNull("priority")) {
                    parsePriority(args.optString("priority", "NONE"))
                } else null
                val notes = if (args.has("notes") && !args.isNull("notes")) {
                    args.optString("notes", "").trim()
                } else null
                val repeatDays = if (args.has("repeat")) parseRepeatDays(args) else null
                val conflict = checkTimeConflict(dueEpochDay, normalizedReminder, ignoreTaskId = taskId)

                val res = executor.executeUpdateTask(
                    taskId = taskId,
                    targetTitle = targetTitle,
                    newTitle = newTitle,
                    estimatedPomodoros = estPoms,
                    reminderTime = normalizedReminder,
                    projectQuery = project,
                    tagQuery = tag,
                    dueDateEpochDay = dueEpochDay,
                    priority = priority,
                    notes = notes,
                    repeatDays = repeatDays
                )
                if (conflict != null) res.resultJson.put("timeConflictWarning", conflict)
                res
            }

            "updateTasks" -> {
                val arr = args.optJSONArray("updates") ?: return validationError("Missing 'updates' array.")
                var count = 0
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    validateDateAndTime(item)?.let { return validationError("updates[$i]: $it") }
                    val tid = resolveStrictTaskId(item) ?: return validationError("updates[$i]: task_id is required.")
                    if (snapshotState.tasks.none { it.id == tid }) {
                        return validationError("updates[$i]: task_id '$tid' not found.")
                    }
                    val subRes = dispatchToolCall(TomatoFunctionCall("updateTask", item), executor)
                    if (subRes.resultJson.optString("status") == "validation_error") return subRes
                    count++
                }
                TomatoToolExecutionResult(
                    functionName = "updateTasks",
                    resultJson = JSONObject().put("status", "success").put("updatedCount", count),
                    humanSummary = "✏️ تم تحديث $count مهام بنجاح"
                )
            }

            "completeTask" -> {
                val taskId = resolveStrictTaskId(args)
                val targetTitle = args.optString("targetTitle", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                if (taskId != null && snapshotState.tasks.none { it.id == taskId }) {
                    return validationError("task_id '$taskId' not found.")
                }
                val completed = if (args.has("completed") && !args.isNull("completed")) {
                    args.optBoolean("completed", true)
                } else true
                executor.executeCompleteTask(taskId, targetTitle, completed)
            }

            "deleteTask" -> {
                val taskId = resolveStrictTaskId(args)
                val targetTitle = args.optString("targetTitle", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                if (taskId != null && snapshotState.tasks.none { it.id == taskId }) {
                    return validationError("task_id '$taskId' not found.")
                }
                executor.executeDeleteTask(taskId, targetTitle)
            }

            "deleteTasks" -> {
                val arr = args.optJSONArray("task_ids") ?: return validationError("Missing 'task_ids' array.")
                var count = 0
                for (i in 0 until arr.length()) {
                    val tid = arr.optString(i, "").trim()
                    if (tid.isNotEmpty() && snapshotState.tasks.any { it.id == tid }) {
                        executor.executeDeleteTask(tid, null)
                        count++
                    }
                }
                TomatoToolExecutionResult(
                    functionName = "deleteTasks",
                    resultJson = JSONObject().put("status", "success").put("deletedCount", count),
                    humanSummary = "🗑️ تم حذف $count مهام"
                )
            }

            "createProject" -> {
                val name = args.optString("name", "").trim()
                if (name.isEmpty()) return validationError("Project name cannot be empty.")
                val colorHex = args.optString("colorHex", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                val folderName = args.optString("folderName", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                executor.executeCreateProject(name, colorHex, folderName)
            }

            "break_down_task" -> {
                val taskId = resolveStrictTaskId(args)
                val targetTitle = args.optString("targetTitle", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                val subtasksArr = args.optJSONArray("subtasks") ?: JSONArray()
                val subtasks = mutableListOf<String>()
                for (i in 0 until subtasksArr.length()) {
                    val s = subtasksArr.optString(i, "").trim()
                    if (s.isNotEmpty()) subtasks.add(s)
                }
                executor.executeBreakDownTask(taskId, targetTitle, subtasks)
            }

            "start_pomodoro" -> {
                val taskId = resolveStrictTaskId(args)
                val durationMinutes = if (args.has("durationMinutes") && !args.isNull("durationMinutes")) {
                    args.optInt("durationMinutes", 25).coerceIn(1, 120)
                } else null
                val taskTitle = args.optString("taskTitle", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                executor.executeStartPomodoro(durationMinutes, taskTitle, taskId)
            }

            "save_user_rule" -> {
                val rule = args.optString("rule", "").trim()
                if (rule.isEmpty()) return validationError("Rule text cannot be empty.")
                executor.executeSaveUserRule(rule)
            }

            "search_tasks" -> {
                val projQuery = args.optString("project", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                val dateRange = args.optString("date_range", "ALL").trim().uppercase(Locale.ENGLISH)
                val statusFilter = args.optString("status", "ACTIVE").trim().uppercase(Locale.ENGLISH)
                val todayEpoch = DateUtils.epochDayFromMillis(System.currentTimeMillis())
                val projIds = if (projQuery != null) {
                    snapshotState.projects.filter { it.name.contains(projQuery, ignoreCase = true) }.map { it.id }.toSet()
                } else null
                val projectsById = snapshotState.projects.associateBy { it.id }
                val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply { timeZone = TimeZone.getTimeZone("UTC") }

                val matched = snapshotState.tasks.filter { t ->
                    val statusOk = when (statusFilter) {
                        "ACTIVE" -> !t.isCompleted
                        "COMPLETED" -> t.isCompleted
                        else -> true
                    }
                    val projOk = projIds == null || (t.projectId != null && t.projectId in projIds)
                    val dateOk = when (dateRange) {
                        "TODAY" -> t.dueDateEpochDay == todayEpoch
                        "TOMORROW" -> t.dueDateEpochDay == todayEpoch + 1
                        "OVERDUE" -> !t.isCompleted && t.dueDateEpochDay != null && t.dueDateEpochDay < todayEpoch
                        "UPCOMING" -> t.dueDateEpochDay != null && t.dueDateEpochDay > todayEpoch
                        else -> true
                    }
                    statusOk && projOk && dateOk
                }.take(30)

                val resultsArr = JSONArray()
                matched.forEach { t ->
                    resultsArr.put(
                        JSONObject().apply {
                            put("task_id", t.id)
                            put("title", t.title)
                            put("completed", t.isCompleted)
                            put("estimatedPomodoros", t.estimatedPomodoros)
                            put("completedPomodoros", t.completedPomodoros)
                            put("priority", t.priority.name)
                            put("project", t.projectId?.let { projectsById[it]?.name } ?: "Inbox")
                            put("dueDateIso", t.dueDateEpochDay?.let { dateFmt.format(Date(DateUtils.millisFromEpochDay(it))) } ?: JSONObject.NULL)
                            put("reminderTime", t.reminderTime ?: JSONObject.NULL)
                            put("repeat", JSONArray(t.repeatDays))
                        }
                    )
                }
                TomatoToolExecutionResult(
                    functionName = "search_tasks",
                    resultJson = JSONObject().put("status", "success").put("count", matched.size).put("tasks", resultsArr),
                    humanSummary = "🔍 تم العثور على ${matched.size} مهام"
                )
            }

            "toggle_strict_mode" -> {
                val enabled = args.optBoolean("enabled", true)
                executor.executeToggleStrictMode(enabled)
            }

            "carry_over_unfinished" -> {
                executor.executeCarryOverUnfinished()
            }

            "get_weekly_audit_data" -> {
                val todayEpoch = DateUtils.epochDayFromMillis(System.currentTimeMillis())
                val weekStart = todayEpoch - 6
                val weekRecords = snapshotState.focusRecords.filter {
                    DateUtils.epochDayFromMillis(it.startedAtEpochMillis) >= weekStart
                }
                val totalMins = weekRecords.sumOf { it.durationMinutes }
                val totalSessions = weekRecords.size
                val postponedTasks = snapshotState.tasks.filter {
                    !it.isCompleted && it.dueDateEpochDay != null && it.dueDateEpochDay < todayEpoch
                }.map { it.title }.take(5)
                val energy = executor.getEnergyPatternSummary()

                TomatoToolExecutionResult(
                    functionName = "get_weekly_audit_data",
                    resultJson = JSONObject().apply {
                        put("status", "success")
                        put("weeklyFocusMinutes", totalMins)
                        put("weeklyPomodoroSessions", totalSessions)
                        put("bestFocusHours", energy.optString("bestFocusHours", "N/A"))
                        put("abortedSessions", energy.optInt("abortedSessions", 0))
                        put("mostPostponedTasks", JSONArray(postponedTasks))
                    },
                    humanSummary = "📊 تم جلب بيانات التقرير الأسبوعي"
                )
            }

            "reschedule_missed_tasks" -> {
                executor.executeRescheduleMissedTasks()
            }

            "trigger_mascot_state" -> {
                val stateName = args.optString("stateName", "IDLE_BREATHE").trim()
                val reactionText = args.optString("reactionText", "").trim().takeIf { it.isNotEmpty() && it != "null" }
                executor.executeTriggerMascotState(stateName, reactionText)
            }

            else -> TomatoToolExecutionResult(
                functionName = call.name,
                resultJson = JSONObject().put("status", "error").put("message", "Unknown tool ${call.name}"),
                humanSummary = "أداة غير معروفة: ${call.name}"
            )
        }
    }

    private fun resolveDueDateEpochDay(args: JSONObject): Long? {
        if (args.has("dueDateIso") && !args.isNull("dueDateIso")) {
            val iso = args.optString("dueDateIso", "").trim()
            if (iso.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                try {
                    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    val parsed = fmt.parse(iso)
                    if (parsed != null) {
                        return DateUtils.epochDayFromMillis(parsed.time)
                    }
                } catch (_: Exception) {
                }
            }
        }
        if (args.has("dueDateOffsetDays") && !args.isNull("dueDateOffsetDays")) {
            val offset = args.optInt("dueDateOffsetDays", 0)
            return DateUtils.epochDayFromMillis(System.currentTimeMillis()) + offset
        }
        return null
    }

    private fun normalizeReminderTime(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val clean = raw.trim()
        val match = Regex("(\\d{1,2}):(\\d{2})").find(clean) ?: return null
        val hour = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: return null
        val minute = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: return null
        return String.format(Locale.ENGLISH, "%02d:%02d", hour, minute)
    }

    private fun parsePriority(raw: String?): TaskPriority {
        return when (raw?.trim()?.uppercase(Locale.ENGLISH)) {
            "HIGH" -> TaskPriority.HIGH
            "MEDIUM" -> TaskPriority.MEDIUM
            "LOW" -> TaskPriority.LOW
            else -> TaskPriority.NONE
        }
    }

    private class RetryableGeminiHttpException(
        val statusCode: Int,
        override val message: String
    ) : Exception(message)

    private suspend fun executeStreamRequestWithRetry(
        apiKey: String,
        modelChain: List<DiscoveredGeminiModel>,
        payload: JSONObject,
        onTextDelta: (String) -> Unit
    ): Pair<JSONObject, DiscoveredGeminiModel> {
        val chain = modelChain.ifEmpty { defaultFallbackModels() }
        var lastError: Exception? = null

        for (model in chain) {
            for (attempt in 0..2) {
                try {
                    val json = executeStreamRequest(apiKey, model.modelId, payload, onTextDelta)
                    return json to model
                } catch (e: RetryableGeminiHttpException) {
                    lastError = e
                    if (e.statusCode == 404) {
                        // Model not found / deprecated: skip immediately to next verified model in chain
                        break
                    }
                    if ((e.statusCode == 429 || e.statusCode == 503) && attempt < 2) {
                        val backoffMs = if (attempt == 0) 1500L else 3000L
                        kotlinx.coroutines.delay(backoffMs)
                        continue
                    }
                    // Exhausted retries for this model: fall back to next model in chain
                    break
                }
            }
        }
        throw (lastError ?: Exception("تعذر الاتصال بخادم Gemini حالياً. يرجى المحاولة بعد قليل."))
    }

    private fun executeStreamRequest(
        apiKey: String,
        modelId: String,
        payload: JSONObject,
        onTextDelta: (String) -> Unit
    ): JSONObject {
        val endpoint = buildStreamEndpointUrl(modelId, apiKey)
        val url = URL(endpoint)
        val conn = (url.openConnection() as HttpsURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 25_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "text/event-stream")
        }

        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val statusCode = conn.responseCode
            if (statusCode !in 200..299) {
                val errBody = conn.errorStream?.let {
                    BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
                }.orEmpty()
                val apiErrorMsg = try {
                    JSONObject(errBody).optJSONObject("error")?.optString("message").orEmpty()
                } catch (_: Exception) {
                    ""
                }
                val friendlyError = when (statusCode) {
                    400, 401, 403 -> {
                        if (apiErrorMsg.contains("API_KEY", ignoreCase = true) ||
                            apiErrorMsg.contains("key", ignoreCase = true) ||
                            statusCode == 401 || statusCode == 403
                        ) {
                            "مفتاح Gemini API غير صالح أو غير مفعل. يرجى التأكد من المفتاح من أيقونة المفتاح بالأعلى."
                        } else {
                            "تعذر إتمام الطلب، يرجى التحقق من المدخلات أو مفتاح API."
                        }
                    }
                    404 -> "النموذج غير متاح (404)، جاري التبديل تلقائياً لنموذج آخر..."
                    429 -> "الخادم مزدحم مؤقتاً (حد الطلبات). يرجى الانتظار بضع ثوانٍ ثم المحاولة."
                    503 -> "خدمة Gemini تشهد ضغطاً مرتفعاً حالياً. يرجى المحاولة بعد قليل."
                    else -> "حدث خلل مؤقت في الاتصال بخادم Gemini ($statusCode). يرجى المحاولة لاحقاً."
                }
                if (statusCode == 404 || statusCode == 429 || statusCode == 503) {
                    throw RetryableGeminiHttpException(statusCode, friendlyError)
                }
                throw Exception(friendlyError)
            }

            val mergedParts = JSONArray()
            val textBuilder = StringBuilder()

            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val jsonStr = line.removePrefix("data:").trim()
                    if (jsonStr.isEmpty() || jsonStr == "[DONE]") continue
                    val chunk = try {
                        JSONObject(jsonStr)
                    } catch (_: Exception) {
                        continue
                    }
                    val candidates = chunk.optJSONArray("candidates") ?: continue
                    if (candidates.length() == 0) continue
                    val parts = candidates.getJSONObject(0)
                        .optJSONObject("content")
                        ?.optJSONArray("parts") ?: continue
                    for (i in 0 until parts.length()) {
                        val part = parts.getJSONObject(i)
                        if (part.has("text") && !part.isNull("text")) {
                            val delta = part.optString("text", "")
                            if (delta.isNotEmpty()) {
                                textBuilder.append(delta)
                                onTextDelta(delta)
                            }
                        }
                        if (part.has("functionCall") && !part.isNull("functionCall")) {
                            mergedParts.put(part)
                        }
                    }
                }
            }

            if (textBuilder.isNotEmpty()) {
                mergedParts.put(JSONObject().put("text", textBuilder.toString()))
            }

            val contentObj = JSONObject()
                .put("role", "model")
                .put("parts", mergedParts)

            return JSONObject().put(
                "candidates",
                JSONArray().put(JSONObject().put("content", contentObj))
            )
        } finally {
            conn.disconnect()
        }
    }
}
