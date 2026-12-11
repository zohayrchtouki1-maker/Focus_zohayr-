package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AchievementItem
import com.example.data.FocusGamification
import com.example.data.LevelRoadmapItem
import com.example.model.AppLanguage
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkBorderSubtle
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DarkTextMuted
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.ForestContainerDark
import com.example.ui.theme.ForestEmerald
import com.example.ui.theme.SunlightContainerDark
import com.example.ui.theme.SunlightGold
import com.example.ui.theme.TabularStatStyle
import com.example.ui.theme.TrackCharcoal
import com.example.viewmodel.MainUiState

/**
 * Interactive clickable user profile header pill used across the main Focus Timer screen
 * and Settings screen. Displays user avatar, display name, and live Level & Rank badge.
 */
@Composable
fun InteractiveProfileHeaderPill(
    avatarEmoji: String,
    displayName: String,
    levelBadge: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "interactive_profile_header"
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(24.dp),
        color = DarkSurface,
        border = BorderStroke(1.dp, DarkBorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(DarkSurfaceVariant)
                    .border(1.dp, CoralPrimary.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = avatarEmoji.ifBlank { "🍅" },
                    fontSize = 18.sp
                )
            }

            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = DarkTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(SunlightGold)
                    )
                    Text(
                        text = levelBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = SunlightGold,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = DarkTextMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Dedicated matte-dark ModalBottomSheet showing complete, live User Profile & Levels Details:
 * 1. Current Level Hero Card (level badge, rank title, total harvested tomatoes, live progress bar + remaining count)
 * 2. Complete Levels Roadmap (Level 1 -> Max with exact thresholds, unlocked / current / locked states)
 * 3. Real Achievements / Milestones wired directly to persisted focus stats
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileLevelsModalSheet(
    uiState: MainUiState,
    onDismiss: () -> Unit,
    onOpenAvatarPicker: () -> Unit
) {
    val lang = uiState.data.settings.language
    val isAr = lang == AppLanguage.AR
    val isFr = lang == AppLanguage.FR
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val displayName = remember(uiState.userProfile.name, uiState.cloudSync.user?.displayName, lang) {
        FocusGamification.resolveDisplayName(
            profileName = uiState.userProfile.name,
            cloudDisplayName = uiState.cloudSync.user?.displayName,
            language = lang
        )
    }
    val avatarEmoji = uiState.userProfile.avatarEmoji.ifBlank { "🍅" }

    val harvestedTomatoes = remember(uiState.data.forestState, uiState.data.focusRecords) {
        FocusGamification.effectiveHarvestedTomatoes(uiState.data.forestState, uiState.data.focusRecords)
    }
    val levelInfo = remember(harvestedTomatoes, lang) {
        FocusGamification.computeUserLevel(harvestedTomatoes, lang)
    }
    val roadmap = remember(harvestedTomatoes, lang) {
        FocusGamification.getLevelsRoadmap(harvestedTomatoes, lang)
    }
    val achievements = remember(uiState.data.forestState, uiState.data.focusRecords, uiState.data.tasks, lang) {
        FocusGamification.computeAchievements(
            forestState = uiState.data.forestState,
            focusRecords = uiState.data.focusRecords,
            tasks = uiState.data.tasks,
            language = lang
        )
    }
    val (currentStreak, bestStreak) = remember(uiState.data.forestState, uiState.data.focusRecords) {
        FocusGamification.effectiveStreaks(uiState.data.forestState, uiState.data.focusRecords)
    }
    val completedSessions = remember(uiState.data.focusRecords) {
        uiState.data.focusRecords.count { it.wasCompleted && it.durationMinutes >= 1 }
    }
    val totalFocusMinutes = remember(uiState.data.focusRecords) {
        uiState.data.focusRecords.filter { it.wasCompleted }.sumOf { it.durationMinutes }
    }
    val formattedTotalFocus = remember(totalFocusMinutes, lang) {
        FocusGamification.formatDurationCompact(totalFocusMinutes, lang)
    }
    val unlockedAchievementsCount = remember(achievements) {
        achievements.count { it.isUnlocked }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DarkBackground,
        contentColor = DarkTextPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("profile_levels_modal_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sheet Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when {
                        isAr -> "الملف الشخصي والمستويات"
                        isFr -> "Profil & Niveaux"
                        else -> "Profile & Levels"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = DarkTextPrimary
                )
                Surface(
                    shape = CircleShape,
                    color = SunlightContainerDark,
                    border = BorderStroke(1.dp, SunlightGold.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "$harvestedTomatoes 🍅",
                        style = TabularStatStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = SunlightGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // 1. Current Level Hero Card
            MatteCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_current_level_hero_card"),
                containerColor = DarkSurface,
                borderColor = CoralPrimary.copy(alpha = 0.45f),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Tappable Avatar with subtle edit indicator
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .clickable {
                                onDismiss()
                                onOpenAvatarPicker()
                            }
                            .testTag("profile_sheet_avatar_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(DarkSurfaceVariant)
                                .border(1.5.dp, CoralPrimary.copy(alpha = 0.7f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = avatarEmoji, fontSize = 28.sp)
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(CoralPrimary)
                                .border(1.5.dp, DarkSurface, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = if (isAr) "تغيير الصورة" else "Edit Avatar",
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = DarkTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = CoralContainerDark,
                                border = BorderStroke(1.dp, CoralPrimary.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = when {
                                        isAr -> "المستوى ${levelInfo.level}"
                                        isFr -> "Niveau ${levelInfo.level}"
                                        else -> "Level ${levelInfo.level}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CoralPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = levelInfo.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = SunlightGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Live Progress Bar to Next Level
                val progressPct = (levelInfo.progressToNext * 100).toInt().coerceIn(0, 100)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val remainingLabel = if (levelInfo.nextLevelNumber != null && levelInfo.nextLevelTomatoes != null) {
                        when {
                            isAr -> "باقي ${levelInfo.remainingToNextLevel} طماطم للوصول للمستوى ${levelInfo.nextLevelNumber}"
                            isFr -> "${levelInfo.remainingToNextLevel} tomates restantes pour le niveau ${levelInfo.nextLevelNumber}"
                            else -> "${levelInfo.remainingToNextLevel} tomatoes left to reach Level ${levelInfo.nextLevelNumber}"
                        }
                    } else {
                        when {
                            isAr -> "وصلت إلى أعلى مستوى — أسطورة التركيز!"
                            isFr -> "Niveau maximum atteint — Légende Focus !"
                            else -> "Max level reached — Focus Legend!"
                        }
                    }
                    Text(
                        text = remainingLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = DarkTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$progressPct%",
                        style = TabularStatStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = CoralPrimary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(TrackCharcoal)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(levelInfo.progressToNext.coerceIn(0.03f, 1f))
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(if (levelInfo.nextLevelTomatoes == null) ForestEmerald else CoralPrimary)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Real Persisted Quick Stats Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroMiniStatBox(
                        label = when {
                            isAr -> "إجمالي التركيز"
                            isFr -> "Focus total"
                            else -> "Total Focus"
                        },
                        value = formattedTotalFocus,
                        accent = CoralPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    HeroMiniStatBox(
                        label = when {
                            isAr -> "أفضل سلسلة"
                            isFr -> "Meilleure série"
                            else -> "Best Streak"
                        },
                        value = if (isAr) "$bestStreak أيام" else "${bestStreak}d",
                        accent = SunlightGold,
                        modifier = Modifier.weight(1f)
                    )
                    HeroMiniStatBox(
                        label = when {
                            isAr -> "الجلسات"
                            isFr -> "Sessions"
                            else -> "Sessions"
                        },
                        value = "$completedSessions",
                        accent = ForestEmerald,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 2. Complete Levels Roadmap Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MilitaryTech,
                    contentDescription = null,
                    tint = SunlightGold,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = when {
                        isAr -> "خريطة المستويات"
                        isFr -> "Parcours des niveaux"
                        else -> "Levels Roadmap"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DarkTextPrimary
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_levels_roadmap_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                roadmap.forEach { tier ->
                    LevelRoadmapRow(
                        item = tier,
                        language = lang
                    )
                }
            }

            // 3. Real Achievements / Milestones Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = ForestEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = when {
                            isAr -> "الإنجازات والأوسمة"
                            isFr -> "Succès & Jalons"
                            else -> "Achievements & Milestones"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DarkTextPrimary
                    )
                }
                Text(
                    text = "$unlockedAchievementsCount / ${achievements.size}",
                    style = TabularStatStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = ForestEmerald
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_achievements_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                achievements.forEach { achievement ->
                    AchievementCardRow(
                        item = achievement,
                        language = lang
                    )
                }
            }

            if (currentStreak > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SunlightContainerDark,
                    border = BorderStroke(1.dp, SunlightGold.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            isAr -> "🔥 سلسلتك النشطة الآن: $currentStreak أيام متواصلة — استمر في الحفاظ على هذا الإيقاع!"
                            isFr -> "🔥 Série active : $currentStreak jours consécutifs — continuez ainsi !"
                            else -> "🔥 Active streak: $currentStreak consecutive days — keep the rhythm going!"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SunlightGold,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMiniStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = DarkSurfaceVariant,
        border = BorderStroke(1.dp, DarkBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = TabularStatStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = DarkTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LevelRoadmapRow(
    item: LevelRoadmapItem,
    language: AppLanguage
) {
    val isAr = language == AppLanguage.AR
    val isFr = language == AppLanguage.FR
    val containerColor = when {
        item.isCurrent -> CoralContainerDark
        item.isUnlocked -> DarkSurface
        else -> DarkSurface.copy(alpha = 0.72f)
    }
    val borderColor = when {
        item.isCurrent -> CoralPrimary
        item.isUnlocked -> ForestEmerald.copy(alpha = 0.35f)
        else -> DarkBorderSubtle
    }
    val thresholdText = if (item.maxTomatoes != null) {
        when {
            isAr -> "${item.minTomatoes} – ${item.maxTomatoes - 1} طماطم 🍅"
            isFr -> "${item.minTomatoes} – ${item.maxTomatoes - 1} tomates 🍅"
            else -> "${item.minTomatoes} – ${item.maxTomatoes - 1} tomatoes 🍅"
        }
    } else {
        when {
            isAr -> "${item.minTomatoes}+ طماطم 🍅"
            isFr -> "${item.minTomatoes}+ tomates 🍅"
            else -> "${item.minTomatoes}+ tomatoes 🍅"
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("level_roadmap_tier_${item.level}"),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Status icon / level circle
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            item.isCurrent -> CoralPrimary
                            item.isUnlocked -> ForestContainerDark
                            else -> DarkSurfaceVariant
                        }
                    )
                    .border(
                        width = 1.dp,
                        color = when {
                            item.isCurrent -> CoralPrimary
                            item.isUnlocked -> ForestEmerald.copy(alpha = 0.55f)
                            else -> DarkBorderSubtle
                        },
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    item.isCurrent -> Text(
                        text = "${item.level}",
                        style = TabularStatStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    item.isUnlocked -> Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = ForestEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    else -> Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = DarkTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = when {
                        isAr -> "المستوى ${item.level} • ${item.title}"
                        isFr -> "Niveau ${item.level} • ${item.title}"
                        else -> "Level ${item.level} • ${item.title}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (item.isUnlocked || item.isCurrent) DarkTextPrimary else DarkTextMuted
                )
                Text(
                    text = thresholdText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.isCurrent) SunlightGold else DarkTextMuted
                )
            }

            Surface(
                shape = CircleShape,
                color = when {
                    item.isCurrent -> CoralPrimary.copy(alpha = 0.18f)
                    item.isUnlocked -> ForestContainerDark
                    else -> DarkSurfaceVariant
                },
                border = BorderStroke(
                    1.dp,
                    when {
                        item.isCurrent -> CoralPrimary.copy(alpha = 0.6f)
                        item.isUnlocked -> ForestEmerald.copy(alpha = 0.45f)
                        else -> DarkBorderSubtle
                    }
                )
            ) {
                Text(
                    text = when {
                        item.isCurrent -> if (isAr) "المستوى الحالي" else if (isFr) "Actuel" else "Current"
                        item.isUnlocked -> if (isAr) "مفتوح" else if (isFr) "Débloqué" else "Unlocked"
                        else -> if (isAr) "مغلق" else if (isFr) "Verrouillé" else "Locked"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        item.isCurrent -> CoralPrimary
                        item.isUnlocked -> ForestEmerald
                        else -> DarkTextSecondary
                    },
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun AchievementCardRow(
    item: AchievementItem,
    language: AppLanguage
) {
    val isAr = language == AppLanguage.AR
    val isFr = language == AppLanguage.FR
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("achievement_card_${item.id}"),
        shape = RoundedCornerShape(14.dp),
        color = if (item.isUnlocked) DarkSurface else DarkSurface.copy(alpha = 0.72f),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isUnlocked) ForestEmerald.copy(alpha = 0.42f) else DarkBorderSubtle
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (item.isUnlocked) ForestContainerDark else DarkSurfaceVariant)
                        .border(
                            1.dp,
                            if (item.isUnlocked) ForestEmerald.copy(alpha = 0.5f) else DarkBorderSubtle,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.emoji,
                        fontSize = 18.sp
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (item.isUnlocked) DarkTextPrimary else DarkTextMuted
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkTextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.progressText,
                        style = TabularStatStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = if (item.isUnlocked) ForestEmerald else DarkTextMuted
                    )
                    Text(
                        text = if (item.isUnlocked) {
                            if (isAr) "مكتمل" else if (isFr) "Débloqué" else "Unlocked"
                        } else {
                            if (isAr) "قيد التقدم" else if (isFr) "En cours" else "In progress"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.isUnlocked) ForestEmerald else DarkTextSecondary
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(TrackCharcoal)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(item.progressFraction.coerceIn(0.02f, 1f))
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (item.isUnlocked) ForestEmerald else CoralPrimary.copy(alpha = 0.7f))
                )
            }
        }
    }
}
