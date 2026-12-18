package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Full-screen futuristic sci-fi HUD cyber-grid background with subtle radial core glow
 * and corner reticle ticks.
 */
@Composable
fun HudGridBackground(
    modifier: Modifier = Modifier,
    accentColor: Color = NeonCyan,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(HudObsidian, HudDeepSpace, HudObsidian)
                )
            )
            .drawBehind {
                val step = 28.dp.toPx()
                val minorColor = HudGridLine.copy(alpha = 0.42f)
                val majorColor = accentColor.copy(alpha = 0.09f)

                var x = 0f
                var colIndex = 0
                while (x <= size.width) {
                    drawLine(
                        color = if (colIndex % 4 == 0) majorColor else minorColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = if (colIndex % 4 == 0) 1.2f else 0.7f,
                    )
                    x += step
                    colIndex++
                }

                var y = 0f
                var rowIndex = 0
                while (y <= size.height) {
                    drawLine(
                        color = if (rowIndex % 4 == 0) majorColor else minorColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = if (rowIndex % 4 == 0) 1.2f else 0.7f,
                    )
                    y += step
                    rowIndex++
                }

                // Subtle radial aura behind central orb area
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.14f),
                            ElectricViolet.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width / 2f, size.height * 0.36f),
                        radius = size.minDimension * 0.65f,
                    ),
                    center = Offset(size.width / 2f, size.height * 0.36f),
                    radius = size.minDimension * 0.65f,
                )
            },
        content = content,
    )
}

@Composable
fun HudPanelCard(
    modifier: Modifier = Modifier,
    borderColor: Color = HudBorder,
    containerColor: Color = HudPanelBg.copy(alpha = 0.88f),
    cornerRadius: Dp = 14.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 2.dp,
            content = content,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 2.dp,
            content = content,
        )
    }
}
