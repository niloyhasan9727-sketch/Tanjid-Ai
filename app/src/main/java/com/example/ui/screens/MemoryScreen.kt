package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.MemoryItem
import com.example.data.model.SoulOptions
import com.example.data.model.UiState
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

@Composable
fun MemoryScreen(
    viewModel: TanjidViewModel,
    onBack: () -> Unit,
) {
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    var selectedCategory by remember { mutableStateOf("ALL") }
    var editingMemory by remember { mutableStateOf<MemoryItem?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val categories = listOf("ALL") + SoulOptions.memoryCategories

    HudGridBackground(accentColor = NeonCyan) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            modifier = Modifier.testTag("btn_back_memory"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to HUD",
                                tint = NeonCyan,
                            )
                        }
                        Column {
                            Text(
                                text = "NEURAL MEMORY",
                                style = MaterialTheme.typography.titleLarge,
                                color = NeonCyan,
                            )
                            Text(
                                text = "CLOUD FIRESTORE LONG-TERM CONTEXT",
                                style = MaterialTheme.typography.labelSmall,
                                color = HudTextSecondary,
                            )
                        }
                    }

                    Button(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_add_memory"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = HudObsidian,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "ADD FACT",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }

                // Category filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categories.forEach { cat ->
                        val active = selectedCategory == cat
                        Surface(
                            onClick = { selectedCategory = cat },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("chip_memory_${cat.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) NeonCyan.copy(alpha = 0.2f) else HudPanelBg,
                            border = BorderStroke(1.dp, if (active) NeonCyan else HudBorder),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            ) {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) NeonCyan else HudTextSecondary,
                                )
                            }
                        }
                    }
                }

                when (val state = memoriesState) {
                    UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = NeonCyan)
                        }
                    }
                    is UiState.Error -> {
                        HudPanelCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = CrimsonInterrupt,
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrimsonInterrupt,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                    is UiState.Success -> {
                        val filtered = if (selectedCategory == "ALL") {
                            state.data
                        } else {
                            state.data.filter { it.category == selectedCategory }
                        }

                        if (filtered.isEmpty()) {
                            HudPanelCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = NeonCyan.copy(alpha = 0.4f),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Memory,
                                        contentDescription = null,
                                        tint = NeonCyan,
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Text(
                                        text = "NO MEMORIES STORED",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = HudTextPrimary,
                                    )
                                    Text(
                                        text = "Add facts manually or tell Tanjid AI via voice (\"Remember that I prefer concise Bengali summaries\").",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = HudTextSecondary,
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(filtered, key = { it.id }) { item ->
                                    MemoryFactCard(
                                        item = item,
                                        onEdit = { editingMemory = item },
                                        onDelete = { viewModel.deleteMemory(item.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        MemoryEditorDialog(
            title = "NEW NEURAL FACT",
            initialFact = "",
            initialCategory = "PREFERENCE",
            onDismiss = { showAddDialog = false },
            onSave = { fact, category ->
                viewModel.addMemory(fact, category)
                showAddDialog = false
            },
        )
    }

    editingMemory?.let { item ->
        MemoryEditorDialog(
            title = "EDIT NEURAL FACT",
            initialFact = item.fact,
            initialCategory = item.category,
            onDismiss = { editingMemory = null },
            onSave = { fact, category ->
                viewModel.updateMemory(item.id, fact, category)
                editingMemory = null
            },
        )
    }
}

@Composable
private fun MemoryFactCard(
    item: MemoryItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val badgeColor = when (item.category) {
        "PREFERENCE" -> NeonCyan
        "PERSONAL" -> EmeraldTelemetry
        "WORK" -> ElectricViolet
        else -> HudTextSecondary
    }

    HudPanelCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("memory_card_${item.id}"),
        borderColor = badgeColor.copy(alpha = 0.45f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = item.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = HudObsidian,
                    ) {
                        Text(
                            text = item.source,
                            style = MaterialTheme.typography.labelSmall,
                            color = HudTextMuted,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = item.fact,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextPrimary,
                )
            }

            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit memory",
                    tint = NeonCyan,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete memory",
                    tint = CrimsonInterrupt,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun MemoryEditorDialog(
    title: String,
    initialFact: String,
    initialCategory: String,
    onDismiss: () -> Unit,
    onSave: (fact: String, category: String) -> Unit,
) {
    var fact by remember(initialFact) { mutableStateOf(initialFact) }
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudPanelBg,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = NeonCyan,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = fact,
                    onValueChange = { fact = it },
                    label = { Text("User fact or preference") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_memory_fact"),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SoulOptions.memoryCategories.forEach { cat ->
                        val active = category == cat
                        Surface(
                            onClick = { category = cat },
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) NeonCyan.copy(alpha = 0.2f) else HudObsidian,
                            border = BorderStroke(1.dp, if (active) NeonCyan else HudBorder),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            ) {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) NeonCyan else HudTextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (fact.isNotBlank()) onSave(fact.trim(), category) },
                enabled = fact.isNotBlank(),
                modifier = Modifier.testTag("btn_save_memory"),
            ) {
                Text("SAVE")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL")
            }
        },
    )
}
