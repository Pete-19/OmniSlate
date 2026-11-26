package com.phaseshift.app.ui.theme

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// ============================================================================
// Saved Custom Theme Slots
// ============================================================================

@Immutable
@Serializable
data class SavedCustomThemeSlot(
    val id: String,
    val name: String,
    val config: CustomThemePaletteConfig
)

// ============================================================================
// MTG Guild, Shard & Wedge Theme Preset Packs
// ============================================================================

enum class MtgPresetCategory(val label: String) {
    GUILDS("Guilds (10)"),
    SHARDS_WEDGES("Shards & Wedges (10)")
}

@Immutable
data class MtgColorThemePreset(
    val id: String,
    val name: String,
    val manaIdentity: String,
    val category: MtgPresetCategory,
    val primaryHex: Long,
    val secondaryHex: Long,
    val backgroundHex: Long,
    val suggestedPattern: PlaymatPattern
)

val MtgGuildPresets: List<MtgColorThemePreset> = listOf(
    MtgColorThemePreset(
        id = "azorius",
        name = "Azorius",
        manaIdentity = "WU",
        category = MtgPresetCategory.GUILDS,
        primaryHex = 0xFF7DD3FCL,
        secondaryHex = 0xFFF1F5F9L,
        backgroundHex = 0xFF0A1628L,
        suggestedPattern = PlaymatPattern.SUBTLE_GRID
    ),
    MtgColorThemePreset(
        id = "dimir",
        name = "Dimir",
        manaIdentity = "UB",
        category = MtgPresetCategory.GUILDS,
        primaryHex = 0xFF60A5FAL,
        secondaryHex = 0xFFA78BFAL,
        backgroundHex = 0xFF070C18L,
        suggestedPattern = PlaymatPattern.SUBTLE_GRID
    ),
    MtgColorThemePreset(
        id = "rakdos",
        name = "Rakdos",
        manaIdentity = "BR",
        category = MtgPresetCategory.GUILDS,
        primaryHex = 0xFFEF4444L,
        secondaryHex = 0xFFFB923CL,
        backgroundHex = 0xFF17070AL,
        suggestedPattern = PlaymatPattern.EMBER_GLOW
    ),
    MtgColorThemePreset(
        id = "gruul",
        name = "Gruul",
        manaIdentity = "RG",
        category = MtgPresetCategory.GUILDS,
        primaryHex = 0xFFF97316L,
        secondaryHex = 0xFF4ADE80L,
        backgroundHex = 0xFF1A1008L,
        suggestedPattern = PlaymatPattern.WOOD_GRAIN
    ),
    MtgColorThemePreset(
        id = "selesnya",
        name = "Selesnya",
        manaIdentity = "GW",
        category = MtgPresetCategory.GUILDS,
        primaryHex = 0xFF34D399L,
        secondaryHex = 0xFFFDE68AL,
        backgroundHex = 0xFF0B1F16L,
        suggestedPattern = PlaymatPattern.FELT_WEAVE
    ),
    MtgColorThemePreset(
        id = "orzhov",
        name = "Orzhov",
        manaIdentity = "WB",
        category = MtgPresetCategory.GUILDS,
        primaryHex = 0xFFE2E8F0L,
        secondaryHex = 0xFFF5B041L,
        backgroundHex = 0xFF111016L,
        suggestedPattern = PlaymatPattern.SUBTLE_GRID
    ),
    MtgColorThemePreset(
        id = "izzet",
        name = "Izzet",
        manaIdentity = "UR",
        category = MtgPresetCategory.GUILDS,
        primaryHex = 0xFF38BDF8L,
        secondaryHex = 0xFFF87171L,
        backgroundHex = 0xFF100E24L,
        suggestedPattern = PlaymatPattern.NYX_STARS
    ),
    MtgColorThemePreset(
        id = "golgari",
        name = "Golgari",
        manaIdentity = "BG",
        category = MtgPresetCategory.GUILDS,
        primaryHex = 0xFFA3E635L,
        secondaryHex = 0xFF34D399L,
        backgroundHex = 0xFF0B140DL,
        suggestedPattern = PlaymatPattern.FELT_WEAVE
    ),
    MtgColorThemePreset(
        id = "boros",
        name = "Boros",
        manaIdentity = "RW",
        category = MtgPresetCategory.GUILDS,
        primaryHex = 0xFFF87171L,
        secondaryHex = 0xFFFBBF24L,
        backgroundHex = 0xFF1C0D0DL,
        suggestedPattern = PlaymatPattern.EMBER_GLOW
    ),
    MtgColorThemePreset(
        id = "simic",
        name = "Simic",
        manaIdentity = "GU",
        category = MtgPresetCategory.GUILDS,
        primaryHex = 0xFF2DD4BFL,
        secondaryHex = 0xFF38BDF8L,
        backgroundHex = 0xFF071B1EL,
        suggestedPattern = PlaymatPattern.NYX_STARS
    )
)

val MtgShardWedgePresets: List<MtgColorThemePreset> = listOf(
    MtgColorThemePreset(
        id = "bant",
        name = "Bant",
        manaIdentity = "GWU",
        category = MtgPresetCategory.SHARDS_WEDGES,
        primaryHex = 0xFF38BDF8L,
        secondaryHex = 0xFF4ADE80L,
        backgroundHex = 0xFF0A1D24L,
        suggestedPattern = PlaymatPattern.FELT_WEAVE
    ),
    MtgColorThemePreset(
        id = "esper",
        name = "Esper",
        manaIdentity = "WUB",
        category = MtgPresetCategory.SHARDS_WEDGES,
        primaryHex = 0xFF93C5FDL,
        secondaryHex = 0xFFC4B5FDL,
        backgroundHex = 0xFF0C1222L,
        suggestedPattern = PlaymatPattern.SUBTLE_GRID
    ),
    MtgColorThemePreset(
        id = "grixis",
        name = "Grixis",
        manaIdentity = "UBR",
        category = MtgPresetCategory.SHARDS_WEDGES,
        primaryHex = 0xFFFB7185L,
        secondaryHex = 0xFF60A5FAL,
        backgroundHex = 0xFF140916L,
        suggestedPattern = PlaymatPattern.EMBER_GLOW
    ),
    MtgColorThemePreset(
        id = "jund",
        name = "Jund",
        manaIdentity = "BRG",
        category = MtgPresetCategory.SHARDS_WEDGES,
        primaryHex = 0xFFFB923CL,
        secondaryHex = 0xFF84CC16L,
        backgroundHex = 0xFF18100AL,
        suggestedPattern = PlaymatPattern.WOOD_GRAIN
    ),
    MtgColorThemePreset(
        id = "naya",
        name = "Naya",
        manaIdentity = "RGW",
        category = MtgPresetCategory.SHARDS_WEDGES,
        primaryHex = 0xFFFBBF24L,
        secondaryHex = 0xFF4ADE80L,
        backgroundHex = 0xFF1B1509L,
        suggestedPattern = PlaymatPattern.FELT_WEAVE
    ),
    MtgColorThemePreset(
        id = "abzan",
        name = "Abzan",
        manaIdentity = "WBG",
        category = MtgPresetCategory.SHARDS_WEDGES,
        primaryHex = 0xFFD9B26FL,
        secondaryHex = 0xFF4ADE80L,
        backgroundHex = 0xFF131710L,
        suggestedPattern = PlaymatPattern.WOOD_GRAIN
    ),
    MtgColorThemePreset(
        id = "jeskai",
        name = "Jeskai",
        manaIdentity = "URW",
        category = MtgPresetCategory.SHARDS_WEDGES,
        primaryHex = 0xFF38BDF8L,
        secondaryHex = 0xFFFB7185L,
        backgroundHex = 0xFF0E1528L,
        suggestedPattern = PlaymatPattern.SUBTLE_GRID
    ),
    MtgColorThemePreset(
        id = "sultai",
        name = "Sultai",
        manaIdentity = "BGU",
        category = MtgPresetCategory.SHARDS_WEDGES,
        primaryHex = 0xFF2DD4BFL,
        secondaryHex = 0xFFA3E635L,
        backgroundHex = 0xFF071514L,
        suggestedPattern = PlaymatPattern.NYX_STARS
    ),
    MtgColorThemePreset(
        id = "mardu",
        name = "Mardu",
        manaIdentity = "RWB",
        category = MtgPresetCategory.SHARDS_WEDGES,
        primaryHex = 0xFFF87171L,
        secondaryHex = 0xFFFDE68AL,
        backgroundHex = 0xFF1A0A0EL,
        suggestedPattern = PlaymatPattern.EMBER_GLOW
    ),
    MtgColorThemePreset(
        id = "temur",
        name = "Temur",
        manaIdentity = "GUR",
        category = MtgPresetCategory.SHARDS_WEDGES,
        primaryHex = 0xFF34D399L,
        secondaryHex = 0xFFFB923CL,
        backgroundHex = 0xFF0B191BL,
        suggestedPattern = PlaymatPattern.NYX_STARS
    )
)

// ============================================================================
// Auto-Palette Extractor from Commander Artwork (Zero-Dependency, Deterministic)
// ============================================================================

@Immutable
data class ExtractedArtPalette(
    val primaryHex: Long,
    val secondaryHex: Long,
    val backgroundHex: Long
)

/**
 * Extracts a cohesive MTG HUD/theme triad (Primary accent, Secondary accent, Dark HUD background)
 * from raw ARGB pixel data using 24-bucket HSV vibrancy scoring.
 */
fun extractPaletteFromPixels(pixels: IntArray): ExtractedArtPalette {
    if (pixels.isEmpty()) {
        return ExtractedArtPalette(
            primaryHex = 0xFFF5B041L,
            secondaryHex = 0xFF38BDF8L,
            backgroundHex = 0xFF0E1525L
        )
    }

    val bucketCount = 24 // 15 degrees per hue bin
    val vibrantScore = FloatArray(bucketCount)
    val hueSum = FloatArray(bucketCount)
    val satSum = FloatArray(bucketCount)
    val valSum = FloatArray(bucketCount)
    val count = IntArray(bucketCount)

    var bgR = 0.0
    var bgG = 0.0
    var bgB = 0.0
    var bgWeight = 0.0

    val step = max(1, pixels.size / 4096)
    var idx = 0
    while (idx < pixels.size) {
        val px = pixels[idx]
        idx += step
        val alpha = (px ushr 24) and 0xFF
        if (alpha < 128) continue

        val r = ((px ushr 16) and 0xFF) / 255f
        val g = ((px ushr 8) and 0xFF) / 255f
        val b = (px and 0xFF) / 255f

        val maxVal = max(r, max(g, b))
        val minVal = min(r, min(g, b))
        val delta = maxVal - minVal
        val s = if (maxVal <= 0.0001f) 0f else delta / maxVal
        val v = maxVal

        // Accumulate chromatic ambient average for deep HUD background tint
        val ambientW = (0.35 + s * 0.65) * (1.0 - abs(v - 0.35) * 0.6)
        bgR += r * ambientW
        bgG += g * ambientW
        bgB += b * ambientW
        bgWeight += ambientW

        // Skip near-gray or pitch-black pixels for accent vibrancy buckets
        if (s < 0.16f || v < 0.16f) continue

        val h = when {
            delta <= 0.0001f -> 0f
            maxVal == r -> 60f * (((g - b) / delta) % 6f)
            maxVal == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val bin = ((h / 15f).toInt()).coerceIn(0, bucketCount - 1)
        // Favor saturated, mid-to-bright hues that read crisply on dark HUD surfaces
        val brightPref = 1f - abs(v - 0.72f) * 0.7f
        val score = s * s * brightPref.coerceAtLeast(0.2f)
        vibrantScore[bin] += score
        hueSum[bin] += h * score
        satSum[bin] += s * score
        valSum[bin] += v * score
        count[bin] += 1
    }

    var primaryBin = -1
    var bestPrimaryScore = 0f
    for (b in 0 until bucketCount) {
        if (vibrantScore[b] > bestPrimaryScore) {
            bestPrimaryScore = vibrantScore[b]
            primaryBin = b
        }
    }

    val primaryColor = if (primaryBin >= 0 && bestPrimaryScore > 0f) {
        val avgH = (hueSum[primaryBin] / bestPrimaryScore).coerceIn(0f, 360f)
        val avgS = (satSum[primaryBin] / bestPrimaryScore).coerceIn(0.42f, 0.88f)
        val avgV = (valSum[primaryBin] / bestPrimaryScore).coerceIn(0.76f, 0.96f)
        hsvToColor(avgH, avgS, avgV)
    } else {
        Color(0xFFF5B041)
    }

    // Pick a distinct secondary bin at least 3 bins (~45°) away from primary
    var secondaryBin = -1
    var bestSecondaryScore = 0f
    if (primaryBin >= 0) {
        for (b in 0 until bucketCount) {
            val circularDist = min(abs(b - primaryBin), bucketCount - abs(b - primaryBin))
            if (circularDist >= 3 && vibrantScore[b] > bestSecondaryScore) {
                bestSecondaryScore = vibrantScore[b]
                secondaryBin = b
            }
        }
    }

    val secondaryColor = if (secondaryBin >= 0 && bestSecondaryScore > 0f) {
        val avgH = (hueSum[secondaryBin] / bestSecondaryScore).coerceIn(0f, 360f)
        val avgS = (satSum[secondaryBin] / bestSecondaryScore).coerceIn(0.38f, 0.86f)
        val avgV = (valSum[secondaryBin] / bestSecondaryScore).coerceIn(0.74f, 0.95f)
        hsvToColor(avgH, avgS, avgV)
    } else {
        // Harmonious triadic fallback for monochrome artwork
        val pHsv = colorToHsv(primaryColor)
        hsvToColor((pHsv[0] + 150f) % 360f, (pHsv[1] * 0.85f).coerceIn(0.38f, 0.82f), 0.86f)
    }

    // Deepen the ambient color into a sleek dark HUD/playmat base
    val bgColor = if (bgWeight > 0.001) {
        val avgColor = Color(
            red = (bgR / bgWeight).toFloat().coerceIn(0f, 1f),
            green = (bgG / bgWeight).toFloat().coerceIn(0f, 1f),
            blue = (bgB / bgWeight).toFloat().coerceIn(0f, 1f)
        )
        val bgHsv = colorToHsv(avgColor)
        hsvToColor(
            hue = bgHsv[0],
            saturation = bgHsv[1].coerceIn(0.22f, 0.62f),
            value = 0.14f
        )
    } else {
        Color(0xFF0E1525)
    }

    return ExtractedArtPalette(
        primaryHex = primaryColor.toArgb().toLong() and 0xFFFFFFFFL,
        secondaryHex = secondaryColor.toArgb().toLong() and 0xFFFFFFFFL,
        backgroundHex = bgColor.toArgb().toLong() and 0xFFFFFFFFL
    )
}

/**
 * Loads the commander artwork via Coil3 (preferring Scryfall `/art_crop/` for pure illustration colors)
 * and extracts a matching theme triad off the main thread.
 */
suspend fun extractCommanderArtPalette(
    context: Context,
    imageUri: String
): ExtractedArtPalette? = withContext(Dispatchers.IO) {
    val loader = SingletonImageLoader.get(context)
    val candidates = listOfNotNull(deriveScryfallArtCropUri(imageUri), imageUri).distinct()
    for (url in candidates) {
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(96, 96)
            .allowHardware(false)
            .build()
        val result = runCatching { loader.execute(request) }.getOrNull()
        val bitmap: Bitmap? = (result as? SuccessResult)?.image?.toBitmap()
        if (bitmap != null && bitmap.width > 0 && bitmap.height > 0) {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            return@withContext withContext(Dispatchers.Default) {
                extractPaletteFromPixels(pixels)
            }
        }
    }
    null
}

// ============================================================================
// Card Sleeve / Card Back Themes
// ============================================================================

enum class SleeveCategory(val label: String) {
    CLASSIC_AND_ART("Classic & Art"),
    GUILD_CRESTS("Guilds (10)"),
    SOLID_TEXTURED("Solid & Textured")
}

enum class SleeveEmblemStyle {
    CLASSIC_MTG_BACK,
    ARCANE_DIAMOND,
    GILDED_CREST,
    DRAGON_SCALES,
    SYLVAN_RING,
    NYX_CONSTELLATION,
    SERAPH_HALO,
    PHYREXIAN_MARK,
    PRISMATIC_SHARD,
    // 10 Ravnica Guild-Inspired Geometric Sigils
    GUILD_AZORIUS,
    GUILD_DIMIR,
    GUILD_RAKDOS,
    GUILD_GRUUL,
    GUILD_SELESNYA,
    GUILD_ORZHOV,
    GUILD_IZZET,
    GUILD_GOLGARI,
    GUILD_BOROS,
    GUILD_SIMIC,
    // Solid Color Textured Sleeves
    SOLID_PEBBLED_MATTE,
    SOLID_BRUSHED_METAL,
    SOLID_CARBON_WEAVE,
    SOLID_WOVEN_LINEN,
    SOLID_SATIN_SHEEN
}

enum class CardSleeveId(
    val displayName: String,
    val subtitle: String,
    val baseTop: Color,
    val baseBottom: Color,
    val borderTint: Color,
    val emblemTint: Color,
    val emblemStyle: SleeveEmblemStyle,
    val category: SleeveCategory = SleeveCategory.CLASSIC_AND_ART,
    val isLightSurface: Boolean = false,
    val followsPlaymatPalette: Boolean = false
) {
    CLASSIC_MTG_BACK(
        displayName = "Classic Card Back",
        subtitle = "Traditional 5-color pentagon back",
        baseTop = Color(0xFF4B2B17),
        baseBottom = Color(0xFF28150A),
        borderTint = Color(0xFFD6A85E),
        emblemTint = Color(0xFF8B6342),
        emblemStyle = SleeveEmblemStyle.CLASSIC_MTG_BACK,
        category = SleeveCategory.CLASSIC_AND_ART
    ),
    CLASSIC_ARCANE(
        displayName = "Arcane Indigo",
        subtitle = "Classic deep blue & gold",
        baseTop = Color(0xFF172544),
        baseBottom = Color(0xFF0A1021),
        borderTint = Color(0xFFF5B041),
        emblemTint = Color(0xFF38BDF8),
        emblemStyle = SleeveEmblemStyle.ARCANE_DIAMOND,
        category = SleeveCategory.CLASSIC_AND_ART
    ),
    OBSIDIAN_GOLD(
        displayName = "Obsidian Crest",
        subtitle = "Pitch black & gilded filigree",
        baseTop = Color(0xFF181A20),
        baseBottom = Color(0xFF07080B),
        borderTint = Color(0xFFEAB308),
        emblemTint = Color(0xFFFDE68A),
        emblemStyle = SleeveEmblemStyle.GILDED_CREST,
        category = SleeveCategory.CLASSIC_AND_ART
    ),
    CRIMSON_DRAGON(
        displayName = "Crimson Scale",
        subtitle = "Dragon ruby & molten trim",
        baseTop = Color(0xFF451018),
        baseBottom = Color(0xFF1A060A),
        borderTint = Color(0xFFFB923C),
        emblemTint = Color(0xFFF87171),
        emblemStyle = SleeveEmblemStyle.DRAGON_SCALES,
        category = SleeveCategory.CLASSIC_AND_ART
    ),
    EMERALD_SYLVAN(
        displayName = "Sylvan Velvet",
        subtitle = "Forest green & elven gold",
        baseTop = Color(0xFF0F3828),
        baseBottom = Color(0xFF061912),
        borderTint = Color(0xFF34D399),
        emblemTint = Color(0xFFFDE68A),
        emblemStyle = SleeveEmblemStyle.SYLVAN_RING,
        category = SleeveCategory.CLASSIC_AND_ART
    ),
    AMETHYST_NYX(
        displayName = "Nyx Nebula",
        subtitle = "Cosmic violet & starlight",
        baseTop = Color(0xFF28154A),
        baseBottom = Color(0xFF0E071E),
        borderTint = Color(0xFFC084FC),
        emblemTint = Color(0xFFFBBF24),
        emblemStyle = SleeveEmblemStyle.NYX_CONSTELLATION,
        category = SleeveCategory.CLASSIC_AND_ART
    ),
    IVORY_SERAPH(
        displayName = "Seraph Ivory",
        subtitle = "Alabaster pearl & gold halo",
        baseTop = Color(0xFFF1EAE0),
        baseBottom = Color(0xFFD6CBB8),
        borderTint = Color(0xFFB45309),
        emblemTint = Color(0xFFD97706),
        emblemStyle = SleeveEmblemStyle.SERAPH_HALO,
        category = SleeveCategory.CLASSIC_AND_ART,
        isLightSurface = true
    ),
    PHYREXIAN_OIL(
        displayName = "Phyrexian Oil",
        subtitle = "Glistening oil & toxic jade",
        baseTop = Color(0xFF0B1712),
        baseBottom = Color(0xFF030705),
        borderTint = Color(0xFF34D399),
        emblemTint = Color(0xFFA3E635),
        emblemStyle = SleeveEmblemStyle.PHYREXIAN_MARK,
        category = SleeveCategory.CLASSIC_AND_ART
    ),
    PRISMATIC_FOIL(
        displayName = "Prismatic Foil",
        subtitle = "Holographic WUBRG sheen",
        baseTop = Color(0xFF231942),
        baseBottom = Color(0xFF0E2936),
        borderTint = Color(0xFFF472B6),
        emblemTint = Color(0xFF38BDF8),
        emblemStyle = SleeveEmblemStyle.PRISMATIC_SHARD,
        category = SleeveCategory.CLASSIC_AND_ART
    ),
    MATCH_PLAYMAT(
        displayName = "Match Playmat",
        subtitle = "Syncs with match palette",
        baseTop = Color(0xFF1A2438),
        baseBottom = Color(0xFF0D131F),
        borderTint = Color(0xFFF5B041),
        emblemTint = Color(0xFF38BDF8),
        emblemStyle = SleeveEmblemStyle.GILDED_CREST,
        category = SleeveCategory.CLASSIC_AND_ART,
        followsPlaymatPalette = true
    ),
    // 10 Ravnica Guild-Themed Sleeves
    GUILD_AZORIUS(
        displayName = "Azorius Senate",
        subtitle = "WU • Frost ivory & law triad",
        baseTop = Color(0xFF1E3A5F),
        baseBottom = Color(0xFF0C1A2E),
        borderTint = Color(0xFFE2E8F0),
        emblemTint = Color(0xFF7DD3FC),
        emblemStyle = SleeveEmblemStyle.GUILD_AZORIUS,
        category = SleeveCategory.GUILD_CRESTS
    ),
    GUILD_DIMIR(
        displayName = "House Dimir",
        subtitle = "UB • Abyss shadow & covert eye",
        baseTop = Color(0xFF0F1B33),
        baseBottom = Color(0xFF050812),
        borderTint = Color(0xFF38BDF8),
        emblemTint = Color(0xFF818CF8),
        emblemStyle = SleeveEmblemStyle.GUILD_DIMIR,
        category = SleeveCategory.GUILD_CRESTS
    ),
    GUILD_RAKDOS(
        displayName = "Cult of Rakdos",
        subtitle = "BR • Blood obsidian & ember crown",
        baseTop = Color(0xFF3F0C12),
        baseBottom = Color(0xFF110406),
        borderTint = Color(0xFFF87171),
        emblemTint = Color(0xFFFB923C),
        emblemStyle = SleeveEmblemStyle.GUILD_RAKDOS,
        category = SleeveCategory.GUILD_CRESTS
    ),
    GUILD_GRUUL(
        displayName = "Gruul Clans",
        subtitle = "RG • Wild rust & primal torch",
        baseTop = Color(0xFF451D10),
        baseBottom = Color(0xFF172613),
        borderTint = Color(0xFFFB923C),
        emblemTint = Color(0xFF4ADE80),
        emblemStyle = SleeveEmblemStyle.GUILD_GRUUL,
        category = SleeveCategory.GUILD_CRESTS
    ),
    GUILD_SELESNYA(
        displayName = "Selesnya Conclave",
        subtitle = "GW • Canopy emerald & sunburst",
        baseTop = Color(0xFF14452F),
        baseBottom = Color(0xFF0A2418),
        borderTint = Color(0xFFFDE68A),
        emblemTint = Color(0xFF4ADE80),
        emblemStyle = SleeveEmblemStyle.GUILD_SELESNYA,
        category = SleeveCategory.GUILD_CRESTS
    ),
    GUILD_ORZHOV(
        displayName = "Orzhov Syndicate",
        subtitle = "WB • Gilded onyx & sun-wheel",
        baseTop = Color(0xFF26232D),
        baseBottom = Color(0xFF0D0B10),
        borderTint = Color(0xFFEAB308),
        emblemTint = Color(0xFFF8FAFC),
        emblemStyle = SleeveEmblemStyle.GUILD_ORZHOV,
        category = SleeveCategory.GUILD_CRESTS
    ),
    GUILD_IZZET(
        displayName = "Izzet League",
        subtitle = "UR • Storm cobalt & arc coil",
        baseTop = Color(0xFF172B5E),
        baseBottom = Color(0xFF3E1220),
        borderTint = Color(0xFF38BDF8),
        emblemTint = Color(0xFFFB7185),
        emblemStyle = SleeveEmblemStyle.GUILD_IZZET,
        category = SleeveCategory.GUILD_CRESTS
    ),
    GUILD_GOLGARI(
        displayName = "Golgari Swarm",
        subtitle = "BG • Undercity moss & rot lotus",
        baseTop = Color(0xFF172B1C),
        baseBottom = Color(0xFF09110B),
        borderTint = Color(0xFFA3E635),
        emblemTint = Color(0xFF34D399),
        emblemStyle = SleeveEmblemStyle.GUILD_GOLGARI,
        category = SleeveCategory.GUILD_CRESTS
    ),
    GUILD_BOROS(
        displayName = "Boros Legion",
        subtitle = "RW • Crimson steel & radiant blade",
        baseTop = Color(0xFF5C1518),
        baseBottom = Color(0xFF260A0B),
        borderTint = Color(0xFFFDE68A),
        emblemTint = Color(0xFFFCA5A5),
        emblemStyle = SleeveEmblemStyle.GUILD_BOROS,
        category = SleeveCategory.GUILD_CRESTS
    ),
    GUILD_SIMIC(
        displayName = "Simic Combine",
        subtitle = "GU • Deep reef & bio-spiral",
        baseTop = Color(0xFF0E3A47),
        baseBottom = Color(0xFF082422),
        borderTint = Color(0xFF2DD4BF),
        emblemTint = Color(0xFF38BDF8),
        emblemStyle = SleeveEmblemStyle.GUILD_SIMIC,
        category = SleeveCategory.GUILD_CRESTS
    ),
    // Solid Color Textured Sleeves (Pebbled Matte, Brushed Metal, Carbon Fiber, Linen, Satin)
    MATTE_JET(
        displayName = "Matte Jet",
        subtitle = "Pebbled matte obsidian black",
        baseTop = Color(0xFF21242B),
        baseBottom = Color(0xFF121418),
        borderTint = Color(0xFF525866),
        emblemTint = Color(0xFF9CA3AF),
        emblemStyle = SleeveEmblemStyle.SOLID_PEBBLED_MATTE,
        category = SleeveCategory.SOLID_TEXTURED
    ),
    MATTE_RUBY(
        displayName = "Matte Ruby",
        subtitle = "Pebbled matte crimson red",
        baseTop = Color(0xFF991B1B),
        baseBottom = Color(0xFF5C0E11),
        borderTint = Color(0xFFFCA5A5),
        emblemTint = Color(0xFFFECACA),
        emblemStyle = SleeveEmblemStyle.SOLID_PEBBLED_MATTE,
        category = SleeveCategory.SOLID_TEXTURED
    ),
    MATTE_COBALT(
        displayName = "Matte Cobalt",
        subtitle = "Pebbled matte sapphire blue",
        baseTop = Color(0xFF1D4ED8),
        baseBottom = Color(0xFF112A75),
        borderTint = Color(0xFF93C5FD),
        emblemTint = Color(0xFFBFDBFE),
        emblemStyle = SleeveEmblemStyle.SOLID_PEBBLED_MATTE,
        category = SleeveCategory.SOLID_TEXTURED
    ),
    MATTE_EMERALD(
        displayName = "Matte Forest",
        subtitle = "Pebbled matte emerald green",
        baseTop = Color(0xFF15803D),
        baseBottom = Color(0xFF0B4622),
        borderTint = Color(0xFF86EFAC),
        emblemTint = Color(0xFFBBF7D0),
        emblemStyle = SleeveEmblemStyle.SOLID_PEBBLED_MATTE,
        category = SleeveCategory.SOLID_TEXTURED
    ),
    MATTE_IVORY(
        displayName = "Matte Ivory",
        subtitle = "Pebbled matte pearl white",
        baseTop = Color(0xFFF3EFE6),
        baseBottom = Color(0xFFDAD3C5),
        borderTint = Color(0xFF8C8272),
        emblemTint = Color(0xFF6B6254),
        emblemStyle = SleeveEmblemStyle.SOLID_PEBBLED_MATTE,
        category = SleeveCategory.SOLID_TEXTURED,
        isLightSurface = true
    ),
    BRUSHED_SILVER(
        displayName = "Brushed Steel",
        subtitle = "Fine brushed metallic silver",
        baseTop = Color(0xFFCBD5E1),
        baseBottom = Color(0xFF7B8798),
        borderTint = Color(0xFF475569),
        emblemTint = Color(0xFFFFFFFF),
        emblemStyle = SleeveEmblemStyle.SOLID_BRUSHED_METAL,
        category = SleeveCategory.SOLID_TEXTURED,
        isLightSurface = true
    ),
    BRUSHED_GOLD(
        displayName = "Brushed Gold",
        subtitle = "Brushed champagne gold foil",
        baseTop = Color(0xFFE9C46A),
        baseBottom = Color(0xFF9A7020),
        borderTint = Color(0xFF6B4A0E),
        emblemTint = Color(0xFFFFF4CC),
        emblemStyle = SleeveEmblemStyle.SOLID_BRUSHED_METAL,
        category = SleeveCategory.SOLID_TEXTURED,
        isLightSurface = true
    ),
    CARBON_ONYX(
        displayName = "Carbon Onyx",
        subtitle = "Tactical carbon-fiber weave",
        baseTop = Color(0xFF20242C),
        baseBottom = Color(0xFF0E1116),
        borderTint = Color(0xFF64748B),
        emblemTint = Color(0xFF94A3B8),
        emblemStyle = SleeveEmblemStyle.SOLID_CARBON_WEAVE,
        category = SleeveCategory.SOLID_TEXTURED
    ),
    LINEN_AMETHYST(
        displayName = "Linen Violet",
        subtitle = "Cross-woven royal purple linen",
        baseTop = Color(0xFF5B21B6),
        baseBottom = Color(0xFF33116B),
        borderTint = Color(0xFFC4B5FD),
        emblemTint = Color(0xFFDDD6FE),
        emblemStyle = SleeveEmblemStyle.SOLID_WOVEN_LINEN,
        category = SleeveCategory.SOLID_TEXTURED
    ),
    SATIN_TEAL(
        displayName = "Satin Teal",
        subtitle = "Silky diagonal turquoise sheen",
        baseTop = Color(0xFF0F766E),
        baseBottom = Color(0xFF083E3A),
        borderTint = Color(0xFF5EEAD4),
        emblemTint = Color(0xFFCCFBF1),
        emblemStyle = SleeveEmblemStyle.SOLID_SATIN_SHEEN,
        category = SleeveCategory.SOLID_TEXTURED
    );

    companion object {
        fun fromStoredName(raw: String?): CardSleeveId {
            if (raw.isNullOrBlank()) return CLASSIC_ARCANE
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
                ?: CLASSIC_ARCANE
        }

        fun fromNullableStoredName(raw: String?): CardSleeveId? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        }
    }
}

val LocalCardSleeveId = staticCompositionLocalOf { CardSleeveId.CLASSIC_ARCANE }

/**
 * Renders a stylized MTG card sleeve / card back for Library piles, face-down Morph/Manifest
 * permanents, masked exiled cards, and theme previews.
 */
@Composable
fun ArenaCardBackView(
    sleeveId: CardSleeveId = LocalCardSleeveId.current,
    label: String? = null,
    subLabel: String? = null,
    cornerRadius: Dp = 6.dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalTabletopPalette.current
    val topColor = if (sleeveId.followsPlaymatPalette) palette.hudSurfaceHigh else sleeveId.baseTop
    val bottomColor = if (sleeveId.followsPlaymatPalette) palette.bgBottom else sleeveId.baseBottom
    val borderColor = if (sleeveId.followsPlaymatPalette) palette.accentPrimary else sleeveId.borderTint
    val emblemColor = if (sleeveId.followsPlaymatPalette) palette.accentSecondary else sleeveId.emblemTint
    val isLightSleeve = sleeveId.isLightSurface

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                if (sleeveId == CardSleeveId.PRISMATIC_FOIL) {
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF311B54),
                            Color(0xFF15385A),
                            Color(0xFF13443C),
                            Color(0xFF471B3E)
                        )
                    )
                } else {
                    Brush.verticalGradient(listOf(topColor, bottomColor))
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val minDim = minOf(w, h)
            val pad = (minDim * 0.08f).coerceAtLeast(2f)
            val strokeW = (minDim * 0.03f).coerceIn(1f, 2.2f)
            val isSolidTexture = sleeveId.category == SleeveCategory.SOLID_TEXTURED

            if (sleeveId.emblemStyle == SleeveEmblemStyle.CLASSIC_MTG_BACK) {
                // Authentic classic fantasy TCG card back homage:
                // Dark espresso outer rim -> warm mottled brown parchment frame -> central gold-rimmed oval -> WUBRG 5-dot pentagon
                val outerPad = (minDim * 0.06f).coerceAtLeast(1.8f)
                // Dark outer card border
                drawRect(color = Color(0xFF140B06))
                // Marbled brown inner card frame
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF6B4226), Color(0xFF4A2B16), Color(0xFF351D0E))
                    ),
                    topLeft = Offset(outerPad, outerPad),
                    size = Size((w - outerPad * 2f).coerceAtLeast(1f), (h - outerPad * 2f).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(outerPad * 0.8f, outerPad * 0.8f)
                )
                // Decorative subtle diagonal leather grain lines
                val grainStep = (minDim * 0.16f).coerceAtLeast(5f)
                var gx = -h
                while (gx < w) {
                    drawLine(
                        color = Color(0x18F5D08A),
                        start = Offset(gx, 0f),
                        end = Offset(gx + h * 0.6f, h),
                        strokeWidth = 0.8f
                    )
                    gx += grainStep
                }
                // Warm antique border inset
                val framePad = (minDim * 0.12f).coerceAtLeast(3f)
                drawRoundRect(
                    color = Color(0xFFD6A85E).copy(alpha = 0.72f),
                    topLeft = Offset(framePad, framePad),
                    size = Size((w - framePad * 2f).coerceAtLeast(1f), (h - framePad * 2f).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(framePad * 0.45f, framePad * 0.45f),
                    style = Stroke(width = (minDim * 0.024f).coerceIn(0.9f, 1.8f))
                )
                // Central oval medallion (leather tan with indigo/parchment inner sheen)
                val ovalW = (w - framePad * 2.5f).coerceAtLeast(4f)
                val ovalH = (h - framePad * 2.3f).coerceAtLeast(4f)
                val ovalLeft = cx - ovalW * 0.5f
                val ovalTop = cy - ovalH * 0.5f
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFA97B4F), Color(0xFF7B5232), Color(0xFF472B17)),
                        center = Offset(cx, cy),
                        radius = maxOf(ovalW, ovalH) * 0.58f
                    ),
                    topLeft = Offset(ovalLeft, ovalTop),
                    size = Size(ovalW, ovalH)
                )
                drawOval(
                    color = Color(0xFFE7C278).copy(alpha = 0.85f),
                    topLeft = Offset(ovalLeft, ovalTop),
                    size = Size(ovalW, ovalH),
                    style = Stroke(width = (minDim * 0.028f).coerceIn(1f, 2f))
                )
                // Upper gilded crest banner bar (evokes the classic title scroll without copyrighted text)
                val bannerW = ovalW * 0.68f
                val bannerH = (ovalH * 0.14f).coerceAtLeast(2.5f)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF284B7A), Color(0xFF3E6CA8), Color(0xFF284B7A))
                    ),
                    topLeft = Offset(cx - bannerW * 0.5f, cy - ovalH * 0.28f),
                    size = Size(bannerW, bannerH),
                    cornerRadius = CornerRadius(bannerH * 0.5f, bannerH * 0.5f)
                )
                drawRoundRect(
                    color = Color(0xFFF2D38B).copy(alpha = 0.85f),
                    topLeft = Offset(cx - bannerW * 0.5f, cy - ovalH * 0.28f),
                    size = Size(bannerW, bannerH),
                    cornerRadius = CornerRadius(bannerH * 0.5f, bannerH * 0.5f),
                    style = Stroke(width = (minDim * 0.018f).coerceIn(0.75f, 1.4f))
                )
                // Iconic 5-Color Mana Pentagon Dots (W, U, B, R, G clockwise starting top)
                val pentCenterY = cy + ovalH * 0.12f
                val pentRadius = minOf(ovalW, ovalH) * 0.25f
                val dotRadius = (minDim * 0.062f).coerceIn(1.6f, 6.5f)
                val wubrgColors = listOf(
                    Color(0xFFFDF7DC), // White
                    Color(0xFF38BDF8), // Blue
                    Color(0xFF3A3542), // Black
                    Color(0xFFEF4444), // Red
                    Color(0xFF22C55E)  // Green
                )
                wubrgColors.forEachIndexed { idx, dotColor ->
                    val angle = Math.toRadians(idx * 72.0 - 90.0)
                    val dx = cx + (cos(angle) * pentRadius).toFloat()
                    val dy = pentCenterY + (sin(angle) * pentRadius).toFloat()
                    drawCircle(
                        color = Color(0xFF1A0E06),
                        radius = dotRadius * 1.22f,
                        center = Offset(dx, dy)
                    )
                    drawCircle(
                        color = dotColor,
                        radius = dotRadius,
                        center = Offset(dx, dy)
                    )
                    drawCircle(
                        color = Color(0x99FFFFFF),
                        radius = dotRadius * 0.34f,
                        center = Offset(dx - dotRadius * 0.25f, dy - dotRadius * 0.25f)
                    )
                }
            } else if (isSolidTexture) {
                // Solid Color Textured Sleeves — tactile surface grain + clean minimal sleeve edge
                when (sleeveId.emblemStyle) {
                    SleeveEmblemStyle.SOLID_PEBBLED_MATTE -> {
                        val step = (minDim * 0.11f).coerceIn(3.5f, 7.5f)
                        val dotR = (step * 0.22f).coerceIn(0.8f, 1.8f)
                        var row = 0
                        var y = step * 0.5f
                        while (y < h) {
                            var x = if (row % 2 == 0) step * 0.5f else step
                            var col = 0
                            while (x < w) {
                                val bright = ((row * 13 + col * 7) % 3) == 0
                                drawCircle(
                                    color = if (isLightSleeve) {
                                        Color.Black.copy(alpha = if (bright) 0.07f else 0.035f)
                                    } else {
                                        Color.White.copy(alpha = if (bright) 0.10f else 0.045f)
                                    },
                                    radius = dotR,
                                    center = Offset(x, y)
                                )
                                x += step
                                col++
                            }
                            y += step * 0.85f
                            row++
                        }
                    }

                    SleeveEmblemStyle.SOLID_BRUSHED_METAL -> {
                        // Diagonal sheen highlight across brushed metallic stock
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    emblemColor.copy(alpha = 0.26f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.14f)
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(w, h)
                            )
                        )
                        val lineStep = (minDim * 0.055f).coerceIn(1.8f, 3.8f)
                        var y = 0f
                        var idx = 0
                        while (y < h) {
                            val lightLine = idx % 2 == 0
                            drawLine(
                                color = if (lightLine) {
                                    Color.White.copy(alpha = 0.16f)
                                } else {
                                    Color.Black.copy(alpha = 0.10f)
                                },
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1f
                            )
                            y += lineStep
                            idx++
                        }
                    }

                    SleeveEmblemStyle.SOLID_CARBON_WEAVE -> {
                        val cell = (minDim * 0.13f).coerceIn(4f, 8.5f)
                        var row = 0
                        var y = 0f
                        while (y < h) {
                            var col = 0
                            var x = 0f
                            while (x < w) {
                                val phase = (row + col) % 2 == 0
                                drawRect(
                                    color = if (phase) {
                                        Color.White.copy(alpha = 0.095f)
                                    } else {
                                        Color.Black.copy(alpha = 0.24f)
                                    },
                                    topLeft = Offset(x, y),
                                    size = Size(cell * 0.88f, cell * 0.88f)
                                )
                                x += cell
                                col++
                            }
                            y += cell
                            row++
                        }
                        // Specular gloss streak
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.12f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.18f)
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(w, h * 0.8f)
                            )
                        )
                    }

                    SleeveEmblemStyle.SOLID_WOVEN_LINEN -> {
                        val threadStep = (minDim * 0.10f).coerceIn(3f, 6.5f)
                        var x = 0f
                        while (x < w) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.11f),
                                start = Offset(x, 0f),
                                end = Offset(x, h),
                                strokeWidth = 1f
                            )
                            x += threadStep
                        }
                        var y = 0f
                        while (y < h) {
                            drawLine(
                                color = Color.Black.copy(alpha = 0.16f),
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1f
                            )
                            y += threadStep
                        }
                    }

                    SleeveEmblemStyle.SOLID_SATIN_SHEEN -> {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.18f),
                                    Color.Transparent,
                                    emblemColor.copy(alpha = 0.22f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.20f)
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(w, h)
                            )
                        )
                        val silkStep = (minDim * 0.15f).coerceIn(5f, 10f)
                        var d = -h
                        while (d < w) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.08f),
                                start = Offset(d, 0f),
                                end = Offset(d + h, h),
                                strokeWidth = 1.4f
                            )
                            d += silkStep
                        }
                    }

                    else -> Unit
                }

                // Subtle solid sleeve perimeter trim (like physical Dragon Shield / Katana seam)
                val edgeInset = (minDim * 0.045f).coerceAtLeast(1.2f)
                drawRoundRect(
                    color = borderColor.copy(alpha = 0.48f),
                    topLeft = Offset(edgeInset, edgeInset),
                    size = Size((w - edgeInset * 2f).coerceAtLeast(1f), (h - edgeInset * 2f).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(edgeInset * 1.4f, edgeInset * 1.4f),
                    style = Stroke(width = (minDim * 0.022f).coerceIn(0.8f, 1.6f))
                )
            } else {
                // Emblem sleeves: Inner ornate frame + corner pips + signature crest
                drawRoundRect(
                    color = borderColor.copy(alpha = 0.65f),
                    topLeft = Offset(pad, pad),
                    size = Size((w - pad * 2f).coerceAtLeast(1f), (h - pad * 2f).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(pad * 1.1f, pad * 1.1f),
                    style = Stroke(width = strokeW)
                )

                val pipInset = pad * 2.1f
                val pipR = (minDim * 0.035f).coerceIn(1f, 2.5f)
                if (w > pipInset * 2 && h > pipInset * 2) {
                    listOf(
                        Offset(pipInset, pipInset),
                        Offset(w - pipInset, pipInset),
                        Offset(pipInset, h - pipInset),
                        Offset(w - pipInset, h - pipInset)
                    ).forEach { pt ->
                        drawCircle(color = borderColor.copy(alpha = 0.55f), radius = pipR, center = pt)
                    }
                }

                val r = minDim * 0.28f
                when (sleeveId.emblemStyle) {
                    SleeveEmblemStyle.ARCANE_DIAMOND -> {
                        val diamond = Path().apply {
                            moveTo(cx, cy - r * 1.25f)
                            lineTo(cx + r * 0.85f, cy)
                            lineTo(cx, cy + r * 1.25f)
                            lineTo(cx - r * 0.85f, cy)
                            close()
                        }
                        drawPath(diamond, color = emblemColor.copy(alpha = 0.22f))
                        drawPath(diamond, color = emblemColor.copy(alpha = 0.82f), style = Stroke(strokeW))
                        drawCircle(borderColor.copy(alpha = 0.85f), radius = r * 0.26f, center = Offset(cx, cy))
                    }

                    SleeveEmblemStyle.GILDED_CREST -> {
                        drawCircle(borderColor.copy(alpha = 0.72f), radius = r, center = Offset(cx, cy), style = Stroke(strokeW))
                        drawCircle(emblemColor.copy(alpha = 0.45f), radius = r * 0.62f, center = Offset(cx, cy), style = Stroke(strokeW * 0.8f))
                        drawLine(borderColor.copy(alpha = 0.65f), Offset(cx, cy - r * 1.3f), Offset(cx, cy + r * 1.3f), strokeW * 0.8f)
                        drawLine(borderColor.copy(alpha = 0.65f), Offset(cx - r * 0.9f, cy), Offset(cx + r * 0.9f, cy), strokeW * 0.8f)
                    }

                    SleeveEmblemStyle.DRAGON_SCALES -> {
                        val scaleStep = (minDim * 0.22f).coerceAtLeast(6f)
                        var row = 0
                        var y = pad * 2f
                        while (y < h - pad * 2f) {
                            var x = pad * 2f + if (row % 2 == 0) 0f else scaleStep * 0.5f
                            while (x < w - pad * 2f) {
                                drawCircle(
                                    color = emblemColor.copy(alpha = 0.16f),
                                    radius = scaleStep * 0.42f,
                                    center = Offset(x, y),
                                    style = Stroke(1f)
                                )
                                x += scaleStep
                            }
                            y += scaleStep * 0.72f
                            row++
                        }
                        drawCircle(borderColor.copy(alpha = 0.82f), radius = r * 0.75f, center = Offset(cx, cy), style = Stroke(strokeW))
                    }

                    SleeveEmblemStyle.SYLVAN_RING -> {
                        drawCircle(borderColor.copy(alpha = 0.75f), radius = r, center = Offset(cx, cy), style = Stroke(strokeW))
                        for (i in 0 until 5) {
                            val angle = Math.toRadians(i * 72.0 - 90.0)
                            val px = cx + (cos(angle) * r * 0.95f).toFloat()
                            val py = cy + (sin(angle) * r * 0.95f).toFloat()
                            drawCircle(emblemColor.copy(alpha = 0.85f), radius = (minDim * 0.048f).coerceAtLeast(1.5f), center = Offset(px, py))
                        }
                    }

                    SleeveEmblemStyle.NYX_CONSTELLATION -> {
                        drawCircle(borderColor.copy(alpha = 0.65f), radius = r * 1.05f, center = Offset(cx, cy), style = Stroke(strokeW * 0.8f))
                        val pts = listOf(
                            Offset(cx - r * 0.7f, cy - r * 0.4f),
                            Offset(cx, cy - r * 0.85f),
                            Offset(cx + r * 0.65f, cy - r * 0.2f),
                            Offset(cx + r * 0.2f, cy + r * 0.75f),
                            Offset(cx - r * 0.55f, cy + r * 0.45f)
                        )
                        for (i in 0 until pts.lastIndex) {
                            drawLine(emblemColor.copy(alpha = 0.55f), pts[i], pts[i + 1], strokeW * 0.7f)
                        }
                        pts.forEach { p ->
                            drawCircle(emblemColor.copy(alpha = 0.92f), radius = (minDim * 0.042f).coerceAtLeast(1.4f), center = p)
                        }
                    }

                    SleeveEmblemStyle.SERAPH_HALO -> {
                        drawCircle(borderColor.copy(alpha = 0.82f), radius = r, center = Offset(cx, cy), style = Stroke(strokeW))
                        drawCircle(emblemColor.copy(alpha = 0.24f), radius = r * 0.68f, center = Offset(cx, cy))
                        for (i in 0 until 8) {
                            val angle = Math.toRadians(i * 45.0)
                            drawLine(
                                color = borderColor.copy(alpha = 0.55f),
                                start = Offset(cx + (cos(angle) * r * 0.7f).toFloat(), cy + (sin(angle) * r * 0.7f).toFloat()),
                                end = Offset(cx + (cos(angle) * r * 1.25f).toFloat(), cy + (sin(angle) * r * 1.25f).toFloat()),
                                strokeWidth = strokeW * 0.75f
                            )
                        }
                    }

                    SleeveEmblemStyle.PHYREXIAN_MARK -> {
                        drawCircle(emblemColor.copy(alpha = 0.85f), radius = r * 0.82f, center = Offset(cx, cy), style = Stroke(strokeW * 1.15f))
                        drawLine(
                            color = emblemColor.copy(alpha = 0.92f),
                            start = Offset(cx, cy - r * 1.45f),
                            end = Offset(cx, cy + r * 1.45f),
                            strokeWidth = strokeW * 1.2f
                        )
                    }

                    SleeveEmblemStyle.PRISMATIC_SHARD -> {
                        val shard = Path().apply {
                            moveTo(cx, cy - r * 1.3f)
                            lineTo(cx + r * 0.9f, cy - r * 0.25f)
                            lineTo(cx + r * 0.5f, cy + r * 1.15f)
                            lineTo(cx - r * 0.5f, cy + r * 1.15f)
                            lineTo(cx - r * 0.9f, cy - r * 0.25f)
                            close()
                        }
                        drawPath(
                            shard,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color(0x88F472B6),
                                    Color(0x8838BDF8),
                                    Color(0x8834D399),
                                    Color(0x88FBBF24)
                                )
                            )
                        )
                        drawPath(shard, color = Color.White.copy(alpha = 0.78f), style = Stroke(strokeW))
                    }

                    // 10 Ravnica Guild-Inspired Geometric Sigils
                    SleeveEmblemStyle.GUILD_AZORIUS -> {
                        // Interlocking triangle of law + circular halo
                        drawCircle(borderColor.copy(alpha = 0.75f), radius = r * 1.05f, center = Offset(cx, cy), style = Stroke(strokeW))
                        val tri = Path().apply {
                            moveTo(cx, cy - r * 1.0f)
                            lineTo(cx + r * 0.88f, cy + r * 0.56f)
                            lineTo(cx - r * 0.88f, cy + r * 0.56f)
                            close()
                        }
                        drawPath(tri, color = emblemColor.copy(alpha = 0.24f))
                        drawPath(tri, color = emblemColor.copy(alpha = 0.90f), style = Stroke(strokeW))
                        val innerTri = Path().apply {
                            moveTo(cx, cy + r * 0.65f)
                            lineTo(cx + r * 0.52f, cy - r * 0.30f)
                            lineTo(cx - r * 0.52f, cy - r * 0.30f)
                            close()
                        }
                        drawPath(innerTri, color = borderColor.copy(alpha = 0.82f), style = Stroke(strokeW * 0.85f))
                    }

                    SleeveEmblemStyle.GUILD_DIMIR -> {
                        // Shadow crescent & watchful arcane eye
                        val eye = Path().apply {
                            moveTo(cx - r * 1.1f, cy)
                            quadraticTo(cx, cy - r * 0.85f, cx + r * 1.1f, cy)
                            quadraticTo(cx, cy + r * 0.85f, cx - r * 1.1f, cy)
                            close()
                        }
                        drawPath(eye, color = emblemColor.copy(alpha = 0.20f))
                        drawPath(eye, color = borderColor.copy(alpha = 0.85f), style = Stroke(strokeW))
                        drawCircle(emblemColor.copy(alpha = 0.82f), radius = r * 0.36f, center = Offset(cx, cy), style = Stroke(strokeW))
                        drawCircle(borderColor.copy(alpha = 0.95f), radius = r * 0.14f, center = Offset(cx, cy))
                        // Subtle shadow daggers top/bottom
                        drawLine(borderColor.copy(alpha = 0.65f), Offset(cx, cy - r * 1.25f), Offset(cx, cy - r * 0.45f), strokeW * 0.85f)
                        drawLine(borderColor.copy(alpha = 0.65f), Offset(cx, cy + r * 0.45f), Offset(cx, cy + r * 1.25f), strokeW * 0.85f)
                    }

                    SleeveEmblemStyle.GUILD_RAKDOS -> {
                        // Horned flame crown / jagged chaos mask
                        val crown = Path().apply {
                            moveTo(cx - r * 0.95f, cy - r * 0.9f)
                            lineTo(cx - r * 0.42f, cy - r * 0.15f)
                            lineTo(cx, cy - r * 1.15f)
                            lineTo(cx + r * 0.42f, cy - r * 0.15f)
                            lineTo(cx + r * 0.95f, cy - r * 0.9f)
                            lineTo(cx + r * 0.68f, cy + r * 0.65f)
                            lineTo(cx, cy + r * 1.15f)
                            lineTo(cx - r * 0.68f, cy + r * 0.65f)
                            close()
                        }
                        drawPath(crown, color = emblemColor.copy(alpha = 0.26f))
                        drawPath(crown, color = borderColor.copy(alpha = 0.90f), style = Stroke(strokeW))
                        drawCircle(emblemColor.copy(alpha = 0.88f), radius = r * 0.24f, center = Offset(cx, cy + r * 0.18f))
                    }

                    SleeveEmblemStyle.GUILD_GRUUL -> {
                        // Primal twin-fang war torch & blaze
                        val flame = Path().apply {
                            moveTo(cx, cy - r * 1.2f)
                            lineTo(cx + r * 0.72f, cy - r * 0.1f)
                            lineTo(cx + r * 0.35f, cy + r * 0.18f)
                            lineTo(cx + r * 0.85f, cy + r * 0.95f)
                            lineTo(cx, cy + r * 0.52f)
                            lineTo(cx - r * 0.85f, cy + r * 0.95f)
                            lineTo(cx - r * 0.35f, cy + r * 0.18f)
                            lineTo(cx - r * 0.72f, cy - r * 0.1f)
                            close()
                        }
                        drawPath(flame, color = borderColor.copy(alpha = 0.28f))
                        drawPath(flame, color = borderColor.copy(alpha = 0.90f), style = Stroke(strokeW))
                        drawLine(emblemColor.copy(alpha = 0.85f), Offset(cx, cy - r * 0.65f), Offset(cx, cy + r * 1.15f), strokeW * 1.15f)
                    }

                    SleeveEmblemStyle.GUILD_SELESNYA -> {
                        // World-tree sunburst & 8-ray harmony blossom
                        drawCircle(emblemColor.copy(alpha = 0.24f), radius = r * 0.72f, center = Offset(cx, cy))
                        drawCircle(borderColor.copy(alpha = 0.88f), radius = r * 0.72f, center = Offset(cx, cy), style = Stroke(strokeW))
                        for (i in 0 until 8) {
                            val angle = Math.toRadians(i * 45.0)
                            val outer = if (i % 2 == 0) r * 1.25f else r * 1.02f
                            drawLine(
                                color = if (i % 2 == 0) borderColor.copy(alpha = 0.88f) else emblemColor.copy(alpha = 0.80f),
                                start = Offset(cx + (cos(angle) * r * 0.42f).toFloat(), cy + (sin(angle) * r * 0.42f).toFloat()),
                                end = Offset(cx + (cos(angle) * outer).toFloat(), cy + (sin(angle) * outer).toFloat()),
                                strokeWidth = strokeW * 0.9f
                            )
                        }
                        drawCircle(borderColor.copy(alpha = 0.92f), radius = r * 0.22f, center = Offset(cx, cy))
                    }

                    SleeveEmblemStyle.GUILD_ORZHOV -> {
                        // Radiant stained-glass sun wheel (gold & alabaster)
                        drawCircle(borderColor.copy(alpha = 0.88f), radius = r * 0.95f, center = Offset(cx, cy), style = Stroke(strokeW * 1.1f))
                        drawCircle(emblemColor.copy(alpha = 0.22f), radius = r * 0.56f, center = Offset(cx, cy))
                        drawCircle(emblemColor.copy(alpha = 0.88f), radius = r * 0.56f, center = Offset(cx, cy), style = Stroke(strokeW * 0.9f))
                        for (i in 0 until 12) {
                            val angle = Math.toRadians(i * 30.0)
                            val innerR = r * 0.56f
                            val outerR = if (i % 2 == 0) r * 1.28f else r * 0.95f
                            drawLine(
                                color = if (i % 2 == 0) borderColor.copy(alpha = 0.85f) else emblemColor.copy(alpha = 0.65f),
                                start = Offset(cx + (cos(angle) * innerR).toFloat(), cy + (sin(angle) * innerR).toFloat()),
                                end = Offset(cx + (cos(angle) * outerR).toFloat(), cy + (sin(angle) * outerR).toFloat()),
                                strokeWidth = strokeW * 0.8f
                            )
                        }
                    }

                    SleeveEmblemStyle.GUILD_IZZET -> {
                        // Dual-coil lightning arc conduit
                        val bolt = Path().apply {
                            moveTo(cx + r * 0.22f, cy - r * 1.2f)
                            lineTo(cx - r * 0.55f, cy + r * 0.05f)
                            lineTo(cx + r * 0.08f, cy + r * 0.05f)
                            lineTo(cx - r * 0.25f, cy + r * 1.2f)
                            lineTo(cx + r * 0.55f, cy - r * 0.08f)
                            lineTo(cx - r * 0.06f, cy - r * 0.08f)
                            close()
                        }
                        drawCircle(borderColor.copy(alpha = 0.65f), radius = r * 0.96f, center = Offset(cx, cy), style = Stroke(strokeW * 0.85f))
                        drawPath(bolt, color = emblemColor.copy(alpha = 0.32f))
                        drawPath(bolt, color = borderColor.copy(alpha = 0.92f), style = Stroke(strokeW))
                    }

                    SleeveEmblemStyle.GUILD_GOLGARI -> {
                        // Symmetrical undercity carapace / decay lotus
                        val outerPetal = Path().apply {
                            moveTo(cx, cy - r * 1.2f)
                            quadraticTo(cx + r * 0.95f, cy - r * 0.25f, cx, cy + r * 1.2f)
                            quadraticTo(cx - r * 0.95f, cy - r * 0.25f, cx, cy - r * 1.2f)
                            close()
                        }
                        drawPath(outerPetal, color = emblemColor.copy(alpha = 0.24f))
                        drawPath(outerPetal, color = borderColor.copy(alpha = 0.88f), style = Stroke(strokeW))
                        // Lateral beetle wings / spores
                        drawLine(borderColor.copy(alpha = 0.80f), Offset(cx - r * 0.92f, cy - r * 0.2f), Offset(cx + r * 0.92f, cy - r * 0.2f), strokeW * 0.85f)
                        drawLine(emblemColor.copy(alpha = 0.82f), Offset(cx - r * 0.70f, cy + r * 0.35f), Offset(cx + r * 0.70f, cy + r * 0.35f), strokeW * 0.85f)
                        drawCircle(borderColor.copy(alpha = 0.92f), radius = r * 0.20f, center = Offset(cx, cy - r * 0.2f))
                    }

                    SleeveEmblemStyle.GUILD_BOROS -> {
                        // Radiant legion shield & winged war-blade
                        val shield = Path().apply {
                            moveTo(cx, cy - r * 1.1f)
                            lineTo(cx + r * 0.85f, cy - r * 0.45f)
                            lineTo(cx + r * 0.60f, cy + r * 0.55f)
                            lineTo(cx, cy + r * 1.15f)
                            lineTo(cx - r * 0.60f, cy + r * 0.55f)
                            lineTo(cx - r * 0.85f, cy - r * 0.45f)
                            close()
                        }
                        drawPath(shield, color = emblemColor.copy(alpha = 0.24f))
                        drawPath(shield, color = borderColor.copy(alpha = 0.90f), style = Stroke(strokeW))
                        // Central radiant sword cross
                        drawLine(borderColor.copy(alpha = 0.92f), Offset(cx, cy - r * 0.88f), Offset(cx, cy + r * 0.92f), strokeW * 1.1f)
                        drawLine(borderColor.copy(alpha = 0.90f), Offset(cx - r * 0.48f, cy - r * 0.15f), Offset(cx + r * 0.48f, cy - r * 0.15f), strokeW)
                    }

                    SleeveEmblemStyle.GUILD_SIMIC -> {
                        // Bio-spiral / nautilus helix
                        val spiral = Path()
                        val turns = 28
                        for (i in 0..turns) {
                            val t = i / turns.toFloat()
                            val angle = t * Math.PI * 3.6 - Math.PI / 2.0
                            val sr = r * 0.14f + t * r * 1.02f
                            val px = cx + (cos(angle) * sr).toFloat()
                            val py = cy + (sin(angle) * sr).toFloat()
                            if (i == 0) spiral.moveTo(px, py) else spiral.lineTo(px, py)
                        }
                        drawCircle(emblemColor.copy(alpha = 0.22f), radius = r * 0.92f, center = Offset(cx, cy))
                        drawPath(spiral, color = borderColor.copy(alpha = 0.92f), style = Stroke(strokeW * 1.15f))
                        drawCircle(emblemColor.copy(alpha = 0.92f), radius = r * 0.18f, center = Offset(cx, cy))
                    }

                    else -> Unit
                }
            }
        }

        if (!label.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = if (isLightSleeve) Color(0xD8FAF5EC) else Color(0xC4080D16),
                border = BorderStroke(0.75.dp, borderColor.copy(alpha = 0.75f)),
                modifier = Modifier.padding(horizontal = 3.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = label,
                        fontSize = 7.5.sp,
                        lineHeight = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isLightSleeve) Color(0xFF291D0F) else Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subLabel.isNullOrBlank()) {
                        Text(
                            text = subLabel,
                            fontSize = 6.sp,
                            lineHeight = 7.sp,
                            color = if (isLightSleeve) Color(0xFF6B563E) else Color(0xFFCBD5E1),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

