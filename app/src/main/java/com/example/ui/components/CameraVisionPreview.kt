package com.example.ui.components

import android.graphics.Bitmap
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.CrimsonInterrupt
import com.example.ui.theme.EmeraldTelemetry
import com.example.ui.theme.HudObsidian
import com.example.ui.theme.HudPanelCard
import com.example.ui.theme.NeonCyan
import com.example.vision.CameraFrameProcessor
import java.util.concurrent.Executors

private const val TAG = "CameraVisionPreview"

@Composable
fun CameraVisionPreview(
    useFrontCamera: Boolean,
    videoFps: Int,
    onFrameCaptured: (ByteArray, Bitmap) -> Unit,
    onToggleLens: () -> Unit,
    onCloseCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentFps by rememberUpdatedState(videoFps)
    val currentOnFrame by rememberUpdatedState(onFrameCaptured)

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(lifecycleOwner, useFrontCamera) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            try {
                val cameraProvider = cameraProviderFuture.get()
                cameraProvider.unbindAll()

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                val analyzer = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(
                            analysisExecutor,
                            CameraFrameProcessor(
                                fpsProvider = { currentFps },
                                onFrameCaptured = { bytes, bmp -> currentOnFrame(bytes, bmp) },
                            ),
                        )
                    }

                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    analyzer,
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to bind CameraX use cases", e)
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            try {
                if (cameraProviderFuture.isDone) {
                    cameraProviderFuture.get().unbindAll()
                }
            } catch (_: Exception) {
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdownNow()
        }
    }

    HudPanelCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = NeonCyan.copy(alpha = 0.7f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(HudObsidian),
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )

            // Sci-fi targeting reticle overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bracket = 22.dp.toPx()
                val pad = 14.dp.toPx()
                val stroke = 2.dp.toPx()
                val w = size.width
                val h = size.height

                // Top-left
                drawLine(NeonCyan, Offset(pad, pad), Offset(pad + bracket, pad), stroke)
                drawLine(NeonCyan, Offset(pad, pad), Offset(pad, pad + bracket), stroke)
                // Top-right
                drawLine(NeonCyan, Offset(w - pad - bracket, pad), Offset(w - pad, pad), stroke)
                drawLine(NeonCyan, Offset(w - pad, pad), Offset(w - pad, pad + bracket), stroke)
                // Bottom-left
                drawLine(NeonCyan, Offset(pad, h - pad), Offset(pad + bracket, h - pad), stroke)
                drawLine(NeonCyan, Offset(pad, h - pad - bracket), Offset(pad, h - pad), stroke)
                // Bottom-right
                drawLine(NeonCyan, Offset(w - pad - bracket, h - pad), Offset(w - pad, h - pad), stroke)
                drawLine(NeonCyan, Offset(w - pad, h - pad - bracket), Offset(w - pad, h - pad), stroke)

                // Center crosshair
                val cx = w / 2f
                val cy = h / 2f
                val cross = 10.dp.toPx()
                drawLine(NeonCyan.copy(alpha = 0.65f), Offset(cx - cross, cy), Offset(cx + cross, cy), 1.5f)
                drawLine(NeonCyan.copy(alpha = 0.65f), Offset(cx, cy - cross), Offset(cx, cy + cross), 1.5f)
            }

            // Top telemetry bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = HudObsidian.copy(alpha = 0.78f),
                ) {
                    Text(
                        text = "VISION FEED · ${videoFps} FPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldTelemetry,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleLens,
                        modifier = Modifier.testTag("btn_flip_camera"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Switch camera lens",
                            tint = NeonCyan,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onCloseCamera,
                        modifier = Modifier.testTag("btn_close_camera"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close live camera",
                            tint = CrimsonInterrupt,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
