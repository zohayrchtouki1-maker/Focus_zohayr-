package com.example.mascot

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.ForestEmerald

/**
 * Debug Panel with 12 test buttons to verify every LivingTomatoEngine animation,
 * watchdog auto-reset, and hybrid reaction pool.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TomatoDebugPanel(
    mascotUiState: LivingTomatoUiState,
    language: AppLanguage,
    onTriggerState: (TomatoState) -> Unit,
    onTestHybridReaction: () -> Unit,
    onForceReset: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val isArabic = language == AppLanguage.AR

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tomato_debug_panel"),
        color = DarkBackground.copy(alpha = 0.98f),
        contentColor = DarkTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isArabic) "لوحة اختبار طماطم الحية 🧪" else "Living Tomato Debug Panel 🧪",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkTextPrimary
                    )
                    Text(
                        text = if (isArabic) "اختبار الـ 12 حالة، المؤقت الحارس، وردود الفعل الفورية" else "Test all 12 states, watchdog timeout & hybrid reactions",
                        fontSize = 12.sp,
                        color = DarkTextSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = DarkTextPrimary)
                }
            }

            // Live Preview Stage
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = DarkSurface,
                border = BorderStroke(1.dp, DarkOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LivingTomatoEngine(
                        state = mascotUiState.state,
                        transitionId = mascotUiState.transitionId,
                        size = 112.dp
                    )
                    Text(
                        text = "${mascotUiState.state.name} (${if (isArabic) mascotUiState.state.displayLabelAr else mascotUiState.state.displayLabelEn})",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoralPrimary
                    )
                    if (mascotUiState.speechBubbleText != null) {
                        Text(
                            text = mascotUiState.speechBubbleText,
                            fontSize = 12.sp,
                            color = ForestEmerald
                        )
                    }
                    Text(
                        text = "Looping: ${mascotUiState.state.isLooping} • MaxWatchdog: ${mascotUiState.state.maxDurationMs}ms • Priority: ${mascotUiState.state.priority}",
                        fontSize = 11.sp,
                        color = DarkTextSecondary
                    )
                }
            }

            // Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTestHybridReaction,
                    colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isArabic) "رد فعل فوري ⚡" else "Hybrid Reaction ⚡",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = onForceReset,
                    border = BorderStroke(1.dp, DarkOutline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = if (isArabic) "إعادة ضبط" else "Force Reset",
                        fontSize = 12.sp,
                        color = DarkTextPrimary
                    )
                }
            }

            // 12 State Test Grid
            Text(
                text = if (isArabic) "اختر أي حالة للاختبار (12 حالة):" else "Trigger Any State (12 States):",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = DarkTextSecondary
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TomatoState.entries.forEach { state ->
                    val isSelected = mascotUiState.state == state
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) CoralPrimary.copy(alpha = 0.22f) else DarkSurfaceVariant)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) CoralPrimary else DarkOutline,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onTriggerState(state) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("debug_state_${state.name}")
                    ) {
                        Column {
                            Text(
                                text = state.name,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) CoralPrimary else DarkTextPrimary
                            )
                            Text(
                                text = if (isArabic) state.displayLabelAr else state.displayLabelEn,
                                fontSize = 10.sp,
                                color = DarkTextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}
