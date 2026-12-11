package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DarkBorderSubtle
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DarkTextMuted
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.DockBackground
import com.example.ui.theme.ForestEmerald
import com.example.ui.theme.TabularBadgeStyle

enum class MainNavTab {
    TIMER,
    TASKS,
    ANALYTICS,
    TOMATO_AI,
    SETTINGS
}

val MatteCardShape = RoundedCornerShape(16.dp)
val MatteControlShape = RoundedCornerShape(13.dp)
val MatteDockShape = RoundedCornerShape(22.dp)
val MatteDockBottomClearance = 104.dp

@Composable
fun MatteCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun TomatoCounterPill(
    count: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .then(if (onClick != null) Modifier.clip(CircleShape).clickable(onClick = onClick) else Modifier)
            .testTag("tomato_counter_pill"),
        shape = CircleShape,
        color = DarkSurfaceVariant,
        border = BorderStroke(1.dp, DarkBorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = count.toString(),
                style = TabularBadgeStyle,
                color = DarkTextPrimary
            )
            Text(
                text = "🍅",
                fontSize = 13.sp
            )
        }
    }
}

@Composable
fun <T> MatteSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = CoralPrimary,
    testTagPrefix: String = "segment"
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = DarkSurface,
        border = BorderStroke(1.dp, DarkBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) activeColor else Color.Transparent)
                        .clickable { onSelect(value) }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("${testTagPrefix}_${value.toString().lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else DarkTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Clean, lightweight flat vector Tomato badge for Motivation Banner and AI Insight Card.
 * Never used inside the Focus Timer ring.
 */
@Composable
fun SmallFlatTomatoMascot(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.57f
        val rx = w * 0.41f
        val ry = h * 0.37f

        // Matte tomato body
        drawOval(
            color = CoralPrimary,
            topLeft = Offset(cx - rx, cy - ry),
            size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f)
        )

        // Subtle soft highlight arc
        drawCircle(
            color = Color.White.copy(alpha = 0.16f),
            radius = rx * 0.22f,
            center = Offset(cx - rx * 0.42f, cy - ry * 0.32f)
        )

        // Minimalist leaf crown
        val leafPath = Path().apply {
            moveTo(cx, cy - ry * 0.85f)
            lineTo(cx - rx * 0.42f, cy - ry * 1.18f)
            lineTo(cx - rx * 0.08f, cy - ry * 0.96f)
            lineTo(cx, cy - ry * 1.38f)
            lineTo(cx + rx * 0.08f, cy - ry * 0.96f)
            lineTo(cx + rx * 0.42f, cy - ry * 1.18f)
            close()
        }
        drawPath(path = leafPath, color = ForestEmerald)

        // Minimal friendly eyes & calm smile
        val eyeY = cy + ry * 0.02f
        val eyeOffset = rx * 0.30f
        drawCircle(color = Color(0xFF15171F), radius = w * 0.055f, center = Offset(cx - eyeOffset, eyeY))
        drawCircle(color = Color(0xFF15171F), radius = w * 0.055f, center = Offset(cx + eyeOffset, eyeY))

        val smilePath = Path().apply {
            moveTo(cx - rx * 0.18f, cy + ry * 0.28f)
            quadraticTo(cx, cy + ry * 0.44f, cx + rx * 0.18f, cy + ry * 0.28f)
        }
        drawPath(
            path = smilePath,
            color = Color(0xFF15171F),
            style = Stroke(width = w * 0.055f, cap = StrokeCap.Round)
        )
    }
}

private data class DockTabSpec(
    val tab: MainNavTab,
    val labelAr: String,
    val labelEn: String,
    val labelFr: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val DockTabs = listOf(
    DockTabSpec(
        tab = MainNavTab.TIMER,
        labelAr = "التايمر",
        labelEn = "Timer",
        labelFr = "Minuteur",
        selectedIcon = Icons.Rounded.Timer,
        unselectedIcon = Icons.Outlined.Timer,
        testTag = "dock_tab_timer"
    ),
    DockTabSpec(
        tab = MainNavTab.TASKS,
        labelAr = "المهام",
        labelEn = "Tasks",
        labelFr = "Tâches",
        selectedIcon = Icons.Rounded.CheckCircle,
        unselectedIcon = Icons.Outlined.CheckCircle,
        testTag = "dock_tab_tasks"
    ),
    DockTabSpec(
        tab = MainNavTab.ANALYTICS,
        labelAr = "الإحصائيات",
        labelEn = "Stats",
        labelFr = "Stats",
        selectedIcon = Icons.Rounded.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "dock_tab_analytics"
    ),
    DockTabSpec(
        tab = MainNavTab.TOMATO_AI,
        labelAr = "طماطم AI",
        labelEn = "Tomato AI",
        labelFr = "Tomate IA",
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "dock_tab_ai"
    ),
    DockTabSpec(
        tab = MainNavTab.SETTINGS,
        labelAr = "الإعدادات",
        labelEn = "Settings",
        labelFr = "Réglages",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "dock_tab_settings"
    )
)

@Composable
fun FloatingBottomNavDock(
    activeTab: MainNavTab,
    language: AppLanguage,
    isTimerRunning: Boolean,
    onSelectTab: (MainNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("floating_bottom_nav_dock"),
            shape = MatteDockShape,
            color = DockBackground,
            border = BorderStroke(1.dp, DarkBorderSubtle),
            tonalElevation = 0.dp,
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockTabs.forEach { spec ->
                    val selected = activeTab == spec.tab
                    val label = when (language) {
                        AppLanguage.AR -> spec.labelAr
                        AppLanguage.EN -> spec.labelEn
                        AppLanguage.FR -> spec.labelFr
                    }
                    val iconTint = if (selected) CoralPrimary else DarkTextMuted
                    val labelColor = if (selected) CoralPrimary else DarkTextSecondary

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) CoralContainerDark.copy(alpha = 0.72f) else Color.Transparent)
                            .clickable { onSelectTab(spec.tab) }
                            .padding(vertical = 6.dp, horizontal = 2.dp)
                            .testTag(spec.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                    contentDescription = label,
                                    tint = iconTint,
                                    modifier = Modifier.size(21.dp)
                                )
                                if (spec.tab == MainNavTab.TIMER && isTimerRunning && !selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(CoralPrimary)
                                            .border(1.dp, DockBackground, CircleShape)
                                    )
                                }
                            }
                            Text(
                                text = label,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = labelColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
