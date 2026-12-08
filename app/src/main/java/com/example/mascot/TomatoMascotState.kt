package com.example.mascot

import com.example.model.AppLanguage
import com.example.model.TomatoTone
import com.example.model.UserProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 12 expressive finite states for the Living Tomato Mascot.
 */
enum class TomatoState(
    val priority: Int,
    val isLooping: Boolean,
    val maxDurationMs: Long,
    val displayLabelAr: String,
    val displayLabelEn: String
) {
    IDLE_BREATHE(
        priority = 1,
        isLooping = true,
        maxDurationMs = 0L,
        displayLabelAr = "تنفس هادئ (افتراضي)",
        displayLabelEn = "Idle Breathe"
    ),
    PEEK_EDGE(
        priority = 3,
        isLooping = false,
        maxDurationMs = 3000L,
        displayLabelAr = "إطلالة فضولية",
        displayLabelEn = "Peek Edge"
    ),
    CELEBRATE_CLAP(
        priority = 6,
        isLooping = false,
        maxDurationMs = 2200L,
        displayLabelAr = "تصفيق احتفالي",
        displayLabelEn = "Celebrate Clap"
    ),
    EPIC_VICTORY(
        priority = 8,
        isLooping = false,
        maxDurationMs = 3000L,
        displayLabelAr = "نصر أسطوري",
        displayLabelEn = "Epic Victory"
    ),
    FURIOUS_SHAKE(
        priority = 7,
        isLooping = false,
        maxDurationMs = 2500L,
        displayLabelAr = "غضب واهتزاز",
        displayLabelEn = "Furious Shake"
    ),
    DEEP_FOCUS(
        priority = 5,
        isLooping = true,
        maxDurationMs = 0L,
        displayLabelAr = "تركيز عميق",
        displayLabelEn = "Deep Focus"
    ),
    SQUASH_POKE(
        priority = 7,
        isLooping = false,
        maxDurationMs = 550L,
        displayLabelAr = "ضغطة جيلي",
        displayLabelEn = "Squash Poke"
    ),
    THINKING_AI(
        priority = 6,
        isLooping = false,
        maxDurationMs = 10_000L,
        displayLabelAr = "تفكير الذكاء الاصطناعي",
        displayLabelEn = "Thinking AI"
    ),
    SLEEPY_DOZE(
        priority = 2,
        isLooping = true,
        maxDurationMs = 0L,
        displayLabelAr = "نعاس الليل",
        displayLabelEn = "Sleepy Doze"
    ),
    SAD_MELT(
        priority = 4,
        isLooping = false,
        maxDurationMs = 2500L,
        displayLabelAr = "حزن وذوبان",
        displayLabelEn = "Sad Melt"
    ),
    HYPED_FIRE(
        priority = 7,
        isLooping = false,
        maxDurationMs = 2500L,
        displayLabelAr = "حماس ناري",
        displayLabelEn = "Hyped Fire"
    ),
    SNEAK_HIDE(
        priority = 10,
        isLooping = true,
        maxDurationMs = 0L,
        displayLabelAr = "اختباء سريع",
        displayLabelEn = "Sneak Hide"
    );

    companion object {
        fun fromNameOrNull(raw: String?): TomatoState? {
            if (raw.isNullOrBlank()) return null
            val normalized = raw.trim().uppercase()
            return entries.find { it.name == normalized }
        }
    }
}

enum class ReactionCategory {
    TASK_DONE,
    POMODORO_DONE,
    TIMER_ABORTED,
    STREAK_HYPE,
    POKE_TAP,
    MISSED_DEADLINE,
    SLEEPY_NIGHT,
    PEEK_CURIOUS,
    FOCUS_START
}

/**
 * Hybrid Zero-Latency Engine: 54+ witty, energetic, and sarcastic micro-reactions
 * that run 100% locally offline with zero API latency.
 */
object TomatoReactionPool {
    private val taskDoneAr = listOf(
        "شغل معلمين! مهمة طارت في الهوا 🍅👏",
        "كفو! خطوة أقرب للقمة 🔥",
        "تم السحق بنجاح! اللي بعده 💪",
        "إنجاز نظيف يفتح النفس ✨",
        "الماكينة شغالة نار اليوم! 🚀",
        "يا سلام على التركيز والانضباط! 🎯"
    )
    private val taskDoneEn = listOf(
        "Crushed it! Another task bites the dust 🍅👏",
        "Clean execution! Keep that momentum rolling 🔥",
        "Boom! One step closer to unstoppable 💪",
        "Productivity level: Chef's kiss ✨",
        "You're on a roll—next target locked 🎯",
        "Pure focus magic! Let's go 🚀"
    )

    private val pomodoroDoneAr = listOf(
        "نصر أسطوري! تستاهل التاج الذهبي 👑🍅",
        "جلسة بومودورو عالمية! خد نفس وارتاح شوية 🏆",
        "تركيز فولاذي! الدماغ الآن في قمة مجده ⚡",
        "يا وحش! خلصت الجلسة بدون ما تستسلم 🔥",
        "طماطم فخورة بيك جداً! 👑✨",
        "أسطورة التركيز عادت من جديد! 🎉"
    )
    private val pomodoroDoneEn = listOf(
        "Epic victory! You earned the golden crown 👑🍅",
        "25 minutes of pure laser focus—legendary! 🏆",
        "Brainpower maxed out! Enjoy a well-earned break ⚡",
        "Zero distractions, 100% grit. Respect! 🔥",
        "Tomato is officially proud of you 👑✨",
        "Focus boss defeated! Ready for round two? 🎉"
    )

    private val timerAbortedAr = listOf(
        "أفااا! وقفت المؤقت بدري ليه؟ السوشيال ميديا نادتك؟ 😤🍅",
        "طماطم زعلانة وبتطلع دخان! ارجع ركز حالاً 🔥😠",
        "انسحاب تكتيكي ولا هروب؟ يلا نبدأ من جديد! 💢",
        "المشتتات انتصرت المرة دي... بس مش هنسيبها! 😤",
        "سلسلة التركيز بتبكي في الزاوية! ارجع بسرعة 🍅💨",
        "يا ساتر! المؤقت انكسر، نصلحه بجلسة جديدة؟ 😠"
    )
    private val timerAbortedEn = listOf(
        "Whoa! Aborted early? Did TikTok call your name? 😤🍅",
        "Steam coming out of my leaf! Get back in the zone 🔥😠",
        "Tactical retreat or distraction trap? Let's restart! 💢",
        "Distractions won this round... don't let 'em win the war! 😤",
        "Your focus streak is crying in the corner 🍅💨",
        "Abort?! My tomato blood pressure just spiked! 😠"
    )

    private val streakHypeAr = listOf(
        "سلسلة نارية! محدش يقدر يوقفك دلوقتي 🔥⭐",
        "3+ إنجازات ورا بعض! أنت في وضع الوحش 🚀",
        "طاقة خارقة! استمر على الإيقاع ده ⚡🍅",
        "نجوم في عيني من كتر الحماس! ⭐🔥",
        "ده مش تركيز، ده إعصار إنتاجية! 🌪️🔥",
        "الأسطورة بتتكتب قدامنا دلوقتي! ✨🏆"
    )
    private val streakHypeEn = listOf(
        "3+ Streak Combo! You're literally on fire 🔥⭐",
        "Beast mode unlocked! Nobody can stop you now 🚀",
        "Pure adrenaline & discipline! Keep blazing ⚡🍅",
        "I've got stars in my eyes watching you work! ⭐🔥",
        "That's not focus, that's a productivity hurricane! 🌪️",
        "Legend status loading... 99% complete! ✨🏆"
    )

    private val pokeTapAr = listOf(
        "أوتش! أنا طماطم مش كرة ضغط 🍅😆",
        "بتنغزني ليه؟ روح خلص مهمة! 😜",
        "بوووب! خد بالك لا أبقى صلصة 🍅💦",
        "هاها! دغدغتني، جاهز نركز؟ 😄",
        "نغزة خفيفة... طماطم شغالة! ⚡",
        "أيوة كده صحيني عشان ننجز! 👀"
    )
    private val pokeTapEn = listOf(
        "Boop! Hey, I'm a tomato, not a stress ball 🍅😆",
        "Poke me one more time and I'm turning into ketchup 😜",
        "Squish! Careful, I'm ripe and ready to focus 🍅💦",
        "Hehe! Need a hand or just saying hi? 😄",
        "Boing! Systems online and bouncy ⚡",
        "Alright, I'm awake! What's our next move? 👀"
    )

    private val missedDeadlineAr = listOf(
        "في مهام متأخرة بتبص لنا بحزن... نعيد جدولتها؟ 🥺🍅",
        "الورقة الخضرا دبلت من كتر التأجيل 😢",
        "بلاش تسويف! تعالى نقسم المهمة الصعبة لخطوات صغيرة 💡",
        "مهمة فاتت؟ عادي، نلمها ونبدأ صفحة جديدة 🌧️",
        "طماطم بتذوب من الزعل... خلينا ننجز مهمة واحدة بس! 🥺"
    )
    private val missedDeadlineEn = listOf(
        "Overdue tasks are staring at us... wanna reschedule? 🥺🍅",
        "My green leaf is wilting from procrastination 😢",
        "Don't sweat it—let's break the big task into tiny steps 💡",
        "Missed a deadline? Shake it off and pick one quick win 🌧️",
        "Tomato is melting... knock out just ONE task for me! 🥺"
    )

    private val sleepyNightAr = listOf(
        "الساعة اتأخرت... النوم مهم للتركيز بكرة 😴🌙",
        "ززز... حتى الطماطم محتاجة تشحن بطاريتها 💤🍅",
        "نراجع يومنا وننام بدري؟ صحتك أولاً 🌙✨",
        "عيوني بتقفل لوحدها... تصبح على إنجاز 😴"
    )
    private val sleepyNightEn = listOf(
        "Getting late... sleep is your secret productivity weapon 😴🌙",
        "Zzz... even tomatoes need to recharge 💤🍅",
        "Want a quick nightly review before bed? 🌙✨",
        "Eyelids getting heavy... rest up for tomorrow 😴"
    )

    private val peekCuriousAr = listOf(
        "أهلاً! عامل إيه في مهام النهارده؟ 👀🍅",
        "أنا هنا لو احتجت خطة سريعة أو تقسيم مهمة! ✨",
        "إيه رأيك نضرب جلسة بومودورو سريعة؟ 🎯",
        "ببص عليك بس أتأكد إنك مركز 😉🍅"
    )
    private val peekCuriousEn = listOf(
        "Psst! How's the focus going today? 👀🍅",
        "Tap me anytime for a smart plan or task breakdown! ✨",
        "Fancy a quick Pomodoro sprint right now? 🎯",
        "Just peeking in to keep you accountable 😉🍅"
    )

    private val focusStartAr = listOf(
        "نظارة التركيز اتلبست! يلا نختفي في الشغل 😎🍅",
        "وضع التركيز العميق مفعل! بالتوفيق يا بطل 🎯",
        "هدوء تام... الساحة لك الآن ⚡"
    )
    private val focusStartEn = listOf(
        "Focus shades ON! Time to lock in 😎🍅",
        "Deep Focus mode engaged! You've got this 🎯",
        "Quiet mode... go make magic happen ⚡"
    )

    private val taskDoneFr = listOf(
        "Excellent travail ! Une tâche de moins sur la liste 🍅👏",
        "Exécution impeccable ! Gardez ce rythme 🔥",
        "Bravo ! Vous avancez avec une grande discipline 💪",
        "Résultat net et précis ✨",
        "Votre concentration est remarquable aujourd'hui 🚀"
    )
    private val pomodoroDoneFr = listOf(
        "Victoire légendaire ! Vous méritez la couronne d'or 👑🍅",
        "Session Pomodoro accomplie ! Prenez un moment pour respirer 🏆",
        "Concentration d'acier ! Votre esprit est au sommet ⚡",
        "Zéro distraction, 100 % maîtrise. Respect ! 🔥"
    )
    private val timerAbortedFr = listOf(
        "Arrêt prématuré ? Ne laissez pas les distractions gagner 😤🍅",
        "Votre série de concentration vous attend, reprenez vite ! 🔥",
        "Retraite tactique ? Relançons une session dès maintenant 💢"
    )
    private val focusStartFr = listOf(
        "Lunettes de concentration activées ! Au travail 😎🍅",
        "Mode concentration profonde activé ! Bon courage 🎯",
        "Silence total... la scène est à vous ⚡"
    )

    fun pick(
        category: ReactionCategory,
        language: AppLanguage,
        userProfile: UserProfile? = null
    ): String {
        val base = when (language) {
            AppLanguage.AR -> when (category) {
                ReactionCategory.TASK_DONE -> listOf(
                    "عمل ممتاز! أُنجزت المهمة بنجاح 🍅👏",
                    "إنجاز رائع! خطوة جديدة نحو القمة 🔥",
                    "انضباط يُحتذى به، إلى المهمة التالية 💪",
                    "تنفيذ متقن يبعث على الفخر ✨",
                    "وتيرة تركيز عالية ومستمرة اليوم! 🚀",
                    "أحسنت! هكذا تُصنع النتائج العظيمة 🎯"
                )
                ReactionCategory.POMODORO_DONE -> listOf(
                    "نصر مستحق! تستحق وسام التركيز اليوم 👑🍅",
                    "جلسة بومودورو متكاملة! التقط أنفاسك واسترح قليلاً 🏆",
                    "تركيز فولاذي! ذهنك الآن في قمة عطائه ⚡",
                    "أتممت الجلسة دون استسلام، أحسنت! 🔥"
                )
                ReactionCategory.TIMER_ABORTED -> if (userProfile?.tone == TomatoTone.STRICT) {
                    listOf(
                        "توقفت مبكراً؟ لا تدع المشتتات تهزم إرادتك! 😤🍅",
                        "الانسحاب الآن يقطع سلسلة إنجازك! عد للتركيز فوراً 🔥",
                        "لم يبقَ سوى القليل... أعد تشغيل المؤقت وأكمل ما بدأت! 💢"
                    )
                } else {
                    listOf(
                        "توقف مبكر؟ لا بأس، خذ نفساً عميقاً ولنعد معاً 🍅",
                        "المشتتات حاولت إيقافك، هل نبدأ جلسة قصيرة جديدة؟ 💪",
                        "سلسلة التركيز تنتظرك، هيا نستأنف بهدوء 🎯"
                    )
                }
                ReactionCategory.STREAK_HYPE -> streakHypeAr
                ReactionCategory.POKE_TAP -> listOf(
                    "أهلاً! أنا هنا لمساعدتك على التركيز اليوم 🍅",
                    "هل نبدأ جلسة بومودورو مركزة الآن؟ 🎯",
                    "اضغط مرتين لفتح Tomato AI والتخطيط بذكاء ✨"
                )
                ReactionCategory.MISSED_DEADLINE -> listOf(
                    "تراكمت بعض المهام الفائتة، لنرتبها بهدوء معاً 🍅",
                    "لا تقلق، يمكننا إعادة جدولة المهام المتأخرة بضغطة واحدة ✨"
                )
                ReactionCategory.SLEEPY_NIGHT -> listOf(
                    "تأخر الوقت، تذكّر أن الراحة جزء من الإنجاز 🌙",
                    "أمسية هادئة! أنجز ما تبقى ثم امنح نفسك قسطاً من النوم 😴"
                )
                ReactionCategory.PEEK_CURIOUS -> listOf(
                    "مرحباً! كيف تسير وتيرة تركيزك اليوم؟ 👀🍅",
                    "اضغط عليّ في أي وقت للحصول على خطة ذكية ✨",
                    "ما رأيك في جلسة تركيز سريعة الآن؟ 🎯"
                )
                ReactionCategory.FOCUS_START -> listOf(
                    "وضع التركيز العميق مُفعّل! لننطلق بكل همة 😎🍅",
                    "هدوء تام... الساحة لك الآن لتحقيق الإنجاز ⚡",
                    "تجاهل المشتتات، هذه الدقائق ملكك وحدك 🎯"
                )
            }
            AppLanguage.FR -> when (category) {
                ReactionCategory.TASK_DONE -> taskDoneFr
                ReactionCategory.POMODORO_DONE -> pomodoroDoneFr
                ReactionCategory.TIMER_ABORTED -> timerAbortedFr
                ReactionCategory.STREAK_HYPE -> listOf("Série en feu ! Continuez ainsi 🔥⭐", "Mode concentration maximale activé 🚀")
                ReactionCategory.POKE_TAP -> listOf("Salut ! Prêt pour une session productive ? 🍅", "Double-cliquez pour ouvrir Tomato AI ✨")
                ReactionCategory.MISSED_DEADLINE -> listOf("Quelques tâches en retard — réorganisons-les ensemble 🍅")
                ReactionCategory.SLEEPY_NIGHT -> listOf("Il se fait tard, pensez aussi à vous reposer 🌙")
                ReactionCategory.PEEK_CURIOUS -> listOf("Coucou ! Comment avance votre concentration aujourd'hui ? 👀🍅")
                ReactionCategory.FOCUS_START -> focusStartFr
            }
            AppLanguage.EN -> when (category) {
                ReactionCategory.TASK_DONE -> taskDoneEn
                ReactionCategory.POMODORO_DONE -> pomodoroDoneEn
                ReactionCategory.TIMER_ABORTED -> timerAbortedEn
                ReactionCategory.STREAK_HYPE -> streakHypeEn
                ReactionCategory.POKE_TAP -> pokeTapEn
                ReactionCategory.MISSED_DEADLINE -> missedDeadlineEn
                ReactionCategory.SLEEPY_NIGHT -> sleepyNightEn
                ReactionCategory.PEEK_CURIOUS -> peekCuriousEn
                ReactionCategory.FOCUS_START -> focusStartEn
            }
        }.random()

        val name = userProfile?.name?.trim().orEmpty()
        return if (name.isNotEmpty() && (category == ReactionCategory.POMODORO_DONE || category == ReactionCategory.FOCUS_START)) {
            when (language) {
                AppLanguage.AR -> "$name — $base"
                AppLanguage.FR -> "$name, $base"
                AppLanguage.EN -> "$name, $base"
            }
        } else {
            base
        }
    }
}

data class LivingTomatoUiState(
    val state: TomatoState = TomatoState.IDLE_BREATHE,
    val speechBubbleText: String? = null,
    val isHiddenByContext: Boolean = false,
    val transitionId: Long = 0L,
    val lastWatchdogResetAt: Long = 0L,
    val stateStartedAt: Long = System.currentTimeMillis()
)

/**
 * Single-instance finite state machine with:
 * - Priority Queue & Clean Interruption (cancels active timers before transitioning)
 * - Hard Watchdog Timeout (max 3.5s for non-looping states, 10s for THINKING_AI)
 * - Safe-Zone & Keyboard/Modal Awareness (auto-triggers SNEAK_HIDE)
 */
class LivingTomatoController(
    private val scope: CoroutineScope
) {
    private val _uiState = MutableStateFlow(LivingTomatoUiState())
    val uiState: StateFlow<LivingTomatoUiState> = _uiState.asStateFlow()

    private var watchdogJob: Job? = null
    private var bubbleDismissJob: Job? = null
    private var baseLoopState: TomatoState = TomatoState.IDLE_BREATHE
    private var isContextBlocked: Boolean = false

    /**
     * Updates the resting/looping baseline state (e.g., DEEP_FOCUS during active timer,
     * SLEEPY_DOZE late at night, or IDLE_BREATHE otherwise).
     */
    fun setBaseLoopState(loopState: TomatoState) {
        if (!loopState.isLooping || loopState == TomatoState.SNEAK_HIDE) return
        baseLoopState = loopState
        val current = _uiState.value.state
        if (!isContextBlocked && current.isLooping && current != loopState) {
            transitionInternal(loopState, speechText = null, force = true)
        }
    }

    /**
     * Auto-triggers SNEAK_HIDE when keyboard or a blocking modal opens,
     * and restores the base state when closed.
     */
    fun setContextBlocked(blocked: Boolean) {
        if (isContextBlocked == blocked) return
        isContextBlocked = blocked
        if (blocked) {
            watchdogJob?.cancel()
            bubbleDismissJob?.cancel()
            _uiState.update {
                it.copy(
                    state = TomatoState.SNEAK_HIDE,
                    speechBubbleText = null,
                    isHiddenByContext = true,
                    transitionId = it.transitionId + 1,
                    stateStartedAt = System.currentTimeMillis()
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    state = baseLoopState,
                    isHiddenByContext = false,
                    transitionId = it.transitionId + 1,
                    stateStartedAt = System.currentTimeMillis()
                )
            }
        }
    }

    /**
     * Triggers a mascot state with priority & watchdog protection.
     */
    fun trigger(
        newState: TomatoState,
        speechText: String? = null,
        bubbleDurationMs: Long = 3500L,
        force: Boolean = false
    ) {
        if (isContextBlocked && newState != TomatoState.SNEAK_HIDE) {
            return
        }

        val current = _uiState.value.state
        if (!force && !current.isLooping && newState.priority < current.priority) {
            // Higher-priority non-looping animation is currently running; don't downgrade it.
            return
        }

        transitionInternal(newState, speechText, bubbleDurationMs, force)
    }

    fun dismissSpeechBubble() {
        bubbleDismissJob?.cancel()
        _uiState.update { it.copy(speechBubbleText = null) }
    }

    fun forceResetToIdle() {
        watchdogJob?.cancel()
        bubbleDismissJob?.cancel()
        baseLoopState = TomatoState.IDLE_BREATHE
        isContextBlocked = false
        _uiState.update {
            it.copy(
                state = TomatoState.IDLE_BREATHE,
                speechBubbleText = null,
                isHiddenByContext = false,
                transitionId = it.transitionId + 1,
                lastWatchdogResetAt = System.currentTimeMillis(),
                stateStartedAt = System.currentTimeMillis()
            )
        }
    }

    private fun transitionInternal(
        newState: TomatoState,
        speechText: String?,
        bubbleDurationMs: Long = 3500L,
        force: Boolean = false
    ) {
        // Clean interruption: cancel any active watchdog/bubble timers first
        watchdogJob?.cancel()
        if (speechText != null || force) {
            bubbleDismissJob?.cancel()
        }

        val now = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                state = newState,
                speechBubbleText = speechText ?: if (force) null else it.speechBubbleText,
                transitionId = it.transitionId + 1,
                stateStartedAt = now
            )
        }

        if (speechText != null) {
            bubbleDismissJob = scope.launch {
                delay(bubbleDurationMs.coerceIn(1500L, 6000L))
                _uiState.update { it.copy(speechBubbleText = null) }
            }
        }

        // Hard Watchdog Timeout for non-looping states
        if (!newState.isLooping && newState.maxDurationMs > 0L) {
            val hardCapMs = if (newState == TomatoState.THINKING_AI) {
                10_000L
            } else {
                newState.maxDurationMs.coerceAtMost(3500L)
            }
            watchdogJob = scope.launch {
                delay(hardCapMs)
                val targetRest = if (isContextBlocked) TomatoState.SNEAK_HIDE else baseLoopState
                _uiState.update {
                    it.copy(
                        state = targetRest,
                        transitionId = it.transitionId + 1,
                        lastWatchdogResetAt = System.currentTimeMillis(),
                        stateStartedAt = System.currentTimeMillis()
                    )
                }
            }
        }
    }
}
