package com.example.mascot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkTextPrimary

/**
 * Global non-blocking overlay for the Living Tomato Mascot.
 * - Zero UI blocking: when no speech bubble is open, only the mascot hitbox receives touches.
 * - Auto-triggers SNEAK_HIDE when the keyboard or any modal is open.
 * - Safe-zone positioned above bottom timer bar / nav bars.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun LivingTomatoOverlay(
    mascotUiState: LivingTomatoUiState,
    language: AppLanguage,
    isModalOrTimerOpen: Boolean,
    onPokeMascot: () -> Unit,
    onOpenTomatoAi: () -> Unit,
    onOpenDebugPanel: () -> Unit,
    onDismissBubble: () -> Unit,
    onContextBlockedChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isKeyboardOpen = WindowInsets.isImeVisible
    val shouldHide = isKeyboardOpen || isModalOrTimerOpen
    val haptics = LocalHapticFeedback.current
    val isArabic = language == AppLanguage.AR

    LaunchedEffect(shouldHide) {
        onContextBlockedChanged(shouldHide)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Tap-outside-to-dismiss ONLY when a speech bubble popup is actively shown.
        // When speechBubbleText == null, this layer is absent so 100% of touches pass through.
        if (mascotUiState.speechBubbleText != null && !mascotUiState.isHiddenByContext) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissBubble
                    )
            )
        }

        AnimatedVisibility(
            visible = !mascotUiState.isHiddenByContext && mascotUiState.state != TomatoState.SNEAK_HIDE,
            enter = fadeIn() + slideInHorizontally(initialOffsetX = { it / 2 }),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it / 2 }),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 92.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Speech Bubble Pop-up
                AnimatedVisibility(
                    visible = mascotUiState.speechBubbleText != null,
                    enter = fadeIn() + scaleIn(initialScale = 0.85f),
                    exit = fadeOut() + scaleOut(targetScale = 0.85f)
                ) {
                    val bubbleText = mascotUiState.speechBubbleText.orEmpty()
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = DarkSurface.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, CoralPrimary.copy(alpha = 0.55f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .widthIn(max = 235.dp)
                            .clickable {
                                onDismissBubble()
                                onOpenTomatoAi()
                            }
                            .testTag("living_tomato_speech_bubble")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = bubbleText,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.Medium,
                                color = DarkTextPrimary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) "اضغط لفتح Tomato AI ✨" else "Tap to open Tomato AI ✨",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CoralPrimary
                                )
                            }
                        }
                    }
                }

                // Mascot Hitbox (ONLY this small box captures taps)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                try {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } catch (_: Exception) {
                                }
                                onPokeMascot()
                            },
                            onDoubleClick = onOpenTomatoAi,
                            onLongClick = onOpenDebugPanel
                        )
                        .testTag("living_tomato_hitbox")
                ) {
                    LivingTomatoEngine(
                        state = mascotUiState.state,
                        transitionId = mascotUiState.transitionId,
                        size = 68.dp
                    )
                }
            }
        }
    }
}
