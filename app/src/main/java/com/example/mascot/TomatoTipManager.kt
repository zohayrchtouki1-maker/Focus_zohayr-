package com.example.mascot

import android.content.Context
import com.example.data.FocusRepository
import com.example.model.AppLanguage

enum class PowerShortcut(val id: String) {
    SWIPE_COMPLETE("swipe_complete"),
    SWIPE_DELETE("swipe_delete"),
    LONG_PRESS_TASK("long_press_task"),
    DOUBLE_TAP_TASK("double_tap_task"),
    LONG_PRESS_FAB("long_press_fab"),
    TIMER_CIRCLE("timer_circle")
}

object TomatoTipManager {
    private const val KEY_USED_SHORTCUTS = "tomato_used_shortcuts_set"
    private const val KEY_SHOWN_TIPS = "tomato_shown_tips_set"

    @Volatile
    private var tipShownThisSession = false

    private fun prefs(context: Context) =
        context.getSharedPreferences(FocusRepository.PREFS_NAME, Context.MODE_PRIVATE)

    fun markShortcutUsed(context: Context, shortcut: PowerShortcut) {
        val p = prefs(context)
        val current = p.getStringSet(KEY_USED_SHORTCUTS, emptySet()).orEmpty().toMutableSet()
        if (current.add(shortcut.id)) {
            p.edit().putStringSet(KEY_USED_SHORTCUTS, current).apply()
        }
    }

    fun pickNextTipIfAllowed(context: Context, language: AppLanguage): String? {
        if (tipShownThisSession) return null
        val p = prefs(context)
        val used = p.getStringSet(KEY_USED_SHORTCUTS, emptySet()).orEmpty()
        val shown = p.getStringSet(KEY_SHOWN_TIPS, emptySet()).orEmpty()

        val candidate = PowerShortcut.entries.firstOrNull { !used.contains(it.id) && !shown.contains(it.id) }
            ?: PowerShortcut.entries.firstOrNull { !used.contains(it.id) }
            ?: return null

        tipShownThisSession = true
        val updatedShown = shown.toMutableSet().apply { add(candidate.id) }
        p.edit().putStringSet(KEY_SHOWN_TIPS, updatedShown).apply()

        return tipText(candidate, language)
    }

    private fun tipText(shortcut: PowerShortcut, language: AppLanguage): String = when (language) {
        AppLanguage.AR -> when (shortcut) {
            PowerShortcut.SWIPE_COMPLETE -> "تلميح سريع: اسحب المهمة لليمين لإنجازها فوراً، أو لليسار لحذفها مع إمكانية التراجع!"
            PowerShortcut.SWIPE_DELETE -> "تلميح سريع: سحب المهمة لليسار يحذفها بسرعة مع زر «تراجع» لمدة ٤ ثوانٍ."
            PowerShortcut.LONG_PRESS_TASK -> "تلميح سريع: اضغط مطوّلاً على أي مهمة لفتح قائمة الإجراءات السريعة وتغيير الأولوية."
            PowerShortcut.DOUBLE_TAP_TASK -> "تلميح سريع: انقر مرتين على أي مهمة لبدء جلسة بومودورو لها فوراً!"
            PowerShortcut.LONG_PRESS_FAB -> "تلميح سريع: اضغط مطوّلاً على زر (+) لفتح القائمة السريعة لبدء جلسة أو سؤال Tomato AI."
            PowerShortcut.TIMER_CIRCLE -> "تلميح سريع: اضغط على دائرة المؤقت للتشغيل أو الإيقاف المؤقت، واستخدم +5 د و -5 د للتعديل السريع."
        }
        AppLanguage.FR -> when (shortcut) {
            PowerShortcut.SWIPE_COMPLETE -> "Astuce : glissez une tâche vers la droite pour la terminer immédiatement !"
            PowerShortcut.SWIPE_DELETE -> "Astuce : glissez vers la gauche pour supprimer avec option Annuler."
            PowerShortcut.LONG_PRESS_TASK -> "Astuce : appuyez longuement sur une tâche pour ouvrir le menu rapide."
            PowerShortcut.DOUBLE_TAP_TASK -> "Astuce : double-cliquez sur une tâche pour lancer directement un Pomodoro !"
            PowerShortcut.LONG_PRESS_FAB -> "Astuce : appuyez longuement sur (+) pour le menu d'actions rapides."
            PowerShortcut.TIMER_CIRCLE -> "Astuce : touchez le cercle du minuteur pour lancer/mettre en pause ou ajuster de ±5 min."
        }
        AppLanguage.EN -> when (shortcut) {
            PowerShortcut.SWIPE_COMPLETE -> "Quick tip: Swipe any task right to complete it instantly, or left to delete with Undo!"
            PowerShortcut.SWIPE_DELETE -> "Quick tip: Swipe a task left to delete it with a 4-second Undo snackbar."
            PowerShortcut.LONG_PRESS_TASK -> "Quick tip: Long-press any task to open quick actions, cycle priority, or split with AI!"
            PowerShortcut.DOUBLE_TAP_TASK -> "Quick tip: Double-tap any task to launch a Pomodoro session immediately!"
            PowerShortcut.LONG_PRESS_FAB -> "Quick tip: Long-press the (+) button for a speed-dial to Quick Focus or Tomato AI."
            PowerShortcut.TIMER_CIRCLE -> "Quick tip: Tap the timer circle to Play/Pause, or use +5m / -5m chips on the fly."
        }
    }
}
