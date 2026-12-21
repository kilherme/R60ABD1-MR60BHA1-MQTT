package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class VitalColors(
    val heart: Color,
    val breath: Color,
    val move: Color,
    val distance: Color,
    val presence: Color,
    val position: Color,
    val warning: Color,
    val gridLine: Color,
    val chartTrack: Color,
    val radarSweep: Color,
    val isDark: Boolean,
)

private val DarkVitalColors = VitalColors(
    heart = VitalHeartDark,
    breath = VitalBreathDark,
    move = VitalMoveDark,
    distance = VitalDistanceDark,
    presence = VitalPresenceDark,
    position = VitalPositionDark,
    warning = StatusWarningDark,
    gridLine = Color(0xFF1F2E40),
    chartTrack = Color(0xFF16202C),
    radarSweep = Color(0xFF2DD4BF),
    isDark = true,
)

private val LightVitalColors = VitalColors(
    heart = VitalHeartLight,
    breath = VitalBreathLight,
    move = VitalMoveLight,
    distance = VitalDistanceLight,
    presence = VitalPresenceLight,
    position = VitalPositionLight,
    warning = StatusWarningLight,
    gridLine = Color(0xFFE2E8F0),
    chartTrack = Color(0xFFF1F5F9),
    radarSweep = Color(0xFF0D9488),
    isDark = false,
)

val LocalVitalColors = staticCompositionLocalOf { DarkVitalColors }

private val DarkColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = CyanPrimaryDarkText,
    primaryContainer = CyanPrimaryContainer,
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = TealSecondary,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = TealSecondaryContainer,
    onSecondaryContainer = Color(0xFF99F6E4),
    tertiary = VitalHeartDark,
    onTertiary = Color(0xFF4C0519),
    background = ObsidianBg,
    onBackground = ObsidianOnSurface,
    surface = ObsidianBg,
    onSurface = ObsidianOnSurface,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianOnSurfaceVariant,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF27364A),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = StatusErrorDark,
    onError = Color(0xFF450A0A),
)

private val LightColorScheme = lightColorScheme(
    primary = CyanPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = CyanPrimaryLightContainer,
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = TealSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = TealSecondaryLightContainer,
    onSecondaryContainer = Color(0xFF115E59),
    tertiary = VitalHeartLight,
    onTertiary = Color.White,
    background = SlateLightBg,
    onBackground = SlateLightOnSurface,
    surface = SlateLightBg,
    onSurface = SlateLightOnSurface,
    surfaceVariant = SlateLightSurfaceHigh,
    onSurfaceVariant = SlateLightOnSurfaceVariant,
    surfaceContainerLowest = SlateLightSurface,
    surfaceContainerLow = SlateLightSurface,
    surfaceContainer = SlateLightSurfaceHigh,
    surfaceContainerHigh = SlateLightSurfaceHighest,
    surfaceContainerHighest = Color(0xFFD3DDE9),
    outline = SlateLightOutline,
    outlineVariant = SlateLightOutlineVariant,
    error = StatusErrorLight,
    onError = Color.White,
)

private val RadarVitalShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RadarVitalTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val vitalColors = if (darkTheme) DarkVitalColors else LightVitalColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalVitalColors provides vitalColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RadarVitalTypography,
            shapes = RadarVitalShapes,
            content = content,
        )
    }
}
