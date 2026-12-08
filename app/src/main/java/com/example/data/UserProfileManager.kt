package com.example.data

import android.content.Context
import com.example.model.AppLanguage
import com.example.model.TomatoTone
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Calendar

data class AvatarCategory(
    val id: String,
    val title: String,
    val emojis: List<String>
)

object UserProfileManager {
    private const val KEY_ONBOARDING_DONE = "has_completed_onboarding"
    private const val KEY_USER_NAME = "user_profile_name"
    private const val KEY_USER_AVATAR = "user_profile_avatar"
    private const val KEY_USER_ROLE = "user_profile_role"
    private const val KEY_USER_FIELD = "user_profile_field"
    private const val KEY_USER_PEAK_TIME = "user_profile_peak_time"
    private const val KEY_USER_GOAL = "user_profile_goal"
    private const val KEY_USER_TONE = "user_profile_tone"
    private const val KEY_GREETING_DISMISSED_DAY = "home_greeting_dismissed_day"

    private fun prefs(context: Context) =
        context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)

    fun loadProfile(context: Context): UserProfile {
        val p = prefs(context)
        val toneName = p.getString(KEY_USER_TONE, TomatoTone.FRIENDLY.name) ?: TomatoTone.FRIENDLY.name
        val tone = runCatching { TomatoTone.valueOf(toneName) }.getOrDefault(TomatoTone.FRIENDLY)
        return UserProfile(
            name = p.getString(KEY_USER_NAME, "")?.trim().orEmpty(),
            avatarEmoji = p.getString(KEY_USER_AVATAR, "🍅")?.takeIf { it.isNotBlank() } ?: "🍅",
            role = p.getString(KEY_USER_ROLE, "")?.trim().orEmpty(),
            field = p.getString(KEY_USER_FIELD, "")?.trim().orEmpty(),
            peakTime = p.getString(KEY_USER_PEAK_TIME, "")?.trim().orEmpty(),
            goal = p.getString(KEY_USER_GOAL, "")?.trim().orEmpty(),
            tone = tone,
            hasCompletedOnboarding = p.getBoolean(KEY_ONBOARDING_DONE, false)
        )
    }

    fun saveProfile(context: Context, profile: UserProfile) {
        prefs(context).edit()
            .putBoolean(KEY_ONBOARDING_DONE, profile.hasCompletedOnboarding)
            .putString(KEY_USER_NAME, profile.name.trim())
            .putString(KEY_USER_AVATAR, profile.avatarEmoji.ifBlank { "🍅" })
            .putString(KEY_USER_ROLE, profile.role.trim())
            .putString(KEY_USER_FIELD, profile.field.trim())
            .putString(KEY_USER_PEAK_TIME, profile.peakTime.trim())
            .putString(KEY_USER_GOAL, profile.goal.trim())
            .putString(KEY_USER_TONE, profile.tone.name)
            .apply()
    }

    fun markOnboardingCompleted(context: Context, completed: Boolean = true) {
        prefs(context).edit().putBoolean(KEY_ONBOARDING_DONE, completed).apply()
    }

    fun isGreetingDismissedToday(context: Context): Boolean {
        val today = DateUtils.todayEpochDay()
        return prefs(context).getLong(KEY_GREETING_DISMISSED_DAY, -1L) == today
    }

    fun dismissGreetingToday(context: Context) {
        val today = DateUtils.todayEpochDay()
        prefs(context).edit().putLong(KEY_GREETING_DISMISSED_DAY, today).apply()
    }

    suspend fun checkAndRestoreProfileFromFirestore(
        uid: String,
        fallbackDisplayName: String?
    ): Pair<Boolean, UserProfile?> = withContext(Dispatchers.IO) {
        try {
            val db = FirebaseFirestore.getInstance()
            val userDoc = db.collection("users").document(uid).get().await()
            val tasksSnap = db.collection("users").document(uid).collection("tasks").limit(1).get().await()

            var profileSnapData: Map<String, Any>? = null
            try {
                val profDoc = db.collection("users").document(uid).collection("profile").document("main").get().await()
                if (profDoc.exists()) {
                    profileSnapData = profDoc.data
                }
            } catch (_: Throwable) {
                // Firestore rules may restrict profile subcollection; fall back to root user doc
            }

            val isReturning = userDoc.exists() || !tasksSnap.isEmpty || profileSnapData != null
            if (!isReturning) {
                return@withContext false to null
            }

            val restoredName = (profileSnapData?.get("name") as? String)
                ?.takeIf { it.isNotBlank() }
                ?: userDoc.getString("displayName")?.takeIf { it.isNotBlank() }
                ?: fallbackDisplayName?.takeIf { it.isNotBlank() }
                ?: ""

            val restoredAvatar = (profileSnapData?.get("avatarEmoji") as? String)
                ?.takeIf { it.isNotBlank() }
                ?: "🍅"

            val restoredRole = (profileSnapData?.get("role") as? String).orEmpty()
            val restoredField = (profileSnapData?.get("field") as? String).orEmpty()
            val restoredPeak = (profileSnapData?.get("peakTime") as? String).orEmpty()
            val restoredGoal = (profileSnapData?.get("goal") as? String).orEmpty()
            val toneRaw = (profileSnapData?.get("tone") as? String).orEmpty()
            val restoredTone = runCatching { TomatoTone.valueOf(toneRaw) }.getOrDefault(TomatoTone.FRIENDLY)

            val restored = UserProfile(
                name = restoredName,
                avatarEmoji = restoredAvatar,
                role = restoredRole,
                field = restoredField,
                peakTime = restoredPeak,
                goal = restoredGoal,
                tone = restoredTone,
                hasCompletedOnboarding = true
            )
            true to restored
        } catch (_: Throwable) {
            false to null
        }
    }

    suspend fun saveProfileToFirestore(uid: String, profile: UserProfile) = withContext(Dispatchers.IO) {
        try {
            val db = FirebaseFirestore.getInstance()
            val now = System.currentTimeMillis()
            if (profile.name.isNotBlank()) {
                val rootUpdate = hashMapOf<String, Any>(
                    "uid" to uid,
                    "displayName" to profile.name.take(256),
                    "updatedAtEpochMillis" to now
                )
                db.collection("users").document(uid).set(rootUpdate, SetOptions.merge()).await()
            }
            try {
                val profileData = hashMapOf<String, Any>(
                    "name" to profile.name,
                    "avatarEmoji" to profile.avatarEmoji,
                    "role" to profile.role,
                    "field" to profile.field,
                    "peakTime" to profile.peakTime,
                    "goal" to profile.goal,
                    "tone" to profile.tone.name,
                    "updatedAtEpochMillis" to now
                )
                db.collection("users").document(uid).collection("profile").document("main")
                    .set(profileData, SetOptions.merge()).await()
            } catch (_: Throwable) {
                // Gracefully ignore if profile subcollection is not yet permitted in rules
            }
        } catch (_: Throwable) {
            // Offline or unconfigured Firebase
        }
    }

    fun getTimeOfDayGreeting(name: String, language: AppLanguage): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val displayName = name.trim()
        val hasName = displayName.isNotEmpty()

        return when (language) {
            AppLanguage.AR -> when {
                hour in 5..11 -> if (hasName) "صباح الخير يا $displayName!" else "صباح الخير!"
                hour in 12..17 -> if (hasName) "مساء الخير يا $displayName!" else "طاب مساؤك!"
                else -> if (hasName) "أمسية هادئة يا $displayName!" else "أمسية تركيز هادئة!"
            }
            AppLanguage.FR -> when {
                hour in 5..11 -> if (hasName) "Bonjour, $displayName !" else "Bonjour !"
                hour in 12..17 -> if (hasName) "Bon après-midi, $displayName !" else "Bon après-midi !"
                else -> if (hasName) "Bonsoir, $displayName !" else "Bonsoir !"
            }
            AppLanguage.EN -> when {
                hour in 5..11 -> if (hasName) "Good morning, $displayName!" else "Good morning!"
                hour in 12..17 -> if (hasName) "Good afternoon, $displayName!" else "Good afternoon!"
                else -> if (hasName) "Good evening, $displayName!" else "Good evening!"
            }
        }
    }

    fun getAvatarCategories(language: AppLanguage): List<AvatarCategory> = when (language) {
        AppLanguage.AR -> listOf(
            AvatarCategory("focus", "التركيز والطماطم", listOf("🍅", "🎯", "🔥", "⚡", "⏱️", "🏆")),
            AvatarCategory("study", "الدراسة والعمل", listOf("📚", "🧠", "💻", "🎓", "✍️", "🚀")),
            AvatarCategory("animals", "الحيوانات", listOf("🦉", "🦊", "🐺", "🐱", "🦁", "🐼")),
            AvatarCategory("special", "رموز مميزة", listOf("👑", "🥷", "👾", "🤖", "😎", "🌟"))
        )
        AppLanguage.FR -> listOf(
            AvatarCategory("focus", "Concentration & Tomate", listOf("🍅", "🎯", "🔥", "⚡", "⏱️", "🏆")),
            AvatarCategory("study", "Études & Travail", listOf("📚", "🧠", "💻", "🎓", "✍️", "🚀")),
            AvatarCategory("animals", "Animaux", listOf("🦉", "🦊", "🐺", "🐱", "🦁", "🐼")),
            AvatarCategory("special", "Symboles spéciaux", listOf("👑", "🥷", "👾", "🤖", "😎", "🌟"))
        )
        AppLanguage.EN -> listOf(
            AvatarCategory("focus", "Focus & Tomato", listOf("🍅", "🎯", "🔥", "⚡", "⏱️", "🏆")),
            AvatarCategory("study", "Study & Work", listOf("📚", "🧠", "💻", "🎓", "✍️", "🚀")),
            AvatarCategory("animals", "Animals", listOf("🦉", "🦊", "🐺", "🐱", "🦁", "🐼")),
            AvatarCategory("special", "Special Badges", listOf("👑", "🥷", "👾", "🤖", "😎", "🌟"))
        )
    }
}
