package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ai.DiscoveredGeminiModel
import com.example.ai.TomatoAiService
import com.example.ai.TomatoChatMessage
import com.example.ai.TomatoGeminiModel
import com.example.ai.TomatoModelTier
import com.example.ai.TomatoPendingActionStatus
import com.example.mascot.LivingTomatoEngine
import com.example.mascot.TomatoState
import com.example.model.AppLanguage
import com.example.ui.theme.CoralContainerDark
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkBorderSubtle
import com.example.ui.theme.DarkIconMuted
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.ForestContainerDark
import com.example.ui.theme.ForestEmerald
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Calendar
import java.util.TimeZone

private val ProBg = DarkBackground
private val ProCard = DarkSurface
private val ProCardBorder = DarkBorderSubtle

@Composable
fun SmilingTomatoMascotIcon(
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val legColor = Color(0xFF4E2A2A)
        val shoeColor = Color(0xFFE05246)
        val legStroke = w * 0.075f

        drawLine(
            color = legColor,
            start = Offset(w * 0.38f, h * 0.74f),
            end = Offset(w * 0.35f, h * 0.90f),
            strokeWidth = legStroke,
            cap = StrokeCap.Round
        )
        drawRoundRect(
            color = shoeColor,
            topLeft = Offset(w * 0.23f, h * 0.86f),
            size = Size(w * 0.17f, h * 0.10f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
        )
        drawLine(
            color = legColor,
            start = Offset(w * 0.62f, h * 0.74f),
            end = Offset(w * 0.65f, h * 0.90f),
            strokeWidth = legStroke,
            cap = StrokeCap.Round
        )
        drawRoundRect(
            color = shoeColor,
            topLeft = Offset(w * 0.60f, h * 0.86f),
            size = Size(w * 0.17f, h * 0.10f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
        )

        val tomatoRed = Color(0xFFE5483B)
        val tomatoShadow = Color(0xFFC8372B)
        drawOval(
            color = tomatoShadow,
            topLeft = Offset(w * 0.12f, h * 0.21f),
            size = Size(w * 0.76f, h * 0.62f)
        )
        drawOval(
            color = tomatoRed,
            topLeft = Offset(w * 0.12f, h * 0.19f),
            size = Size(w * 0.76f, h * 0.59f)
        )
        drawOval(
            color = Color.White.copy(alpha = 0.28f),
            topLeft = Offset(w * 0.22f, h * 0.27f),
            size = Size(w * 0.16f, h * 0.10f)
        )

        val leafGreen = Color(0xFF22C55E)
        val stemDarkGreen = Color(0xFF15803D)
        val crownPath = Path().apply {
            moveTo(w * 0.50f, h * 0.07f)
            lineTo(w * 0.54f, h * 0.18f)
            lineTo(w * 0.68f, h * 0.14f)
            lineTo(w * 0.57f, h * 0.24f)
            lineTo(w * 0.64f, h * 0.30f)
            lineTo(w * 0.50f, h * 0.24f)
            lineTo(w * 0.36f, h * 0.30f)
            lineTo(w * 0.43f, h * 0.24f)
            lineTo(w * 0.32f, h * 0.14f)
            lineTo(w * 0.46f, h * 0.18f)
            close()
        }
        drawPath(path = crownPath, color = leafGreen)
        drawLine(
            color = stemDarkGreen,
            start = Offset(w * 0.50f, h * 0.06f),
            end = Offset(w * 0.50f, h * 0.20f),
            strokeWidth = w * 0.055f,
            cap = StrokeCap.Round
        )

        val eyeColor = Color(0xFF1E1414)
        val eyeRadius = w * 0.048f
        val leftEyeCenter = Offset(w * 0.37f, h * 0.46f)
        val rightEyeCenter = Offset(w * 0.63f, h * 0.46f)
        drawCircle(color = eyeColor, radius = eyeRadius, center = leftEyeCenter)
        drawCircle(color = eyeColor, radius = eyeRadius, center = rightEyeCenter)
        drawCircle(
            color = Color.White,
            radius = eyeRadius * 0.38f,
            center = Offset(leftEyeCenter.x - eyeRadius * 0.25f, leftEyeCenter.y - eyeRadius * 0.25f)
        )
        drawCircle(
            color = Color.White,
            radius = eyeRadius * 0.38f,
            center = Offset(rightEyeCenter.x - eyeRadius * 0.25f, rightEyeCenter.y - eyeRadius * 0.25f)
        )
        val cheekColor = Color(0xFFFF9E99).copy(alpha = 0.65f)
        drawOval(
            color = cheekColor,
            topLeft = Offset(w * 0.24f, h * 0.49f),
            size = Size(w * 0.10f, h * 0.06f)
        )
        drawOval(
            color = cheekColor,
            topLeft = Offset(w * 0.66f, h * 0.49f),
            size = Size(w * 0.10f, h * 0.06f)
        )
        drawArc(
            color = eyeColor,
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(w * 0.41f, h * 0.46f),
            size = Size(w * 0.18f, h * 0.12f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TomatoAiDialog(
    apiKey: String,
    selectedModel: TomatoGeminiModel = TomatoGeminiModel.FLASH_2_5,
    selectedModelId: String = TomatoAiService.ADAPTIVE_MODEL_ID,
    availableModels: List<DiscoveredGeminiModel> = emptyList(),
    isRefreshingModels: Boolean = false,
    liveStatus: String? = null,
    savedRules: List<String> = emptyList(),
    messages: List<TomatoChatMessage>,
    isLoading: Boolean,
    language: AppLanguage,
    mascotState: TomatoState = TomatoState.IDLE_BREATHE,
    onSaveApiKey: (String) -> Unit,
    onSelectModel: (TomatoGeminiModel) -> Unit = {},
    onSelectModelId: (String) -> Unit = { onSelectModel(TomatoGeminiModel.fromModelId(it)) },
    onRefreshModels: () -> Unit = {},
    onSendMessage: (String) -> Unit,
    onSendMultimodalMessage: (String, String?, String?) -> Unit = { txt, _, _ -> onSendMessage(txt) },
    onStopGenerating: () -> Unit = {},
    onRegenerateMessage: (String) -> Unit = {},
    onUndoMessageAction: (String) -> Unit = {},
    onConfirmPreview: (String) -> Unit = {},
    onCancelPreview: (String) -> Unit = {},
    onClearSavedRules: () -> Unit = {},
    pendingTasksCount: Int = 0,
    overdueTasksCount: Int = 0,
    onClearChat: () -> Unit,
    onOpenMascotDebug: () -> Unit = {},
    onDismiss: () -> Unit,
    isEmbeddedTab: Boolean = false
) {
    if (!isEmbeddedTab) {
        BackHandler(onBack = onDismiss)
    }
    val isImeOpen = WindowInsets.isImeVisible

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val isArabic = language == AppLanguage.AR

    var showKeyEditor by remember(apiKey) { mutableStateOf(apiKey.isBlank()) }
    var draftKey by remember(apiKey) { mutableStateOf(apiKey) }
    var showKeyPlaintext by remember { mutableStateOf(false) }
    var inputMessage by remember { mutableStateOf("") }
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var showMemoryDialog by remember { mutableStateOf(false) }

    // Attached image preview state before sending
    var pendingImageBase64 by remember { mutableStateOf<String?>(null) }
    var pendingImageBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Voice-to-Task (Darija) recording state
    var isRecordingAudio by remember { mutableStateOf(false) }
    var audioRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var audioFile by remember { mutableStateOf<File?>(null) }

    fun stopAndSendAudio() {
        try {
            audioRecorder?.apply {
                stop()
                release()
            }
        } catch (_: Exception) {
        }
        audioRecorder = null
        isRecordingAudio = false
        val f = audioFile
        audioFile = null
        if (f != null && f.exists() && f.length() > 0L) {
            try {
                val bytes = f.readBytes()
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                f.delete()
                val prompt = if (isArabic) {
                    "استمع إلى هذه الرسالة الصوتية (بالدارجة المغربية أو العربية) ونفّذ المطلوب مباشرة بتحويلها إلى مهام أو إجراءات في التطبيق."
                } else {
                    "Listen to this voice command and convert it directly into tasks or actions in the app."
                }
                onSendMultimodalMessage(prompt, b64, "audio/mp4")
            } catch (_: Exception) {
            }
        }
    }

    fun startAudioRecording() {
        try {
            val outFile = File(context.cacheDir, "tomato_voice_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64000)
                setAudioSamplingRate(16000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            audioFile = outFile
            audioRecorder = recorder
            isRecordingAudio = true
        } catch (_: Exception) {
            isRecordingAudio = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                audioRecorder?.release()
            } catch (_: Exception) {
            }
            audioRecorder = null
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startAudioRecording()
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null && !isLoading) {
            try {
                val rawBmp = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it)
                }
                if (rawBmp != null) {
                    val maxDim = 1024
                    val ratio = minOf(maxDim.toFloat() / rawBmp.width, maxDim.toFloat() / rawBmp.height, 1f)
                    val scaled = if (ratio < 1f) {
                        Bitmap.createScaledBitmap(rawBmp, (rawBmp.width * ratio).toInt(), (rawBmp.height * ratio).toInt(), true)
                    } else rawBmp
                    val baos = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                    pendingImageBase64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    pendingImageBitmap = scaled
                }
            } catch (_: Exception) {
            }
        }
    }

    val listState = rememberLazyListState()
    val showScrollToBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total <= 1) false
            else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible < total - 2
            }
        }
    }

    val lastMsgLen = messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(messages.size, lastMsgLen) {
        if (messages.isNotEmpty() && !showScrollToBottom) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val activeModelBadge = remember(selectedModelId, availableModels, isArabic) {
        if (selectedModelId == TomatoAiService.ADAPTIVE_MODEL_ID) {
            if (isArabic) "✨ متكيف (تلقائي)" else "✨ Adaptive"
        } else {
            availableModels.find { it.modelId == selectedModelId }?.shortBadge
                ?: selectedModelId.removePrefix("gemini-").take(18)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tomato_ai_screen"),
        color = ProBg,
        contentColor = DarkTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .then(if (!isEmbeddedTab) Modifier.navigationBarsPadding() else Modifier)
                .imePadding()
        ) {
            // Modern Compact Matte Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ProBg)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isEmbeddedTab) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("tomato_ai_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isArabic) "إغلاق" else "Close",
                            tint = DarkTextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }

                SmallFlatTomatoMascot(size = 34.dp)

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tomato AI",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkTextPrimary,
                        maxLines = 1
                    )
                    // Pill-shaped Interactive Model Selector Dropdown
                    Box {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = ProCard,
                            border = BorderStroke(1.dp, CoralPrimary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .clickable {
                                    modelDropdownExpanded = true
                                    onRefreshModels()
                                }
                                .testTag("tomato_ai_model_selector")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = activeModelBadge,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CoralPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = CoralPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = modelDropdownExpanded,
                            onDismissRequest = { modelDropdownExpanded = false },
                            containerColor = ProCard
                        ) {
                            // Top Default Option: Adaptive (Auto)
                            val isAdaptive = selectedModelId == TomatoAiService.ADAPTIVE_MODEL_ID
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = if (isArabic) "✨ متكيف (تلقائي)" else "✨ Adaptive (Auto)",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isAdaptive) CoralPrimary else DarkTextPrimary
                                        )
                                        Text(
                                            text = if (isArabic) "يختار أفضل نموذج تلقائياً حسب صعوبة طلبك" else "Auto-routes between Lite, Flash & Pro",
                                            fontSize = 11.sp,
                                            color = DarkTextSecondary
                                        )
                                    }
                                },
                                trailingIcon = {
                                    if (isAdaptive) {
                                        Icon(Icons.Default.Check, null, tint = CoralPrimary, modifier = Modifier.size(18.dp))
                                    }
                                },
                                onClick = {
                                    onSelectModelId(TomatoAiService.ADAPTIVE_MODEL_ID)
                                    modelDropdownExpanded = false
                                }
                            )

                            HorizontalDivider(color = ProCardBorder)

                            val grouped = availableModels.groupBy { it.tier }
                            listOf(TomatoModelTier.LITE, TomatoModelTier.FLASH, TomatoModelTier.PRO).forEach { tier ->
                                val tierModels = grouped[tier].orEmpty()
                                if (tierModels.isNotEmpty()) {
                                    Text(
                                        text = if (isArabic) tier.labelAr else tier.labelEn,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = DarkTextSecondary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                    tierModels.forEach { m ->
                                        val isSelected = selectedModelId == m.modelId
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = m.shortBadge,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) CoralPrimary else DarkTextPrimary
                                                )
                                            },
                                            trailingIcon = {
                                                if (isSelected) {
                                                    Icon(Icons.Default.Check, null, tint = CoralPrimary, modifier = Modifier.size(16.dp))
                                                }
                                            },
                                            onClick = {
                                                onSelectModelId(m.modelId)
                                                modelDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = ProCardBorder)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isRefreshingModels) {
                                            if (isArabic) "جاري تحديث النماذج..." else "Refreshing..."
                                        } else {
                                            if (isArabic) "🔄 تحديث قائمة النماذج" else "🔄 Refresh Live Models"
                                        },
                                        fontSize = 12.sp,
                                        color = CoralPrimary
                                    )
                                },
                                onClick = { onRefreshModels() }
                            )
                        }
                    }
                }

                // Quick Clear / New Chat button
                IconButton(
                    onClick = onClearChat,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("tomato_ai_clear_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = if (isArabic) "محادثة جديدة" else "New Chat",
                        tint = DarkIconMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Neat Overflow Menu: New Chat / Saved Memory Rules / Settings
                Box {
                    IconButton(
                        onClick = { overflowMenuExpanded = true },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Menu",
                            tint = DarkIconMuted
                        )
                    }
                    DropdownMenu(
                        expanded = overflowMenuExpanded,
                        onDismissRequest = { overflowMenuExpanded = false },
                        containerColor = ProCard
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Default.Add, null, tint = CoralPrimary, modifier = Modifier.size(18.dp)) },
                            text = { Text(if (isArabic) "محادثة جديدة" else "New Chat", color = DarkTextPrimary, fontSize = 13.sp) },
                            onClick = {
                                overflowMenuExpanded = false
                                onClearChat()
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Default.Psychology, null, tint = ForestEmerald, modifier = Modifier.size(18.dp)) },
                            text = {
                                Text(
                                    text = if (isArabic) "القواعد المحفوظة (${savedRules.size})" else "Saved Rules (${savedRules.size})",
                                    color = DarkTextPrimary,
                                    fontSize = 13.sp
                                )
                            },
                            onClick = {
                                overflowMenuExpanded = false
                                showMemoryDialog = true
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.Key, null, tint = DarkIconMuted, modifier = Modifier.size(18.dp)) },
                            text = { Text(if (isArabic) "إعدادات مفتاح API" else "API Key Settings", color = DarkTextPrimary, fontSize = 13.sp) },
                            onClick = {
                                overflowMenuExpanded = false
                                showKeyEditor = !showKeyEditor
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.Science, null, tint = DarkIconMuted, modifier = Modifier.size(18.dp)) },
                            text = { Text(if (isArabic) "لوحة تعابير Tomato" else "Mascot Debug Panel", color = DarkTextPrimary, fontSize = 13.sp) },
                            onClick = {
                                overflowMenuExpanded = false
                                onOpenMascotDebug()
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = ProCardBorder)

            // API Key Setup Panel
            AnimatedVisibility(visible = showKeyEditor) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ProCard,
                    border = BorderStroke(1.dp, ProCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (isArabic) "ربط مفتاح Gemini API" else "Connect Gemini API Key",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkTextPrimary
                        )
                        Text(
                            text = if (isArabic) {
                                "أدخل مفتاح Google Gemini API لتفعيل المحادثة المباشرة، اكتشاف النماذج، والأوامر الصوتية والصور."
                            } else {
                                "Enter your Google Gemini API key to unlock live model discovery, streaming, voice, and image scheduling."
                            },
                            fontSize = 12.sp,
                            color = DarkTextSecondary
                        )
                        OutlinedTextField(
                            value = draftKey,
                            onValueChange = { draftKey = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tomato_ai_key_input"),
                            placeholder = { Text("AIzaSy...", color = DarkTextSecondary.copy(alpha = 0.6f)) },
                            singleLine = true,
                            visualTransformation = if (showKeyPlaintext) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKeyPlaintext = !showKeyPlaintext }) {
                                    Icon(
                                        imageVector = if (showKeyPlaintext) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = null,
                                        tint = DarkIconMuted
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CoralPrimary,
                                unfocusedBorderColor = ProCardBorder,
                                focusedTextColor = DarkTextPrimary,
                                unfocusedTextColor = DarkTextPrimary,
                                cursorColor = CoralPrimary,
                                focusedContainerColor = ProBg,
                                unfocusedContainerColor = ProBg
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            if (apiKey.isNotBlank()) {
                                TextButton(onClick = { showKeyEditor = false }) {
                                    Text(if (isArabic) "إلغاء" else "Cancel", color = DarkTextSecondary)
                                }
                                Spacer(Modifier.width(8.dp))
                            }
                            Button(
                                onClick = {
                                    val clean = draftKey.trim()
                                    if (clean.isNotEmpty()) {
                                        onSaveApiKey(clean)
                                        showKeyEditor = false
                                    }
                                },
                                enabled = draftKey.trim().isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("tomato_ai_save_key_button")
                            ) {
                                Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isArabic) "حفظ وبدء المحادثة" else "Save & Start", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Main Chat Area
            if (apiKey.isNotBlank() && !showKeyEditor) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (messages.isEmpty() && !isLoading) {
                        // Smart Empty State with 4 Clean Starter Cards
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            LivingTomatoEngine(
                                state = TomatoState.PEEK_EDGE,
                                size = 84.dp
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = if (isArabic) "مرحباً! كيف أساعدك اليوم؟" else "Hey! How can I help today?",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkTextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (isArabic) {
                                    "مدعوم بالتوجيه الذكي بين النماذج، الأوامر الصوتية، واستخراج الجداول من الصور."
                                } else {
                                    "Powered by Adaptive model routing, voice commands, and image-to-schedule."
                                },
                                fontSize = 13.sp,
                                color = DarkTextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 360.dp)
                            )
                            Spacer(Modifier.height(22.dp))

                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.widthIn(max = 420.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    StarterActionCard(
                                        emoji = "☀️",
                                        title = if (isArabic) "نظم لي نهاري" else "Plan My Day",
                                        subtitle = if (isArabic) "خطة ذكية لمهام اليوم" else "Smart daily schedule",
                                        onClick = { onSendMessage(TomatoAiService.buildDailyBriefingPrompt(isArabic)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    StarterActionCard(
                                        emoji = "📷",
                                        title = if (isArabic) "صور جدول الحصص" else "Image to Schedule",
                                        subtitle = if (isArabic) "استخرج المهام من صورة" else "Extract tasks from photo",
                                        onClick = { imagePickerLauncher.launch("image/*") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    StarterActionCard(
                                        emoji = "📊",
                                        title = if (isArabic) "تقرير الأسبوع" else "Weekly Audit",
                                        subtitle = if (isArabic) "ملخص إنجازاتك وتركيزك" else "Focus & streak summary",
                                        onClick = {
                                            onSendMessage(
                                                if (isArabic) "استخدم أداة get_weekly_audit_data وقدّم لي تقريراً أسبوعياً شاملاً عن إنجازاتي وساعات تركيزي والمهام المؤجلة"
                                                else "Run get_weekly_audit_data and give me a weekly productivity audit"
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    StarterActionCard(
                                        emoji = "🍅",
                                        title = if (isArabic) "بدا جلسة تركيز" else "Start Focus",
                                        subtitle = if (isArabic) "مؤقت بومودورو 25 دقيقة" else "25m Pomodoro session",
                                        onClick = {
                                            onSendMessage(
                                                if (isArabic) "ابدأ جلسة بومودورو 25 دقيقة الآن"
                                                else "Start a 25 minute Pomodoro session now"
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                TomatoMessageBubble(
                                    message = msg,
                                    isArabic = isArabic,
                                    onEditApiKey = { showKeyEditor = true },
                                    onCopyText = { textToCopy ->
                                        clipboard.setText(AnnotatedString(textToCopy))
                                        Toast.makeText(
                                            context,
                                            if (isArabic) "تم نسخ النص" else "Copied",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    onRegenerate = { onRegenerateMessage(msg.id) },
                                    onUndoAction = { onUndoMessageAction(msg.id) },
                                    onConfirmPreview = { onConfirmPreview(msg.id) },
                                    onCancelPreview = { onCancelPreview(msg.id) }
                                )
                            }

                            if (isLoading) {
                                item(key = "tomato_live_status_pill") {
                                    LiveStatusIndicatorPill(
                                        statusText = liveStatus ?: if (isArabic) "جاري التحليل..." else "Analyzing..."
                                    )
                                }
                            }
                        }

                        // Floating Scroll-to-Bottom Button
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showScrollToBottom,
                            enter = fadeIn() + scaleIn(),
                            exit = fadeOut() + scaleOut(),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(14.dp)
                        ) {
                            SmallFloatingActionButton(
                                onClick = {
                                    scope.launch {
                                        if (messages.isNotEmpty()) {
                                            listState.animateScrollToItem(messages.size - 1)
                                        }
                                    }
                                },
                                containerColor = ProCard,
                                contentColor = CoralPrimary,
                                shape = CircleShape
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Scroll to bottom")
                            }
                        }
                    }
                }

                // Floating Bottom Input Dock (clears FloatingBottomNavDock when IME is closed)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ProBg)
                        .padding(
                            top = 4.dp,
                            bottom = if (isEmbeddedTab && !isImeOpen) MatteDockBottomClearance else 10.dp
                        )
                ) {
                    // Horizontally Scrollable Smart Quick Chips
                    val utcHour = remember {
                        Calendar.getInstance(TimeZone.getTimeZone("UTC")).get(Calendar.HOUR_OF_DAY)
                    }
                    val smartChips = remember(isArabic, utcHour, pendingTasksCount, overdueTasksCount) {
                        buildList {
                            if (pendingTasksCount > 0 || overdueTasksCount > 0) {
                                add(
                                    (if (isArabic) "🔄 تخربق ليا النهار" else "🔄 Rebuild My Day") to
                                        (if (isArabic) "تخربق ليا النهار: اقرأ مهامي المتبقية والوقت المتبقي اليوم وأعد بناء جدول واقعي" else "Rebuild a realistic schedule for today")
                                )
                            }
                            if (utcHour < 13) {
                                add((if (isArabic) "☀️ خطة الصباح" else "☀️ Morning Plan") to TomatoAiService.buildDailyBriefingPrompt(isArabic))
                            } else {
                                add((if (isArabic) "🌙 مراجعة المساء" else "🌙 Nightly Review") to TomatoAiService.buildNightlyReviewPrompt(isArabic))
                            }
                            add(
                                (if (isArabic) "📊 التقرير الأسبوعي" else "📊 Weekly Audit") to
                                    (if (isArabic) "استخدم أداة get_weekly_audit_data وقدّم لي تقريراً أسبوعياً شاملاً عن إنجازاتي وساعات تركيزي والمهام المؤجلة" else "Run get_weekly_audit_data and give me a weekly audit")
                            )
                            add(
                                (if (isArabic) "🔁 ترحيل المتبقي لغداً" else "🔁 Carry Over") to
                                    (if (isArabic) "استخدم carry_over_unfinished لترحيل البومودوروات المتبقية من اليوم إلى أقرب وقت متاح غداً" else "Use carry_over_unfinished to move remaining Pomodoros to tomorrow")
                            )
                            add(
                                (if (isArabic) "🍅 ابدأ 25 د" else "🍅 Start 25m") to
                                    (if (isArabic) "ابدأ جلسة بومودورو 25 دقيقة الآن" else "Start a 25 minute Pomodoro session now")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        smartChips.forEach { (label, prompt) ->
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = ProCard,
                                border = BorderStroke(1.dp, ProCardBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .clickable(enabled = !isLoading) { onSendMessage(prompt) }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = DarkTextPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Image Attachment Thumbnail Preview before sending
                    AnimatedVisibility(visible = pendingImageBitmap != null) {
                        pendingImageBitmap?.let { bmp ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ProCard)
                                    .border(1.dp, CoralPrimary.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    .padding(6.dp)
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Attachment",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (isArabic) "صورة جاهزة للإرسال" else "Image ready to send",
                                    fontSize = 12.sp,
                                    color = DarkTextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        pendingImageBitmap = null
                                        pendingImageBase64 = null
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Close, null, tint = DarkTextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Rounded Floating Input Container
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ProCard,
                        border = BorderStroke(1.dp, if (isRecordingAudio) CoralPrimary else ProCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { imagePickerLauncher.launch("image/*") },
                                enabled = !isLoading && !isRecordingAudio,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Image,
                                    contentDescription = if (isArabic) "صورة" else "Image",
                                    tint = DarkIconMuted,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (isRecordingAudio) {
                                        stopAndSendAudio()
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) startAudioRecording()
                                        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (isRecordingAudio) CoralPrimary.copy(alpha = 0.22f) else Color.Transparent)
                            ) {
                                Icon(
                                    imageVector = if (isRecordingAudio) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = if (isArabic) "صوت" else "Voice",
                                    tint = if (isRecordingAudio) CoralPrimary else DarkIconMuted,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (inputMessage.isEmpty()) {
                                    Text(
                                        text = when {
                                            isRecordingAudio -> if (isArabic) "🎙️ جارٍ التسجيل... اضغط لإرسال الصوت" else "🎙️ Recording... tap stop"
                                            isArabic -> "اسأل Tomato AI أو أرسل جدولك..."
                                            else -> "Ask Tomato AI..."
                                        },
                                        fontSize = 14.sp,
                                        color = if (isRecordingAudio) CoralPrimary else DarkTextSecondary.copy(alpha = 0.65f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = inputMessage,
                                    onValueChange = { inputMessage = it },
                                    textStyle = TextStyle(
                                        color = DarkTextPrimary,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp
                                    ),
                                    cursorBrush = SolidColor(CoralPrimary),
                                    maxLines = 5,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            if (!isLoading) {
                                                val txt = inputMessage.trim()
                                                val imgB64 = pendingImageBase64
                                                if (txt.isNotEmpty() || imgB64 != null) {
                                                    inputMessage = ""
                                                    pendingImageBase64 = null
                                                    pendingImageBitmap = null
                                                    if (imgB64 != null) {
                                                        val p = txt.ifBlank {
                                                            if (isArabic) "استخرج جميع الحصص أو المهام من هذه الصورة وجدولها كمهام بومودورو."
                                                            else "Extract and schedule Pomodoro tasks from this image."
                                                        }
                                                        onSendMultimodalMessage(p, imgB64, "image/jpeg")
                                                    } else {
                                                        onSendMessage(txt)
                                                    }
                                                }
                                            }
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tomato_ai_message_input")
                                )
                            }

                            // Dynamic Send / Stop-Generating Button
                            val canSend = inputMessage.trim().isNotEmpty() || pendingImageBase64 != null
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isLoading -> CoralPrimary.copy(alpha = 0.22f)
                                            canSend -> CoralPrimary
                                            else -> DarkSurfaceVariant
                                        }
                                    )
                                    .clickable(enabled = isLoading || canSend) {
                                        if (isLoading) {
                                            onStopGenerating()
                                        } else {
                                            val txt = inputMessage.trim()
                                            val imgB64 = pendingImageBase64
                                            inputMessage = ""
                                            pendingImageBase64 = null
                                            pendingImageBitmap = null
                                            if (imgB64 != null) {
                                                val p = txt.ifBlank {
                                                    if (isArabic) "استخرج جميع الحصص أو المهام من هذه الصورة وجدولها كمهام بومودورو."
                                                    else "Extract and schedule Pomodoro tasks from this image."
                                                }
                                                onSendMultimodalMessage(p, imgB64, "image/jpeg")
                                            } else if (txt.isNotEmpty()) {
                                                onSendMessage(txt)
                                            }
                                        }
                                    }
                                    .testTag("tomato_ai_send_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isLoading) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                                    contentDescription = if (isLoading) "Stop" else "Send",
                                    tint = when {
                                        isLoading -> CoralPrimary
                                        canSend -> Color.White
                                        else -> DarkIconMuted
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Saved Memory Rules Dialog
    if (showMemoryDialog) {
        AlertDialog(
            onDismissRequest = { showMemoryDialog = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = ProCard,
            title = {
                Text(
                    text = if (isArabic) "🧠 القواعد المحفوظة في الذاكرة" else "🧠 Saved AI Memory Rules",
                    color = DarkTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (savedRules.isEmpty()) {
                    Text(
                        text = if (isArabic) "لا توجد قواعد محفوظة بعد. أخبر Tomato AI بتفضيلاتك (مثل: خصص 3 بومودورو للرياضيات) وسيحفظها تلقائياً." else "No saved rules yet.",
                        color = DarkTextSecondary,
                        fontSize = 13.sp
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedRules.forEach { r ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ProBg,
                                border = BorderStroke(1.dp, ProCardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "• $r",
                                    color = DarkTextPrimary,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMemoryDialog = false }) {
                    Text(if (isArabic) "إغلاق" else "Close", color = CoralPrimary)
                }
            },
            dismissButton = {
                if (savedRules.isNotEmpty()) {
                    TextButton(onClick = {
                        onClearSavedRules()
                        showMemoryDialog = false
                    }) {
                        Text(if (isArabic) "مسح الكل" else "Clear All", color = DarkTextSecondary)
                    }
                }
            }
        )
    }
}

@Composable
private fun StarterActionCard(
    emoji: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ProCard,
        border = BorderStroke(1.dp, ProCardBorder),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = emoji, fontSize = 20.sp)
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = DarkTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = DarkTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiveStatusIndicatorPill(statusText: String) {
    val infinite = rememberInfiniteTransition(label = "live_status_pulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = ProCard,
        border = BorderStroke(1.dp, CoralPrimary.copy(alpha = 0.35f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(CoralPrimary)
            )
            Text(
                text = statusText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = DarkTextSecondary
            )
        }
    }
}

@Composable
private fun TomatoMessageBubble(
    message: TomatoChatMessage,
    isArabic: Boolean,
    onEditApiKey: () -> Unit,
    onCopyText: (String) -> Unit = {},
    onRegenerate: () -> Unit = {},
    onUndoAction: () -> Unit = {},
    onConfirmPreview: () -> Unit = {},
    onCancelPreview: () -> Unit = {}
) {
    val alignment = if (message.isUser) Alignment.End else Alignment.Start
    val bubbleBg = when {
        message.isUser -> CoralContainerDark
        message.isError -> Color(0xFF2B1618)
        else -> ProCard
    }
    val borderColor = when {
        message.isUser -> CoralPrimary.copy(alpha = 0.45f)
        message.isError -> Color(0xFFEF4444).copy(alpha = 0.6f)
        else -> ProCardBorder
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (message.isUser) 16.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 16.dp
            ),
            color = bubbleBg,
            border = BorderStroke(1.dp, borderColor),
            modifier = if (message.isUser) {
                Modifier.widthIn(max = 320.dp)
            } else {
                Modifier.fillMaxWidth(0.95f)
            }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!message.isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SmilingTomatoMascotIcon(size = 18.dp)
                        Text(
                            text = "Tomato AI",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (message.isError) Color(0xFFEF4444) else CoralPrimary
                        )
                    }
                }

                if (message.executedActions.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ForestEmerald.copy(alpha = 0.12f))
                            .border(1.dp, ForestEmerald.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        message.executedActions.forEach { actionSummary ->
                            Text(
                                text = actionSummary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = ForestEmerald,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }

                if (message.isStreaming && message.text.isBlank()) {
                    Text(
                        text = if (isArabic) "يكتب الآن..." else "Typing...",
                        fontSize = 13.sp,
                        color = DarkTextSecondary
                    )
                } else if (message.isUser) {
                    Text(
                        text = message.text,
                        fontSize = 14.sp,
                        color = Color.White,
                        lineHeight = 20.sp
                    )
                } else {
                    TomatoMarkdownText(
                        markdown = message.text,
                        color = DarkTextPrimary,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                }

                // Upgraded Structured Action Preview Card
                message.pendingPreview?.let { preview ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ProBg,
                        border = BorderStroke(1.dp, CoralPrimary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = preview.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoralPrimary
                            )
                            preview.items.forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ProCard,
                                    border = BorderStroke(1.dp, ProCardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = item,
                                        fontSize = 12.sp,
                                        color = DarkTextPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                            when (preview.status) {
                                TomatoPendingActionStatus.PENDING -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                                    ) {
                                        OutlinedButton(
                                            onClick = onCancelPreview,
                                            border = BorderStroke(1.dp, ProCardBorder),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(if (isArabic) "إلغاء" else "Cancel", color = DarkTextSecondary, fontSize = 12.sp)
                                        }
                                        Button(
                                            onClick = onConfirmPreview,
                                            colors = ButtonDefaults.buttonColors(containerColor = ForestEmerald, contentColor = Color.White),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(if (isArabic) "تأكيد" else "Confirm", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                TomatoPendingActionStatus.CONFIRMED -> {
                                    Text(
                                        text = if (isArabic) "✅ تم التأكيد والتنفيذ" else "✅ Confirmed & Executed",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ForestEmerald
                                    )
                                }
                                TomatoPendingActionStatus.CANCELLED -> {
                                    Text(
                                        text = if (isArabic) "❌ تم الإلغاء" else "❌ Cancelled",
                                        fontSize = 12.sp,
                                        color = DarkTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                if (message.isError && message.text.contains("API", ignoreCase = true)) {
                    TextButton(
                        onClick = onEditApiKey,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Outlined.Key, null, tint = CoralPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isArabic) "تحديث مفتاح API" else "Update API Key",
                            fontSize = 12.sp,
                            color = CoralPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Subtle AI Footer: Model Badge + Copy + Regenerate + Undo
                if (!message.isUser && !message.isStreaming && message.text.isNotBlank()) {
                    HorizontalDivider(color = ProCardBorder.copy(alpha = 0.7f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = message.answeredByModel ?: "⚡ Gemini",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = DarkTextSecondary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onCopyText(message.text) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = if (isArabic) "نسخ" else "Copy",
                                    tint = DarkIconMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            IconButton(
                                onClick = onRegenerate,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = if (isArabic) "إعادة" else "Regenerate",
                                    tint = DarkIconMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            if (message.canUndo) {
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = CoralPrimary.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable(onClick = onUndoAction)
                                ) {
                                    Text(
                                        text = if (isArabic) "تراجع" else "Undo",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CoralPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            } else if (message.undoDone) {
                                Text(
                                    text = if (isArabic) "تم التراجع" else "Undone",
                                    fontSize = 10.sp,
                                    color = DarkTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
