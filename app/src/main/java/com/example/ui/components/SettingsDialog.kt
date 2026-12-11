package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.cloud.CloudSyncStatus
import com.example.data.BackupImportMode
import com.example.data.FocusGamification
import com.example.data.FocusRepository
import com.example.i18n.Strings
import com.example.model.AppBackupState
import com.example.model.AppLanguage
import com.example.model.AppSettings
import com.example.model.ManualBackupExportSummary
import com.example.model.TomatoTone
import com.example.model.UserProfile
import com.example.notifications.FocusNotificationManager
import com.example.notifications.SystemPermissionsHelper
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkBorderSubtle
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.ForestEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PriorityHighColor
import com.example.ui.theme.PriorityLowColor
import com.example.ui.theme.SunlightGold
import com.example.viewmodel.MainUiState
import java.io.File
import kotlin.math.roundToInt

@Composable
fun SettingsDialog(
    uiState: MainUiState,
    s: Strings,
    onDismiss: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenBackgroundPermissionsModal: () -> Unit,
    onExportJson: () -> String,
    onExportManualBackupToDocuments: ((Result<String>) -> Unit) -> Unit = {},
    onExportManualBackupWithSummary: ((Result<ManualBackupExportSummary>) -> Unit) -> Unit = {},
    onCreateShareableBackupFile: () -> File,
    onParseBackupPreview: (String) -> AppBackupState?,
    onImportBackupState: (AppBackupState, BackupImportMode) -> Unit,
    onResetDemoData: () -> Unit,
    onStartGoogleSignIn: (Activity, (Intent) -> Unit) -> Unit = { _, _ -> },
    onLegacyGoogleSignInResult: (Intent?) -> Unit = {},
    onSyncCloudNow: () -> Unit = {},
    onSignOutCloud: () -> Unit = {},
    onUpdateUserProfile: ((UserProfile) -> UserProfile) -> Unit = {},
    onOpenAvatarPicker: () -> Unit = {},
    onOpenStrictBlockerSetup: () -> Unit = {},
    onOpenMascotDebugPanel: () -> Unit = {},
    isFloatingMascotEnabled: Boolean = true,
    onToggleFloatingMascot: (Boolean) -> Unit = {},
    isEmbeddedTab: Boolean = false
) {
    if (!isEmbeddedTab) {
        BackHandler { onDismiss() }
    }

    val context = LocalContext.current
    val settings = uiState.data.settings
    val isArabic = settings.language == AppLanguage.AR
    val permSnapshot = uiState.systemPermissions
    var backupFeedback by remember { mutableStateOf<String?>(null) }
    var backupIsError by remember { mutableStateOf(false) }
    var pendingImportState by remember { mutableStateOf<AppBackupState?>(null) }
    var exportSummaryDialogData by remember { mutableStateOf<ManualBackupExportSummary?>(null) }

    // 3x Consecutive Failure Warning State (1/3 -> 2/3 -> 3/3)
    var failureWarningStep by remember { mutableIntStateOf(0) }
    var failureWarningReason by remember { mutableStateOf("") }

    var expandPomodoroSection by remember { mutableStateOf(false) }
    var expandProjectsSection by remember { mutableStateOf(false) }
    var expandGeneralSection by remember { mutableStateOf(false) }
    var expandAppearanceSection by remember { mutableStateOf(false) }
    var showUserGuideDialog by remember { mutableStateOf(false) }
    var showBackupAndSyncSubScreen by remember { mutableStateOf(false) }
    var showProfileLevelsSheet by remember { mutableStateOf(false) }

    fun trigger3xExportFailureWarning(reason: String) {
        val cleanReason = reason.ifBlank { "تعذر الوصول إلى مجلد Documents/FocusTomato" }
        failureWarningReason = cleanReason
        failureWarningStep = 1
        backupIsError = true
        backupFeedback = "فشل حفظ النسخة الاحتياطية في مجلد Documents/FocusTomato ($cleanReason)"
        FocusNotificationManager.showBackupWarningNotification(
            context = context,
            step = 1,
            totalSteps = 3,
            errorReason = cleanReason
        )
    }

    fun triggerManualExportNow() {
        try {
            onExportManualBackupWithSummary { result ->
                result.fold(
                    onSuccess = { summary ->
                        backupIsError = false
                        exportSummaryDialogData = summary
                        val msg = "✅ تم النسخ الاحتياطي الشامل بنجاح! (${summary.fileName} • ${summary.formattedFileSize})"
                        backupFeedback = msg
                        FocusNotificationManager.showManualBackupSuccessNotification(context, summary)
                        try {
                            val toastText = buildString {
                                appendLine("✅ تم النسخ الاحتياطي الشامل بنجاح!")
                                appendLine("📁 المشاريع: ${summary.projectsCount} | 📝 المهام: ${summary.tasksCount} | ☑️ الفرعية: ${summary.subtasksCount}")
                                append("🍅 الجلسات: ${summary.pomodoroSessionsCount} | ⚙️ الإعدادات: ${summary.totalPrefsCount} | 💾 ${summary.formattedFileSize}")
                            }
                            Toast.makeText(
                                context,
                                toastText,
                                Toast.LENGTH_LONG
                            ).show()
                        } catch (_: Exception) {
                        }
                    },
                    onFailure = { err ->
                        trigger3xExportFailureWarning(err.localizedMessage ?: "خطأ في كتابة الملف")
                    }
                )
            }
        } catch (e: Exception) {
            trigger3xExportFailureWarning(e.localizedMessage ?: "خطأ غير متوقع أثناء التصدير")
        }
    }

    fun triggerShareBackupSheet() {
        try {
            val backupFile = onCreateShareableBackupFile()
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, backupFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, backupFile.name)
                putExtra(
                    Intent.EXTRA_TEXT,
                    if (isArabic) {
                        "نسخة احتياطية لتطبيق FocusTomato (${backupFile.name})"
                    } else {
                        "FocusTomato Backup (${backupFile.name})"
                    }
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                shareIntent,
                if (isArabic) "تصدير ومشاركة النسخة الاحتياطية" else "Export & Share Backup"
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            backupIsError = false
            backupFeedback = if (isArabic) {
                "تم تجهيز ملف النسخة الاحتياطية (${backupFile.name}) للمشاركة"
            } else {
                "Backup file (${backupFile.name}) ready to share"
            }
        } catch (e: Exception) {
            trigger3xExportFailureWarning(e.localizedMessage ?: "تعذر مشاركة ملف النسخة الاحتياطية")
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                }
                val parsed = if (raw != null) onParseBackupPreview(raw) else null
                if (parsed != null) {
                    pendingImportState = parsed
                    backupIsError = false
                } else {
                    backupIsError = true
                    backupFeedback = if (isArabic) {
                        "ملف النسخة الاحتياطية غير صالح أو لا يطابق بنية JSON المطلوبة."
                    } else {
                        "Invalid or corrupted backup JSON file."
                    }
                }
            } catch (_: Exception) {
                backupIsError = true
                backupFeedback = s.backupError
            }
        }
    }

    val formattedLastAutoBackup = remember(uiState.lastAutoBackupTimeMillis, isArabic) {
        FocusRepository.formatBackupTimestamp(uiState.lastAutoBackupTimeMillis, isArabic)
    }

    val legacyGoogleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        onLegacyGoogleSignInResult(result.data)
    }

    val cloudSync = uiState.cloudSync
    val formattedLastCloudSync = remember(cloudSync.lastSyncedAtMillis, isArabic) {
        if (cloudSync.lastSyncedAtMillis <= 0L) {
            if (isArabic) "تتم تلقائياً مع كل تعديل" else "Syncs automatically on changes"
        } else {
            FocusRepository.formatBackupTimestamp(cloudSync.lastSyncedAtMillis, isArabic)
        }
    }

    val harvestedTomatoes = remember(uiState.data.forestState, uiState.data.focusRecords) {
        FocusGamification.effectiveHarvestedTomatoes(uiState.data.forestState, uiState.data.focusRecords)
    }
    val userLevel = remember(harvestedTomatoes, settings.language) {
        FocusGamification.computeUserLevel(harvestedTomatoes, settings.language)
    }
    val displayName = remember(uiState.userProfile.name, cloudSync.user?.displayName, settings.language) {
        FocusGamification.resolveDisplayName(
            profileName = uiState.userProfile.name,
            cloudDisplayName = cloudSync.user?.displayName,
            language = settings.language
        )
    }
    val userAvatar = uiState.userProfile.avatarEmoji.ifBlank { "🍅" }

    val syncStatusDotColor = when (cloudSync.status) {
        CloudSyncStatus.SYNCED -> ForestEmerald
        CloudSyncStatus.SYNCING -> SunlightGold
        CloudSyncStatus.OFFLINE_PENDING -> SunlightGold
        CloudSyncStatus.ERROR -> PriorityHighColor
        CloudSyncStatus.SIGNED_OUT -> DarkTextSecondary
    }
    val syncStatusCompactLabel = when (cloudSync.status) {
        CloudSyncStatus.SYNCED -> if (isArabic) "متزامن" else "Synced"
        CloudSyncStatus.SYNCING -> if (isArabic) "جارٍ المزامنة" else "Syncing"
        CloudSyncStatus.OFFLINE_PENDING -> if (isArabic) "بانتظار الاتصال" else "Pending"
        CloudSyncStatus.ERROR -> if (isArabic) "تعذّر مؤقتاً" else "Paused"
        CloudSyncStatus.SIGNED_OUT -> if (isArabic) "محلي" else "Local"
    }
    val syncStatusIcon = when (cloudSync.status) {
        CloudSyncStatus.SYNCED -> Icons.Default.CloudDone
        CloudSyncStatus.SYNCING -> Icons.Default.CloudSync
        CloudSyncStatus.OFFLINE_PENDING -> Icons.Default.CloudOff
        CloudSyncStatus.ERROR -> Icons.Default.Warning
        CloudSyncStatus.SIGNED_OUT -> Icons.Default.CloudQueue
    }

    if (showBackupAndSyncSubScreen) {
        BackHandler { showBackupAndSyncSubScreen = false }
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("backup_and_sync_subscreen"),
            color = DarkBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .then(if (!isEmbeddedTab) Modifier.navigationBarsPadding() else Modifier)
            ) {
                // Sub-screen Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showBackupAndSyncSubScreen = false },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_backup_and_sync_subscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = s.cancel,
                            tint = DarkTextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when (settings.language) {
                            AppLanguage.AR -> "النسخ الاحتياطي والمزامنة"
                            AppLanguage.EN -> "Backup & Sync"
                            AppLanguage.FR -> "Sauvegarde et synchro"
                        },
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = CircleShape,
                        color = DarkSurface,
                        border = BorderStroke(1.dp, DarkBorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(syncStatusDotColor)
                            )
                            Text(
                                text = syncStatusCompactLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (cloudSync.status == CloudSyncStatus.SYNCED) ForestEmerald else DarkTextSecondary
                            )
                        }
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = if (isEmbeddedTab) MatteDockBottomClearance + 24.dp else 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Group 0: Hybrid Cloud Sync & Google Account ("المزامنة السحابية الهجينة")
                    item {
                        GroupedSettingsCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(DarkSurfaceVariant)
                                            .border(1.dp, DarkOutline, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val initial = cloudSync.user?.displayName?.firstOrNull()?.uppercaseChar()
                                            ?: cloudSync.user?.email?.firstOrNull()?.uppercaseChar()
                                        if (cloudSync.isSignedIn && initial != null) {
                                            Text(
                                                text = initial.toString(),
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = CoralPrimary
                                            )
                                        } else {
                                            Icon(
                                                imageVector = syncStatusIcon,
                                                contentDescription = null,
                                                tint = CoralPrimary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(syncStatusDotColor)
                                            .border(1.5.dp, DarkSurface, CircleShape)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (isArabic) "المزامنة السحابية الهجينة (Firebase)" else "Hybrid Cloud Sync (Firebase)",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = DarkTextPrimary
                                    )
                                    if (cloudSync.isSignedIn) {
                                        val userTitle = cloudSync.user?.displayName?.takeIf { it.isNotBlank() }
                                            ?: cloudSync.user?.email.orEmpty()
                                        if (userTitle.isNotBlank()) {
                                            Text(
                                                text = userTitle,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = DarkTextPrimary
                                            )
                                        }
                                        if (!cloudSync.user?.displayName.isNullOrBlank() && !cloudSync.user?.email.isNullOrBlank()) {
                                            Text(
                                                text = cloudSync.user?.email.orEmpty(),
                                                fontSize = 11.sp,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = DarkTextSecondary
                                            )
                                        }
                                        val syncStatusLine = when (cloudSync.status) {
                                            CloudSyncStatus.SYNCING -> if (isArabic) "جارٍ المزامنة والدمج الذكي..." else "Syncing & smart-merging..."
                                            CloudSyncStatus.OFFLINE_PENDING -> if (isArabic) "محفوظ محلياً — بانتظار الاتصال بالإنترنت" else "Saved locally — waiting for internet"
                                            CloudSyncStatus.ERROR -> if (isArabic) "تعذّرت المزامنة مؤقتاً (محفوظ محلياً)" else "Cloud sync paused (saved locally)"
                                            else -> if (isArabic) "متزامن سحابياً • $formattedLastCloudSync" else "Cloud synced • $formattedLastCloudSync"
                                        }
                                        Text(
                                            text = syncStatusLine,
                                            fontSize = 11.sp,
                                            color = if (cloudSync.status == CloudSyncStatus.SYNCED) ForestEmerald else DarkTextSecondary
                                        )
                                    } else {
                                        Text(
                                            text = if (isArabic) {
                                                "وضع الضيف مفعل — يعمل بدون إنترنت مع حفظ محلي كامل"
                                            } else {
                                                "Guest Mode active — works 100% offline with local storage"
                                            },
                                            fontSize = 12.sp,
                                            color = DarkTextSecondary
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = DarkOutline, thickness = 0.8.dp)

                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (!cloudSync.isSignedIn) {
                                    Button(
                                        onClick = {
                                            val act = context.findHostActivity()
                                            if (act != null) {
                                                onStartGoogleSignIn(act) { fallbackIntent ->
                                                    legacyGoogleSignInLauncher.launch(fallbackIntent)
                                                }
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    if (isArabic) "يرجى فتح الإعدادات من الشاشة الرئيسية لتسجيل الدخول" else "Open Settings from main screen to sign in",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        enabled = !cloudSync.isAuthInProgress,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CoralPrimary,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(46.dp)
                                            .testTag("google_sign_in_button")
                                    ) {
                                        if (cloudSync.isAuthInProgress) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        } else {
                                            Icon(Icons.Default.Person, null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        Text(
                                            text = if (isArabic) {
                                                if (cloudSync.isAuthInProgress) "جارٍ تسجيل الدخول..." else "تسجيل الدخول بحساب Google للمزامنة"
                                            } else {
                                                if (cloudSync.isAuthInProgress) "Signing in..." else "Sign in with Google for Cloud Sync"
                                            },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    Button(
                                        onClick = onSyncCloudNow,
                                        enabled = cloudSync.status != CloudSyncStatus.SYNCING,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CoralPrimary,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(46.dp)
                                            .testTag("cloud_sync_now_button")
                                    ) {
                                        if (cloudSync.status == CloudSyncStatus.SYNCING) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (isArabic) "مزامنة ودمج ذكي مع السحابة الآن" else "Sync & Smart Merge Now",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = onSignOutCloud,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = DarkSurfaceVariant,
                                            contentColor = DarkTextSecondary
                                        ),
                                        border = BorderStroke(1.dp, DarkOutline),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(42.dp)
                                            .testTag("cloud_sign_out_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (isArabic) "تسجيل الخروج (تبقى بياناتك المحلية محفوظة)" else "Sign Out (Keep Local Data)",
                                            fontSize = 12.sp,
                                            maxLines = 1
                                        )
                                    }
                                }

                                if (!cloudSync.statusMessage.isNullOrBlank()) {
                                    Text(
                                        text = cloudSync.statusMessage,
                                        fontSize = 12.sp,
                                        color = if (cloudSync.status == CloudSyncStatus.ERROR || cloudSync.isErrorMessage) {
                                            PriorityHighColor
                                        } else {
                                            ForestEmerald
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Group 1: Local Backup & Restore ("النسخ الاحتياطي المحلي (JSON)")
                    item {
                        GroupedSettingsCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(DarkSurfaceVariant)
                                            .border(1.dp, DarkOutline, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Folder,
                                            contentDescription = null,
                                            tint = CoralPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(ForestEmerald)
                                            .border(1.5.dp, DarkSurface, CircleShape)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (isArabic) "النسخ الاحتياطي المحلي (JSON)" else "Local Backup (JSON)",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = DarkTextPrimary
                                    )
                                    Text(
                                        text = if (isArabic) {
                                            "آخر نسخ تلقائي: $formattedLastAutoBackup"
                                        } else {
                                            "Last auto-backup: $formattedLastAutoBackup"
                                        },
                                        fontSize = 12.sp,
                                        color = DarkTextSecondary,
                                        modifier = Modifier.testTag("last_auto_backup_subtitle")
                                    )
                                    Text(
                                        text = "${FocusRepository.BACKUP_DISPLAY_PATH}/${FocusRepository.AUTO_BACKUP_FILE_NAME}",
                                        fontSize = 11.sp,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = DarkTextSecondary
                                    )
                                }
                            }

                            HorizontalDivider(color = DarkOutline, thickness = 0.8.dp)

                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PermissionStatusRow(
                                    label = if (isArabic) "الوصول إلى جميع الملفات (للنسخ الدائم)" else "All Files Access (Persistent Backup)",
                                    isGranted = permSnapshot.allFilesAccessGranted,
                                    s = s,
                                    onClick = {
                                        SystemPermissionsHelper.openAllFilesAccessSettings(context)
                                    }
                                )

                                // 1. Manual Export Button (تصدير نسخة يدوية الآن)
                                Button(
                                    onClick = { triggerManualExportNow() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CoralPrimary,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("export_json_button")
                                ) {
                                    Icon(Icons.Default.SaveAlt, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isArabic) "تصدير نسخة يدوية الآن" else "Export Manual Backup Now",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }

                                // 2. Manual Import / Restore Button (استعادة من ملف نسخ احتياطي)
                                OutlinedButton(
                                    onClick = {
                                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = DarkSurfaceVariant,
                                        contentColor = DarkTextPrimary
                                    ),
                                    border = BorderStroke(1.dp, CoralPrimary.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("import_json_button")
                                ) {
                                    Icon(Icons.Default.Upload, null, tint = CoralPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isArabic) "استعادة من ملف نسخ احتياطي" else "Restore from Backup File",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = DarkTextPrimary,
                                        maxLines = 1
                                    )
                                }

                                // Secondary Share Option (مشاركة النسخة عبر التطبيقات)
                                OutlinedButton(
                                    onClick = { triggerShareBackupSheet() },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = DarkSurfaceVariant,
                                        contentColor = DarkTextSecondary
                                    ),
                                    border = BorderStroke(1.dp, DarkOutline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .testTag("share_backup_file_button")
                                ) {
                                    Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isArabic) {
                                            "مشاركة ملف النسخة الاحتياطية (Share)"
                                        } else {
                                            "Share Backup File"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }

                                // Reset Demo / Local Data
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            onResetDemoData()
                                            backupIsError = false
                                            backupFeedback = if (isArabic) {
                                                "تمت إعادة ضبط البيانات بنجاح."
                                            } else {
                                                "Data reset completed successfully."
                                            }
                                        }
                                        .padding(vertical = 6.dp)
                                        .testTag("reset_demo_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.Default.RestartAlt,
                                        null,
                                        tint = DarkTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = s.resetDemoData,
                                        fontSize = 12.sp,
                                        color = DarkTextSecondary
                                    )
                                }

                                if (backupFeedback != null) {
                                    val bannerColor = if (backupIsError) PriorityHighColor else ForestEmerald
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = bannerColor.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("backup_feedback_banner")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (backupIsError) Icons.Default.Warning else Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = bannerColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = backupFeedback!!,
                                                fontSize = 12.sp,
                                                color = bannerColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = DarkBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .then(if (!isEmbeddedTab) Modifier.navigationBarsPadding() else Modifier)
            ) {
                // Unified Matte Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isEmbeddedTab) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("close_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = s.cancel,
                                tint = DarkTextPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = s.settingsTitle,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TomatoCounterPill(count = harvestedTomatoes)
                }

                // Interactive Clickable User Profile Header Pill (opens full Levels & Achievements sheet)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp)
                ) {
                    InteractiveProfileHeaderPill(
                        avatarEmoji = userAvatar,
                        displayName = displayName,
                        levelBadge = userLevel.badgeLabel,
                        onClick = { showProfileLevelsSheet = true },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "settings_header_profile_pill"
                    )
                }

                // Grouped matte-dark cards (16dp radius, 1dp subtle border)
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = if (isEmbeddedTab) MatteDockBottomClearance + 24.dp else 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Compact Backup & Sync Entry Row (collapses ONLY Firebase Sync & Local Backup into dedicated sub-screen)
                    item {
                        GroupedSettingsCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showBackupAndSyncSubScreen = true }
                                    .padding(horizontal = 14.dp, vertical = 15.dp)
                                    .testTag("open_backup_and_sync_row"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = syncStatusIcon,
                                    contentDescription = null,
                                    tint = CoralPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = when (settings.language) {
                                        AppLanguage.AR -> "النسخ الاحتياطي والمزامنة"
                                        AppLanguage.EN -> "Backup & Sync"
                                        AppLanguage.FR -> "Sauvegarde et synchro"
                                    },
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = DarkTextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(end = 6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(syncStatusDotColor)
                                    )
                                    Text(
                                        text = syncStatusCompactLabel,
                                        fontSize = 12.sp,
                                        color = if (cloudSync.status == CloudSyncStatus.SYNCED) ForestEmerald else DarkTextSecondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = DarkTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Group 2: مؤقت بومودورو + إدارة المشاريع
                    item {
                        GroupedSettingsCard {
                        SettingsChevronRow(
                            title = if (isArabic) "مؤقت بومودورو" else s.pomodoroSettings,
                            valueText = "${settings.pomodoroMinutes} ${s.minutesShort}",
                            onClick = { expandPomodoroSection = !expandPomodoroSection }
                        )

                        AnimatedVisibility(visible = expandPomodoroSection) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(DarkBackground.copy(alpha = 0.45f))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SettingsSliderRow(
                                    label = s.pomodoroLength,
                                    value = settings.pomodoroMinutes,
                                    range = 1f..120f,
                                    unit = s.minutesShort,
                                    onChange = { v -> onUpdateSettings { it.copy(pomodoroMinutes = v) } }
                                )
                                SettingsSliderRow(
                                    label = s.shortBreakLength,
                                    value = settings.shortBreakMinutes,
                                    range = 1f..30f,
                                    unit = s.minutesShort,
                                    onChange = { v -> onUpdateSettings { it.copy(shortBreakMinutes = v) } }
                                )
                                SettingsSliderRow(
                                    label = s.longBreakLength,
                                    value = settings.longBreakMinutes,
                                    range = 5f..60f,
                                    unit = s.minutesShort,
                                    onChange = { v -> onUpdateSettings { it.copy(longBreakMinutes = v) } }
                                )
                                SettingsSliderRow(
                                    label = s.longBreakInterval,
                                    value = settings.longBreakInterval,
                                    range = 2f..8f,
                                    unit = "",
                                    onChange = { v -> onUpdateSettings { it.copy(longBreakInterval = v) } }
                                )
                                HorizontalDivider(color = DarkOutline)
                                SettingsSwitchRow(
                                    label = s.autoStartBreaks,
                                    checked = settings.autoStartBreaks,
                                    onCheckedChange = { c -> onUpdateSettings { it.copy(autoStartBreaks = c) } }
                                )
                                SettingsSwitchRow(
                                    label = s.autoStartNextPomodoro,
                                    checked = settings.autoStartNextPomodoro,
                                    onCheckedChange = { c -> onUpdateSettings { it.copy(autoStartNextPomodoro = c) } }
                                )
                                SettingsSwitchRow(
                                    label = s.disableBreaks,
                                    checked = settings.disableBreaks,
                                    onCheckedChange = { c -> onUpdateSettings { it.copy(disableBreaks = c) } }
                                )
                            }
                        }

                        HorizontalDivider(color = DarkOutline, thickness = 0.8.dp)

                        SettingsChevronRow(
                            title = if (isArabic) "إدارة المشاريع" else "Manage Projects",
                            valueText = "${uiState.data.projects.size}",
                            onClick = { expandProjectsSection = !expandProjectsSection }
                        )

                        AnimatedVisibility(visible = expandProjectsSection) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(DarkBackground.copy(alpha = 0.45f))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.data.projects.forEach { proj ->
                                    val taskCount = uiState.data.tasks.count { it.projectId == proj.id && !it.isCompleted }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColor(proj.colorHex))
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = proj.name,
                                            fontSize = 13.sp,
                                            color = DarkTextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "$taskCount",
                                            fontSize = 12.sp,
                                            color = DarkTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Group 3: عام, المظهر, أذونات المؤقت في الخلفية, دليل المستخدم
                item {
                    GroupedSettingsCard {
                        // عام (General & Notifications)
                        SettingsChevronRow(
                            title = if (isArabic) "عام" else "General",
                            onClick = { expandGeneralSection = !expandGeneralSection }
                        )

                        AnimatedVisibility(visible = expandGeneralSection) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(DarkBackground.copy(alpha = 0.45f))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SettingsSwitchWithSubtitleRow(
                                    label = s.enableTaskRemindersLabel,
                                    subtitle = s.enableTaskRemindersDesc,
                                    checked = settings.enableTaskReminders,
                                    onCheckedChange = { enabled ->
                                        onUpdateSettings { it.copy(enableTaskReminders = enabled) }
                                    },
                                    testTag = "toggle_task_reminders"
                                )
                                SettingsSwitchWithSubtitleRow(
                                    label = s.persistentTimerNotificationLabel,
                                    subtitle = s.persistentTimerNotificationDesc,
                                    checked = settings.persistentTimerNotification,
                                    onCheckedChange = { enabled ->
                                        onUpdateSettings { it.copy(persistentTimerNotification = enabled) }
                                    },
                                    testTag = "toggle_persistent_timer_notification"
                                )
                                SettingsSwitchWithSubtitleRow(
                                    label = s.alarmSoundAndVibrationLabel,
                                    subtitle = s.alarmSoundAndVibrationDesc,
                                    checked = settings.alarmSoundAndVibration && settings.alarmEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateSettings {
                                            it.copy(alarmSoundAndVibration = enabled, alarmEnabled = enabled)
                                        }
                                    },
                                    testTag = "toggle_alarm_sound_vibration"
                                )

                                HorizontalDivider(color = DarkOutline)

                                PermissionStatusRow(
                                    label = s.notificationsPermissionLabel,
                                    isGranted = permSnapshot.notificationsGranted,
                                    s = s,
                                    onClick = {
                                        if (!permSnapshot.notificationsGranted) {
                                            onRequestPermissions()
                                        }
                                        SystemPermissionsHelper.openAppNotificationSettings(context)
                                    }
                                )
                                PermissionStatusRow(
                                    label = s.exactAlarmsPermissionLabel,
                                    isGranted = permSnapshot.exactAlarmsGranted,
                                    s = s,
                                    onClick = {
                                        SystemPermissionsHelper.openExactAlarmSettings(context)
                                    }
                                )
                                PermissionStatusRow(
                                    label = s.batteryUnrestrictedLabel,
                                    isGranted = permSnapshot.ignoringBatteryOptimizations,
                                    s = s,
                                    onClick = {
                                        SystemPermissionsHelper.openIgnoreBatteryOptimizations(context)
                                    }
                                )
                                PermissionStatusRow(
                                    label = if (isArabic) "الوصول إلى جميع الملفات" else "All Files Access",
                                    isGranted = permSnapshot.allFilesAccessGranted,
                                    s = s,
                                    onClick = {
                                        SystemPermissionsHelper.openAllFilesAccessSettings(context)
                                    }
                                )

                                HorizontalDivider(color = DarkOutline)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = s.languageLabel,
                                        fontSize = 13.sp,
                                        color = DarkTextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(
                                            AppLanguage.AR to s.arabicLang,
                                            AppLanguage.EN to s.englishLang,
                                            AppLanguage.FR to "Français"
                                        ).forEach { (lang, lbl) ->
                                            val active = settings.language == lang
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (active) CoralPrimary else DarkSurfaceVariant,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { onUpdateSettings { it.copy(language = lang) } }
                                            ) {
                                                Text(
                                                    text = lbl,
                                                    fontSize = 12.sp,
                                                    color = if (active) Color.White else DarkTextPrimary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = DarkOutline, thickness = 0.8.dp)

                        // المظهر (Appearance)
                        SettingsChevronRow(
                            title = if (isArabic) "المظهر" else "Appearance",
                            valueText = if (settings.darkTheme) (if (isArabic) "داكن" else "Dark") else (if (isArabic) "فاتح" else "Light"),
                            onClick = { expandAppearanceSection = !expandAppearanceSection }
                        )

                        AnimatedVisibility(visible = expandAppearanceSection) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(DarkBackground.copy(alpha = 0.45f))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                SettingsSwitchRow(
                                    label = s.darkMode,
                                    checked = settings.darkTheme,
                                    onCheckedChange = { c -> onUpdateSettings { it.copy(darkTheme = c) } }
                                )
                            }
                        }

                        HorizontalDivider(color = DarkOutline, thickness = 0.8.dp)

                        // أذونات المؤقت في الخلفية (Background Timer Permissions)
                        SettingsChevronRow(
                            title = if (isArabic) "أذونات المؤقت في الخلفية" else "Background Timer Permissions",
                            onClick = onOpenBackgroundPermissionsModal,
                            modifier = Modifier.testTag("open_background_permissions_button")
                        )

                        HorizontalDivider(color = DarkOutline, thickness = 0.8.dp)

                        // درع التركيز (Focus Shield)
                        SettingsChevronRow(
                            title = when (settings.language) {
                                AppLanguage.AR -> "درع التركيز (Focus Shield)"
                                AppLanguage.FR -> "Bouclier de concentration (Focus Shield)"
                                AppLanguage.EN -> "Focus Shield (Strict App Blocker)"
                            },
                            onClick = onOpenStrictBlockerSetup
                        )

                        HorizontalDivider(color = DarkOutline, thickness = 0.8.dp)

                        // دليل المستخدم (User Guide)
                        SettingsChevronRow(
                            title = if (isArabic) "دليل المستخدم" else "User Guide",
                            onClick = { showUserGuideDialog = true }
                        )
                    }
                }

                // Group 3.5: مساعد Tomato AI والشخصية & الملف الشخصي
                item {
                    val userProfile = uiState.userProfile
                    GroupedSettingsCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenAvatarPicker() }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(DarkSurfaceVariant)
                                    .border(1.5.dp, CoralPrimary, CircleShape)
                            ) {
                                Text(text = userProfile.avatarEmoji.ifBlank { "🍅" }, fontSize = 19.sp)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userProfile.name.ifBlank {
                                        when (settings.language) {
                                            AppLanguage.AR -> "الملف الشخصي"
                                            AppLanguage.FR -> "Profil utilisateur"
                                            AppLanguage.EN -> "User Profile"
                                        }
                                    },
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DarkTextPrimary
                                )
                                Text(
                                    text = when (settings.language) {
                                        AppLanguage.AR -> "اضغط لتغيير الصورة الرمزية"
                                        AppLanguage.FR -> "Toucher pour changer d'avatar"
                                        AppLanguage.EN -> "Tap to change avatar"
                                    },
                                    fontSize = 12.sp,
                                    color = DarkTextSecondary
                                )
                            }
                        }

                        HorizontalDivider(color = DarkOutline, thickness = 0.8.dp)

                        // Tone Switcher (لطيف ومحفز vs صارم وساخر)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (settings.language) {
                                    AppLanguage.AR -> "أسلوب Tomato AI"
                                    AppLanguage.FR -> "Ton de Tomato AI"
                                    AppLanguage.EN -> "Tomato AI Tone"
                                },
                                fontSize = 14.sp,
                                color = DarkTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val isFriendly = userProfile.tone == TomatoTone.FRIENDLY
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isFriendly) CoralPrimary else DarkSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            onUpdateUserProfile { it.copy(tone = TomatoTone.FRIENDLY) }
                                        }
                                ) {
                                    Text(
                                        text = when (settings.language) {
                                            AppLanguage.AR -> "لطيف ومحفز"
                                            AppLanguage.FR -> "Doux"
                                            AppLanguage.EN -> "Friendly"
                                        },
                                        fontSize = 11.sp,
                                        color = if (isFriendly) Color.White else DarkTextPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (!isFriendly) CoralPrimary else DarkSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            onUpdateUserProfile { it.copy(tone = TomatoTone.STRICT) }
                                        }
                                ) {
                                    Text(
                                        text = when (settings.language) {
                                            AppLanguage.AR -> "صارم وساخر"
                                            AppLanguage.FR -> "Strict"
                                            AppLanguage.EN -> "Strict"
                                        },
                                        fontSize = 11.sp,
                                        color = if (!isFriendly) Color.White else DarkTextPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = DarkOutline, thickness = 0.8.dp)

                        // Floating Mascot Toggle
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                            SettingsSwitchRow(
                                label = when (settings.language) {
                                    AppLanguage.AR -> "إظهار الطماطم العائمة"
                                    AppLanguage.FR -> "Afficher la tomate flottante"
                                    AppLanguage.EN -> "Show Floating Tomato Mascot"
                                },
                                checked = isFloatingMascotEnabled,
                                onCheckedChange = onToggleFloatingMascot
                            )
                        }

                        HorizontalDivider(color = DarkOutline, thickness = 0.8.dp)

                        // Debug Panel Link
                        SettingsChevronRow(
                            title = when (settings.language) {
                                AppLanguage.AR -> "لوحة اختبار تعابير Tomato"
                                AppLanguage.FR -> "Panneau de test Tomato"
                                AppLanguage.EN -> "Tomato Mascot Debug Panel"
                            },
                            onClick = onOpenMascotDebugPanel
                        )
                    }
                }

                // Group 4: الإصدار (18.0 on left)
                item {
                    GroupedSettingsCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isArabic) "الإصدار" else "Version",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = DarkTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "18.0",
                                fontSize = 13.sp,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = DarkTextSecondary
                            )
                        }
                    }
                }

                // Footer: TOFO — BY ZOHAYR with App Logo
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.app_logo),
                            contentDescription = "TOFO Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "TOFO — BY ZOHAYR",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp,
                            color = DarkTextSecondary.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }
    }

    // Interactive Profile & Levels Modal Sheet (opened by tapping the Settings Profile Header)
    if (showProfileLevelsSheet) {
        ProfileLevelsModalSheet(
            uiState = uiState,
            onDismiss = { showProfileLevelsSheet = false },
            onOpenAvatarPicker = onOpenAvatarPicker
        )
    }

    // Detailed Live Export Summary Dialog on Manual Backup
    exportSummaryDialogData?.let { summary ->
        AlertDialog(
            onDismissRequest = { exportSummaryDialogData = null },
            shape = RoundedCornerShape(16.dp),
            containerColor = DarkSurface,
            modifier = Modifier
                .border(1.dp, ForestEmerald.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                .testTag("manual_export_summary_dialog"),
            title = {
                Text(
                    text = "✅ تم النسخ الاحتياطي الشامل بنجاح!",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = ForestEmerald
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "📁 المشاريع: ${summary.projectsCount}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = DarkTextPrimary
                    )
                    Text(
                        text = "📝 المهام الرئيسية: ${summary.tasksCount}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = DarkTextPrimary
                    )
                    Text(
                        text = "☑️ المهام الفرعية: ${summary.subtasksCount}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = DarkTextPrimary
                    )
                    Text(
                        text = "🍅 جلسات البومودورو والإحصائيات: ${summary.pomodoroSessionsCount}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = DarkTextPrimary
                    )
                    Text(
                        text = "⚙️ الإعدادات والتفضيلات: ${summary.totalPrefsCount} إعداد",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = DarkTextPrimary
                    )
                    Text(
                        text = "💾 حجم الملف: ${summary.formattedFileSize} (${summary.fileName})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoralPrimary
                    )
                    if (summary.updatedTimestamp.isNotBlank()) {
                        Text(
                            text = "🕒 وقت التحديث: ${summary.updatedTimestamp}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = DarkTextSecondary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { exportSummaryDialogData = null },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("export_summary_ok_button")
                ) {
                    Text(
                        text = "موافق",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        )
    }

    // Confirmation Dialog for Import / Restore Backup
    pendingImportState?.let { importedState ->
        val subtasksTotal = if (importedState.subtasks.isNotEmpty()) {
            importedState.subtasks.size
        } else {
            importedState.tasks.sumOf { it.subtasks.size }
        }
        val sessionsTotal = if (importedState.pomodoroSessions.isNotEmpty()) {
            importedState.pomodoroSessions.size
        } else {
            importedState.focusRecords.size
        }
        AlertDialog(
            onDismissRequest = { pendingImportState = null },
            shape = RoundedCornerShape(16.dp),
            containerColor = DarkSurface,
            modifier = Modifier.border(1.dp, CoralPrimary.copy(alpha = 0.65f), RoundedCornerShape(16.dp)),
            title = {
                Text(
                    text = if (isArabic) {
                        "استعادة شاملة من ملف نسخ احتياطي"
                    } else {
                        "Restore from Backup File"
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkTextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isArabic) {
                            "هل أنت متأكد من استعادة هذه النسخة؟ سيتم استبدال البيانات الحالية"
                        } else {
                            "Are you sure you want to restore this backup? Current data will be replaced."
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkTextPrimary
                    )

                    Text(
                        text = if (isArabic) {
                            "تحتوي النسخة على ${importedState.projects.size} مشاريع، ${importedState.tasks.size} مهام، $subtasksTotal مهام فرعية، $sessionsTotal جلسات تركيز، وكافة الإعدادات."
                        } else {
                            "Contains ${importedState.projects.size} projects, ${importedState.tasks.size} tasks, $subtasksTotal subtasks, and $sessionsTotal focus sessions."
                        },
                        fontSize = 12.sp,
                        color = DarkTextSecondary
                    )

                    // Option 1 (Primary): Replace (استبدال البيانات الحالية)
                    Button(
                        onClick = {
                            onImportBackupState(importedState, BackupImportMode.REPLACE)
                            pendingImportState = null
                            backupIsError = false
                            val msg = if (isArabic) {
                                "تمت الاستعادة بنجاح: ${importedState.projects.size} مشاريع، ${importedState.tasks.size} مهام، $subtasksTotal مهام فرعية، $sessionsTotal جلسات تركيز، وكافة الإعدادات"
                            } else {
                                "Restored successfully: ${importedState.projects.size} projects, ${importedState.tasks.size} tasks, $subtasksTotal subtasks, $sessionsTotal focus sessions, and all settings"
                            }
                            backupFeedback = msg
                            try {
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            } catch (_: Exception) {
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CoralPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("confirm_import_replace_button")
                    ) {
                        Icon(Icons.Default.SwapHoriz, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isArabic) "تأكيد الاستعادة (استبدال البيانات الحالية)" else "Confirm Restore (Replace Current Data)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    // Option 2: Merge (دمج مع المهام الحالية)
                    OutlinedButton(
                        onClick = {
                            onImportBackupState(importedState, BackupImportMode.MERGE)
                            pendingImportState = null
                            backupIsError = false
                            val msg = if (isArabic) {
                                "تمت الاستعادة بنجاح: ${importedState.projects.size} مشاريع، ${importedState.tasks.size} مهام، $subtasksTotal مهام فرعية، $sessionsTotal جلسات تركيز، وكافة الإعدادات"
                            } else {
                                "Backup merged with current tasks successfully!"
                            }
                            backupFeedback = msg
                            try {
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            } catch (_: Exception) {
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = DarkSurfaceVariant,
                            contentColor = DarkTextPrimary
                        ),
                        border = BorderStroke(1.dp, DarkOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("confirm_import_merge_button")
                    ) {
                        Icon(Icons.Default.MergeType, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isArabic) "دمج مع المهام الحالية (Merge)" else "Merge with Current Tasks",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { pendingImportState = null },
                    modifier = Modifier.testTag("cancel_import_dialog_button")
                ) {
                    Text(s.cancel, color = DarkTextSecondary)
                }
            }
        )
    }

    // 3x Consecutive Failure Warning Alert Dialog (تحذير هام 1/3 -> 2/3 -> 3/3)
    if (failureWarningStep in 1..3) {
        val advanceWarningStep = {
            if (failureWarningStep < 3) {
                val nextStep = failureWarningStep + 1
                failureWarningStep = nextStep
                FocusNotificationManager.showBackupWarningNotification(
                    context = context,
                    step = nextStep,
                    totalSteps = 3,
                    errorReason = failureWarningReason
                )
            } else {
                failureWarningStep = 0
            }
        }

        AlertDialog(
            onDismissRequest = advanceWarningStep,
            shape = RoundedCornerShape(16.dp),
            containerColor = DarkSurface,
            modifier = Modifier
                .border(1.5.dp, CoralPrimary, RoundedCornerShape(16.dp))
                .testTag("manual_export_failure_warning_dialog"),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(CoralPrimary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = CoralPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "تحذير هام ($failureWarningStep/3)",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoralPrimary
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "تعذر حفظ النسخة الاحتياطية اليدوية في مجلد Documents/FocusTomato!",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkTextPrimary
                    )
                    Text(
                        text = "يرجى التأكد من توفر مساحة تخزين كافية على الجهاز وصلاحية الكتابة في مجلد المستندات قبل إغلاق التطبيق أو مسح بياناته.\nالسبب: $failureWarningReason",
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        color = DarkTextSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = advanceWarningStep,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("acknowledge_failure_warning_button")
                ) {
                    Text(
                        text = "أفهم ذلك / متابعة ($failureWarningStep/3)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        )
    }

    if (showUserGuideDialog) {
        AlertDialog(
            onDismissRequest = { showUserGuideDialog = false },
            containerColor = DarkSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = if (isArabic) "دليل المستخدم" else "User Guide",
                    color = DarkTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isArabic) {
                            "1. تقنية بومودورو: قسّم عملك إلى جلسات تركيز (25 دقيقة) تليها استراحة قصيرة (5 دقائق).\n" +
                                "2. إدارة المهام: نظّم مهامك في قوائم اليوم، غدًا، هذا الأسبوع، أو داخل مشاريع ومجلدات مخصصة.\n" +
                                "3. التقويم والإحصائيات: تابع المهام المجدولة والمكتملة بالساعة وراقب تقدمك اليومي والأسبوعي.\n" +
                                "4. النسخ الاحتياطي المحلي: صدّر ملف JSON في أي وقت لحفظ نسخة احتياطية كاملة أو استيرادها مع خيار الدمج أو الاستبدال."
                        } else {
                            "1. Pomodoro Technique: Break work into 25-minute focus sessions followed by 5-minute breaks.\n" +
                                "2. Task Management: Organize tasks into Today, Tomorrow, This Week, or custom Projects & Folders.\n" +
                                "3. Calendar & Statistics: Track scheduled and completed tasks hourly and monitor daily goals.\n" +
                                "4. Local Backup: Export a complete JSON backup anytime and import with Merge or Replace."
                        },
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = DarkTextSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showUserGuideDialog = false }) {
                    Text(if (isArabic) "حسناً" else "Got it", color = CoralPrimary)
                }
            }
        )
    }
}

@Composable
private fun GroupedSettingsCard(
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = DarkSurface,
        border = BorderStroke(1.dp, DarkBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsChevronRow(
    title: String,
    valueText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = DarkTextPrimary,
            modifier = Modifier.weight(1f)
        )
        if (valueText != null) {
            Text(
                text = valueText,
                fontSize = 12.sp,
                color = DarkTextSecondary,
                modifier = Modifier.padding(end = 6.dp)
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = DarkTextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun BackgroundTimerPermissionsDialog(
    uiState: MainUiState,
    s: Strings,
    onDismiss: () -> Unit,
    onToggleLockedInRecents: (Boolean) -> Unit
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val settings = uiState.data.settings
    val perms = uiState.systemPermissions

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = DarkBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("close_background_permissions_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = s.cancel,
                        tint = DarkTextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Icon(Icons.Default.Security, null, tint = CoralPrimary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = s.backgroundTimerPermissionsTitle,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkTextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = DarkOutline)

            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        text = s.backgroundTimerPermissionsSubtitle,
                        fontSize = 13.sp,
                        color = DarkTextSecondary
                    )
                }

                // Card 1: Ignore battery optimization
                item {
                    BackgroundPermissionActionCard(
                        icon = Icons.Default.BatteryChargingFull,
                        iconTint = ForestEmerald,
                        title = s.cardIgnoreBatteryTitle,
                        description = s.cardIgnoreBatteryDesc,
                        statusText = if (perms.ignoringBatteryOptimizations) s.statusEnabledBadge else s.statusDisabledBadge,
                        statusEnabled = perms.ignoringBatteryOptimizations,
                        actionLabel = s.openSystemSettingAction,
                        onClick = { SystemPermissionsHelper.openIgnoreBatteryOptimizations(context) },
                        testTag = "card_ignore_battery_optimization"
                    )
                }

                // Card 2: Allow auto-startup
                item {
                    BackgroundPermissionActionCard(
                        icon = Icons.Default.PlayCircleOutline,
                        iconTint = PriorityLowColor,
                        title = s.cardAllowAutoStartTitle,
                        description = s.cardAllowAutoStartDesc,
                        statusText = null,
                        statusEnabled = false,
                        actionLabel = s.openSystemSettingAction,
                        onClick = { SystemPermissionsHelper.openAutoStartSettings(context) },
                        testTag = "card_allow_auto_startup"
                    )
                }

                // Card 3: Ensure running in background
                item {
                    BackgroundPermissionActionCard(
                        icon = Icons.Default.SettingsApplications,
                        iconTint = SunlightGold,
                        title = s.cardEnsureBackgroundTitle,
                        description = s.cardEnsureBackgroundDesc,
                        statusText = null,
                        statusEnabled = false,
                        actionLabel = s.openSystemSettingAction,
                        onClick = { SystemPermissionsHelper.openAppDetailsSettings(context) },
                        testTag = "card_ensure_running_background"
                    )
                }

                // Card 4: Turn off Power Saving Mode
                item {
                    BackgroundPermissionActionCard(
                        icon = Icons.Default.BatterySaver,
                        iconTint = CoralPrimary,
                        title = s.cardTurnOffPowerSaverTitle,
                        description = s.cardTurnOffPowerSaverDesc,
                        statusText = null,
                        statusEnabled = false,
                        actionLabel = s.openSystemSettingAction,
                        onClick = { SystemPermissionsHelper.openBatterySaverSettings(context) },
                        testTag = "card_turn_off_power_saver"
                    )
                }

                // Card 5: Lock in recent apps
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = DarkSurface,
                        border = BorderStroke(
                            1.dp,
                            if (settings.lockedInRecentsConfirmed) ForestEmerald else DarkOutline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onToggleLockedInRecents(!settings.lockedInRecentsConfirmed) }
                            .testTag("card_lock_in_recent_apps")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(ForestEmerald.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Lock, null, tint = ForestEmerald)
                                }
                                Text(
                                    text = s.cardLockInRecentsTitle,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkTextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Text(
                                text = s.cardLockInRecentsDesc,
                                fontSize = 12.sp,
                                color = DarkTextSecondary
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = s.confirmedLockedLabel,
                                    fontSize = 13.sp,
                                    color = if (settings.lockedInRecentsConfirmed) ForestEmerald else DarkTextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = settings.lockedInRecentsConfirmed,
                                    onCheckedChange = onToggleLockedInRecents,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = ForestEmerald
                                    ),
                                    modifier = Modifier.testTag("toggle_lock_in_recents_confirmed")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackgroundPermissionActionCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    description: String,
    statusText: String?,
    statusEnabled: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = DarkSurface,
        border = BorderStroke(1.dp, DarkOutline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(iconTint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = iconTint)
                }
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (statusText != null) {
                    StatusBadgePill(text = statusText, enabled = statusEnabled)
                }
            }
            Text(
                text = description,
                fontSize = 12.sp,
                color = DarkTextSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = actionLabel,
                    fontSize = 12.sp,
                    color = CoralPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    tint = CoralPrimary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    isGranted: Boolean,
    s: Strings,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = DarkSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                color = DarkTextPrimary,
                modifier = Modifier.weight(1f)
            )
            StatusBadgePill(
                text = if (isGranted) s.statusEnabledBadge else s.statusDisabledBadge,
                enabled = isGranted
            )
        }
    }
}

@Composable
private fun StatusBadgePill(
    text: String,
    enabled: Boolean
) {
    val color = if (enabled) ForestEmerald else PriorityHighColor
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            color = color,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SettingsSliderRow(
    label: String,
    value: Int,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    onChange: (Int) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.sp, color = DarkTextPrimary)
            Text(
                text = "$value $unit".trim(),
                fontSize = 13.sp,
                fontFamily = JetBrainsMonoFontFamily,
                color = CoralPrimary,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = CoralPrimary, activeTrackColor = CoralPrimary)
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = DarkTextPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CoralPrimary)
        )
    }
}

@Composable
private fun SettingsSwitchWithSubtitleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = label,
                fontSize = 13.sp,
                color = DarkTextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = DarkTextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CoralPrimary),
            modifier = Modifier.testTag(testTag)
        )
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
