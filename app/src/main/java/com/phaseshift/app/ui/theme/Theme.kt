package com.phaseshift.app.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ArenaDarkColorScheme = darkColorScheme(
    primary = ArenaGold,
    onPrimary = Color(0xFF1E1300),
    primaryContainer = ArenaGoldContainer,
    onPrimaryContainer = ArenaOnGoldContainer,
    secondary = ArenaCyan,
    onSecondary = Color(0xFF002030),
    secondaryContainer = ArenaCyanContainer,
    onSecondaryContainer = ArenaOnCyanContainer,
    tertiary = ArenaEmerald,
    onTertiary = Color(0xFF002116),
    tertiaryContainer = ArenaEmeraldContainer,
    onTertiaryContainer = ArenaOnEmeraldContainer,
    error = ArenaCrimson,
    onError = Color(0xFF2D0408),
    errorContainer = ArenaCrimsonContainer,
    onErrorContainer = ArenaOnCrimsonContainer,
    background = ArenaBgDark,
    onBackground = ArenaOnSurfaceDark,
    surface = ArenaSurfaceDark,
    onSurface = ArenaOnSurfaceDark,
    surfaceVariant = ArenaSurfaceHighDark,
    onSurfaceVariant = ArenaOnSurfaceVariantDark,
    surfaceContainerLowest = Color(0xFF080C13),
    surfaceContainerLow = ArenaSurfaceLowDark,
    surfaceContainer = ArenaSurfaceContainerDark,
    surfaceContainerHigh = ArenaSurfaceHighDark,
    surfaceContainerHighest = ArenaSurfaceHighestDark,
    outline = ArenaOutlineDark,
    outlineVariant = ArenaOutlineVariantDark
)

private val ArenaLightColorScheme = lightColorScheme(
    primary = ArenaGoldLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF451A03),
    secondary = ArenaCyanLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = ArenaEmeraldLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    background = ArenaBgLight,
    onBackground = ArenaOnSurfaceLight,
    surface = ArenaSurfaceLight,
    onSurface = ArenaOnSurfaceLight,
    surfaceVariant = ArenaSurfaceContainerLight,
    onSurfaceVariant = ArenaOnSurfaceVariantLight,
    surfaceContainerLow = ArenaSurfaceLowLight,
    surfaceContainer = ArenaSurfaceContainerLight,
    outline = ArenaOutlineLight
)

val ArenaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun PhaseShiftTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme && !dynamicColor) {
        ArenaDarkColorScheme
    } else {
        ArenaLightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ArenaShapes,
        content = content
    )
}
