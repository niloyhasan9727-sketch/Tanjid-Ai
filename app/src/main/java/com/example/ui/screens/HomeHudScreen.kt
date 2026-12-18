package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PresentToAll
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.HeadlineItem
import com.example.data.model.LiveSessionStatus
import com.example.data.model.OrbPhase
import com.example.data.model.SoulConfig
import com.example.data.model.TaskItem
import com.example.data.model.UiState
import com.example.ui.components.CameraVisionPreview
import com.example.ui.components.TanjidOrbCanvas
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonInterrupt
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldTelemetry
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudGridBackground
import com.example.ui.theme.HudObsidian
import com.example.ui.theme.HudPanelBg
import com.example.ui.theme.HudPanelCard
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.NeonCyan
import com.example.ui.viewmodel.TanjidViewModel
import com.example.vision.ScreenShareBridge

@Composable
fun HomeHudScreen(
    viewModel: TanjidViewModel,
    onOpenMemory: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenSoul: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val liveStatus by viewModel.liveStatus.collectAsStateWithLifecycle()
    val soulState by viewModel.soulState.collectAsStateWithLifecycle()
    val headlinesState by viewModel.headlinesState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val useFrontCamera by viewModel.useFrontCamera.collectAsStateWithLifecycle()
    val isBriefingLoading by viewModel.isBriefingLoading.collectAsStateWithLifecycle()
    val transientError by viewModel.transientError.collectAsStateWithLifecycle()
    val screenShareFrame by ScreenShareBridge.latestFrame.collectAsStateWithLifecycle()

    val soul = (soulState as? UiState.Success)?.data ?: SoulConfig()
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var showAddTaskDialog by remember { mutableStateOf(false) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            permissionMessage = null
            viewModel.toggleVoiceSession()
        } else {
            permissionMessage = "Microphone permission is required for Gemini Live voice."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            permissionMessage = null
            viewModel.setCameraActive(true)
        } else {
            permissionMessage = "Camera permission is required for Live Camera vision."
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            permissionMessage = null
            viewModel.startScreenShare(context, result.resultCode, result.data!!)
        } else {
            permissionMessage = "Screen share permission was cancelled."
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        val projectionManager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    fun triggerVoiceToggle() {
        if (liveStatus.phase != OrbPhase.STANDBY && liveStatus.phase != OrbPhase.ERROR) {
            viewModel.stopAiImmediately()
            return
        }
        val hasAudio = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAudio) {
            viewModel.toggleVoiceSession()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun triggerCameraToggle() {
        if (liveStatus.cameraActive) {
            viewModel.setCameraActive(false)
            return
        }
        val hasCamera = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCamera) {
            viewModel.setCameraActive(true)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun triggerScreenShareToggle() {
        if (liveStatus.screenShareActive) {
            viewModel.stopScreenShare(context)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasNotif = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasNotif) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        val projectionManager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    val accentColor = when (liveStatus.phase) {
        OrbPhase.SPEAKING -> EmeraldTelemetry
        OrbPhase.THINKING, OrbPhase.CONNECTING -> ElectricViolet
        OrbPhase.ERROR -> CrimsonInterrupt
        else -> NeonCyan
    }

    HudGridBackground(accentColor = accentColor) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            val isWide = maxWidth >= 840.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 1120.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    HudTopBar(
                        assistantName = soul.assistantName,
                        liveStatus = liveStatus,
                        onToggleCamera = ::triggerCameraToggle,
                        onToggleScreenShare = ::triggerScreenShareToggle,
                    )

                    val bannerText = transientError ?: permissionMessage ?: liveStatus.errorMessage ?: liveStatus.lastActionBanner
                    AnimatedVisibility(visible = bannerText != null) {
                        val isErr = transientError != null || permissionMessage != null || liveStatus.errorMessage != null
                        HudPanelCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = if (isErr) CrimsonInterrupt else EmeraldTelemetry,
                            containerColor = if (isErr) CrimsonInterrupt.copy(alpha = 0.14f) else EmeraldTelemetry.copy(alpha = 0.12f),
                            onClick = {
                                permissionMessage = null
                                viewModel.dismissBanner()
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = bannerText.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isErr) CrimsonInterrupt else EmeraldTelemetry,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "DISMISS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HudTextSecondary,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }

                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                OrbCommandDeck(
                                    liveStatus = liveStatus,
                                    soul = soul,
                                    screenShareFrame = screenShareFrame,
                                    useFrontCamera = useFrontCamera,
                                    onOrbClick = ::triggerVoiceToggle,
                                    onStopAi = { viewModel.stopAiImmediately() },
                                    onOpenMemory = onOpenMemory,
                                    onOpenChat = onOpenChat,
                                    onOpenSoul = onOpenSoul,
                                    onOpenSettings = onOpenSettings,
                                    onCameraFrame = { bytes, bmp -> viewModel.onCameraFrameCaptured(bytes, bmp) },
                                    onToggleLens = { viewModel.toggleCameraLens() },
                                    onCloseCamera = { viewModel.setCameraActive(false) },
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                TodayHeadlinesCard(
                                    state = headlinesState,
                                    isRefreshing = isBriefingLoading,
                                    onRefresh = { viewModel.refreshHeadlines() },
                                )
                                TodayTasksCard(
                                    state = tasksState,
                                    onAddClick = { showAddTaskDialog = true },
                                    onToggleTask = { id, done -> viewModel.toggleTask(id, done) },
                                    onDeleteTask = { id -> viewModel.deleteTask(id) },
                                )
                            }
                        }
                    } else {
                        OrbCommandDeck(
                            liveStatus = liveStatus,
                            soul = soul,
                            screenShareFrame = screenShareFrame,
                            useFrontCamera = useFrontCamera,
                            onOrbClick = ::triggerVoiceToggle,
                            onStopAi = { viewModel.stopAiImmediately() },
                            onOpenMemory = onOpenMemory,
                            onOpenChat = onOpenChat,
                            onOpenSoul = onOpenSoul,
                            onOpenSettings = onOpenSettings,
                            onCameraFrame = { bytes, bmp -> viewModel.onCameraFrameCaptured(bytes, bmp) },
                            onToggleLens = { viewModel.toggleCameraLens() },
                            onCloseCamera = { viewModel.setCameraActive(false) },
                        )

                        TodayHeadlinesCard(
                            state = headlinesState,
                            isRefreshing = isBriefingLoading,
                            onRefresh = { viewModel.refreshHeadlines() },
                        )

                        TodayTasksCard(
                            state = tasksState,
                            onAddClick = { showAddTaskDialog = true },
                            onToggleTask = { id, done -> viewModel.toggleTask(id, done) },
                            onDeleteTask = { id -> viewModel.deleteTask(id) },
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (showAddTaskDialog) {
        QuickAddTaskDialog(
            onDismiss = { showAddTaskDialog = false },
            onAdd = { title, priority ->
                viewModel.addTask(title = title, priority = priority)
                showAddTaskDialog = false
            },
        )
    }
}

@Composable
private fun HudTopBar(
    assistantName: String,
    liveStatus: LiveSessionStatus,
    onToggleCamera: () -> Unit,
    onToggleScreenShare: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = assistantName.uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = NeonCyan,
                )
                Text(
                    text = "LIVE API · BILINGUAL বাংলা / EN · ${liveStatus.phase.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudTextSecondary,
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (liveStatus.phase == OrbPhase.STANDBY) HudPanelBg else EmeraldTelemetry.copy(alpha = 0.16f),
                border = BorderStroke(
                    1.dp,
                    if (liveStatus.phase == OrbPhase.STANDBY) HudBorder else EmeraldTelemetry,
                ),
            ) {
                Text(
                    text = if (liveStatus.phase == OrbPhase.STANDBY) "ONLINE" else "LIVE LINK",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (liveStatus.phase == OrbPhase.STANDBY) NeonCyan else EmeraldTelemetry,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HudModeTogglePill(
                label = stringResource(R.string.btn_live_camera),
                icon = Icons.Default.Videocam,
                active = liveStatus.cameraActive,
                activeColor = EmeraldTelemetry,
                onClick = onToggleCamera,
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_live_camera"),
            )
            HudModeTogglePill(
                label = stringResource(R.string.btn_share_screen),
                icon = Icons.Default.PresentToAll,
                active = liveStatus.screenShareActive,
                activeColor = ElectricViolet,
                onClick = onToggleScreenShare,
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_share_screen"),
            )
        }
    }
}

@Composable
private fun HudModeTogglePill(
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (active) activeColor.copy(alpha = 0.18f) else HudPanelBg.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (active) activeColor else HudBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeColor else NeonCyan,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) activeColor else HudTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OrbCommandDeck(
    liveStatus: LiveSessionStatus,
    soul: SoulConfig,
    screenShareFrame: android.graphics.Bitmap?,
    useFrontCamera: Boolean,
    onOrbClick: () -> Unit,
    onStopAi: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenSoul: () -> Unit,
    onOpenSettings: () -> Unit,
    onCameraFrame: (ByteArray, android.graphics.Bitmap) -> Unit,
    onToggleLens: () -> Unit,
    onCloseCamera: () -> Unit,
) {
    val isLiveActive = liveStatus.phase != OrbPhase.STANDBY && liveStatus.phase != OrbPhase.ERROR

    AnimatedVisibility(visible = liveStatus.cameraActive) {
        CameraVisionPreview(
            useFrontCamera = useFrontCamera,
            videoFps = soul.videoFps.toInt().coerceIn(1, 2),
            onFrameCaptured = onCameraFrame,
            onToggleLens = onToggleLens,
            onCloseCamera = onCloseCamera,
        )
    }

    AnimatedVisibility(visible = liveStatus.screenShareActive) {
        HudPanelCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ElectricViolet,
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "SCREEN SHARE VISION · STREAMING",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricViolet,
                    )
                    Text(
                        text = "1 FPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldTelemetry,
                    )
                }
                if (screenShareFrame != null) {
                    Image(
                        bitmap = screenShareFrame.asImageBitmap(),
                        contentDescription = "Live screen share frame",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                } else {
                    Text(
                        text = "Capturing device display frames for Gemini vision...",
                        style = MaterialTheme.typography.bodySmall,
                        color = HudTextSecondary,
                    )
                }
            }
        }
    }

    // Central glowing orb connected via HUD circuit lines to the 4 core modules
    HudPanelCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = NeonCyan.copy(alpha = 0.35f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            // Circuit connector lines behind orb & modules
            Canvas(
                modifier = Modifier
                    .matchParentSize(),
            ) {
                val cx = size.width / 2f
                val cy = size.height * 0.42f
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                val lineColor = NeonCyan.copy(alpha = 0.35f)
                drawLine(lineColor, Offset(cx, cy), Offset(size.width * 0.22f, size.height * 0.14f), 2f, pathEffect = dash)
                drawLine(lineColor, Offset(cx, cy), Offset(size.width * 0.78f, size.height * 0.14f), 2f, pathEffect = dash)
                drawLine(lineColor, Offset(cx, cy), Offset(size.width * 0.22f, size.height * 0.72f), 2f, pathEffect = dash)
                drawLine(lineColor, Offset(cx, cy), Offset(size.width * 0.78f, size.height * 0.72f), 2f, pathEffect = dash)
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HudModuleCard(
                        title = stringResource(R.string.module_memory),
                        subtitle = "Facts & Recall",
                        icon = Icons.Default.Memory,
                        accent = NeonCyan,
                        onClick = onOpenMemory,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("module_memory_card"),
                    )
                    HudModuleCard(
                        title = stringResource(R.string.module_chat),
                        subtitle = "Voice & Text Log",
                        icon = Icons.Default.ChatBubbleOutline,
                        accent = EmeraldTelemetry,
                        onClick = onOpenChat,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("module_chat_card"),
                    )
                }

                TanjidOrbCanvas(
                    phase = liveStatus.phase,
                    amplitude = liveStatus.audioAmplitude,
                    modifier = Modifier
                        .size(196.dp)
                        .testTag("voice_orb_button"),
                    onClick = onOrbClick,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HudModuleCard(
                        title = stringResource(R.string.module_soul),
                        subtitle = "${soul.voiceName} · ${soul.languageMode}",
                        icon = Icons.Default.Psychology,
                        accent = ElectricViolet,
                        onClick = onOpenSoul,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("module_soul_card"),
                    )
                    HudModuleCard(
                        title = stringResource(R.string.module_settings),
                        subtitle = "Apps & Security",
                        icon = Icons.Default.Settings,
                        accent = AmberAlert,
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("module_settings_card"),
                    )
                }

                // Live bilingual transcription strip
                if (liveStatus.liveInputTranscript.isNotBlank() || liveStatus.liveOutputTranscript.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = HudObsidian.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, HudBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (liveStatus.liveInputTranscript.isNotBlank()) {
                                Text(
                                    text = "YOU: ${liveStatus.liveInputTranscript}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NeonCyan,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (liveStatus.liveOutputTranscript.isNotBlank()) {
                                Text(
                                    text = "${soul.assistantName.uppercase()}: ${liveStatus.liveOutputTranscript}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldTelemetry,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Primary voice & STOP AI controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onOrbClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("btn_voice_toggle"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLiveActive) EmeraldTelemetry else NeonCyan,
                            contentColor = HudObsidian,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Voice session toggle",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isLiveActive) "LIVE ACTIVE" else "START VOICE",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Button(
                        onClick = onStopAi,
                        enabled = isLiveActive,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("btn_stop_ai"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonInterrupt,
                            contentColor = Color.White,
                            disabledContainerColor = CrimsonInterrupt.copy(alpha = 0.25f),
                            disabledContentColor = HudTextMuted,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Default.StopCircle,
                            contentDescription = "Stop AI",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.btn_stop_ai),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HudModuleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HudPanelCard(
        modifier = modifier,
        borderColor = accent.copy(alpha = 0.5f),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accent.copy(alpha = 0.16f),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = HudTextPrimary,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = HudTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TodayHeadlinesCard(
    state: UiState<List<HeadlineItem>>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
) {
    HudPanelCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_today_headlines"),
        borderColor = NeonCyan.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Newspaper,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.card_today_headlines),
                        style = MaterialTheme.typography.titleSmall,
                        color = NeonCyan,
                    )
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    modifier = Modifier.testTag("btn_refresh_headlines"),
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = NeonCyan,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Generate AI daily briefing",
                            tint = NeonCyan,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            when (state) {
                UiState.Loading -> {
                    Text(
                        text = "Syncing briefing telemetry...",
                        style = MaterialTheme.typography.bodySmall,
                        color = HudTextSecondary,
                    )
                }
                is UiState.Error -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonInterrupt,
                    )
                }
                is UiState.Success -> {
                    val items = state.data
                    if (items.isEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "No briefing generated yet. Generate a Gemini intelligence briefing tailored to your Memory & Soul.",
                                style = MaterialTheme.typography.bodySmall,
                                color = HudTextSecondary,
                            )
                            OutlinedButton(
                                onClick = onRefresh,
                                enabled = !isRefreshing,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_generate_briefing_empty"),
                                border = BorderStroke(1.dp, NeonCyan),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "GENERATE BRIEFING",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeonCyan,
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items.take(4).forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = HudObsidian.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, HudBorder),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = "[${item.category}] ${item.title}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = HudTextPrimary,
                                        )
                                        Text(
                                            text = item.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HudTextSecondary,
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
}

@Composable
private fun TodayTasksCard(
    state: UiState<List<TaskItem>>,
    onAddClick: () -> Unit,
    onToggleTask: (String, Boolean) -> Unit,
    onDeleteTask: (String) -> Unit,
) {
    HudPanelCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_today_tasks"),
        borderColor = EmeraldTelemetry.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.TaskAlt,
                        contentDescription = null,
                        tint = EmeraldTelemetry,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.card_today_tasks),
                        style = MaterialTheme.typography.titleSmall,
                        color = EmeraldTelemetry,
                    )
                }

                IconButton(
                    onClick = onAddClick,
                    modifier = Modifier.testTag("btn_add_task"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add task",
                        tint = EmeraldTelemetry,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            when (state) {
                UiState.Loading -> {
                    Text(
                        text = "Loading mission queue...",
                        style = MaterialTheme.typography.bodySmall,
                        color = HudTextSecondary,
                    )
                }
                is UiState.Error -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonInterrupt,
                    )
                }
                is UiState.Success -> {
                    val tasks = state.data
                    if (tasks.isEmpty()) {
                        Text(
                            text = "No tasks queued. Tap + or say \"Create a task...\" via Voice.",
                            style = MaterialTheme.typography.bodySmall,
                            color = HudTextSecondary,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            tasks.forEach { task ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = HudObsidian.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, HudBorder),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = task.completed,
                                            onCheckedChange = { checked -> onToggleTask(task.id, checked) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = EmeraldTelemetry,
                                                uncheckedColor = NeonCyan,
                                                checkmarkColor = HudObsidian,
                                            ),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (task.completed) HudTextMuted else HudTextPrimary,
                                                textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                                            )
                                            Text(
                                                text = "PRIORITY: ${task.priority}" + (task.dueLabel?.let { " · $it" } ?: ""),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (task.priority == "HIGH") AmberAlert else HudTextSecondary,
                                            )
                                        }
                                        IconButton(onClick = { onDeleteTask(task.id) }) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete task ${task.title}",
                                                tint = HudTextMuted,
                                                modifier = Modifier.size(18.dp),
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
    }
}

@Composable
private fun QuickAddTaskDialog(
    onDismiss: () -> Unit,
    onAdd: (title: String, priority: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("NORMAL") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudPanelBg,
        title = {
            Text(
                text = "NEW MISSION TASK",
                style = MaterialTheme.typography.titleMedium,
                color = NeonCyan,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task description") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_task_title"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("HIGH", "NORMAL", "LOW").forEach { option ->
                        val selected = priority == option
                        Surface(
                            onClick = { priority = option },
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) NeonCyan.copy(alpha = 0.2f) else HudObsidian,
                            border = BorderStroke(1.dp, if (selected) NeonCyan else HudBorder),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            ) {
                                Text(
                                    text = option,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) NeonCyan else HudTextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onAdd(title.trim(), priority) },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("btn_confirm_add_task"),
            ) {
                Text("SAVE TASK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL")
            }
        },
    )
}
