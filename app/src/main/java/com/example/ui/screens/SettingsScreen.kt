package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import com.example.auth.signOutUser
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonInterrupt
import com.example.ui.theme.EmeraldTelemetry
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudGridBackground
import com.example.ui.theme.HudObsidian
import com.example.ui.theme.HudPanelCard
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.NeonCyan
import com.example.ui.viewmodel.TanjidViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun SettingsScreen(
    viewModel: TanjidViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val currentUser = Firebase.auth.currentUser
    var permissionRefreshKey by remember { mutableIntStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        permissionRefreshKey++
    }

    fun isGranted(permission: String): Boolean {
        permissionRefreshKey
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    HudGridBackground(accentColor = AmberAlert) {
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
                        modifier = Modifier.testTag("btn_back_settings"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to HUD",
                            tint = AmberAlert,
                        )
                    }
                    Column {
                        Text(
                            text = "SYSTEM & AUTOMATION",
                            style = MaterialTheme.typography.titleLarge,
                            color = AmberAlert,
                        )
                        Text(
                            text = "APPFUNCTIONS · PERMISSIONS · CLOUD AUTH",
                            style = MaterialTheme.typography.labelSmall,
                            color = HudTextSecondary,
                        )
                    }
                }

                // Account & Security Card
                HudPanelCard(modifier = Modifier.fillMaxWidth(), borderColor = NeonCyan.copy(alpha = 0.5f)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(32.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentUser?.displayName ?: "Authenticated Operator",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = HudTextPrimary,
                                )
                                Text(
                                    text = currentUser?.email ?: viewModel.currentUserId,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HudTextSecondary,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = EmeraldTelemetry,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Firebase Auth + Firestore Sync + AI Logic App Check Active",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldTelemetry,
                            )
                        }

                        Button(
                            onClick = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_sign_out"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CrimsonInterrupt.copy(alpha = 0.2f),
                                contentColor = CrimsonInterrupt,
                            ),
                            border = BorderStroke(1.dp, CrimsonInterrupt),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "SIGN OUT",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }

                // Runtime Permissions Status
                HudPanelCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldTelemetry.copy(alpha = 0.45f)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "HARDWARE & PERMISSIONS",
                            style = MaterialTheme.typography.titleSmall,
                            color = EmeraldTelemetry,
                        )
                        PermissionStatusRow(
                            label = "Microphone (RECORD_AUDIO)",
                            granted = isGranted(Manifest.permission.RECORD_AUDIO),
                            onRequest = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        )
                        PermissionStatusRow(
                            label = "Camera (CAMERA)",
                            granted = isGranted(Manifest.permission.CAMERA),
                            onRequest = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            PermissionStatusRow(
                                label = "Notifications (Screen Share FGS)",
                                granted = isGranted(Manifest.permission.POST_NOTIFICATIONS),
                                onRequest = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            )
                        }
                    }
                }

                // AppFunctions Automation Registry
                HudPanelCard(modifier = Modifier.fillMaxWidth(), borderColor = AmberAlert.copy(alpha = 0.5f)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = AmberAlert,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "ANDROID APPFUNCTIONS REGISTRY",
                                style = MaterialTheme.typography.titleSmall,
                                color = AmberAlert,
                            )
                        }

                        viewModel.registeredAppFunctions.forEach { fn ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = HudObsidian.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, HudBorder),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = fn.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = HudTextPrimary,
                                        )
                                        Text(
                                            text = fn.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HudTextSecondary,
                                        )
                                        Text(
                                            text = "Voice: ${fn.sampleCommand}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonCyan,
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { viewModel.executeSampleAction(fn.id) },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("btn_test_fn_${fn.id}"),
                                        border = BorderStroke(1.dp, AmberAlert),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Test ${fn.name}",
                                            tint = AmberAlert,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "RUN",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberAlert,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    onRequest: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = HudTextPrimary,
            modifier = Modifier.weight(1f),
        )
        if (granted) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = EmeraldTelemetry.copy(alpha = 0.16f),
            ) {
                Text(
                    text = "GRANTED",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldTelemetry,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        } else {
            OutlinedButton(
                onClick = onRequest,
                modifier = Modifier.height(48.dp),
                border = BorderStroke(1.dp, NeonCyan),
            ) {
                Text(
                    text = "GRANT",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                )
            }
        }
    }
}
