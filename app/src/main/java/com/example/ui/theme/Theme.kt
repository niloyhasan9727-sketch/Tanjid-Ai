package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val TanjidDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = HudObsidian,
    primaryContainer = HudPanelElevated,
    onPrimaryContainer = NeonCyan,
    secondary = ElectricViolet,
    onSecondary = HudObsidian,
    secondaryContainer = ElectricVioletDeep.copy(alpha = 0.35f),
    onSecondaryContainer = ElectricViolet,
    tertiary = EmeraldTelemetry,
    onTertiary = HudObsidian,
    background = HudObsidian,
    onBackground = HudTextPrimary,
    surface = HudDeepSpace,
    onSurface = HudTextPrimary,
    surfaceVariant = HudPanelBg,
    onSurfaceVariant = HudTextSecondary,
    surfaceContainerLowest = HudObsidian,
    surfaceContainerLow = HudDeepSpace,
    surfaceContainer = HudPanelBg,
    surfaceContainerHigh = HudPanelElevated,
    surfaceContainerHighest = Color(0xFF1A2D50),
    outline = HudBorder,
    outlineVariant = HudGridLine,
    error = CrimsonInterrupt,
    onError = Color.White,
)

val TanjidShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun TanjidAiTheme(
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = TanjidDarkColorScheme,
        typography = TanjidTypography,
        shapes = TanjidShapes,
        content = content,
    )
}
