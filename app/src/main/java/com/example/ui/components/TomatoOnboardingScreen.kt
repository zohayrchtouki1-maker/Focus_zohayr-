package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mascot.LivingTomatoCanvas
import com.example.mascot.TomatoState
import com.example.model.AppLanguage
import com.example.model.TomatoTone
import com.example.model.UserProfile
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.ForestEmerald

private fun Context.findOnboardingActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TomatoOnboardingScreen(
    currentLanguage: AppLanguage,
    initialProfile: UserProfile,
    isSigningIn: Boolean,
    authWelcomeMessage: String?,
    isReturningUser: Boolean?,
    onSelectLanguage: (AppLanguage) -> Unit,
    onStartGoogleSignIn: (Activity, UserProfile, (Intent) -> Unit) -> Unit,
    onLegacyGoogleSignInResult: (Intent?, UserProfile) -> Unit,
    onCompleteOnboarding: (UserProfile) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var step by remember { mutableIntStateOf(1) }
    var languageSelectedOnce by remember { mutableStateOf(false) }

    var name by remember(initialProfile.name) { mutableStateOf(initialProfile.name) }
    var role by remember(initialProfile.role) { mutableStateOf(initialProfile.role.ifBlank { "STUDENT" }) }
    var field by remember(initialProfile.field) { mutableStateOf(initialProfile.field) }
    var peakTime by remember(initialProfile.peakTime) { mutableStateOf(initialProfile.peakTime.ifBlank { "MORNING" }) }
    var goal by remember(initialProfile.goal) { mutableStateOf(initialProfile.goal.ifBlank { "DEEP_FOCUS" }) }
    var tone by remember(initialProfile.tone) { mutableStateOf(initialProfile.tone) }

    val legacyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val draft = UserProfile(
            name = name.trim(),
            avatarEmoji = initialProfile.avatarEmoji,
            role = role,
            field = field.trim(),
            peakTime = peakTime,
            goal = goal,
            tone = tone,
            hasCompletedOnboarding = false
        )
        onLegacyGoogleSignInResult(result.data, draft)
    }

    val tomatoState = when {
        authWelcomeMessage != null && isReturningUser == true -> TomatoState.CELEBRATE_CLAP
        authWelcomeMessage != null && isReturningUser == false -> TomatoState.EPIC_VICTORY
        step == 1 && languageSelectedOnce -> TomatoState.CELEBRATE_CLAP
        step == 1 -> TomatoState.PEEK_EDGE
        step == 2 -> TomatoState.IDLE_BREATHE
        step == 3 -> TomatoState.THINKING_AI
        step == 4 -> TomatoState.HYPED_FIRE
        else -> TomatoState.IDLE_BREATHE
    }

    val bubbleText = when {
        authWelcomeMessage != null -> authWelcomeMessage
        step == 1 -> when (currentLanguage) {
            AppLanguage.AR -> "مرحباً بك في TOFO! اختر لغتك المفضلة لنبدأ رحلة التركيز."
            AppLanguage.FR -> "Bienvenue sur TOFO ! Choisissez votre langue pour commencer."
            AppLanguage.EN -> "Welcome to TOFO! Pick your preferred language to begin."
        }
        step == 2 -> when (currentLanguage) {
            AppLanguage.AR -> "ما هو الاسم الذي تفضل أن أناديك به؟"
            AppLanguage.FR -> "Quel nom préférez-vous que j'utilise pour vous appeler ?"
            AppLanguage.EN -> "What name would you like me to call you?"
        }
        step == 3 -> when (currentLanguage) {
            AppLanguage.AR -> "أخبرني قليلاً عنك لأخصص لك نصائح التركيز!"
            AppLanguage.FR -> "Parlez-moi un peu de vous pour personnaliser vos conseils !"
            AppLanguage.EN -> "Tell me a bit about yourself so I can tailor your focus tips!"
        }
        step == 4 -> when (currentLanguage) {
            AppLanguage.AR -> "لنضبط إيقاعك اليومي وأسلوب تحفيزي لك!"
            AppLanguage.FR -> "Réglons votre rythme quotidien et mon style de coaching !"
            AppLanguage.EN -> "Let's tune your daily rhythm and my coaching style!"
        }
        else -> when (currentLanguage) {
            AppLanguage.AR -> "احفظ تقدمك سحابياً مع Google، أو ابدأ مباشرة وقم بالمزامنة لاحقاً."
            AppLanguage.FR -> "Sauvegardez votre progression avec Google, ou commencez tout de suite."
            AppLanguage.EN -> "Sync your progress safely with Google, or start right away and link later."
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = step / 5f,
        label = "onboarding_progress"
    )

    fun buildDraftProfile(completed: Boolean): UserProfile = UserProfile(
        name = name.trim(),
        avatarEmoji = initialProfile.avatarEmoji.ifBlank { "🍅" },
        role = role,
        field = field.trim(),
        peakTime = peakTime,
        goal = goal,
        tone = tone,
        hasCompletedOnboarding = completed
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = DarkBackground,
        contentColor = DarkTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Back button + Progress bar + Step indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 1 && authWelcomeMessage == null) {
                    IconButton(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        step -= 1
                    }) {
                        Icon(
                            imageVector = if (currentLanguage == AppLanguage.AR) Icons.AutoMirrored.Filled.ArrowForward else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = DarkTextPrimary
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = CoralPrimary,
                    trackColor = DarkSurfaceVariant
                )

                Text(
                    text = "$step/5",
                    color = DarkTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp)
                )
            }

            Spacer(Modifier.height(14.dp))

            // Living Tomato Host + Speech Bubble
            LivingTomatoCanvas(
                state = tomatoState,
                transitionId = step.toLong() + (if (languageSelectedOnce) 10L else 0L) + (if (authWelcomeMessage != null) 100L else 0L),
                size = 112.dp
            )

            Spacer(Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = DarkSurface,
                border = BorderStroke(1.dp, CoralPrimary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = bubbleText,
                    color = DarkTextPrimary,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }

            Spacer(Modifier.height(20.dp))

            // Step Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "onboarding_step"
                ) { currentStep ->
                    when (currentStep) {
                        1 -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                listOf(
                                    Triple(AppLanguage.AR, "العربية", "الواجهة العربية الفصحى"),
                                    Triple(AppLanguage.EN, "English", "Clean English interface"),
                                    Triple(AppLanguage.FR, "Français", "Interface en français")
                                ).forEach { (lang, title, subtitle) ->
                                    val selected = currentLanguage == lang
                                    OnboardingChoiceCard(
                                        title = title,
                                        subtitle = subtitle,
                                        selected = selected,
                                        icon = Icons.Default.Language,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            languageSelectedOnce = true
                                            onSelectLanguage(lang)
                                        }
                                    )
                                }
                            }
                        }

                        2 -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    singleLine = true,
                                    label = {
                                        Text(
                                            when (currentLanguage) {
                                                AppLanguage.AR -> "الاسم الأول أو اللقب"
                                                AppLanguage.FR -> "Votre prénom ou surnom"
                                                AppLanguage.EN -> "Your name or nickname"
                                            }
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = CoralPrimary)
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = CoralPrimary,
                                        unfocusedBorderColor = DarkOutline,
                                        focusedTextColor = DarkTextPrimary,
                                        unfocusedTextColor = DarkTextPrimary,
                                        focusedLabelColor = CoralPrimary,
                                        unfocusedLabelColor = DarkTextSecondary
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        3 -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val roles = listOf(
                                    Triple("STUDENT", when (currentLanguage) { AppLanguage.AR -> "طالب"; AppLanguage.FR -> "Étudiant(e)"; AppLanguage.EN -> "Student" }, Icons.Default.School),
                                    Triple("WORKER", when (currentLanguage) { AppLanguage.AR -> "أعمل"; AppLanguage.FR -> "Professionnel(le)"; AppLanguage.EN -> "Working" }, Icons.Default.Work),
                                    Triple("BOTH", when (currentLanguage) { AppLanguage.AR -> "كلاهما"; AppLanguage.FR -> "Les deux"; AppLanguage.EN -> "Both" }, Icons.Default.Person)
                                )
                                roles.forEach { (id, label, icon) ->
                                    OnboardingChoiceCard(
                                        title = label,
                                        subtitle = null,
                                        selected = role == id,
                                        icon = icon,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            role = id
                                        }
                                    )
                                }

                                OutlinedTextField(
                                    value = field,
                                    onValueChange = { field = it },
                                    singleLine = true,
                                    label = {
                                        Text(
                                            when (currentLanguage) {
                                                AppLanguage.AR -> if (role == "STUDENT") "ما هو تخصصك الدراسي؟" else "ما هو مجال عملك أو دراستك؟"
                                                AppLanguage.FR -> if (role == "STUDENT") "Quel est votre domaine d'études ?" else "Quel est votre domaine ?"
                                                AppLanguage.EN -> if (role == "STUDENT") "What is your field of study?" else "What is your field or role?"
                                            }
                                        )
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = CoralPrimary,
                                        unfocusedBorderColor = DarkOutline,
                                        focusedTextColor = DarkTextPrimary,
                                        unfocusedTextColor = DarkTextPrimary,
                                        focusedLabelColor = CoralPrimary,
                                        unfocusedLabelColor = DarkTextSecondary
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        4 -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OnboardingSectionLabel(
                                    when (currentLanguage) {
                                        AppLanguage.AR -> "وقت الذروة للتركيز"
                                        AppLanguage.FR -> "Meilleur moment de concentration"
                                        AppLanguage.EN -> "Peak Focus Time"
                                    }
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        "MORNING" to when (currentLanguage) { AppLanguage.AR -> "صباحي"; AppLanguage.FR -> "Matin"; AppLanguage.EN -> "Morning" },
                                        "NIGHT" to when (currentLanguage) { AppLanguage.AR -> "ليلي"; AppLanguage.FR -> "Soir / Nuit"; AppLanguage.EN -> "Night" },
                                        "FLEXIBLE" to when (currentLanguage) { AppLanguage.AR -> "مرن"; AppLanguage.FR -> "Flexible"; AppLanguage.EN -> "Flexible" }
                                    ).forEach { (id, label) ->
                                        OnboardingChip(label = label, selected = peakTime == id) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            peakTime = id
                                        }
                                    }
                                }

                                OnboardingSectionLabel(
                                    when (currentLanguage) {
                                        AppLanguage.AR -> "الهدف الأساسي"
                                        AppLanguage.FR -> "Objectif principal"
                                        AppLanguage.EN -> "Main Goal"
                                    }
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        "PROCRASTINATION" to when (currentLanguage) { AppLanguage.AR -> "التغلب على التسويف"; AppLanguage.FR -> "Vaincre la procrastination"; AppLanguage.EN -> "Beat Procrastination" },
                                        "EXAMS" to when (currentLanguage) { AppLanguage.AR -> "التحضير للامتحانات"; AppLanguage.FR -> "Préparer les examens"; AppLanguage.EN -> "Exam Prep" },
                                        "DEEP_FOCUS" to when (currentLanguage) { AppLanguage.AR -> "تركيز عميق"; AppLanguage.FR -> "Concentration profonde"; AppLanguage.EN -> "Deep Focus" }
                                    ).forEach { (id, label) ->
                                        OnboardingChip(label = label, selected = goal == id) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            goal = id
                                        }
                                    }
                                }

                                OnboardingSectionLabel(
                                    when (currentLanguage) {
                                        AppLanguage.AR -> "أسلوب Tomato"
                                        AppLanguage.FR -> "Ton de Tomato"
                                        AppLanguage.EN -> "Tomato Tone"
                                    }
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OnboardingChip(
                                        label = when (currentLanguage) {
                                            AppLanguage.AR -> "لطيف ومحفز ✨"
                                            AppLanguage.FR -> "Doux & Motivant ✨"
                                            AppLanguage.EN -> "Friendly & Encouraging ✨"
                                        },
                                        selected = tone == TomatoTone.FRIENDLY
                                    ) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        tone = TomatoTone.FRIENDLY
                                    }
                                    OnboardingChip(
                                        label = when (currentLanguage) {
                                            AppLanguage.AR -> "صارم وساخر 🔥"
                                            AppLanguage.FR -> "Strict & Sarcastique 🔥"
                                            AppLanguage.EN -> "Strict & Witty 🔥"
                                        },
                                        selected = tone == TomatoTone.STRICT
                                    ) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        tone = TomatoTone.STRICT
                                    }
                                }
                            }
                        }

                        else -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (authWelcomeMessage == null) {
                                    Button(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            val act = context.findOnboardingActivity() ?: return@Button
                                            onStartGoogleSignIn(act, buildDraftProfile(false)) { intent ->
                                                legacyLauncher.launch(intent)
                                            }
                                        },
                                        enabled = !isSigningIn,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CoralPrimary,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                    ) {
                                        if (isSigningIn) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                color = Color.White,
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(Icons.Default.CloudDone, contentDescription = null)
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = when (currentLanguage) {
                                                    AppLanguage.AR -> "تسجيل الدخول عبر Google"
                                                    AppLanguage.FR -> "Se connecter avec Google"
                                                    AppLanguage.EN -> "Sign in with Google"
                                                },
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    TextButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onCompleteOnboarding(buildDraftProfile(true))
                                        },
                                        enabled = !isSigningIn
                                    ) {
                                        Text(
                                            text = when (currentLanguage) {
                                                AppLanguage.AR -> "تخطي مؤقتاً"
                                                AppLanguage.FR -> "Ignorer pour le moment"
                                                AppLanguage.EN -> "Skip for now"
                                            },
                                            color = DarkTextSecondary,
                                            fontSize = 14.sp
                                        )
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onCompleteOnboarding(buildDraftProfile(true))
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ForestEmerald,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                    ) {
                                        Text(
                                            text = when (currentLanguage) {
                                                AppLanguage.AR -> "انطلق إلى TOFO 🚀"
                                                AppLanguage.FR -> "Commencer avec TOFO 🚀"
                                                AppLanguage.EN -> "Enter TOFO 🚀"
                                            },
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Navigation Button for Steps 1..4
            AnimatedVisibility(visible = step < 5) {
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        step += 1
                    },
                    enabled = step != 2 || name.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralPrimary,
                        contentColor = Color.White,
                        disabledContainerColor = DarkSurfaceVariant,
                        disabledContentColor = DarkTextSecondary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = when (currentLanguage) {
                            AppLanguage.AR -> "متابعة"
                            AppLanguage.FR -> "Continuer"
                            AppLanguage.EN -> "Continue"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingChoiceCard(
    title: String,
    subtitle: String?,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) CoralPrimary.copy(alpha = 0.14f) else DarkSurface,
        border = BorderStroke(1.dp, if (selected) CoralPrimary else com.example.ui.theme.DarkBorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) CoralPrimary else DarkTextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = DarkTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = DarkTextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = CoralPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun OnboardingSectionLabel(text: String) {
    Text(
        text = text,
        color = DarkTextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun OnboardingChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (selected) CoralPrimary.copy(alpha = 0.18f) else DarkSurface,
        border = BorderStroke(1.dp, if (selected) CoralPrimary else DarkOutline),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) DarkTextPrimary else DarkTextSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}
