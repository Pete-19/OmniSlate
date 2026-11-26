package com.phaseshift.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val ArenaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun PhaseShiftTheme(
    appThemeId: AppThemeId = AppThemeId.ARENA_GOLD,
    tabletopThemeId: TabletopThemeId = TabletopThemeId.FOLLOW_MENU,
    customColors: CustomThemePaletteConfig = CustomThemePaletteConfig(),
    cardSleeveId: CardSleeveId = CardSleeveId.CLASSIC_ARCANE,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val (colorScheme, isDark) = remember(appThemeId, systemDark, customColors) {
        resolveMenuColorScheme(
            themeId = appThemeId,
            context = context,
            systemDark = systemDark,
            customColors = customColors
        )
    }
    val tabletopPalette = remember(tabletopThemeId, appThemeId, colorScheme, customColors) {
        resolveTabletopPalette(
            tabletopThemeId = tabletopThemeId,
            menuThemeId = appThemeId,
            menuColorScheme = colorScheme,
            customColors = customColors
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalTabletopPalette provides tabletopPalette,
        LocalCardSleeveId provides cardSleeveId
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ArenaShapes,
            content = content
        )
    }
}
