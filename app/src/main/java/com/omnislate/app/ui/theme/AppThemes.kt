package com.omnislate.app.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
@Serializable
data class CustomThemePaletteConfig(
    val menuPrimaryHex: Long = 0xFFF5B041L,
    val menuSecondaryHex: Long = 0xFF38BDF8L,
    val menuBackgroundHex: Long = 0xFF0B0F17L,
    val tabletopBgHex: Long = 0xFF102A22L,
    val tabletopAccentHex: Long = 0xFFF5B041L,
    val tabletopSecondaryHex: Long = 0xFF38BDF8L,
    val useCustomColorsOnImagePlaymat: Boolean = false,
    val playmatPatternOverride: String? = null,
    val playmatPatternIntensity: Float = 1.0f
)

fun deriveScryfallArtCropUri(cardImageUri: String): String? {
    if (!cardImageUri.contains("cards.scryfall.io/", ignoreCase = true)) return null
    val replaced = cardImageUri
        .replace("/normal/", "/art_crop/")
        .replace("/large/", "/art_crop/")
        .replace("/small/", "/art_crop/")
        .replace("/border_crop/", "/art_crop/")
        .replace("/png/", "/art_crop/")
        .replace(".png", ".jpg")
    return replaced.takeIf { it != cardImageUri && it.contains("/art_crop/") }
}

/**
 * Menu & global app visual themes.
 * Persisted by [name] in SharedPreferences (`AppSettings.appThemeId`).
 */
enum class AppThemeId(
    val displayName: String,
    val subtitle: String,
    val isDarkDefault: Boolean,
    val swatchBg: Color,
    val swatchSurface: Color,
    val swatchPrimary: Color,
    val swatchSecondary: Color
) {
    ARENA_GOLD(
        displayName = "Arena Gold",
        subtitle = "Obsidian navy, gold & cyan",
        isDarkDefault = true,
        swatchBg = Color(0xFF0B0F17),
        swatchSurface = Color(0xFF192336),
        swatchPrimary = Color(0xFFF5B041),
        swatchSecondary = Color(0xFF38BDF8)
    ),
    OLED_MIDNIGHT(
        displayName = "OLED Midnight",
        subtitle = "True black & crisp ice blue",
        isDarkDefault = true,
        swatchBg = Color(0xFF000000),
        swatchSurface = Color(0xFF10141C),
        swatchPrimary = Color(0xFF60A5FA),
        swatchSecondary = Color(0xFF38BDF8)
    ),
    NYX_VIOLET(
        displayName = "Nyx Violet",
        subtitle = "Cosmic indigo & amethyst",
        isDarkDefault = true,
        swatchBg = Color(0xFF0D091A),
        swatchSurface = Color(0xFF1B1433),
        swatchPrimary = Color(0xFFC084FC),
        swatchSecondary = Color(0xFFFBBF24)
    ),
    PHYREXIAN_EMERALD(
        displayName = "Phyrexian Jade",
        subtitle = "Dark oil slate & toxic emerald",
        isDarkDefault = true,
        swatchBg = Color(0xFF07110D),
        swatchSurface = Color(0xFF11241C),
        swatchPrimary = Color(0xFF34D399),
        swatchSecondary = Color(0xFFA3E635)
    ),
    CRIMSON_FORGE(
        displayName = "Crimson Forge",
        subtitle = "Volcanic charcoal & molten gold",
        isDarkDefault = true,
        swatchBg = Color(0xFF13090A),
        swatchSurface = Color(0xFF261316),
        swatchPrimary = Color(0xFFF87171),
        swatchSecondary = Color(0xFFFB923C)
    ),
    AZORIUS_FROST(
        displayName = "Azorius Frost",
        subtitle = "Deep sapphire & glacier silver",
        isDarkDefault = true,
        swatchBg = Color(0xFF07111F),
        swatchSurface = Color(0xFF13253D),
        swatchPrimary = Color(0xFF7DD3FC),
        swatchSecondary = Color(0xFFE2E8F0)
    ),
    PARCHMENT_LIGHT(
        displayName = "Parchment Light",
        subtitle = "Daylight ivory & burnished gold",
        isDarkDefault = false,
        swatchBg = Color(0xFFF7F4EC),
        swatchSurface = Color(0xFFFFFFFF),
        swatchPrimary = Color(0xFFB45309),
        swatchSecondary = Color(0xFF0284C7)
    ),
    DYNAMIC_SYSTEM(
        displayName = "Material You",
        subtitle = "Matches device wallpaper",
        isDarkDefault = true,
        swatchBg = Color(0xFF161822),
        swatchSurface = Color(0xFF282C3D),
        swatchPrimary = Color(0xFFA78BFA),
        swatchSecondary = Color(0xFF2DD4BF)
    ),
    CUSTOM(
        displayName = "Custom Colors",
        subtitle = "Open color picker...",
        isDarkDefault = true,
        swatchBg = Color(0xFF111827),
        swatchSurface = Color(0xFF1E293B),
        swatchPrimary = Color(0xFFF5B041),
        swatchSecondary = Color(0xFF38BDF8)
    );

    companion object {
        fun fromStoredName(raw: String?): AppThemeId {
            if (raw.isNullOrBlank()) return ARENA_GOLD
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: ARENA_GOLD
        }
    }
}

enum class PlaymatPattern(val displayName: String) {
    NONE("Clean"),
    FELT_WEAVE("LGS Felt"),
    PEBBLED_LEATHER("Leather"),
    WOOD_GRAIN("Tavern Wood"),
    CRT_SCANLINES("TV Scanlines"),
    CARBON_FIBER("Carbon Fiber"),
    LINEN_CANVAS("Woven Linen"),
    BRUSHED_METAL("Brushed Slate"),
    SLATE_SPECKLE("Fine Stone"),
    DIAMOND_KNURL("Diamond Knurl"),
    DOT_MATRIX("Micro Dots"),
    DRAGON_SCALES("Fine Scales"),
    SUBTLE_GRID("Arcane Grid"),
    HEX_MESH("Hedron Hex"),
    CHEVRON_WEAVE("Herringbone"),
    TOPOGRAPHIC("Leyline Waves"),
    MARBLE_VEINS("Marble Veins"),
    PHYREXIAN_CIRCUIT("Aether Circuit"),
    NYX_STARS("Nyx Stars"),
    EMBER_GLOW("Ember Glow"),
    RUNIC_CIRCLE("Spell Circle");

    companion object {
        fun fromNullableStoredName(raw: String?): PlaymatPattern? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        }
    }
}

/**
 * In-match Tabletop / Playmat visual themes (independent from Menu theme).
 * Persisted by [name] in SharedPreferences (`AppSettings.tabletopThemeId`).
 */
enum class TabletopThemeId(
    val displayName: String,
    val subtitle: String,
    val swatchTop: Color,
    val swatchBottom: Color,
    val swatchAccent: Color,
    val usesImageBackdrop: Boolean = false
) {
    FOLLOW_MENU(
        displayName = "Match Menu",
        subtitle = "Syncs with menu theme",
        swatchTop = Color(0xFF151E2E),
        swatchBottom = Color(0xFF0B0F17),
        swatchAccent = Color(0xFFF5B041)
    ),
    MIDNIGHT_ARENA(
        displayName = "Midnight Arena",
        subtitle = "Classic obsidian & hex grid",
        swatchTop = Color(0xFF131D30),
        swatchBottom = Color(0xFF0A0E17),
        swatchAccent = Color(0xFFF5B041)
    ),
    VELVET_FELT(
        displayName = "Classic Felt",
        subtitle = "Rich LGS emerald playmat",
        swatchTop = Color(0xFF0F3526),
        swatchBottom = Color(0xFF071B13),
        swatchAccent = Color(0xFF34D399)
    ),
    OLED_OBSIDIAN(
        displayName = "OLED Obsidian",
        subtitle = "Pitch black battery saver",
        swatchTop = Color(0xFF05070B),
        swatchBottom = Color(0xFF000000),
        swatchAccent = Color(0xFF60A5FA)
    ),
    NYX_STARFIELD(
        displayName = "Nyx Starfield",
        subtitle = "Cosmic purple & starlight",
        swatchTop = Color(0xFF1E1138),
        swatchBottom = Color(0xFF0B0718),
        swatchAccent = Color(0xFFC084FC)
    ),
    VOLCANIC_FORGE(
        displayName = "Volcanic Forge",
        subtitle = "Obsidian & ember glow",
        swatchTop = Color(0xFF2B1112),
        swatchBottom = Color(0xFF100708),
        swatchAccent = Color(0xFFFB923C)
    ),
    TAVERN_WALNUT(
        displayName = "Tavern Walnut",
        subtitle = "Warm dark tabletop wood",
        swatchTop = Color(0xFF2A1D15),
        swatchBottom = Color(0xFF150E0A),
        swatchAccent = Color(0xFFE5A952)
    ),
    COMMANDER_ART(
        displayName = "Deck / Cmdr Art",
        subtitle = "Commander or cover card art",
        swatchTop = Color(0xFF2A2140),
        swatchBottom = Color(0xFF111827),
        swatchAccent = Color(0xFFFFCA62),
        usesImageBackdrop = true
    ),
    CUSTOM_IMAGE(
        displayName = "Custom Photo",
        subtitle = "Pick playmat from gallery",
        swatchTop = Color(0xFF1A2C3D),
        swatchBottom = Color(0xFF0D1721),
        swatchAccent = Color(0xFF38BDF8),
        usesImageBackdrop = true
    ),
    CUSTOM_COLOR(
        displayName = "Custom Color",
        subtitle = "Open color picker...",
        swatchTop = Color(0xFF102A22),
        swatchBottom = Color(0xFF091813),
        swatchAccent = Color(0xFFF5B041)
    );

    companion object {
        fun fromStoredName(raw: String?): TabletopThemeId {
            if (raw.isNullOrBlank()) return COMMANDER_ART
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: COMMANDER_ART
        }
    }
}

@Immutable
data class TabletopPalette(
    val themeId: TabletopThemeId,
    val bgTop: Color,
    val bgMiddle: Color,
    val bgBottom: Color,
    val pattern: PlaymatPattern,
    val patternTint: Color,
    val patternIntensity: Float = 1.0f,
    val playmatSurface: Color,
    val hudSurface: Color,
    val hudSurfaceLow: Color,
    val hudSurfaceContainer: Color,
    val hudSurfaceHigh: Color,
    val outline: Color,
    val outlineVariant: Color,
    val accentPrimary: Color,
    val accentPrimaryContainer: Color,
    val accentSecondary: Color,
    val accentSecondaryContainer: Color,
    val accentTertiary: Color,
    val accentDanger: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color
)

val DefaultTabletopPalette = TabletopPalette(
    themeId = TabletopThemeId.MIDNIGHT_ARENA,
    bgTop = ArenaBgDark,
    bgMiddle = Color(0xFF0F1624),
    bgBottom = ArenaBgDark,
    pattern = PlaymatPattern.SUBTLE_GRID,
    patternTint = Color(0xFF38BDF8),
    playmatSurface = Color(0xFF101827),
    hudSurface = ArenaSurfaceDark,
    hudSurfaceLow = ArenaSurfaceLowDark,
    hudSurfaceContainer = ArenaSurfaceContainerDark,
    hudSurfaceHigh = ArenaSurfaceHighDark,
    outline = ArenaOutlineDark,
    outlineVariant = ArenaOutlineVariantDark,
    accentPrimary = ArenaGold,
    accentPrimaryContainer = ArenaGoldContainer,
    accentSecondary = ArenaCyan,
    accentSecondaryContainer = ArenaCyanContainer,
    accentTertiary = ArenaEmerald,
    accentDanger = ArenaCrimson,
    onSurface = ArenaOnSurfaceDark,
    onSurfaceVariant = ArenaOnSurfaceVariantDark
)

val LocalTabletopPalette = staticCompositionLocalOf { DefaultTabletopPalette }

fun resolveMenuColorScheme(
    themeId: AppThemeId,
    context: Context,
    systemDark: Boolean,
    customColors: CustomThemePaletteConfig = CustomThemePaletteConfig()
): Pair<ColorScheme, Boolean> {
    return when (themeId) {
        AppThemeId.ARENA_GOLD -> ArenaDarkColorScheme to true
        AppThemeId.OLED_MIDNIGHT -> OledMidnightColorScheme to true
        AppThemeId.NYX_VIOLET -> NyxVioletColorScheme to true
        AppThemeId.PHYREXIAN_EMERALD -> PhyrexianEmeraldColorScheme to true
        AppThemeId.CRIMSON_FORGE -> CrimsonForgeColorScheme to true
        AppThemeId.AZORIUS_FROST -> AzoriusFrostColorScheme to true
        AppThemeId.PARCHMENT_LIGHT -> ParchmentLightColorScheme to false
        AppThemeId.DYNAMIC_SYSTEM -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val scheme = if (systemDark) {
                    dynamicDarkColorScheme(context)
                } else {
                    dynamicLightColorScheme(context)
                }
                scheme to systemDark
            } else {
                if (systemDark) ArenaDarkColorScheme to true else ParchmentLightColorScheme to false
            }
        }
        AppThemeId.CUSTOM -> buildCustomMenuColorScheme(customColors)
    }
}

fun buildCustomMenuColorScheme(config: CustomThemePaletteConfig): Pair<ColorScheme, Boolean> {
    val bg = Color(config.menuBackgroundHex)
    val primary = Color(config.menuPrimaryHex)
    val secondary = Color(config.menuSecondaryHex)
    val isDark = bg.luminance() <= 0.42f
    val onPrimary = if (primary.luminance() > 0.42f) Color(0xFF161310) else Color.White
    val onSecondary = if (secondary.luminance() > 0.42f) Color(0xFF161310) else Color.White

    return if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = blendColors(bg, primary, 0.28f),
            onPrimaryContainer = blendColors(primary, Color.White, 0.70f),
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = blendColors(bg, secondary, 0.26f),
            onSecondaryContainer = blendColors(secondary, Color.White, 0.72f),
            tertiary = ArenaEmerald,
            onTertiary = Color(0xFF002116),
            tertiaryContainer = blendColors(bg, ArenaEmerald, 0.24f),
            onTertiaryContainer = Color(0xFFA7F3D0),
            error = ArenaCrimson,
            onError = Color(0xFF2D0408),
            errorContainer = ArenaCrimsonContainer,
            onErrorContainer = ArenaOnCrimsonContainer,
            background = bg,
            onBackground = Color(0xFFF3F6FA),
            surface = blendColors(bg, Color.White, 0.045f),
            onSurface = Color(0xFFF3F6FA),
            surfaceVariant = blendColors(bg, Color.White, 0.12f),
            onSurfaceVariant = Color(0xFFA0AEC0),
            surfaceContainerLowest = blendColors(bg, Color.Black, 0.25f),
            surfaceContainerLow = blendColors(bg, Color.White, 0.065f),
            surfaceContainer = blendColors(bg, Color.White, 0.095f),
            surfaceContainerHigh = blendColors(bg, Color.White, 0.135f),
            surfaceContainerHighest = blendColors(bg, Color.White, 0.185f),
            outline = blendColors(bg, Color.White, 0.26f),
            outlineVariant = blendColors(bg, Color.White, 0.14f)
        ) to true
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = blendColors(bg, primary, 0.22f),
            onPrimaryContainer = blendColors(primary, Color.Black, 0.65f),
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = blendColors(bg, secondary, 0.20f),
            onSecondaryContainer = blendColors(secondary, Color.Black, 0.65f),
            tertiary = Color(0xFF059669),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD1FAE5),
            onTertiaryContainer = Color(0xFF064E3B),
            error = Color(0xFFDC2626),
            onError = Color.White,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF7F1D1D),
            background = bg,
            onBackground = Color(0xFF1A1917),
            surface = blendColors(bg, Color.White, 0.45f),
            onSurface = Color(0xFF1A1917),
            surfaceVariant = blendColors(bg, Color.Black, 0.08f),
            onSurfaceVariant = Color(0xFF54504A),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = blendColors(bg, Color.Black, 0.03f),
            surfaceContainer = blendColors(bg, Color.Black, 0.065f),
            surfaceContainerHigh = blendColors(bg, Color.Black, 0.10f),
            surfaceContainerHighest = blendColors(bg, Color.Black, 0.14f),
            outline = blendColors(bg, Color.Black, 0.28f),
            outlineVariant = blendColors(bg, Color.Black, 0.15f)
        ) to false
    }
}

fun buildCustomTabletopPalette(
    config: CustomThemePaletteConfig,
    themeId: TabletopThemeId = TabletopThemeId.CUSTOM_COLOR
): TabletopPalette {
    val rawBase = Color(config.tabletopBgHex)
    // Keep playmat rich and dark enough so white card/HUD labels stay crisp even if a bright hue is picked
    val base = if (rawBase.luminance() > 0.26f) {
        blendColors(rawBase, Color(0xFF090D14), 0.62f)
    } else {
        rawBase
    }
    val accent = Color(config.tabletopAccentHex)
    val secondary = Color(config.tabletopSecondaryHex)
    val resolvedPattern = PlaymatPattern.fromNullableStoredName(config.playmatPatternOverride)
        ?: if (themeId.usesImageBackdrop) PlaymatPattern.NONE else PlaymatPattern.SUBTLE_GRID
    return TabletopPalette(
        themeId = themeId,
        bgTop = blendColors(base, Color.White, 0.04f),
        bgMiddle = blendColors(base, accent, 0.09f),
        bgBottom = blendColors(base, Color.Black, 0.28f),
        pattern = resolvedPattern,
        patternTint = accent,
        patternIntensity = config.playmatPatternIntensity.coerceIn(0.25f, 2.0f),
        playmatSurface = blendColors(base, Color.Black, 0.10f),
        hudSurface = blendColors(base, Color.White, 0.04f),
        hudSurfaceLow = blendColors(base, Color.White, 0.075f),
        hudSurfaceContainer = blendColors(base, Color.White, 0.115f),
        hudSurfaceHigh = blendColors(base, Color.White, 0.16f),
        outline = blendColors(base, Color.White, 0.28f),
        outlineVariant = blendColors(base, Color.White, 0.15f),
        accentPrimary = accent,
        accentPrimaryContainer = blendColors(base, accent, 0.30f),
        accentSecondary = secondary,
        accentSecondaryContainer = blendColors(base, secondary, 0.28f),
        accentTertiary = ArenaEmerald,
        accentDanger = ArenaCrimson,
        onSurface = Color(0xFFF3F6FA),
        onSurfaceVariant = Color(0xFFA8B5C7)
    )
}

fun resolveTabletopPalette(
    tabletopThemeId: TabletopThemeId,
    menuThemeId: AppThemeId,
    menuColorScheme: ColorScheme,
    customColors: CustomThemePaletteConfig = CustomThemePaletteConfig()
): TabletopPalette {
    val basePalette = resolveBaseTabletopPalette(
        tabletopThemeId = tabletopThemeId,
        menuThemeId = menuThemeId,
        menuColorScheme = menuColorScheme,
        customColors = customColors
    )
    val patternOverride = PlaymatPattern.fromNullableStoredName(customColors.playmatPatternOverride)
    val clampedIntensity = customColors.playmatPatternIntensity.coerceIn(0.25f, 2.0f)
    return basePalette.copy(
        pattern = patternOverride ?: basePalette.pattern,
        patternIntensity = clampedIntensity
    )
}

private fun resolveBaseTabletopPalette(
    tabletopThemeId: TabletopThemeId,
    menuThemeId: AppThemeId,
    menuColorScheme: ColorScheme,
    customColors: CustomThemePaletteConfig
): TabletopPalette {
    if (tabletopThemeId == TabletopThemeId.CUSTOM_COLOR) {
        return buildCustomTabletopPalette(customColors, TabletopThemeId.CUSTOM_COLOR)
    }

    val effectiveId = if (tabletopThemeId == TabletopThemeId.FOLLOW_MENU) {
        when (menuThemeId) {
            AppThemeId.ARENA_GOLD -> TabletopThemeId.MIDNIGHT_ARENA
            AppThemeId.OLED_MIDNIGHT -> TabletopThemeId.OLED_OBSIDIAN
            AppThemeId.NYX_VIOLET -> TabletopThemeId.NYX_STARFIELD
            AppThemeId.PHYREXIAN_EMERALD -> TabletopThemeId.VELVET_FELT
            AppThemeId.CRIMSON_FORGE -> TabletopThemeId.VOLCANIC_FORGE
            AppThemeId.AZORIUS_FROST -> TabletopThemeId.MIDNIGHT_ARENA
            AppThemeId.PARCHMENT_LIGHT -> TabletopThemeId.TAVERN_WALNUT
            AppThemeId.DYNAMIC_SYSTEM, AppThemeId.CUSTOM -> TabletopThemeId.FOLLOW_MENU
        }
    } else {
        tabletopThemeId
    }

    if (effectiveId == TabletopThemeId.FOLLOW_MENU && menuThemeId == AppThemeId.CUSTOM) {
        return buildCustomTabletopPalette(
            config = customColors.copy(
                tabletopBgHex = customColors.menuBackgroundHex,
                tabletopAccentHex = customColors.menuPrimaryHex,
                tabletopSecondaryHex = customColors.menuSecondaryHex
            ),
            themeId = TabletopThemeId.FOLLOW_MENU
        )
    }

    if (effectiveId == TabletopThemeId.FOLLOW_MENU && menuThemeId == AppThemeId.DYNAMIC_SYSTEM) {
        // Derive a rich dark tabletop directly from the Material You dynamic palette so white card/HUD labels stay legible.
        val dynPrimary = menuColorScheme.primary
        val dynSecondary = menuColorScheme.secondary
        val dynTertiary = menuColorScheme.tertiary
        return DefaultTabletopPalette.copy(
            themeId = TabletopThemeId.FOLLOW_MENU,
            bgTop = blendColors(Color(0xFF090B10), dynPrimary, 0.08f),
            bgMiddle = blendColors(Color(0xFF10141D), dynSecondary, 0.10f),
            bgBottom = blendColors(Color(0xFF07090D), dynPrimary, 0.05f),
            pattern = PlaymatPattern.SUBTLE_GRID,
            patternTint = dynPrimary,
            playmatSurface = blendColors(Color(0xFF101520), dynPrimary, 0.08f),
            hudSurface = blendColors(Color(0xFF121722), dynPrimary, 0.07f),
            hudSurfaceLow = blendColors(Color(0xFF171E2C), dynPrimary, 0.08f),
            hudSurfaceContainer = blendColors(Color(0xFF1C2434), dynPrimary, 0.10f),
            hudSurfaceHigh = blendColors(Color(0xFF242E42), dynPrimary, 0.12f),
            accentPrimary = dynPrimary,
            accentPrimaryContainer = blendColors(Color(0xFF1E1E28), dynPrimary, 0.30f),
            accentSecondary = dynSecondary,
            accentSecondaryContainer = blendColors(Color(0xFF122230), dynSecondary, 0.28f),
            accentTertiary = dynTertiary
        )
    }

    // Special tint for Azorius Frost when following menu theme
    if (tabletopThemeId == TabletopThemeId.FOLLOW_MENU && menuThemeId == AppThemeId.AZORIUS_FROST) {
        return DefaultTabletopPalette.copy(
            themeId = TabletopThemeId.FOLLOW_MENU,
            bgTop = Color(0xFF081424),
            bgMiddle = Color(0xFF0E2038),
            bgBottom = Color(0xFF060F1C),
            pattern = PlaymatPattern.SUBTLE_GRID,
            patternTint = Color(0xFF7DD3FC),
            playmatSurface = Color(0xFF0E1D31),
            hudSurface = Color(0xFF0F1F35),
            hudSurfaceLow = Color(0xFF132742),
            hudSurfaceContainer = Color(0xFF18304F),
            hudSurfaceHigh = Color(0xFF1F3C61),
            outline = Color(0xFF34567D),
            outlineVariant = Color(0xFF1E3756),
            accentPrimary = Color(0xFF7DD3FC),
            accentPrimaryContainer = Color(0xFF0E3452),
            accentSecondary = Color(0xFFE2E8F0),
            accentSecondaryContainer = Color(0xFF1D3552)
        )
    }

    return when (effectiveId) {
        TabletopThemeId.MIDNIGHT_ARENA, TabletopThemeId.FOLLOW_MENU -> DefaultTabletopPalette.copy(
            themeId = tabletopThemeId
        )

        TabletopThemeId.VELVET_FELT -> TabletopPalette(
            themeId = tabletopThemeId,
            bgTop = Color(0xFF0A241A),
            bgMiddle = Color(0xFF103627),
            bgBottom = Color(0xFF071A12),
            pattern = PlaymatPattern.FELT_WEAVE,
            patternTint = Color(0xFF34D399),
            playmatSurface = Color(0xFF0B251B),
            hudSurface = Color(0xFF0D231A),
            hudSurfaceLow = Color(0xFF112E23),
            hudSurfaceContainer = Color(0xFF163A2C),
            hudSurfaceHigh = Color(0xFF1D4938),
            outline = Color(0xFF2D654E),
            outlineVariant = Color(0xFF1A4232),
            accentPrimary = Color(0xFFF5C156),
            accentPrimaryContainer = Color(0xFF3E3110),
            accentSecondary = Color(0xFF34D399),
            accentSecondaryContainer = Color(0xFF064E3B),
            accentTertiary = Color(0xFFA3E635),
            accentDanger = ArenaCrimson,
            onSurface = Color(0xFFF0FDF4),
            onSurfaceVariant = Color(0xFF96B8A6)
        )

        TabletopThemeId.OLED_OBSIDIAN -> TabletopPalette(
            themeId = tabletopThemeId,
            bgTop = Color(0xFF000000),
            bgMiddle = Color(0xFF04060A),
            bgBottom = Color(0xFF000000),
            pattern = PlaymatPattern.NONE,
            patternTint = Color(0xFF38BDF8),
            playmatSurface = Color(0xFF070A10),
            hudSurface = Color(0xFF090C12),
            hudSurfaceLow = Color(0xFF0E131D),
            hudSurfaceContainer = Color(0xFF131926),
            hudSurfaceHigh = Color(0xFF1B2334),
            outline = Color(0xFF2B364B),
            outlineVariant = Color(0xFF171E2C),
            accentPrimary = Color(0xFF60A5FA),
            accentPrimaryContainer = Color(0xFF0F2747),
            accentSecondary = Color(0xFF38BDF8),
            accentSecondaryContainer = Color(0xFF0C354C),
            accentTertiary = ArenaEmerald,
            accentDanger = ArenaCrimson,
            onSurface = Color(0xFFF8FAFC),
            onSurfaceVariant = Color(0xFF94A3B8)
        )

        TabletopThemeId.NYX_STARFIELD -> TabletopPalette(
            themeId = tabletopThemeId,
            bgTop = Color(0xFF140B29),
            bgMiddle = Color(0xFF1E113B),
            bgBottom = Color(0xFF0B0718),
            pattern = PlaymatPattern.NYX_STARS,
            patternTint = Color(0xFFD8B4FE),
            playmatSurface = Color(0xFF150E2A),
            hudSurface = Color(0xFF16102B),
            hudSurfaceLow = Color(0xFF1D1538),
            hudSurfaceContainer = Color(0xFF241B45),
            hudSurfaceHigh = Color(0xFF2E2257),
            outline = Color(0xFF4C3980),
            outlineVariant = Color(0xFF2B204F),
            accentPrimary = Color(0xFFC084FC),
            accentPrimaryContainer = Color(0xFF3B1A63),
            accentSecondary = Color(0xFFFBBF24),
            accentSecondaryContainer = Color(0xFF423009),
            accentTertiary = Color(0xFF34D399),
            accentDanger = Color(0xFFFB7185),
            onSurface = Color(0xFFF5F3FF),
            onSurfaceVariant = Color(0xFFB4A7D6)
        )

        TabletopThemeId.VOLCANIC_FORGE -> TabletopPalette(
            themeId = tabletopThemeId,
            bgTop = Color(0xFF1B0B0C),
            bgMiddle = Color(0xFF291112),
            bgBottom = Color(0xFF110708),
            pattern = PlaymatPattern.EMBER_GLOW,
            patternTint = Color(0xFFFB923C),
            playmatSurface = Color(0xFF1C0E10),
            hudSurface = Color(0xFF1E1012),
            hudSurfaceLow = Color(0xFF281517),
            hudSurfaceContainer = Color(0xFF331B1E),
            hudSurfaceHigh = Color(0xFF402327),
            outline = Color(0xFF66383D),
            outlineVariant = Color(0xFF3B2023),
            accentPrimary = Color(0xFFFB923C),
            accentPrimaryContainer = Color(0xFF4D230B),
            accentSecondary = Color(0xFFF87171),
            accentSecondaryContainer = Color(0xFF4C1118),
            accentTertiary = Color(0xFFFBBF24),
            accentDanger = Color(0xFFEF4444),
            onSurface = Color(0xFFFFF1F2),
            onSurfaceVariant = Color(0xFFC7A1A4)
        )

        TabletopThemeId.TAVERN_WALNUT -> TabletopPalette(
            themeId = tabletopThemeId,
            bgTop = Color(0xFF221710),
            bgMiddle = Color(0xFF2D1E15),
            bgBottom = Color(0xFF160E0A),
            pattern = PlaymatPattern.WOOD_GRAIN,
            patternTint = Color(0xFFD6A468),
            playmatSurface = Color(0xFF201610),
            hudSurface = Color(0xFF211711),
            hudSurfaceLow = Color(0xFF2B1E16),
            hudSurfaceContainer = Color(0xFF35251C),
            hudSurfaceHigh = Color(0xFF422F23),
            outline = Color(0xFF664A38),
            outlineVariant = Color(0xFF3D2B20),
            accentPrimary = Color(0xFFE8B056),
            accentPrimaryContainer = Color(0xFF47310E),
            accentSecondary = Color(0xFF56C2E8),
            accentSecondaryContainer = Color(0xFF133645),
            accentTertiary = Color(0xFF4ADE80),
            accentDanger = ArenaCrimson,
            onSurface = Color(0xFFFAF5EF),
            onSurfaceVariant = Color(0xFFC2AE9D)
        )

        TabletopThemeId.COMMANDER_ART, TabletopThemeId.CUSTOM_IMAGE -> {
            if (customColors.useCustomColorsOnImagePlaymat) {
                buildCustomTabletopPalette(customColors, tabletopThemeId).copy(
                    pattern = PlaymatPattern.NONE
                )
            } else {
                DefaultTabletopPalette.copy(
                    themeId = tabletopThemeId,
                    pattern = PlaymatPattern.NONE,
                    playmatSurface = Color(0xFF0C121D),
                    hudSurface = Color(0xFF0F1624),
                    hudSurfaceLow = Color(0xFF141E30),
                    hudSurfaceContainer = Color(0xFF19253B)
                )
            }
        }

        TabletopThemeId.CUSTOM_COLOR -> buildCustomTabletopPalette(customColors, TabletopThemeId.CUSTOM_COLOR)
    }
}

private fun blendColors(base: Color, tint: Color, ratio: Float): Color {
    val r = ratio.coerceIn(0f, 1f)
    return Color(
        red = base.red * (1f - r) + tint.red * r,
        green = base.green * (1f - r) + tint.green * r,
        blue = base.blue * (1f - r) + tint.blue * r,
        alpha = 1f
    )
}

// ============================================================================
// Menu ColorSchemes
// ============================================================================

internal val ArenaDarkColorScheme = darkColorScheme(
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

private val OledMidnightColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF04162E),
    primaryContainer = Color(0xFF0F294A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF001F2E),
    secondaryContainer = Color(0xFF0A3247),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF002116),
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = Color(0xFFA7F3D0),
    error = ArenaCrimson,
    onError = Color(0xFF2D0408),
    errorContainer = ArenaCrimsonContainer,
    onErrorContainer = ArenaOnCrimsonContainer,
    background = Color(0xFF000000),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF090C12),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF151C28),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0B0F17),
    surfaceContainer = Color(0xFF101622),
    surfaceContainerHigh = Color(0xFF172030),
    surfaceContainerHighest = Color(0xFF1F2A3E),
    outline = Color(0xFF2E3A4F),
    outlineVariant = Color(0xFF18202E)
)

private val NyxVioletColorScheme = darkColorScheme(
    primary = Color(0xFFC084FC),
    onPrimary = Color(0xFF270845),
    primaryContainer = Color(0xFF3B1A63),
    onPrimaryContainer = Color(0xFFF3E8FF),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF291A00),
    secondaryContainer = Color(0xFF473107),
    onSecondaryContainer = Color(0xFFFEF3C7),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF002116),
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = Color(0xFFA7F3D0),
    error = Color(0xFFFB7185),
    onError = Color(0xFF360512),
    errorContainer = Color(0xFF521224),
    onErrorContainer = Color(0xFFFFE4E6),
    background = Color(0xFF0D091A),
    onBackground = Color(0xFFF5F3FF),
    surface = Color(0xFF140E26),
    onSurface = Color(0xFFF5F3FF),
    surfaceVariant = Color(0xFF251B42),
    onSurfaceVariant = Color(0xFFB4A7D6),
    surfaceContainerLowest = Color(0xFF090612),
    surfaceContainerLow = Color(0xFF18112E),
    surfaceContainer = Color(0xFF1E1638),
    surfaceContainerHigh = Color(0xFF261C47),
    surfaceContainerHighest = Color(0xFF312459),
    outline = Color(0xFF4C3980),
    outlineVariant = Color(0xFF2B204F)
)

private val PhyrexianEmeraldColorScheme = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF002116),
    primaryContainer = Color(0xFF08422F),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = Color(0xFFA3E635),
    onSecondary = Color(0xFF182900),
    secondaryContainer = Color(0xFF2B4208),
    onSecondaryContainer = Color(0xFFECFCCB),
    tertiary = Color(0xFFF5B041),
    onTertiary = Color(0xFF1E1300),
    tertiaryContainer = Color(0xFF422D09),
    onTertiaryContainer = Color(0xFFFFDF9E),
    error = ArenaCrimson,
    onError = Color(0xFF2D0408),
    errorContainer = ArenaCrimsonContainer,
    onErrorContainer = ArenaOnCrimsonContainer,
    background = Color(0xFF07110D),
    onBackground = Color(0xFFF0FDF4),
    surface = Color(0xFF0C1A14),
    onSurface = Color(0xFFF0FDF4),
    surfaceVariant = Color(0xFF193328),
    onSurfaceVariant = Color(0xFF96B8A6),
    surfaceContainerLowest = Color(0xFF040B08),
    surfaceContainerLow = Color(0xFF0F211A),
    surfaceContainer = Color(0xFF132920),
    surfaceContainerHigh = Color(0xFF193429),
    surfaceContainerHighest = Color(0xFF214235),
    outline = Color(0xFF2F5E4B),
    outlineVariant = Color(0xFF19382B)
)

private val CrimsonForgeColorScheme = darkColorScheme(
    primary = Color(0xFFF87171),
    onPrimary = Color(0xFF360508),
    primaryContainer = Color(0xFF54141A),
    onPrimaryContainer = Color(0xFFFEE2E2),
    secondary = Color(0xFFFB923C),
    onSecondary = Color(0xFF2E1200),
    secondaryContainer = Color(0xFF4D230B),
    onSecondaryContainer = Color(0xFFFFEDD5),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF291A00),
    tertiaryContainer = Color(0xFF452E06),
    onTertiaryContainer = Color(0xFFFEF3C7),
    error = Color(0xFFEF4444),
    onError = Color(0xFF2D0408),
    errorContainer = Color(0xFF5C1018),
    onErrorContainer = Color(0xFFFECACA),
    background = Color(0xFF13090A),
    onBackground = Color(0xFFFFF1F2),
    surface = Color(0xFF1C0E10),
    onSurface = Color(0xFFFFF1F2),
    surfaceVariant = Color(0xFF331B1E),
    onSurfaceVariant = Color(0xFFC7A1A4),
    surfaceContainerLowest = Color(0xFF0C0506),
    surfaceContainerLow = Color(0xFF211114),
    surfaceContainer = Color(0xFF291619),
    surfaceContainerHigh = Color(0xFF341C20),
    surfaceContainerHighest = Color(0xFF422429),
    outline = Color(0xFF66383D),
    outlineVariant = Color(0xFF3B2023)
)

private val AzoriusFrostColorScheme = darkColorScheme(
    primary = Color(0xFF7DD3FC),
    onPrimary = Color(0xFF032136),
    primaryContainer = Color(0xFF0E3452),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFFE2E8F0),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF1E3654),
    onSecondaryContainer = Color(0xFFF1F5F9),
    tertiary = Color(0xFFF5B041),
    onTertiary = Color(0xFF1E1300),
    tertiaryContainer = Color(0xFF422D09),
    onTertiaryContainer = Color(0xFFFFDF9E),
    error = ArenaCrimson,
    onError = Color(0xFF2D0408),
    errorContainer = ArenaCrimsonContainer,
    onErrorContainer = ArenaOnCrimsonContainer,
    background = Color(0xFF07111F),
    onBackground = Color(0xFFF0F9FF),
    surface = Color(0xFF0D1B2E),
    onSurface = Color(0xFFF0F9FF),
    surfaceVariant = Color(0xFF1B3352),
    onSurfaceVariant = Color(0xFF9AB4D1),
    surfaceContainerLowest = Color(0xFF040B14),
    surfaceContainerLow = Color(0xFF102238),
    surfaceContainer = Color(0xFF152B45),
    surfaceContainerHigh = Color(0xFF1C3657),
    surfaceContainerHighest = Color(0xFF24446B),
    outline = Color(0xFF365A85),
    outlineVariant = Color(0xFF1E3859)
)

private val ParchmentLightColorScheme = lightColorScheme(
    primary = Color(0xFFB45309),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF451A03),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFF5F1E8),
    onBackground = Color(0xFF1C1917),
    surface = Color(0xFFFCF9F2),
    onSurface = Color(0xFF1C1917),
    surfaceVariant = Color(0xFFE7E0D2),
    onSurfaceVariant = Color(0xFF57534E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F2E7),
    surfaceContainer = Color(0xFFEFE9DC),
    surfaceContainerHigh = Color(0xFFE7DFCF),
    surfaceContainerHighest = Color(0xFFDDD4C2),
    outline = Color(0xFFBFB5A3),
    outlineVariant = Color(0xFFD6CEBE)
)

// ============================================================================
// Procedural Playmat Texture Overlay (Fast GPU Canvas)
// ============================================================================

@Composable
fun PlaymatPatternCanvas(
    palette: TabletopPalette,
    modifier: Modifier = Modifier
) {
    if (palette.pattern == PlaymatPattern.NONE) return
    val intensity = palette.patternIntensity.coerceIn(0.25f, 2.0f)
    fun scaledAlpha(base: Float): Float = (base * intensity).coerceIn(0f, 0.92f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minDim = minOf(w, h)
        when (palette.pattern) {
            PlaymatPattern.NONE -> Unit

            PlaymatPattern.SUBTLE_GRID -> {
                val step = (minDim * 0.10f).coerceIn(10.dp.toPx(), 18.dp.toPx())
                val lineColor = palette.patternTint.copy(alpha = scaledAlpha(0.13f))
                val majorColor = palette.patternTint.copy(alpha = scaledAlpha(0.22f))
                var xi = 0
                var x = 0f
                while (x <= w) {
                    drawLine(
                        if (xi % 4 == 0) majorColor else lineColor,
                        Offset(x, 0f),
                        Offset(x, h),
                        strokeWidth = if (xi % 4 == 0) 1.25f else 0.85f
                    )
                    x += step
                    xi++
                }
                var yi = 0
                var y = 0f
                while (y <= h) {
                    drawLine(
                        if (yi % 4 == 0) majorColor else lineColor,
                        Offset(0f, y),
                        Offset(w, y),
                        strokeWidth = if (yi % 4 == 0) 1.25f else 0.85f
                    )
                    y += step
                    yi++
                }
                // Subtle arcane center medallion rings
                drawCircle(
                    color = palette.patternTint.copy(alpha = scaledAlpha(0.18f)),
                    radius = minDim * 0.30f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = 1.4f)
                )
                drawCircle(
                    color = palette.accentSecondary.copy(alpha = scaledAlpha(0.13f)),
                    radius = minDim * 0.18f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = 1.0f)
                )
            }

            PlaymatPattern.FELT_WEAVE -> {
                val step = (minDim * 0.12f).coerceIn(10.dp.toPx(), 18.dp.toPx())
                val diagLight = palette.patternTint.copy(alpha = scaledAlpha(0.14f))
                val diagDark = Color.Black.copy(alpha = scaledAlpha(0.18f))
                var offset = -h
                while (offset <= w) {
                    drawLine(diagLight, Offset(offset, 0f), Offset(offset + h, h), strokeWidth = 1.2f)
                    drawLine(diagDark, Offset(offset + h, 0f), Offset(offset, h), strokeWidth = 1.2f)
                    offset += step
                }
                val inset = (minDim * 0.06f).coerceIn(4.dp.toPx(), 10.dp.toPx())
                drawRect(
                    color = palette.accentPrimary.copy(alpha = scaledAlpha(0.28f)),
                    topLeft = Offset(inset, inset),
                    size = Size(
                        (w - inset * 2).coerceAtLeast(1f),
                        (h - inset * 2).coerceAtLeast(1f)
                    ),
                    style = Stroke(width = 1.8f)
                )
            }

            PlaymatPattern.PEBBLED_LEATHER -> {
                val cell = (minDim * 0.085f).coerceIn(7.dp.toPx(), 11.dp.toPx())
                val shadowColor = Color.Black.copy(alpha = scaledAlpha(0.26f))
                val rimColor = palette.patternTint.copy(alpha = scaledAlpha(0.17f))
                val sheenColor = Color.White.copy(alpha = scaledAlpha(0.08f))
                val maxCols = ((w / cell).toInt() + 2).coerceAtMost(140)
                val maxRows = ((h / cell).toInt() + 2).coerceAtMost(90)
                for (row in 0 until maxRows) {
                    val rowOffset = if (row % 2 == 0) 0f else cell * 0.5f
                    val baseY = row * cell * 0.88f
                    for (col in 0 until maxCols) {
                        val hash = (row * 73 + col * 37 + row * col * 11) and 0xFF
                        val jx = (((hash and 0x0F) / 15f) - 0.5f) * cell * 0.28f
                        val jy = ((((hash ushr 4) and 0x0F) / 15f) - 0.5f) * cell * 0.28f
                        val cx = col * cell + rowOffset + jx
                        val cy = baseY + jy
                        if (cx < -cell || cx > w + cell || cy < -cell || cy > h + cell) continue
                        val rx = cell * (0.36f + (hash % 4) * 0.035f)
                        val ry = cell * (0.31f + ((hash / 4) % 4) * 0.032f)
                        drawOval(
                            color = shadowColor,
                            topLeft = Offset(cx - rx + 0.9f, cy - ry + 1.0f),
                            size = Size(rx * 2f, ry * 2f),
                            style = Stroke(width = 1.25f)
                        )
                        drawOval(
                            color = rimColor,
                            topLeft = Offset(cx - rx, cy - ry),
                            size = Size(rx * 2f, ry * 2f),
                            style = Stroke(width = 1.0f)
                        )
                        if (hash % 3 == 0) {
                            drawCircle(
                                color = sheenColor,
                                radius = (rx * 0.28f).coerceAtLeast(0.8f),
                                center = Offset(cx - rx * 0.28f, cy - ry * 0.26f)
                            )
                        }
                    }
                }
                // Subtle perimeter saddle stitching on full-size playmat
                if (minDim >= 56.dp.toPx()) {
                    val inset = (minDim * 0.045f).coerceIn(5.dp.toPx(), 10.dp.toPx())
                    val dashLen = 5.dp.toPx()
                    val gapLen = 4.dp.toPx()
                    drawRect(
                        color = palette.accentPrimary.copy(alpha = scaledAlpha(0.28f)),
                        topLeft = Offset(inset, inset),
                        size = Size(
                            (w - inset * 2f).coerceAtLeast(1f),
                            (h - inset * 2f).coerceAtLeast(1f)
                        ),
                        style = Stroke(
                            width = 1.4f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLen, gapLen), 0f)
                        )
                    )
                }
            }

            PlaymatPattern.CRT_SCANLINES -> {
                val pitch = (minDim * 0.045f).coerceIn(3.dp.toPx(), 4.5.dp.toPx())
                val darkBand = Color.Black.copy(alpha = scaledAlpha(0.32f))
                val phosphorLine = palette.patternTint.copy(alpha = scaledAlpha(0.11f))
                val subPixelLine = Color.White.copy(alpha = scaledAlpha(0.035f))

                var y = 0f
                var rowIdx = 0
                while (y < h && rowIdx < 320) {
                    drawLine(
                        color = darkBand,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = (pitch * 0.46f).coerceAtLeast(1.2f)
                    )
                    drawLine(
                        color = phosphorLine,
                        start = Offset(0f, y + pitch * 0.5f),
                        end = Offset(w, y + pitch * 0.5f),
                        strokeWidth = 0.9f
                    )
                    y += pitch
                    rowIdx++
                }
                // Subtle aperture-grille vertical micro-lines
                val xStep = (pitch * 2.6f).coerceAtLeast(7.dp.toPx())
                var x = 0f
                var colIdx = 0
                while (x < w && colIdx < 160) {
                    drawLine(
                        color = subPixelLine,
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 0.8f
                    )
                    x += xStep
                    colIdx++
                }
                // Subtle CRT screen edge vignette
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color.Black.copy(alpha = scaledAlpha(0.26f))
                        ),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = maxOf(w, h) * 0.68f
                    )
                )
            }

            PlaymatPattern.CARBON_FIBER -> {
                val cell = (minDim * 0.075f).coerceIn(6.dp.toPx(), 10.dp.toPx())
                val darkCell = Color.Black.copy(alpha = scaledAlpha(0.25f))
                val sheenPrimary = palette.patternTint.copy(alpha = scaledAlpha(0.19f))
                val sheenHighlight = Color.White.copy(alpha = scaledAlpha(0.08f))
                val maxCols = ((w / cell).toInt() + 1).coerceAtMost(140)
                val maxRows = ((h / cell).toInt() + 1).coerceAtMost(90)
                for (row in 0 until maxRows) {
                    val y = row * cell
                    for (col in 0 until maxCols) {
                        val x = col * cell
                        val phase = (row + col) % 2
                        if (phase == 0) {
                            drawRect(
                                color = darkCell,
                                topLeft = Offset(x, y),
                                size = Size(cell * 0.92f, cell * 0.48f)
                            )
                            drawLine(
                                color = sheenPrimary,
                                start = Offset(x + 1f, y + cell * 0.72f),
                                end = Offset(x + cell * 0.9f, y + cell * 0.72f),
                                strokeWidth = (cell * 0.24f).coerceAtLeast(1.2f)
                            )
                            drawLine(
                                color = sheenHighlight,
                                start = Offset(x + 1f, y + cell * 0.60f),
                                end = Offset(x + cell * 0.85f, y + cell * 0.60f),
                                strokeWidth = 0.8f
                            )
                        } else {
                            drawRect(
                                color = darkCell,
                                topLeft = Offset(x, y),
                                size = Size(cell * 0.48f, cell * 0.92f)
                            )
                            drawLine(
                                color = sheenPrimary,
                                start = Offset(x + cell * 0.72f, y + 1f),
                                end = Offset(x + cell * 0.72f, y + cell * 0.9f),
                                strokeWidth = (cell * 0.24f).coerceAtLeast(1.2f)
                            )
                            drawLine(
                                color = sheenHighlight,
                                start = Offset(x + cell * 0.60f, y + 1f),
                                end = Offset(x + cell * 0.60f, y + cell * 0.85f),
                                strokeWidth = 0.8f
                            )
                        }
                    }
                }
            }

            PlaymatPattern.LINEN_CANVAS -> {
                val step = (minDim * 0.065f).coerceIn(5.5.dp.toPx(), 9.dp.toPx())
                val warpLight = palette.patternTint.copy(alpha = scaledAlpha(0.16f))
                val weftLight = palette.patternTint.copy(alpha = scaledAlpha(0.11f))
                val creviceDark = Color.Black.copy(alpha = scaledAlpha(0.20f))
                val maxCols = ((w / step).toInt() + 1).coerceAtMost(150)
                val maxRows = ((h / step).toInt() + 1).coerceAtMost(95)
                for (row in 0 until maxRows) {
                    val y = row * step
                    for (col in 0 until maxCols) {
                        val x = col * step
                        if ((row + col) % 2 == 0) {
                            // Horizontal weft thread over
                            drawLine(
                                color = warpLight,
                                start = Offset(x + step * 0.1f, y + step * 0.5f),
                                end = Offset(x + step * 0.9f, y + step * 0.5f),
                                strokeWidth = 1.35f
                            )
                            drawLine(
                                color = creviceDark,
                                start = Offset(x + step * 0.1f, y + step * 0.75f),
                                end = Offset(x + step * 0.9f, y + step * 0.75f),
                                strokeWidth = 0.8f
                            )
                        } else {
                            // Vertical warp thread over
                            drawLine(
                                color = weftLight,
                                start = Offset(x + step * 0.5f, y + step * 0.1f),
                                end = Offset(x + step * 0.5f, y + step * 0.9f),
                                strokeWidth = 1.35f
                            )
                            drawLine(
                                color = creviceDark,
                                start = Offset(x + step * 0.75f, y + step * 0.1f),
                                end = Offset(x + step * 0.75f, y + step * 0.9f),
                                strokeWidth = 0.8f
                            )
                        }
                    }
                }
            }

            PlaymatPattern.BRUSHED_METAL -> {
                val stepY = (minDim * 0.038f).coerceIn(2.6.dp.toPx(), 4.2.dp.toPx())
                val streakLight = palette.patternTint.copy(alpha = scaledAlpha(0.13f))
                val streakBright = Color.White.copy(alpha = scaledAlpha(0.08f))
                val streakDark = Color.Black.copy(alpha = scaledAlpha(0.18f))

                // Soft anisotropic brushed sheen across playmat
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.patternTint.copy(alpha = scaledAlpha(0.09f)),
                            Color.Transparent,
                            Color.White.copy(alpha = scaledAlpha(0.05f)),
                            Color.Transparent
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    )
                )
                var y = 0f
                var row = 0
                while (y < h && row < 280) {
                    val segCount = 4
                    for (s in 0 until segCount) {
                        val hash = (row * 53 + s * 97 + 19) and 0xFF
                        val startFrac = ((s.toFloat() / segCount) + ((hash and 0x1F) / 256f)).coerceIn(0f, 0.95f)
                        val lenFrac = (0.14f + ((hash ushr 5) / 24f)).coerceAtMost(1f - startFrac)
                        val x1 = w * startFrac
                        val x2 = w * (startFrac + lenFrac)
                        val color = when (hash % 4) {
                            0 -> streakDark
                            1 -> streakBright
                            else -> streakLight
                        }
                        drawLine(
                            color = color,
                            start = Offset(x1, y),
                            end = Offset(x2, y),
                            strokeWidth = if (hash % 5 == 0) 1.25f else 0.85f
                        )
                    }
                    y += stepY
                    row++
                }
            }

            PlaymatPattern.SLATE_SPECKLE -> {
                val cell = (minDim * 0.09f).coerceIn(8.dp.toPx(), 13.dp.toPx())
                val darkGrain = Color.Black.copy(alpha = scaledAlpha(0.30f))
                val midGrain = palette.patternTint.copy(alpha = scaledAlpha(0.20f))
                val quartzSparkle = palette.accentPrimary.copy(alpha = scaledAlpha(0.26f))
                val maxCols = ((w / cell).toInt() + 1).coerceAtMost(120)
                val maxRows = ((h / cell).toInt() + 1).coerceAtMost(80)
                for (row in 0 until maxRows) {
                    for (col in 0 until maxCols) {
                        val h1 = (row * 89 + col * 43 + 17) and 0xFF
                        val h2 = (row * 31 + col * 71 + 59) and 0xFF
                        val x1 = col * cell + (h1 % 100) / 100f * cell
                        val y1 = row * cell + ((h1 * 7) % 100) / 100f * cell
                        drawCircle(
                            color = darkGrain,
                            radius = 1.0f + (h1 % 3) * 0.45f,
                            center = Offset(x1, y1)
                        )
                        val x2 = col * cell + (h2 % 100) / 100f * cell
                        val y2 = row * cell + ((h2 * 11) % 100) / 100f * cell
                        drawCircle(
                            color = if ((h1 + h2) % 7 == 0) quartzSparkle else midGrain,
                            radius = 0.85f + (h2 % 3) * 0.38f,
                            center = Offset(x2, y2)
                        )
                    }
                }
            }

            PlaymatPattern.DIAMOND_KNURL -> {
                val step = (minDim * 0.08f).coerceIn(7.dp.toPx(), 11.dp.toPx())
                val ridgeLight = palette.patternTint.copy(alpha = scaledAlpha(0.17f))
                val grooveDark = Color.Black.copy(alpha = scaledAlpha(0.24f))
                val glint = Color.White.copy(alpha = scaledAlpha(0.09f))
                var offset = -h
                var guard = 0
                while (offset <= w + h && guard < 240) {
                    drawLine(grooveDark, Offset(offset, 0f), Offset(offset + h, h), strokeWidth = 1.3f)
                    drawLine(ridgeLight, Offset(offset + 1.4f, 0f), Offset(offset + h + 1.4f, h), strokeWidth = 0.9f)
                    drawLine(grooveDark, Offset(offset + h, 0f), Offset(offset, h), strokeWidth = 1.3f)
                    drawLine(ridgeLight, Offset(offset + h + 1.4f, 0f), Offset(offset + 1.4f, h), strokeWidth = 0.9f)
                    offset += step
                    guard++
                }
                // Subtle specular pinpoints at diamond crests
                val maxCols = ((w / step).toInt() + 1).coerceAtMost(120)
                val maxRows = ((h / step).toInt() + 1).coerceAtMost(80)
                for (row in 0 until maxRows) {
                    val xOff = if (row % 2 == 0) 0f else step * 0.5f
                    val cy = row * step * 0.5f
                    for (col in 0 until maxCols) {
                        val cx = col * step + xOff
                        if (cx <= w && cy <= h) {
                            drawCircle(glint, radius = 0.85f, center = Offset(cx, cy))
                        }
                    }
                }
            }

            PlaymatPattern.DOT_MATRIX -> {
                val step = (minDim * 0.075f).coerceIn(6.5.dp.toPx(), 10.dp.toPx())
                val dotShadow = Color.Black.copy(alpha = scaledAlpha(0.30f))
                val dotRim = palette.patternTint.copy(alpha = scaledAlpha(0.19f))
                val r = (step * 0.17f).coerceIn(1.1f, 2.1f)
                val maxCols = ((w / step).toInt() + 2).coerceAtMost(140)
                val maxRows = ((h / (step * 0.866f)).toInt() + 2).coerceAtMost(100)
                for (row in 0 until maxRows) {
                    val xOff = if (row % 2 == 0) 0f else step * 0.5f
                    val cy = row * step * 0.866f
                    for (col in 0 until maxCols) {
                        val cx = col * step + xOff
                        if (cx <= w + r && cy <= h + r) {
                            drawCircle(dotRim, radius = r, center = Offset(cx + 0.7f, cy + 0.7f))
                            drawCircle(dotShadow, radius = r, center = Offset(cx, cy))
                        }
                    }
                }
            }

            PlaymatPattern.DRAGON_SCALES -> {
                val sw = (minDim * 0.105f).coerceIn(9.dp.toPx(), 15.dp.toPx())
                val sh = sw * 0.54f
                val arcLight = palette.patternTint.copy(alpha = scaledAlpha(0.20f))
                val arcShadow = Color.Black.copy(alpha = scaledAlpha(0.26f))
                val arcAccent = palette.accentPrimary.copy(alpha = scaledAlpha(0.11f))
                val maxCols = ((w / sw).toInt() + 2).coerceAtMost(120)
                val maxRows = ((h / sh).toInt() + 2).coerceAtMost(90)
                for (row in 0 until maxRows) {
                    val xOff = if (row % 2 == 0) 0f else sw * 0.5f
                    val topY = row * sh - sh * 0.5f
                    for (col in -1 until maxCols) {
                        val leftX = col * sw + xOff
                        drawArc(
                            color = arcShadow,
                            startAngle = 0f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(leftX, topY + 1.3f),
                            size = Size(sw, sw * 0.86f),
                            style = Stroke(width = 1.5f)
                        )
                        drawArc(
                            color = if ((row + col) % 4 == 0) arcAccent else arcLight,
                            startAngle = 0f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(leftX, topY),
                            size = Size(sw, sw * 0.86f),
                            style = Stroke(width = 1.05f)
                        )
                    }
                }
            }

            PlaymatPattern.NYX_STARS -> {
                val starColor = palette.patternTint
                val anchorPts = mutableListOf<Offset>()
                for (i in 0 until 72) {
                    val fx = ((i * 73 + 19) % 97) / 97f
                    val fy = ((i * 41 + 31) % 89) / 89f
                    val pt = Offset(w * fx, h * fy)
                    val isMajor = i % 7 == 0
                    val radius = if (isMajor) 2.6f else if (i % 3 == 0) 1.7f else 1.1f
                    val alpha = if (isMajor) 0.52f else 0.26f
                    if (isMajor) {
                        anchorPts.add(pt)
                        drawCircle(
                            color = starColor.copy(alpha = scaledAlpha(0.18f)),
                            radius = radius * 2.6f,
                            center = pt
                        )
                    }
                    drawCircle(
                        color = if (isMajor) {
                            Color.White.copy(alpha = scaledAlpha(0.65f))
                        } else {
                            starColor.copy(alpha = scaledAlpha(alpha))
                        },
                        radius = radius,
                        center = pt
                    )
                }
                for (i in 0 until anchorPts.lastIndex) {
                    drawLine(
                        color = palette.accentPrimary.copy(alpha = scaledAlpha(0.16f)),
                        start = anchorPts[i],
                        end = anchorPts[i + 1],
                        strokeWidth = 1f
                    )
                }
                drawCircle(
                    color = palette.accentPrimary.copy(alpha = scaledAlpha(0.18f)),
                    radius = minDim * 0.36f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = 1.4f)
                )
                drawCircle(
                    color = palette.accentSecondary.copy(alpha = scaledAlpha(0.14f)),
                    radius = minDim * 0.22f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = 1.1f)
                )
            }

            PlaymatPattern.WOOD_GRAIN -> {
                val plankH = (minDim * 0.16f).coerceIn(13.dp.toPx(), 26.dp.toPx())
                val plankCount = ((h / plankH).toInt() + 1).coerceIn(3, 22)
                val actualPlankH = h / plankCount
                val seamColor = Color.Black.copy(alpha = scaledAlpha(0.32f))
                val bevelHighlight = palette.patternTint.copy(alpha = scaledAlpha(0.15f))
                val grainLight = palette.patternTint.copy(alpha = scaledAlpha(0.15f))
                val grainDark = Color.Black.copy(alpha = scaledAlpha(0.18f))
                val finePore = Color.Black.copy(alpha = scaledAlpha(0.22f))
                val fibersPerPlank = if (actualPlankH < 18.dp.toPx()) 4 else 6
                val xSteps = if (w < 140f) 10 else 18

                for (i in 0 until plankCount) {
                    val y0 = actualPlankH * i
                    if (i > 0) {
                        drawLine(seamColor, Offset(0f, y0), Offset(w, y0), strokeWidth = 1.6f)
                        drawLine(bevelHighlight, Offset(0f, y0 + 1.4f), Offset(w, y0 + 1.4f), strokeWidth = 0.85f)
                    }
                    // Rich undulating organic grain fibers within each plank
                    val phase = i * 1.37f
                    val knotX = w * (((i * 41 + 23) % 76) / 100f + 0.12f)
                    val knotY = y0 + actualPlankH * (0.35f + (i % 3) * 0.14f)
                    for (f in 0 until fibersPerPlank) {
                        val frac = (f + 0.6f) / (fibersPerPlank + 0.3f)
                        val baseY = y0 + actualPlankH * frac
                        val amp = actualPlankH * (0.045f + (f % 2) * 0.025f)
                        val path = Path()
                        for (s in 0..xSteps) {
                            val t = s / xSteps.toFloat()
                            val x = w * t
                            val dxKnot = (x - knotX) / (w * 0.11f).coerceAtLeast(12f)
                            val knotDeflect = if (kotlin.math.abs(dxKnot) < 1.8f) {
                                val bell = (1f - (dxKnot * dxKnot) / 3.24f).coerceAtLeast(0f)
                                val dir = if (baseY >= knotY) 1f else -1f
                                dir * bell * actualPlankH * 0.14f
                            } else {
                                0f
                            }
                            val wave = sin(t * Math.PI * (2.2 + (i % 3) * 0.5) + phase + f * 0.85).toFloat() * amp
                            val y = (baseY + wave + knotDeflect).coerceIn(y0 + 1.5f, y0 + actualPlankH - 1.5f)
                            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = if ((f + i) % 2 == 0) grainLight else grainDark,
                            style = Stroke(width = if (f % 3 == 0) 1.15f else 0.8f)
                        )
                    }
                    // Subtle wood knot & micro wood-pore flecks
                    if (i % 2 == 0 && actualPlankH >= 15.dp.toPx()) {
                        val krx = (actualPlankH * 0.42f).coerceIn(5f, 16f)
                        val kry = (actualPlankH * 0.15f).coerceIn(2.2f, 6f)
                        drawOval(
                            color = grainDark,
                            topLeft = Offset(knotX - krx, knotY - kry),
                            size = Size(krx * 2f, kry * 2f),
                            style = Stroke(width = 1.0f)
                        )
                        drawOval(
                            color = grainLight,
                            topLeft = Offset(knotX - krx * 0.55f, knotY - kry * 0.55f),
                            size = Size(krx * 1.1f, kry * 1.1f),
                            style = Stroke(width = 0.8f)
                        )
                    }
                    for (p in 0 until 6) {
                        val px = w * (((i * 29 + p * 53 + 11) % 94) / 100f + 0.03f)
                        val py = y0 + actualPlankH * (((i * 17 + p * 37) % 80) / 100f + 0.10f)
                        val plen = (4.dp.toPx() + (p % 3) * 3.dp.toPx())
                        drawLine(finePore, Offset(px, py), Offset((px + plen).coerceAtMost(w), py), strokeWidth = 0.75f)
                    }
                }
            }

            PlaymatPattern.EMBER_GLOW -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.patternTint.copy(alpha = scaledAlpha(0.28f)),
                            palette.accentSecondary.copy(alpha = scaledAlpha(0.10f)),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.55f),
                        radius = maxOf(w, h) * 0.68f
                    )
                )
                for (i in 0 until 46) {
                    val fx = ((i * 59 + 13) % 89) / 89f
                    val fy = ((i * 37 + 23) % 83) / 83f
                    val isHot = i % 3 == 0
                    val pt = Offset(w * fx, h * fy)
                    if (isHot) {
                        drawCircle(
                            color = palette.patternTint.copy(alpha = scaledAlpha(0.22f)),
                            radius = 4.6f,
                            center = pt
                        )
                    }
                    drawCircle(
                        color = if (isHot) {
                            Color(0xFFFDE68A).copy(alpha = scaledAlpha(0.72f))
                        } else {
                            palette.patternTint.copy(alpha = scaledAlpha(0.34f))
                        },
                        radius = if (isHot) 1.9f else 1.2f,
                        center = pt
                    )
                }
            }

            PlaymatPattern.HEX_MESH -> {
                val r = (minDim * 0.085f).coerceIn(7.dp.toPx(), 13.dp.toPx())
                val dx = r * 1.5f
                val dy = r * 1.732f
                val hexColor = palette.patternTint.copy(alpha = scaledAlpha(0.18f))
                val nodeColor = palette.accentSecondary.copy(alpha = scaledAlpha(0.24f))
                var col = 0
                var cx = 0f
                while (cx < w + r && col < 120) {
                    var cy = if (col % 2 == 0) 0f else dy * 0.5f
                    var row = 0
                    while (cy < h + r && row < 80) {
                        val hex = Path()
                        for (k in 0 until 6) {
                            val angle = Math.toRadians(60.0 * k)
                            val px = cx + (cos(angle) * r).toFloat()
                            val py = cy + (sin(angle) * r).toFloat()
                            if (k == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
                        }
                        hex.close()
                        drawPath(hex, color = hexColor, style = Stroke(width = 0.95f))
                        if ((col + row) % 4 == 0) {
                            drawCircle(nodeColor, radius = 1.35f, center = Offset(cx, cy))
                        }
                        cy += dy
                        row++
                    }
                    cx += dx
                    col++
                }
            }

            PlaymatPattern.RUNIC_CIRCLE -> {
                val cx = w * 0.5f
                val cy = h * 0.5f
                val outerR = minDim * 0.44f
                val midR = minDim * 0.31f
                val innerR = minDim * 0.17f
                val primaryStroke = palette.accentPrimary.copy(alpha = scaledAlpha(0.28f))
                val secondaryStroke = palette.accentSecondary.copy(alpha = scaledAlpha(0.20f))

                drawCircle(primaryStroke, radius = outerR, center = Offset(cx, cy), style = Stroke(1.8f))
                drawCircle(secondaryStroke, radius = midR, center = Offset(cx, cy), style = Stroke(1.3f))
                drawCircle(primaryStroke, radius = innerR, center = Offset(cx, cy), style = Stroke(1.2f))

                // Inscribed 8-point star (two rotated squares)
                for (rotOffset in listOf(0.0, 45.0)) {
                    val poly = Path()
                    for (i in 0 until 4) {
                        val a = Math.toRadians(i * 90.0 + rotOffset)
                        val px = cx + (cos(a) * outerR).toFloat()
                        val py = cy + (sin(a) * outerR).toFloat()
                        if (i == 0) poly.moveTo(px, py) else poly.lineTo(px, py)
                    }
                    poly.close()
                    drawPath(poly, color = secondaryStroke, style = Stroke(1.1f))
                }
                // 16 compass rune ticks around outer circle
                for (i in 0 until 16) {
                    val a = Math.toRadians(i * 22.5)
                    val rStart = if (i % 2 == 0) midR else outerR * 0.86f
                    drawLine(
                        color = primaryStroke,
                        start = Offset(cx + (cos(a) * rStart).toFloat(), cy + (sin(a) * rStart).toFloat()),
                        end = Offset(cx + (cos(a) * outerR).toFloat(), cy + (sin(a) * outerR).toFloat()),
                        strokeWidth = if (i % 4 == 0) 1.8f else 1f
                    )
                }
            }

            PlaymatPattern.MARBLE_VEINS -> {
                val veinPrimary = palette.patternTint.copy(alpha = scaledAlpha(0.22f))
                val veinSecondary = palette.accentPrimary.copy(alpha = scaledAlpha(0.15f))
                val veinFine = palette.patternTint.copy(alpha = scaledAlpha(0.11f))
                val veinShadow = Color.Black.copy(alpha = scaledAlpha(0.18f))
                val veinCount = if (h < 120f) 7 else 12
                for (v in 0 until veinCount) {
                    val startY = h * ((v * 0.13f + 0.04f) % 1f)
                    val path = Path().apply {
                        moveTo(0f, startY)
                        val segW = w / 8f
                        for (s in 1..8) {
                            val x = segW * s
                            val wave = sin((s * 1.15 + v * 1.9)).toFloat() * (h * 0.09f)
                            val y = (startY + wave + (s * h * 0.022f * if (v % 2 == 0) 1f else -1f))
                                .coerceIn(0f, h)
                            lineTo(x, y)
                        }
                    }
                    if (v % 2 == 0) {
                        drawPath(path, color = veinShadow, style = Stroke(width = 2.4f))
                    }
                    drawPath(
                        path,
                        color = when {
                            v % 3 == 0 -> veinPrimary
                            v % 2 == 0 -> veinSecondary
                            else -> veinFine
                        },
                        style = Stroke(width = if (v % 3 == 0) 1.4f else 0.85f)
                    )
                }
            }

            PlaymatPattern.TOPOGRAPHIC -> {
                val bandCount = if (h < 120f) 9 else 18
                val contourPrimary = palette.patternTint.copy(alpha = scaledAlpha(0.18f))
                val contourSecondary = palette.accentSecondary.copy(alpha = scaledAlpha(0.12f))
                for (b in 0 until bandCount) {
                    val baseY = (h / (bandCount + 1)) * (b + 1)
                    val path = Path()
                    val steps = 24
                    for (s in 0..steps) {
                        val t = s / steps.toFloat()
                        val x = w * t
                        val wave = sin(t * Math.PI * 4.0 + b * 0.65).toFloat() * (minDim * 0.032f) +
                            cos(t * Math.PI * 7.0 - b * 0.35).toFloat() * (minDim * 0.015f)
                        val y = baseY + wave
                        if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path,
                        color = if (b % 2 == 0) contourPrimary else contourSecondary,
                        style = Stroke(width = if (b % 4 == 0) 1.35f else 0.85f)
                    )
                }
            }

            PlaymatPattern.CHEVRON_WEAVE -> {
                val stepX = (minDim * 0.10f).coerceIn(8.dp.toPx(), 14.dp.toPx())
                val stepY = stepX * 0.58f
                val lightChev = palette.patternTint.copy(alpha = scaledAlpha(0.17f))
                val darkChev = Color.Black.copy(alpha = scaledAlpha(0.21f))
                var row = 0
                var y = -stepY
                while (y < h + stepY && row < 120) {
                    val path = Path()
                    var x = 0f
                    var up = true
                    path.moveTo(0f, y)
                    while (x <= w + stepX) {
                        x += stepX * 0.5f
                        path.lineTo(x, if (up) y - stepY * 0.44f else y + stepY * 0.44f)
                        up = !up
                    }
                    drawPath(
                        path,
                        color = if (row % 2 == 0) lightChev else darkChev,
                        style = Stroke(width = 1.1f)
                    )
                    y += stepY
                    row++
                }
            }

            PlaymatPattern.PHYREXIAN_CIRCUIT -> {
                val traceColor = palette.patternTint.copy(alpha = scaledAlpha(0.18f))
                val nodeColor = palette.accentPrimary.copy(alpha = scaledAlpha(0.30f))
                val rows = if (h < 120f) 6 else 13
                val rowH = h / (rows + 1)
                for (r in 1..rows) {
                    val y = rowH * r
                    val jogX = w * (((r * 29 + 17) % 68) / 100f + 0.14f)
                    val jogEndX = (jogX + minDim * 0.08f).coerceAtMost(w * 0.94f)
                    val nextY = (y + if (r % 2 == 0) rowH * 0.48f else -rowH * 0.48f).coerceIn(4f, h - 4f)
                    val trace = Path().apply {
                        moveTo(0f, y)
                        lineTo(jogX, y)
                        lineTo(jogEndX, nextY)
                        lineTo(w, nextY)
                    }
                    drawPath(trace, color = traceColor, style = Stroke(width = 1.05f))
                    drawCircle(nodeColor, radius = 2.0f, center = Offset(jogX, y))
                    drawCircle(nodeColor, radius = 2.0f, center = Offset(jogEndX, nextY))
                    drawCircle(Color.Black.copy(alpha = scaledAlpha(0.45f)), radius = 0.85f, center = Offset(jogX, y))
                }
            }
        }
    }
}

// ============================================================================
// Reusable Collapsible Theme Accordion Subsection
// ============================================================================

@Composable
internal fun CollapsibleThemeSubsection(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    leadingPreview: (@Composable () -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) {
                accentColor.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (leadingPreview != null) {
                        leadingPreview()
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (trailingAction != null) {
                        trailingAction()
                    }
                    Text(
                        text = if (expanded) "▾" else "▸",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    content()
                }
            }
        }
    }
}

// ============================================================================
// Reusable Theme & Playmat Swatch Selector UI (Settings + In-Match Modal)
// ============================================================================

@Composable
fun ThemeAppearanceSelectorSection(
    selectedMenuTheme: AppThemeId,
    selectedTabletopTheme: TabletopThemeId,
    customPlaymatPath: String?,
    playmatDimAlpha: Float,
    playmatStatusMessage: String?,
    onSelectMenuTheme: (AppThemeId) -> Unit,
    onSelectTabletopTheme: (TabletopThemeId) -> Unit,
    onPickCustomPlaymatPhoto: () -> Unit,
    onClearCustomPlaymatPhoto: () -> Unit,
    onPlaymatDimAlphaChange: (Float) -> Unit,
    commanderBackdropUri: String? = null,
    customThemeColors: CustomThemePaletteConfig = CustomThemePaletteConfig(),
    onUpdateCustomThemeColors: (CustomThemeEditorTarget, CustomThemePaletteConfig) -> Unit = { _, _ -> },
    selectedCardSleeve: CardSleeveId = CardSleeveId.CLASSIC_ARCANE,
    onSelectCardSleeve: (CardSleeveId) -> Unit = {},
    playmatPatternOverride: PlaymatPattern? = PlaymatPattern.fromNullableStoredName(customThemeColors.playmatPatternOverride),
    onSelectPlaymatPattern: (PlaymatPattern?) -> Unit = {},
    playmatPatternIntensity: Float = customThemeColors.playmatPatternIntensity,
    onPlaymatPatternIntensityChange: (Float) -> Unit = {},
    savedCustomThemes: List<SavedCustomThemeSlot> = emptyList(),
    onSaveCustomThemeSlot: (String, CustomThemePaletteConfig) -> Unit = { _, _ -> },
    onDeleteCustomThemeSlot: (String) -> Unit = {},
    activeDeckThemeNotice: String? = null,
    compact: Boolean = false
) {
    var colorPickerTarget by remember { mutableStateOf<CustomThemeEditorTarget?>(null) }
    var showClearPlaymatConfirm by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExtractingArtPalette by remember { mutableStateOf(false) }
    var artExtractStatus by remember { mutableStateOf<String?>(null) }

    // Collapsible states — start tidy & collapsed so the user expands only what they want to tweak
    var menuThemeExpanded by remember { mutableStateOf(false) }
    var playmatThemeExpanded by remember { mutableStateOf(false) }
    var backdropOptionsExpanded by remember { mutableStateOf(false) }
    var patternExpanded by remember { mutableStateOf(false) }
    var sleevesExpanded by remember { mutableStateOf(false) }
    var selectedSleeveFilter by remember { mutableStateOf<SleeveCategory?>(null) }

    val colorScheme = MaterialTheme.colorScheme
    val previewBasePalette = remember(selectedTabletopTheme, selectedMenuTheme, customThemeColors, colorScheme) {
        resolveTabletopPalette(
            tabletopThemeId = selectedTabletopTheme,
            menuThemeId = selectedMenuTheme,
            menuColorScheme = colorScheme,
            customColors = customThemeColors.copy(playmatPatternOverride = null)
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)) {
        if (!activeDeckThemeNotice.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = activeDeckThemeNotice,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // 1. Menu & App Theme (Collapsible)
        CollapsibleThemeSubsection(
            title = "Menu & App Theme",
            summary = selectedMenuTheme.displayName,
            expanded = menuThemeExpanded,
            onToggle = { menuThemeExpanded = !menuThemeExpanded },
            accentColor = MaterialTheme.colorScheme.primary,
            leadingPreview = {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (selectedMenuTheme == AppThemeId.CUSTOM) {
                                Color(customThemeColors.menuBackgroundHex)
                            } else {
                                selectedMenuTheme.swatchBg
                            }
                        )
                        .border(
                            1.5.dp,
                            if (selectedMenuTheme == AppThemeId.CUSTOM) {
                                Color(customThemeColors.menuPrimaryHex)
                            } else {
                                selectedMenuTheme.swatchPrimary
                            },
                            RoundedCornerShape(6.dp)
                        )
                )
            },
            trailingAction = {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { colorPickerTarget = CustomThemeEditorTarget.MENU }
                ) {
                    Text(
                        text = "Color Picker",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(AppThemeId.entries, key = { it.name }) { preset ->
                    val isSelected = preset == selectedMenuTheme
                    val topColor = if (preset == AppThemeId.CUSTOM) {
                        blendColors(Color(customThemeColors.menuBackgroundHex), Color.White, 0.12f)
                    } else {
                        preset.swatchSurface
                    }
                    val bottomColor = if (preset == AppThemeId.CUSTOM) {
                        Color(customThemeColors.menuBackgroundHex)
                    } else {
                        preset.swatchBg
                    }
                    val primaryDot = if (preset == AppThemeId.CUSTOM) {
                        Color(customThemeColors.menuPrimaryHex)
                    } else {
                        preset.swatchPrimary
                    }
                    val secondaryDot = if (preset == AppThemeId.CUSTOM) {
                        Color(customThemeColors.menuSecondaryHex)
                    } else {
                        preset.swatchSecondary
                    }
                    ThemeSwatchTile(
                        title = preset.displayName,
                        subtitle = preset.subtitle,
                        topColor = topColor,
                        bottomColor = bottomColor,
                        primaryDot = primaryDot,
                        secondaryDot = secondaryDot,
                        isSelected = isSelected,
                        compact = compact,
                        onClick = {
                            if (preset == AppThemeId.CUSTOM) {
                                colorPickerTarget = CustomThemeEditorTarget.MENU
                            } else {
                                onSelectMenuTheme(preset)
                            }
                        }
                    )
                }
            }
        }

        // 2. In-Match Playmat Theme (Collapsible)
        CollapsibleThemeSubsection(
            title = "In-Match Playmat Theme",
            summary = selectedTabletopTheme.displayName,
            expanded = playmatThemeExpanded,
            onToggle = { playmatThemeExpanded = !playmatThemeExpanded },
            accentColor = MaterialTheme.colorScheme.secondary,
            leadingPreview = {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(previewBasePalette.bgTop, previewBasePalette.bgBottom)
                            )
                        )
                        .border(1.5.dp, previewBasePalette.accentPrimary, RoundedCornerShape(6.dp))
                )
            },
            trailingAction = {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            colorPickerTarget = if (selectedTabletopTheme == TabletopThemeId.COMMANDER_ART) {
                                CustomThemeEditorTarget.COMMANDER_BACKDROP
                            } else {
                                CustomThemeEditorTarget.PLAYMAT
                            }
                        }
                ) {
                    Text(
                        text = "Color Picker",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(TabletopThemeId.entries, key = { it.name }) { preset ->
                    val isSelected = preset == selectedTabletopTheme
                    val topColor = if (preset == TabletopThemeId.CUSTOM_COLOR) {
                        Color(customThemeColors.tabletopBgHex)
                    } else {
                        preset.swatchTop
                    }
                    val bottomColor = if (preset == TabletopThemeId.CUSTOM_COLOR) {
                        blendColors(Color(customThemeColors.tabletopBgHex), Color.Black, 0.35f)
                    } else {
                        preset.swatchBottom
                    }
                    val primaryDot = when {
                        preset == TabletopThemeId.CUSTOM_COLOR ||
                            (preset == TabletopThemeId.COMMANDER_ART && customThemeColors.useCustomColorsOnImagePlaymat) ->
                            Color(customThemeColors.tabletopAccentHex)
                        else -> preset.swatchAccent
                    }
                    val secondaryDot = when {
                        preset == TabletopThemeId.CUSTOM_COLOR ||
                            (preset == TabletopThemeId.COMMANDER_ART && customThemeColors.useCustomColorsOnImagePlaymat) ->
                            Color(customThemeColors.tabletopSecondaryHex)
                        preset.usesImageBackdrop -> Color.White.copy(alpha = 0.85f)
                        else -> preset.swatchTop
                    }
                    ThemeSwatchTile(
                        title = preset.displayName,
                        subtitle = preset.subtitle,
                        topColor = topColor,
                        bottomColor = bottomColor,
                        primaryDot = primaryDot,
                        secondaryDot = secondaryDot,
                        isSelected = isSelected,
                        compact = compact,
                        onClick = {
                            if (preset == TabletopThemeId.CUSTOM_COLOR) {
                                colorPickerTarget = CustomThemeEditorTarget.PLAYMAT
                            } else {
                                onSelectTabletopTheme(preset)
                            }
                        }
                    )
                }
            }
        }

        // 3. Commander Art / Custom Photo Backdrop Controls (Collapsible, shown when image backdrop active)
        if (selectedTabletopTheme == TabletopThemeId.CUSTOM_IMAGE || selectedTabletopTheme == TabletopThemeId.COMMANDER_ART) {
            CollapsibleThemeSubsection(
                title = if (selectedTabletopTheme == TabletopThemeId.CUSTOM_IMAGE) {
                    "Custom Playmat Photo & Dimness"
                } else {
                    "Commander Art HUD & Dimness"
                },
                summary = "Dimness ${(playmatDimAlpha * 100f).roundToInt()}%" +
                    if (selectedTabletopTheme == TabletopThemeId.COMMANDER_ART && customThemeColors.useCustomColorsOnImagePlaymat) {
                        " • Custom HUD"
                    } else {
                        ""
                    },
                expanded = backdropOptionsExpanded,
                onToggle = { backdropOptionsExpanded = !backdropOptionsExpanded },
                accentColor = MaterialTheme.colorScheme.secondary
            ) {
                if (selectedTabletopTheme == TabletopThemeId.CUSTOM_IMAGE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onPickCustomPlaymatPhoto,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Text(
                                text = if (customPlaymatPath.isNullOrBlank()) {
                                    "Choose Playmat Photo..."
                                } else {
                                    "Change Playmat Photo..."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!customPlaymatPath.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { showClearPlaymatConfirm = true },
                                modifier = Modifier.height(36.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    Text(
                        text = if (customPlaymatPath.isNullOrBlank()) {
                            "Pick any image from your phone to use behind the battlefield."
                        } else {
                            "Custom playmat saved locally for offline matches."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                colorPickerTarget = CustomThemeEditorTarget.COMMANDER_BACKDROP
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text(
                                text = if (customThemeColors.useCustomColorsOnImagePlaymat) {
                                    "Edit HUD Colors..."
                                } else {
                                    "Customize HUD Colors..."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!commanderBackdropUri.isNullOrBlank()) {
                            OutlinedButton(
                                enabled = !isExtractingArtPalette,
                                onClick = {
                                    isExtractingArtPalette = true
                                    artExtractStatus = null
                                    scope.launch {
                                        val extracted = extractCommanderArtPalette(
                                            context = context,
                                            imageUri = commanderBackdropUri
                                        )
                                        isExtractingArtPalette = false
                                        if (extracted != null) {
                                            onUpdateCustomThemeColors(
                                                CustomThemeEditorTarget.COMMANDER_BACKDROP,
                                                customThemeColors.copy(
                                                    tabletopAccentHex = extracted.primaryHex,
                                                    tabletopSecondaryHex = extracted.secondaryHex,
                                                    tabletopBgHex = extracted.backgroundHex,
                                                    useCustomColorsOnImagePlaymat = true
                                                )
                                            )
                                            artExtractStatus = "Matched HUD palette to your Commander's artwork!"
                                        } else {
                                            artExtractStatus = "Could not load artwork (check connection or cache)."
                                        }
                                    }
                                },
                                modifier = Modifier.height(36.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = if (isExtractingArtPalette) "Matching..." else "Auto-Match Art",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (customThemeColors.useCustomColorsOnImagePlaymat) {
                            OutlinedButton(
                                onClick = {
                                    artExtractStatus = null
                                    onUpdateCustomThemeColors(
                                        CustomThemeEditorTarget.COMMANDER_BACKDROP,
                                        customThemeColors.copy(useCustomColorsOnImagePlaymat = false)
                                    )
                                },
                                modifier = Modifier.height(36.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Text(
                        text = artExtractStatus
                            ?: "Uses your active Commander's artwork behind the battlefield with 1-tap auto-matched or custom HUD colors.",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (artExtractStatus != null) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Backdrop Dimness (Card Readability)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${(playmatDimAlpha * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = playmatDimAlpha.coerceIn(0.25f, 0.88f),
                        onValueChange = onPlaymatDimAlphaChange,
                        valueRange = 0.25f..0.88f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (!playmatStatusMessage.isNullOrBlank()) {
                    Text(
                        text = playmatStatusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // 4. Playmat Surface Texture (Collapsible, with live miniature texture previews + Intensity slider!)
        val activeEffectivePattern = playmatPatternOverride ?: previewBasePalette.pattern
        val clampedIntensity = playmatPatternIntensity.coerceIn(0.25f, 2.0f)
        CollapsibleThemeSubsection(
            title = "Playmat Surface Texture",
            summary = (if (playmatPatternOverride == null) {
                "Auto (${activeEffectivePattern.displayName})"
            } else {
                playmatPatternOverride.displayName
            }) + if (activeEffectivePattern != PlaymatPattern.NONE) {
                " • ${(clampedIntensity * 100f).roundToInt()}%"
            } else {
                ""
            },
            expanded = patternExpanded,
            onToggle = { patternExpanded = !patternExpanded },
            accentColor = MaterialTheme.colorScheme.primary,
            leadingPreview = {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(previewBasePalette.playmatSurface)
                        .border(1.dp, previewBasePalette.accentPrimary.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                ) {
                    PlaymatPatternCanvas(
                        palette = previewBasePalette.copy(
                            pattern = activeEffectivePattern,
                            patternIntensity = clampedIntensity
                        ),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        ) {
            Text(
                text = "Draws a procedural texture overlay across both battlefield playmats in matches.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                val patternOptions: List<PlaymatPattern?> = listOf(null) + PlaymatPattern.entries
                items(patternOptions, key = { it?.name ?: "AUTO" }) { pattern ->
                    val isSelected = playmatPatternOverride == pattern
                    val previewPattern = pattern ?: previewBasePalette.pattern
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.6.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .width(if (compact) 86.dp else 94.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectPlaymatPattern(pattern) }
                    ) {
                        Column(
                            modifier = Modifier.padding(5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(previewBasePalette.bgTop, previewBasePalette.bgBottom)
                                        )
                                    )
                                    .border(
                                        0.75.dp,
                                        previewBasePalette.accentPrimary.copy(alpha = 0.4f),
                                        RoundedCornerShape(6.dp)
                                    )
                            ) {
                                PlaymatPatternCanvas(
                                    palette = previewBasePalette.copy(
                                        pattern = previewPattern,
                                        patternIntensity = clampedIntensity
                                    ),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Text(
                                text = pattern?.displayName ?: "Auto",
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (activeEffectivePattern != PlaymatPattern.NONE) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Texture Visibility / Intensity",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${(clampedIntensity * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = clampedIntensity,
                        onValueChange = onPlaymatPatternIntensityChange,
                        valueRange = 0.25f..2.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 5. Card Sleeves & Backs (Collapsible, with Category Filter Pills + Live Card Back Miniatures)
        CollapsibleThemeSubsection(
            title = "Card Sleeves & Backs",
            summary = selectedCardSleeve.displayName,
            expanded = sleevesExpanded,
            onToggle = { sleevesExpanded = !sleevesExpanded },
            accentColor = MaterialTheme.colorScheme.primary,
            leadingPreview = {
                ArenaCardBackView(
                    sleeveId = selectedCardSleeve,
                    cornerRadius = 3.dp,
                    modifier = Modifier
                        .width(18.dp)
                        .aspectRatio(0.714f)
                )
            }
        ) {
            // Category filter pills: All | Classic & Art | Guilds (10) | Solid Textured
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val filterOptions: List<Pair<SleeveCategory?, String>> = listOf(
                    null to "All (${CardSleeveId.entries.size})",
                    SleeveCategory.CLASSIC_AND_ART to "Classic & Art",
                    SleeveCategory.GUILD_CRESTS to "Guilds (10)",
                    SleeveCategory.SOLID_TEXTURED to "Solid Textured"
                )
                items(filterOptions, key = { it.second }) { (cat, label) ->
                    val active = selectedSleeveFilter == cat
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            1.dp,
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedSleeveFilter = cat }
                    ) {
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (active) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            val visibleSleeves = remember(selectedSleeveFilter) {
                if (selectedSleeveFilter == null) {
                    CardSleeveId.entries
                } else {
                    CardSleeveId.entries.filter { it.category == selectedSleeveFilter }
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(visibleSleeves, key = { it.name }) { sleeve ->
                    val isSelected = sleeve == selectedCardSleeve
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.8.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .width(if (compact) 76.dp else 84.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .clickable { onSelectCardSleeve(sleeve) }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(6.dp)
                        ) {
                            ArenaCardBackView(
                                sleeveId = sleeve,
                                cornerRadius = 6.dp,
                                modifier = Modifier
                                    .width(if (compact) 40.dp else 46.dp)
                                    .aspectRatio(0.714f)
                            )
                            Text(
                                text = sleeve.displayName,
                                fontSize = 10.sp,
                                lineHeight = 11.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (colorPickerTarget != null) {
            CustomThemeColorPickerDialog(
                initialTarget = colorPickerTarget!!,
                initialConfig = customThemeColors,
                commanderBackdropUri = commanderBackdropUri,
                playmatDimAlpha = playmatDimAlpha,
                savedCustomThemes = savedCustomThemes,
                onSaveCustomThemeSlot = onSaveCustomThemeSlot,
                onDeleteCustomThemeSlot = onDeleteCustomThemeSlot,
                onApply = { target, updated ->
                    onUpdateCustomThemeColors(target, updated)
                    colorPickerTarget = null
                },
                onDismiss = { colorPickerTarget = null }
            )
        }

        if (showClearPlaymatConfirm) {
            AlertDialog(
                onDismissRequest = { showClearPlaymatConfirm = false },
                title = {
                    Text(
                        text = "Remove Custom Playmat?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "Clear your saved custom playmat photo? You can choose a new photo anytime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showClearPlaymatConfirm = false
                            onClearCustomPlaymatPhoto()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text("Remove Playmat", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearPlaymatConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
private fun ThemeSwatchTile(
    title: String,
    subtitle: String,
    topColor: Color,
    bottomColor: Color,
    primaryDot: Color,
    secondaryDot: Color,
    isSelected: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    val tileWidth = if (compact) 114.dp else 124.dp
    val previewHeight = if (compact) 36.dp else 44.dp
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (isSelected) 1.8.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .width(tileWidth)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(previewHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
                    .border(
                        width = 0.8.dp,
                        color = primaryDot.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(6.dp)
            ) {
                Row(
                    modifier = Modifier.align(Alignment.BottomStart),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(primaryDot)
                    )
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(secondaryDot)
                    )
                }
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(RoundedCornerShape(6.dp))
                            .background(primaryDot)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "✓",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF0B0F17)
                        )
                    }
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
