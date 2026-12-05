package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CaptureMode
import com.example.model.ModelDownloadState
import com.example.model.PermissionSnapshot
import com.example.model.PipelineStatus
import com.example.model.ServiceRuntimeState
import com.example.model.SpeechConfig
import com.example.model.TranslationConfig
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealLight
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    captureMode: CaptureMode,
    speechConfig: SpeechConfig,
    translationConfig: TranslationConfig,
    serviceState: ServiceRuntimeState,
    permissions: PermissionSnapshot,
    isSpeechReady: Boolean,
    isMlKitReady: Boolean,
    downloadState: ModelDownloadState,
    onSelectMode: (CaptureMode) -> Unit,
    onStartClicked: () -> Unit,
    onStopClicked: () -> Unit,
    onToggleOverlayClicked: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onOpenModelsTab: () -> Unit,
    onClearHistory: () -> Unit,
    onGeminiApiKeyChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var apiKeyText by remember { mutableStateOf("") }
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HeroStatusCard(serviceState = serviceState)
            }

            item {
                Text(
                    text = "انتخاب حالت دریافت صدا",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeSelectionCard(
                        title = "حالت زنده (صدای داخلی)",
                        subtitle = if (permissions.supportsInternalAudio) {
                            "یوتیوب، مرورگر و پخش‌کننده‌ها"
                        } else {
                            "نیازمند اندروید ۱۰ به بالا"
                        },
                        icon = Icons.Rounded.GraphicEq,
                        selected = captureMode == CaptureMode.INTERNAL_AUDIO,
                        enabled = permissions.supportsInternalAudio && !serviceState.isRunning,
                        badge = if (permissions.supportsInternalAudio) "Android 10+" else "غیرفعال",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mode_internal_card"),
                        onClick = { onSelectMode(CaptureMode.INTERNAL_AUDIO) }
                    )

                    ModeSelectionCard(
                        title = "حالت مستقل (میکروفون)",
                        subtitle = "دریافت صدا از میکروفون گوشی",
                        icon = Icons.Rounded.Mic,
                        selected = captureMode == CaptureMode.MICROPHONE,
                        enabled = !serviceState.isRunning,
                        badge = "همه دستگاه‌ها",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mode_mic_card"),
                        onClick = { onSelectMode(CaptureMode.MICROPHONE) }
                    )
                }
            }

            item {
                ReadinessChecklistCard(
                    permissions = permissions,
                    captureMode = captureMode,
                    speechConfig = speechConfig,
                    translationConfig = translationConfig,
                    isSpeechReady = isSpeechReady,
                    isMlKitReady = isMlKitReady,
                    downloadState = downloadState,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                    onRequestAudioPermission = onRequestAudioPermission,
                    onOpenModelsTab = onOpenModelsTab
                )
            }

            item {
                PrimaryControlBar(
                    serviceState = serviceState,
                    onStartClicked = onStartClicked,
                    onStopClicked = onStopClicked,
                    onToggleOverlayClicked = onToggleOverlayClicked
                )
            }

            item {
                AnimatedVisibility(visible = !serviceState.silenceWarning.isNullOrBlank() || !serviceState.errorMessage.isNullOrBlank()) {
                    val msg = serviceState.errorMessage ?: serviceState.silenceWarning.orEmpty()
                    val isErr = !serviceState.errorMessage.isNullOrBlank()
                    Surface(
                        color = if (isErr) RoseContainer else AmberContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, if (isErr) RoseError.copy(alpha = 0.5f) else AmberAccent.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isErr) Icons.Rounded.ErrorOutline else Icons.Rounded.WarningAmber,
                                contentDescription = "هشدار وضعیت",
                                tint = if (isErr) RoseError else AmberAccent
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "کلید API Gemini (ترجمه آنلاین)",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = apiKeyText,
                        onValueChange = {
                            apiKeyText = it
                            onGeminiApiKeyChanged(it)
                        },
                        label = { Text("کلید API را اینجا بگذارید...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "کلید رایگان را از https://aistudio.google.com بگیرید و اینجا بگذارید.",
                        style = MaterialTheme.typography.caption,
                        color = TextSecondary
                    )
                }
            }

            item {
                LiveInAppSubtitleCard(serviceState = serviceState)
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "تاریخچه ترجمه‌های اخیر (${serviceState.recentEntries.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (serviceState.recentEntries.isNotEmpty()) {
                        IconButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("clear_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ClearAll,
                                contentDescription = "پاک کردن تاریخچه",
                                tint = TextSecondary
                            )
                        }
                    }
                }
            }

            if (serviceState.recentEntries.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateCard),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Subtitles,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "هنوز زیرنویسی ثبت نشده است",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "پس از شروع سرویس و پخش صوت انگلیسی، متن اصلی و ترجمه فارسی اینجا و روی پنجره شناور ظاهر می‌شوند.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(serviceState.recentEntries, key = { it.id }) { entry ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateCard),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = entry.engineLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TealLight
                                )
                                Text(
                                    text = formatTime(entry.timestampMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = entry.englishText,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SpaceGroteskFontFamily),
                                    color = TextSecondary,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text(
                                text = entry.persianText,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatusCard(serviceState: ServiceRuntimeState) {
    val pulseTransition = rememberInfiniteTransition(label = "status_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse_alpha"
    )

    val (badgeBg, badgeColor) = when {
        serviceState.status.isError -> RoseContainer to RoseError
        serviceState.status == PipelineStatus.SHOWING_SUBTITLE -> EmeraldContainer to EmeraldSuccess
        serviceState.status == PipelineStatus.TRANSLATING -> AmberContainer to AmberAccent
        serviceState.isRunning -> TealContainer to TealLight
        else -> SlateCardElevated to TextSecondary
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_subtitle_1796116429517),
                contentDescription = "تصویر موج صوتی FarsiSub",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MidnightBg.copy(alpha = 0.45f),
                                MidnightBg.copy(alpha = 0.92f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "FarsiSub",
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = SpaceGroteskFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "دستیار زیرنویس زنده و ترجمه فارسی",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }

                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        badgeColor.copy(alpha = if (serviceState.isRunning) pulseAlpha else 1f)
                                    )
                            )
                            Text(
                                text = serviceState.status.titleFa,
                                style = MaterialTheme.typography.labelLarge,
                                color = badgeColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    text = serviceState.statusDetail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (serviceState.isRunning) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { (serviceState.audioLevelRms * 5f).coerceIn(0.04f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = TealPrimary,
                            trackColor = SlateCardElevated
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = serviceState.activeMode?.titleFa ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = TealLight
                            )
                            if (serviceState.lastLatencyMs > 0L) {
                                Text(
                                    text = "تأخیر ترجمه: ${serviceState.lastLatencyMs}ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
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
private fun ModeSelectionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    enabled: Boolean,
    badge: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val borderColor = if (selected) TealPrimary else SlateBorder
    val containerColor = if (selected) TealContainer.copy(alpha = 0.55f) else SlateCard

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) containerColor else SlateCard.copy(alpha = 0.5f)
        ),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (selected) TealLight else TextSecondary,
                    modifier = Modifier.size(26.dp)
                )
                Surface(
                    color = if (selected) TealPrimary.copy(alpha = 0.2f) else SlateCardElevated,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) TealLight else TextSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (enabled) TextPrimary else TextSecondary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReadinessChecklistCard(
    permissions: PermissionSnapshot,
    captureMode: CaptureMode,
    speechConfig: SpeechConfig,
    translationConfig: TranslationConfig,
    isSpeechReady: Boolean,
    isMlKitReady: Boolean,
    downloadState: ModelDownloadState,
    onRequestOverlayPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onOpenModelsTab: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateCard),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "وضعیت آماده‌سازی و مجوزها",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (downloadState.isDownloading) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = downloadState.statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TealLight
                    )
                    LinearProgressIndicator(
                        progress = { downloadState.progressPercent / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = TealPrimary
                    )
                }
            }

            ReadinessRow(
                label = "مجوز پنجره شناور روی برنامه‌ها",
                isReady = permissions.hasOverlayPermission,
                actionLabel = "فعال‌سازی",
                onClick = onRequestOverlayPermission
            )
            ReadinessRow(
                label = "مجوز دسترسی به صدا و میکروفون",
                isReady = permissions.hasRecordAudioPermission,
                actionLabel = "تأیید مجوز",
                onClick = onRequestAudioPermission
            )
            ReadinessRow(
                label = "موتور گفتار: ${speechConfig.engineType.titleFa}",
                isReady = isSpeechReady,
                actionLabel = "دانلود مدل",
                onClick = onOpenModelsTab
            )
            ReadinessRow(
                label = "ترجمه: ${translationConfig.mode.titleFa}",
                isReady = isMlKitReady || translationConfig.mode != com.example.model.TranslationMode.OFFLINE_MLKIT,
                actionLabel = "مدیریت مدل‌ها",
                onClick = onOpenModelsTab
            )
            if (captureMode == CaptureMode.INTERNAL_AUDIO && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Text(
                    text = "نکته: برخی برنامه‌ها (مانند محتوای DRM) اجازه ضبط صدای داخلی نمی‌دهند؛ در این موارد از حالت میکروفون استفاده کنید.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun ReadinessRow(
    label: String,
    isReady: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SlateCardElevated.copy(alpha = 0.65f))
            .clickable(enabled = !isReady, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (isReady) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                contentDescription = null,
                tint = if (isReady) EmeraldSuccess else AmberAccent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = if (isReady) "آماده" else actionLabel,
            style = MaterialTheme.typography.labelLarge,
            color = if (isReady) EmeraldSuccess else AmberAccent,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PrimaryControlBar(
    serviceState: ServiceRuntimeState,
    onStartClicked: () -> Unit,
    onStopClicked: () -> Unit,
    onToggleOverlayClicked: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = if (serviceState.isRunning) onStopClicked else onStartClicked,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (serviceState.isRunning) RoseError else TealPrimary,
                contentColor = if (serviceState.isRunning) TextPrimary else MidnightBg
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("primary_toggle_button")
        ) {
            Icon(
                imageVector = if (serviceState.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (serviceState.isRunning) "توقف زیرنویس و سرویس" else "شروع زیرنویس زنده",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (serviceState.isRunning) {
            OutlinedButton(
                onClick = onToggleOverlayClicked,
                border = BorderStroke(1.dp, TealPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("toggle_overlay_button")
            ) {
                Icon(
                    imageVector = if (serviceState.isOverlayVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = null,
                    tint = TealLight
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (serviceState.isOverlayVisible) "مخفی کردن پنجره شناور" else "نمایش مجدد پنجره شناور",
                    color = TealLight
                )
            }
        }
    }
}

@Composable
private fun LiveInAppSubtitleCard(serviceState: ServiceRuntimeState) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateCardElevated),
        border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = TealLight,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "پخش زنده زیرنویس (پیش‌نمایش داخل برنامه)",
                    style = MaterialTheme.typography.labelLarge,
                    color = TealLight
                )
            }

            if (serviceState.currentEnglish.isNotBlank()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = serviceState.currentEnglish,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SpaceGroteskFontFamily),
                        color = TextSecondary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Text(
                text = serviceState.currentPersian.ifBlank {
                    if (serviceState.isRunning) "در انتظار گفتار انگلیسی..." else "سرویس متوقف است."
                },
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                fontWeight = FontWeight.Bold,
                color = if (serviceState.currentPersian.isNotBlank()) TextPrimary else TextSecondary
            )
        }
    }
}

private fun formatTime(timestampMs: Long): String {
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestampMs))
}
