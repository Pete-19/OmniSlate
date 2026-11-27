package com.phaseshift.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object DesktopColors {
    val Bg = Color(0xFF0A0D14)
    val Surface = Color(0xFF121826)
    val SurfaceHigh = Color(0xFF1A2236)
    val SurfaceContainer = Color(0xFF1E293B)
    val Outline = Color(0xFF334155)
    val Gold = Color(0xFFEAB308)
    val Cyan = Color(0xFF38BDF8)
    val Crimson = Color(0xFFEF4444)
    val Emerald = Color(0xFF22C55E)
    val Muted = Color(0xFF94A3B8)
}

private val DesktopDarkScheme = darkColorScheme(
    primary = DesktopColors.Gold,
    onPrimary = Color(0xFF1C1400),
    secondary = DesktopColors.Cyan,
    onSecondary = Color(0xFF031724),
    tertiary = DesktopColors.Emerald,
    background = DesktopColors.Bg,
    onBackground = Color.White,
    surface = DesktopColors.Surface,
    onSurface = Color.White,
    surfaceVariant = DesktopColors.SurfaceHigh,
    onSurfaceVariant = DesktopColors.Muted,
    outline = DesktopColors.Outline,
    outlineVariant = Color(0xFF273248),
    error = DesktopColors.Crimson
)

@Composable
fun PhaseShiftDesktopTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DesktopDarkScheme,
        content = content
    )
}
