package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.model.OrbPhase
import com.example.ui.theme.CrimsonInterrupt
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldTelemetry
import com.example.ui.theme.HudObsidian
import com.example.ui.theme.NeonCyan
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TanjidOrbCanvas(
    phase: OrbPhase,
    amplitude: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val targetColor = when (phase) {
        OrbPhase.STANDBY -> NeonCyan
        OrbPhase.CONNECTING -> ElectricViolet
        OrbPhase.LISTENING -> NeonCyan
        OrbPhase.THINKING -> ElectricViolet
        OrbPhase.SPEAKING -> EmeraldTelemetry
        OrbPhase.ERROR -> CrimsonInterrupt
    }
    val coreColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(350),
        label = "orb_color",
    )
    val smoothAmplitude by animateFloatAsState(
        targetValue = amplitude.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.6f),
        label = "orb_amp",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "orb_spin")
    val outerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "outer_angle",
    )
    val innerAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "inner_angle",
    )
    val breath by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath",
    )

    val statusText = when (phase) {
        OrbPhase.STANDBY -> "TAP TO SPEAK"
        OrbPhase.CONNECTING -> "LINKING..."
        OrbPhase.LISTENING -> "LISTENING"
        OrbPhase.THINKING -> "THINKING"
        OrbPhase.SPEAKING -> "SPEAKING"
        OrbPhase.ERROR -> "RETRY LINK"
    }

    Box(
        modifier = modifier
            .semantics {
                contentDescription = "Tanjid AI Voice Orb, status $statusText"
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f
            val pulseBoost = 1f + smoothAmplitude * 0.14f

            // Outer ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.34f * pulseBoost),
                        ElectricViolet.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxRadius,
                ),
                center = center,
                radius = maxRadius,
            )

            // Outer segmented HUD ring
            val outerR = maxRadius * 0.86f
            val outerArcStroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            for (i in 0 until 4) {
                val start = outerAngle + i * 90f + 10f
                drawArc(
                    color = coreColor.copy(alpha = 0.8f),
                    startAngle = start,
                    sweepAngle = 62f,
                    useCenter = false,
                    topLeft = Offset(center.x - outerR, center.y - outerR),
                    size = Size(outerR * 2f, outerR * 2f),
                    style = outerArcStroke,
                )
            }

            // Middle counter-rotating dashed telemetry ring
            val midR = maxRadius * 0.72f
            val midStroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            for (i in 0 until 6) {
                val start = innerAngle + i * 60f + 6f
                drawArc(
                    color = ElectricViolet.copy(alpha = 0.75f),
                    startAngle = start,
                    sweepAngle = 36f,
                    useCenter = false,
                    topLeft = Offset(center.x - midR, center.y - midR),
                    size = Size(midR * 2f, midR * 2f),
                    style = midStroke,
                )
            }

            // Audio-reactive orbital nodes
            val nodeR = maxRadius * 0.79f
            for (i in 0 until 8) {
                val rad = Math.toRadians((outerAngle * 0.5 + i * 45.0))
                val pt = Offset(
                    x = center.x + (nodeR * cos(rad)).toFloat(),
                    y = center.y + (nodeR * sin(rad)).toFloat(),
                )
                drawCircle(
                    color = if (i % 2 == 0) coreColor else ElectricViolet,
                    radius = (2.5f + smoothAmplitude * 2.5f).dp.toPx(),
                    center = pt,
                )
            }

            // Inner glowing core orb
            val coreR = maxRadius * 0.54f * breath * (1f + smoothAmplitude * 0.08f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.9f),
                        coreColor.copy(alpha = 0.92f),
                        coreColor.copy(alpha = 0.45f),
                        HudObsidian.copy(alpha = 0.95f),
                    ),
                    center = Offset(center.x - coreR * 0.18f, center.y - coreR * 0.18f),
                    radius = coreR,
                ),
                center = center,
                radius = coreR,
            )

            drawCircle(
                color = coreColor,
                radius = coreR,
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(8.dp),
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = HudObsidian,
            )
        }
    }
}
