package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SoulConfig
import com.example.data.model.SoulOptions
import com.example.data.model.UiState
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
fun SoulScreen(
    viewModel: TanjidViewModel,
    onBack: () -> Unit,
) {
    val soulState by viewModel.soulState.collectAsStateWithLifecycle()
    val soul = (soulState as? UiState.Success)?.data ?: SoulConfig()

    var assistantName by remember { mutableStateOf(soul.assistantName) }
    var voiceName by remember { mutableStateOf(soul.voiceName) }
    var languageMode by remember { mutableStateOf(soul.languageMode) }
    var personaDirective by remember { mutableStateOf(soul.personaDirective) }
    var customInstructions by remember { mutableStateOf(soul.customInstructions) }
    var videoFps by remember { mutableLongStateOf(soul.videoFps) }
    var savedToast by remember { mutableStateOf(false) }

    LaunchedEffect(soul) {
        assistantName = soul.assistantName
        voiceName = soul.voiceName
        languageMode = soul.languageMode
        personaDirective = soul.personaDirective
        customInstructions = soul.customInstructions
        videoFps = soul.videoFps
    }

    HudGridBackground(accentColor = ElectricViolet) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 760.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("btn_back_soul"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to HUD",
                            tint = ElectricViolet,
                        )
                    }
                    Column {
                        Text(
                            text = "SOUL MATRIX",
                            style = MaterialTheme.typography.titleLarge,
                            color = ElectricViolet,
                        )
                        Text(
                            text = "VOICE · LANGUAGE · PERSONA DIRECTIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = HudTextSecondary,
                        )
                    }
                }

                if (savedToast) {
                    HudPanelCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = EmeraldTelemetry,
                        onClick = { savedToast = false },
                    ) {
                        Text(
                            text = "Soul matrix synced to Firestore. Next voice session uses updated persona & voice.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldTelemetry,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                HudPanelCard(modifier = Modifier.fillMaxWidth(), borderColor = ElectricViolet.copy(alpha = 0.5f)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = assistantName,
                            onValueChange = { assistantName = it },
                            label = { Text("Assistant Designation") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_soul_name"),
                        )

                        Text(
                            text = "GEMINI LIVE VOICE TIMBRE",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricViolet,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SoulOptions.availableVoices.forEach { (voice, desc) ->
                                val active = voiceName == voice
                                Surface(
                                    onClick = { voiceName = voice },
                                    modifier = Modifier
                                        .height(54.dp)
                                        .testTag("chip_voice_${voice.lowercase()}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) ElectricViolet.copy(alpha = 0.22f) else HudObsidian,
                                    border = BorderStroke(1.dp, if (active) ElectricViolet else HudBorder),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = voice,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) ElectricViolet else HudTextPrimary,
                                        )
                                        Text(
                                            text = desc,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HudTextSecondary,
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "LANGUAGE MATRIX",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SoulOptions.languageModes.forEach { (code, label) ->
                                val active = languageMode == code
                                Surface(
                                    onClick = { languageMode = code },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("chip_lang_${code.lowercase()}"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) NeonCyan.copy(alpha = 0.18f) else HudObsidian,
                                    border = BorderStroke(1.dp, if (active) NeonCyan else HudBorder),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.CenterStart,
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (active) NeonCyan else HudTextPrimary,
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "VISION STREAM RATE",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldTelemetry,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(1L, 2L).forEach { fps ->
                                val active = videoFps == fps
                                Surface(
                                    onClick = { videoFps = fps },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) EmeraldTelemetry.copy(alpha = 0.18f) else HudObsidian,
                                    border = BorderStroke(1.dp, if (active) EmeraldTelemetry else HudBorder),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$fps FPS STREAM",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) EmeraldTelemetry else HudTextSecondary,
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = personaDirective,
                            onValueChange = { personaDirective = it },
                            label = { Text("Persona Directive") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_soul_directive"),
                        )

                        OutlinedTextField(
                            value = customInstructions,
                            onValueChange = { customInstructions = it },
                            label = { Text("Custom System Instructions") },
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_soul_instructions"),
                        )
                    }
                }

                Button(
                    onClick = {
                        viewModel.updateSoul(
                            assistantName = assistantName.ifBlank { "Tanjid AI" },
                            voiceName = voiceName,
                            languageMode = languageMode,
                            personaDirective = personaDirective,
                            customInstructions = customInstructions,
                            videoFps = videoFps,
                        )
                        savedToast = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("btn_save_soul"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricViolet,
                        contentColor = HudObsidian,
                    ),
                ) {
                    Text(
                        text = "SYNC SOUL MATRIX",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
