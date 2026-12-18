package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatMessage
import com.example.data.model.OrbPhase
import com.example.data.model.UiState
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonInterrupt
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldTelemetry
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudGridBackground
import com.example.ui.theme.HudObsidian
import com.example.ui.theme.HudPanelBg
import com.example.ui.theme.HudPanelCard
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.NeonCyan
import com.example.ui.viewmodel.TanjidViewModel

@Composable
fun ChatScreen(
    viewModel: TanjidViewModel,
    onBack: () -> Unit,
) {
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingChatReply.collectAsStateWithLifecycle()
    val isBusy by viewModel.isChatBusy.collectAsStateWithLifecycle()
    val liveStatus by viewModel.liveStatus.collectAsStateWithLifecycle()
    val transientError by viewModel.transientError.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isLiveActive = liveStatus.phase != OrbPhase.STANDBY && liveStatus.phase != OrbPhase.ERROR

    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(messages.size, streamingReply) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    HudGridBackground(accentColor = EmeraldTelemetry) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("btn_back_chat"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to HUD",
                                tint = NeonCyan,
                            )
                        }
                        Column {
                            Text(
                                text = "COMM LOG",
                                style = MaterialTheme.typography.titleLarge,
                                color = EmeraldTelemetry,
                            )
                            Text(
                                text = "VOICE · VISION · TEXT TRANSCRIPT STREAM",
                                style = MaterialTheme.typography.labelSmall,
                                color = HudTextSecondary,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { viewModel.toggleVoiceSession() },
                            modifier = Modifier.testTag("btn_chat_voice_toggle"),
                        ) {
                            Icon(
                                imageVector = if (isLiveActive) Icons.Default.StopCircle else Icons.Default.Mic,
                                contentDescription = if (isLiveActive) "Stop AI voice" else "Start AI voice",
                                tint = if (isLiveActive) CrimsonInterrupt else NeonCyan,
                            )
                        }
                        IconButton(
                            onClick = { viewModel.clearChatHistory() },
                            modifier = Modifier.testTag("btn_clear_chat"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "Clear conversation log",
                                tint = HudTextSecondary,
                            )
                        }
                    }
                }

                if (transientError != null) {
                    HudPanelCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = CrimsonInterrupt,
                        onClick = { viewModel.dismissBanner() },
                    ) {
                        Text(
                            text = transientError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonInterrupt,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (messagesState) {
                        UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = EmeraldTelemetry)
                            }
                        }
                        is UiState.Error -> {
                            HudPanelCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = CrimsonInterrupt,
                            ) {
                                Text(
                                    text = (messagesState as UiState.Error).message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CrimsonInterrupt,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                        is UiState.Success -> {
                            if (messages.isEmpty() && streamingReply == null) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    HudPanelCard(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "Start speaking via the HUD Orb or send a message in বাংলা or English below.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = HudTextSecondary,
                                            modifier = Modifier.padding(18.dp),
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(messages, key = { it.id }) { msg ->
                                        ChatBubbleCard(message = msg)
                                    }
                                    if (streamingReply != null) {
                                        item(key = "streaming_reply") {
                                            ChatBubbleCard(
                                                message = ChatMessage(
                                                    id = "streaming",
                                                    role = "ASSISTANT",
                                                    content = streamingReply.orEmpty().ifBlank { "Thinking..." },
                                                    inputMode = "TEXT",
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom composer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Ask Tanjid AI (বাংলা / English)...") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field"),
                    )

                    Surface(
                        onClick = {
                            if (inputText.isNotBlank() && !isBusy) {
                                val text = inputText
                                inputText = ""
                                viewModel.sendTextChat(text)
                            }
                        },
                        enabled = inputText.isNotBlank() && !isBusy,
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("btn_send_chat"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (inputText.isNotBlank() && !isBusy) EmeraldTelemetry else HudPanelBg,
                        border = BorderStroke(1.dp, EmeraldTelemetry.copy(alpha = 0.6f)),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = EmeraldTelemetry,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send message",
                                    tint = if (inputText.isNotBlank()) HudObsidian else EmeraldTelemetry,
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
private fun ChatBubbleCard(message: ChatMessage) {
    val isUser = message.role == "USER"
    val isAction = message.role == "ACTION"

    val borderColor = when {
        isUser -> NeonCyan.copy(alpha = 0.6f)
        isAction -> AmberAlert.copy(alpha = 0.7f)
        else -> EmeraldTelemetry.copy(alpha = 0.6f)
    }
    val roleLabel = when {
        isUser -> "USER"
        isAction -> "ACTION · ${message.actionName ?: "DEVICE"}"
        else -> "TANJID AI"
    }
    val roleColor: Color = when {
        isUser -> NeonCyan
        isAction -> AmberAlert
        else -> EmeraldTelemetry
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        HudPanelCard(
            modifier = Modifier.widthIn(max = 520.dp),
            borderColor = borderColor,
            containerColor = if (isUser) HudPanelBg else HudObsidian.copy(alpha = 0.9f),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = roleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = roleColor,
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = ElectricViolet.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = message.inputMode,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricViolet,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextPrimary,
                )
            }
        }
    }
}
