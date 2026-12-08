package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.mascot.LivingTomatoCanvas
import com.example.mascot.TomatoState
import com.example.model.AppLanguage
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.ForestEmerald

enum class TomatoTakeoverType {
    POMODORO_FINISHED,
    BREAK_STARTED,
    BREAK_FINISHED,
    TIMER_ABORTED
}

data class TomatoTakeoverEvent(
    val type: TomatoTakeoverType,
    val message: String,
    val breakMinutes: Int = 5,
    val id: Long = System.currentTimeMillis()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TomatoTakeoverModal(
    event: TomatoTakeoverEvent,
    language: AppLanguage,
    onStartBreak: () -> Unit,
    onAddFiveMinutes: () -> Unit,
    onReturnToFocus: () -> Unit,
    onOpenTomatoAi: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val tomatoState = when (event.type) {
        TomatoTakeoverType.POMODORO_FINISHED -> TomatoState.EPIC_VICTORY
        TomatoTakeoverType.BREAK_STARTED -> TomatoState.SLEEPY_DOZE
        TomatoTakeoverType.BREAK_FINISHED -> TomatoState.IDLE_BREATHE
        TomatoTakeoverType.TIMER_ABORTED -> TomatoState.FURIOUS_SHAKE
    }

    val titleText = when (event.type) {
        TomatoTakeoverType.POMODORO_FINISHED -> when (language) {
            AppLanguage.AR -> "اكتملت جلسة التركيز!"
            AppLanguage.FR -> "Session terminée !"
            AppLanguage.EN -> "Focus Session Complete!"
        }
        TomatoTakeoverType.BREAK_STARTED -> when (language) {
            AppLanguage.AR -> "وقت الاستراحة"
            AppLanguage.FR -> "C'est l'heure de la pause"
            AppLanguage.EN -> "Break Time"
        }
        TomatoTakeoverType.BREAK_FINISHED -> when (language) {
            AppLanguage.AR -> "انتهت الاستراحة!"
            AppLanguage.FR -> "Pause terminée !"
            AppLanguage.EN -> "Break Finished!"
        }
        TomatoTakeoverType.TIMER_ABORTED -> when (language) {
            AppLanguage.AR -> "تم إيقاف الجلسة مبكراً"
            AppLanguage.FR -> "Session interrompue"
            AppLanguage.EN -> "Session Aborted Early"
        }
    }

    val accentColor = when (event.type) {
        TomatoTakeoverType.POMODORO_FINISHED -> ForestEmerald
        TomatoTakeoverType.BREAK_STARTED -> Color(0xFF3B82F6)
        TomatoTakeoverType.BREAK_FINISHED -> CoralPrimary
        TomatoTakeoverType.TIMER_ABORTED -> CoralPrimary
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = DarkSurface,
            border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.55f)),
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = titleText,
                        color = accentColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = DarkTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                LivingTomatoCanvas(
                    state = tomatoState,
                    transitionId = event.id,
                    size = 116.dp
                )

                Spacer(Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = DarkSurfaceVariant,
                    border = BorderStroke(1.dp, DarkOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = event.message,
                        color = DarkTextPrimary,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }

                Spacer(Modifier.height(18.dp))

                // Primary Action
                when (event.type) {
                    TomatoTakeoverType.POMODORO_FINISHED -> {
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStartBreak()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ForestEmerald,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Coffee, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (language) {
                                    AppLanguage.AR -> "بدء الاستراحة"
                                    AppLanguage.FR -> "Démarrer la pause"
                                    AppLanguage.EN -> "Start Break"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    else -> {
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onReturnToFocus()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CoralPrimary,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (language) {
                                    AppLanguage.AR -> "العودة للتركيز"
                                    AppLanguage.FR -> "Reprendre la concentration"
                                    AppLanguage.EN -> "Return to Focus"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAddFiveMinutes()
                        },
                        border = BorderStroke(1.dp, DarkOutline),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = DarkTextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = when (language) {
                                AppLanguage.AR -> "إضافة 5 دقائق"
                                AppLanguage.FR -> "Ajouter 5 min"
                                AppLanguage.EN -> "Add 5 Minutes"
                            },
                            color = DarkTextPrimary,
                            fontSize = 12.sp
                        )
                    }

                    if (event.type == TomatoTakeoverType.POMODORO_FINISHED) {
                        OutlinedButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onReturnToFocus()
                            },
                            border = BorderStroke(1.dp, DarkOutline),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = DarkTextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = when (language) {
                                    AppLanguage.AR -> "العودة للتركيز"
                                    AppLanguage.FR -> "Reprendre"
                                    AppLanguage.EN -> "Return to Focus"
                                },
                                color = DarkTextPrimary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenTomatoAi()
                        },
                        border = BorderStroke(1.dp, CoralPrimary.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CoralPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = when (language) {
                                AppLanguage.AR -> "تحدث مع Tomato AI"
                                AppLanguage.FR -> "Parler à Tomato AI"
                                AppLanguage.EN -> "Talk to Tomato AI"
                            },
                            color = CoralPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
