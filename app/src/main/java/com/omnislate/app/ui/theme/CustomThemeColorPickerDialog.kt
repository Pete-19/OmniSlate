package com.omnislate.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class CustomThemeEditorTarget {
    MENU,
    PLAYMAT,
    COMMANDER_BACKDROP
}

private val QuickAccentPresets = listOf(
    Color(0xFFF5B041), // Arena Gold
    Color(0xFF38BDF8), // Mana Cyan
    Color(0xFF34D399), // Phyrexian Emerald
    Color(0xFFF87171), // Crimson Red
    Color(0xFFC084FC), // Nyx Amethyst
    Color(0xFFFB923C), // Ember Orange
    Color(0xFFF472B6), // Rose Pink
    Color(0xFFA3E635), // Toxic Lime
    Color(0xFF2DD4BF), // Teal Aether
    Color(0xFF60A5FA), // Azorius Blue
    Color(0xFFB45309), // Burnished Amber
    Color(0xFFE2E8F0)  // Glacial Silver
)

private val QuickBackgroundPresets = listOf(
    Color(0xFF0B0F17), // Obsidian Navy
    Color(0xFF000000), // True OLED Black
    Color(0xFF0E241C), // Classic Felt Green
    Color(0xFF140B29), // Nyx Indigo
    Color(0xFF1E0D10), // Volcanic Charcoal
    Color(0xFF231710), // Tavern Walnut
    Color(0xFF081424), // Deep Sapphire
    Color(0xFF18181B), // Neutral Zinc Dark
    Color(0xFFF5F1E8), // Parchment Ivory (Light)
    Color(0xFFF8FAFC), // Crisp Daylight (Light)
    Color(0xFFEDF4F8), // Glacier Mist (Light)
    Color(0xFFF3ECF7)  // Lavender Mist (Light)
)

internal fun colorToHsv(color: Color): FloatArray {
    val r = color.red
    val g = color.green
    val b = color.blue
    val maxVal = max(r, max(g, b))
    val minVal = min(r, min(g, b))
    val delta = maxVal - minVal

    val h = when {
        delta <= 0.00001f -> 0f
        maxVal == r -> 60f * (((g - b) / delta) % 6f)
        maxVal == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }

    val s = if (maxVal <= 0.00001f) 0f else (delta / maxVal).coerceIn(0f, 1f)
    val v = maxVal.coerceIn(0f, 1f)
    return floatArrayOf(h.coerceIn(0f, 360f), s, v)
}

internal fun hsvToColor(hue: Float, saturation: Float, value: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val v = value.coerceIn(0f, 1f)
    val c = v * s
    val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
    val m = v - c
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f
    )
}

private fun Color.toHexString(): String {
    val rgb = toArgb() and 0xFFFFFF
    return String.format(java.util.Locale.US, "#%06X", rgb)
}

private fun Color.toColorLong(): Long = toArgb().toLong() and 0xFFFFFFFFL

@Composable
fun CustomThemeColorPickerDialog(
    initialTarget: CustomThemeEditorTarget,
    initialConfig: CustomThemePaletteConfig,
    commanderBackdropUri: String? = null,
    playmatDimAlpha: Float = 0.62f,
    savedCustomThemes: List<SavedCustomThemeSlot> = emptyList(),
    onSaveCustomThemeSlot: (String, CustomThemePaletteConfig) -> Unit = { _, _ -> },
    onDeleteCustomThemeSlot: (String) -> Unit = {},
    onApply: (CustomThemeEditorTarget, CustomThemePaletteConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTarget by remember(initialTarget) { mutableStateOf(initialTarget) }
    var draftConfig by remember(initialConfig) { mutableStateOf(initialConfig) }
    // Slot index: 0 = Primary Accent, 1 = Secondary Accent, 2 = Background / Playmat / HUD Tint
    var selectedSlot by remember { mutableIntStateOf(0) }
    var selectedPresetCategory by remember { mutableStateOf(MtgPresetCategory.GUILDS) }
    var isExtractingArt by remember { mutableStateOf(false) }
    var statusNote by remember { mutableStateOf<String?>(null) }
    var showSaveSlotInput by remember { mutableStateOf(false) }
    var saveSlotNameDraft by remember { mutableStateOf("") }
    var slotPendingDeletion by remember { mutableStateOf<SavedCustomThemeSlot?>(null) }
    // Collapsible sections inside Color Picker to keep the editor clean
    var textureExpanded by remember { mutableStateOf(false) }
    var factionsExpanded by remember { mutableStateOf(false) }
    var quickSwatchesExpanded by remember { mutableStateOf(false) }
    var savedSlotsExpanded by remember { mutableStateOf(false) }

    fun currentSlotColor(config: CustomThemePaletteConfig = draftConfig): Color = when (activeTarget) {
        CustomThemeEditorTarget.MENU -> when (selectedSlot) {
            0 -> Color(config.menuPrimaryHex)
            1 -> Color(config.menuSecondaryHex)
            else -> Color(config.menuBackgroundHex)
        }
        CustomThemeEditorTarget.PLAYMAT, CustomThemeEditorTarget.COMMANDER_BACKDROP -> when (selectedSlot) {
            0 -> Color(config.tabletopAccentHex)
            1 -> Color(config.tabletopSecondaryHex)
            else -> Color(config.tabletopBgHex)
        }
    }

    fun updateSlotColor(newColor: Color) {
        val hex = newColor.toColorLong()
        draftConfig = when (activeTarget) {
            CustomThemeEditorTarget.MENU -> when (selectedSlot) {
                0 -> draftConfig.copy(menuPrimaryHex = hex)
                1 -> draftConfig.copy(menuSecondaryHex = hex)
                else -> draftConfig.copy(menuBackgroundHex = hex)
            }
            CustomThemeEditorTarget.PLAYMAT -> when (selectedSlot) {
                0 -> draftConfig.copy(tabletopAccentHex = hex)
                1 -> draftConfig.copy(tabletopSecondaryHex = hex)
                else -> draftConfig.copy(tabletopBgHex = hex)
            }
            CustomThemeEditorTarget.COMMANDER_BACKDROP -> when (selectedSlot) {
                0 -> draftConfig.copy(tabletopAccentHex = hex, useCustomColorsOnImagePlaymat = true)
                1 -> draftConfig.copy(tabletopSecondaryHex = hex, useCustomColorsOnImagePlaymat = true)
                else -> draftConfig.copy(tabletopBgHex = hex, useCustomColorsOnImagePlaymat = true)
            }
        }
    }

    val initialHsv = remember(activeTarget, selectedSlot) { colorToHsv(currentSlotColor()) }
    var hue by remember(activeTarget, selectedSlot) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(activeTarget, selectedSlot) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(activeTarget, selectedSlot) { mutableFloatStateOf(initialHsv[2]) }

    fun syncSlidersTo(color: Color) {
        val hsv = colorToHsv(color)
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
    }

    fun syncFromColor(color: Color) {
        syncSlidersTo(color)
        updateSlotColor(color)
    }

    fun applyFullTriad(
        primaryHex: Long,
        secondaryHex: Long,
        backgroundHex: Long,
        suggestedPattern: PlaymatPattern? = null,
        note: String? = null
    ) {
        val next = when (activeTarget) {
            CustomThemeEditorTarget.MENU -> draftConfig.copy(
                menuPrimaryHex = primaryHex,
                menuSecondaryHex = secondaryHex,
                menuBackgroundHex = backgroundHex
            )
            CustomThemeEditorTarget.PLAYMAT -> draftConfig.copy(
                tabletopAccentHex = primaryHex,
                tabletopSecondaryHex = secondaryHex,
                tabletopBgHex = backgroundHex,
                playmatPatternOverride = suggestedPattern?.name ?: draftConfig.playmatPatternOverride
            )
            CustomThemeEditorTarget.COMMANDER_BACKDROP -> draftConfig.copy(
                tabletopAccentHex = primaryHex,
                tabletopSecondaryHex = secondaryHex,
                tabletopBgHex = backgroundHex,
                useCustomColorsOnImagePlaymat = true
            )
        }
        draftConfig = next
        syncSlidersTo(currentSlotColor(next))
        statusNote = note
    }

    val currentColor = hsvToColor(hue, sat, value)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 600.dp)
                .fillMaxHeight(0.92f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header Row
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Custom Theme Color Picker",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = statusNote ?: "Pick colors, MTG faction packs, textures, or match Commander art",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (statusNote != null) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!commanderBackdropUri.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable(enabled = !isExtractingArt) {
                                        isExtractingArt = true
                                        statusNote = "Sampling commander artwork..."
                                        scope.launch {
                                            val extracted = extractCommanderArtPalette(
                                                context = context,
                                                imageUri = commanderBackdropUri
                                            )
                                            isExtractingArt = false
                                            if (extracted != null) {
                                                applyFullTriad(
                                                    primaryHex = extracted.primaryHex,
                                                    secondaryHex = extracted.secondaryHex,
                                                    backgroundHex = extracted.backgroundHex,
                                                    note = "Auto-matched colors from Commander artwork!"
                                                )
                                            } else {
                                                statusNote = "Could not load artwork (check network/cache)."
                                            }
                                        }
                                    }
                            ) {
                                Text(
                                    text = if (isExtractingArt) "Matching..." else "Auto-Match Art",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    // Target toggle: Menu | Playmat | Cmdr Art
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            listOf(
                                CustomThemeEditorTarget.MENU to "Menu",
                                CustomThemeEditorTarget.PLAYMAT to "Playmat",
                                CustomThemeEditorTarget.COMMANDER_BACKDROP to "Commander Art"
                            ).forEach { (target, label) ->
                                val isChosen = activeTarget == target
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isChosen) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { activeTarget = target }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isChosen) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Live Mini Sample Outcome Preview with Real Text
                    when (activeTarget) {
                        CustomThemeEditorTarget.MENU -> MenuThemeSamplePreview(config = draftConfig)
                        CustomThemeEditorTarget.PLAYMAT -> PlaymatThemeSamplePreview(
                            config = draftConfig,
                            commanderBackdropUri = null,
                            playmatDimAlpha = playmatDimAlpha
                        )
                        CustomThemeEditorTarget.COMMANDER_BACKDROP -> PlaymatThemeSamplePreview(
                            config = draftConfig,
                            commanderBackdropUri = commanderBackdropUri,
                            playmatDimAlpha = playmatDimAlpha,
                            showCommanderBackdrop = true
                        )
                    }

                    // 2. Editable Color Slot Pills (Primary / Secondary / Background or HUD Tint)
                    val slotSpecs = when (activeTarget) {
                        CustomThemeEditorTarget.MENU -> listOf(
                            Triple(0, "Primary", Color(draftConfig.menuPrimaryHex)),
                            Triple(1, "Secondary", Color(draftConfig.menuSecondaryHex)),
                            Triple(2, "Background", Color(draftConfig.menuBackgroundHex))
                        )
                        CustomThemeEditorTarget.PLAYMAT -> listOf(
                            Triple(0, "Primary", Color(draftConfig.tabletopAccentHex)),
                            Triple(1, "Secondary", Color(draftConfig.tabletopSecondaryHex)),
                            Triple(2, "Playmat", Color(draftConfig.tabletopBgHex))
                        )
                        CustomThemeEditorTarget.COMMANDER_BACKDROP -> listOf(
                            Triple(0, "Primary", Color(draftConfig.tabletopAccentHex)),
                            Triple(1, "Secondary", Color(draftConfig.tabletopSecondaryHex)),
                            Triple(2, "HUD Tint", Color(draftConfig.tabletopBgHex))
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        slotSpecs.forEach { (idx, label, slotColor) ->
                            val isSelected = selectedSlot == idx
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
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
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedSlot = idx }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(slotColor)
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                                                CircleShape
                                            )
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = slotColor.toHexString(),
                                            fontSize = 9.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Interactive 2D Saturation × Brightness Color Pad
                    HsvSaturationValuePad(
                        hue = hue,
                        saturation = sat,
                        value = value,
                        onSatValChange = { newSat, newVal ->
                            sat = newSat
                            value = newVal
                            updateSlotColor(hsvToColor(hue, newSat, newVal))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp)
                    )

                    // 4. Interactive Rainbow Hue Bar + Live Hex Chip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HsvHueBar(
                            hue = hue,
                            onHueChange = { newHue ->
                                hue = newHue
                                updateSlotColor(hsvToColor(newHue, sat, value))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(currentColor)
                                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                                )
                                Text(
                                    text = currentColor.toHexString(),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // 5. Playmat Texture / Pattern Picker + Intensity Slider (Collapsible, for Playmat & Commander Art targets)
                    if (activeTarget != CustomThemeEditorTarget.MENU) {
                        val currentPattern = PlaymatPattern.fromNullableStoredName(draftConfig.playmatPatternOverride)
                        val clampedIntensity = draftConfig.playmatPatternIntensity.coerceIn(0.25f, 2.0f)
                        CollapsibleThemeSubsection(
                            title = "Playmat Surface Texture",
                            summary = (currentPattern?.displayName ?: "Auto") +
                                " • ${(clampedIntensity * 100f).roundToInt()}%",
                            expanded = textureExpanded,
                            onToggle = { textureExpanded = !textureExpanded },
                            accentColor = MaterialTheme.colorScheme.primary
                        ) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(vertical = 1.dp)
                            ) {
                                val options: List<PlaymatPattern?> = listOf(null) + PlaymatPattern.entries
                                items(options, key = { it?.name ?: "AUTO" }) { pattern ->
                                    val chosen = currentPattern == pattern
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (chosen) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                        border = BorderStroke(
                                            width = if (chosen) 1.4.dp else 1.dp,
                                            color = if (chosen) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                draftConfig = draftConfig.copy(
                                                    playmatPatternOverride = pattern?.name
                                                )
                                            }
                                    ) {
                                        Text(
                                            text = pattern?.displayName ?: "Auto",
                                            fontSize = 10.5.sp,
                                            fontWeight = if (chosen) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (chosen) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            if (currentPattern != PlaymatPattern.NONE) {
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Texture Visibility",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${(clampedIntensity * 100f).roundToInt()}%",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Slider(
                                        value = clampedIntensity,
                                        onValueChange = { newVal ->
                                            draftConfig = draftConfig.copy(playmatPatternIntensity = newVal)
                                        },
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
                    }

                    // 6. MTG Guild, Shard & Wedge Preset Packs (Collapsible)
                    CollapsibleThemeSubsection(
                        title = "MTG Faction Presets",
                        summary = "10 Guilds • 10 Shards & Wedges",
                        expanded = factionsExpanded,
                        onToggle = { factionsExpanded = !factionsExpanded },
                        accentColor = MaterialTheme.colorScheme.secondary
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MtgPresetCategory.entries.forEach { cat ->
                                val active = selectedPresetCategory == cat
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = if (active) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable { selectedPresetCategory = cat }
                                ) {
                                    Text(
                                        text = cat.label,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        val activePresets = if (selectedPresetCategory == MtgPresetCategory.GUILDS) {
                            MtgGuildPresets
                        } else {
                            MtgShardWedgePresets
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(vertical = 1.dp)
                        ) {
                            items(activePresets, key = { it.id }) { preset ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            applyFullTriad(
                                                primaryHex = preset.primaryHex,
                                                secondaryHex = preset.secondaryHex,
                                                backgroundHex = preset.backgroundHex,
                                                suggestedPattern = if (activeTarget == CustomThemeEditorTarget.PLAYMAT) {
                                                    preset.suggestedPattern
                                                } else {
                                                    null
                                                },
                                                note = "Loaded ${preset.name} (${preset.manaIdentity}) palette"
                                            )
                                            if (saveSlotNameDraft.isBlank()) {
                                                saveSlotNameDraft = preset.name
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(preset.backgroundHex))
                                                    .border(0.75.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(preset.primaryHex))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(preset.secondaryHex))
                                            )
                                        }
                                        Text(
                                            text = preset.name,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = preset.manaIdentity,
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 7. Quick Swatch Presets (Collapsible)
                    val swatches = if (selectedSlot == 2) QuickBackgroundPresets else QuickAccentPresets
                    CollapsibleThemeSubsection(
                        title = if (selectedSlot == 2) "Quick Base Colors" else "Quick Accent Colors",
                        summary = "${swatches.size} one-tap swatches",
                        expanded = quickSwatchesExpanded,
                        onToggle = { quickSwatchesExpanded = !quickSwatchesExpanded },
                        accentColor = MaterialTheme.colorScheme.primary
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(swatches) { swatch ->
                                val isMatch = swatch.toArgb() == currentColor.toArgb()
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(
                                            width = if (isMatch) 2.5.dp else 1.dp,
                                            color = if (isMatch) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            },
                                            shape = CircleShape
                                        )
                                        .clickable { syncFromColor(swatch) }
                                )
                            }
                        }
                    }

                    // 8. Saved Custom Theme Slots (Collapsible)
                    CollapsibleThemeSubsection(
                        title = "Saved Theme Slots",
                        summary = "${savedCustomThemes.size}/8 saved",
                        expanded = savedSlotsExpanded,
                        onToggle = { savedSlotsExpanded = !savedSlotsExpanded },
                        accentColor = MaterialTheme.colorScheme.primary,
                        trailingAction = if (savedCustomThemes.size < 8) {
                            {
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable {
                                            if (!showSaveSlotInput && saveSlotNameDraft.isBlank()) {
                                                saveSlotNameDraft = "Custom ${savedCustomThemes.size + 1}"
                                            }
                                            savedSlotsExpanded = true
                                            showSaveSlotInput = !showSaveSlotInput
                                        }
                                ) {
                                    Text(
                                        text = "+ Save",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        } else {
                            null
                        }
                    ) {
                        if (showSaveSlotInput) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = saveSlotNameDraft,
                                    onValueChange = { if (it.length <= 24) saveSlotNameDraft = it },
                                    placeholder = { Text("Slot name (e.g. Neon Izzet)", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    enabled = saveSlotNameDraft.trim().isNotEmpty(),
                                    onClick = {
                                        val cleanName = saveSlotNameDraft.trim()
                                        onSaveCustomThemeSlot(cleanName, draftConfig)
                                        statusNote = "Saved slot \"$cleanName\""
                                        saveSlotNameDraft = ""
                                        showSaveSlotInput = false
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Save", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (savedCustomThemes.isEmpty()) {
                            Text(
                                text = "Save your favorite palettes here to swap between them or assign them to specific decks.",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(vertical = 1.dp)
                            ) {
                                items(savedCustomThemes, key = { it.id }) { slot ->
                                    val dotPrimary = if (activeTarget == CustomThemeEditorTarget.MENU) {
                                        Color(slot.config.menuPrimaryHex)
                                    } else {
                                        Color(slot.config.tabletopAccentHex)
                                    }
                                    val dotSecondary = if (activeTarget == CustomThemeEditorTarget.MENU) {
                                        Color(slot.config.menuSecondaryHex)
                                    } else {
                                        Color(slot.config.tabletopSecondaryHex)
                                    }
                                    val dotBg = if (activeTarget == CustomThemeEditorTarget.MENU) {
                                        Color(slot.config.menuBackgroundHex)
                                    } else {
                                        Color(slot.config.tabletopBgHex)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                draftConfig = slot.config
                                                syncSlidersTo(currentSlotColor(slot.config))
                                                statusNote = "Loaded saved slot \"${slot.name}\""
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 8.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(dotBg)
                                                        .border(0.6.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(dotPrimary)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(dotSecondary)
                                                )
                                            }
                                            Text(
                                                text = slot.name,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "×",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        slotPendingDeletion = slot
                                                    }
                                                    .padding(horizontal = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Footer Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            val defaults = CustomThemePaletteConfig()
                            draftConfig = if (activeTarget == CustomThemeEditorTarget.MENU) {
                                draftConfig.copy(
                                    menuPrimaryHex = defaults.menuPrimaryHex,
                                    menuSecondaryHex = defaults.menuSecondaryHex,
                                    menuBackgroundHex = defaults.menuBackgroundHex
                                )
                            } else {
                                draftConfig.copy(
                                    tabletopBgHex = defaults.tabletopBgHex,
                                    tabletopAccentHex = defaults.tabletopAccentHex,
                                    tabletopSecondaryHex = defaults.tabletopSecondaryHex,
                                    playmatPatternOverride = null
                                )
                            }
                            syncSlidersTo(currentSlotColor())
                            statusNote = "Reset to defaults"
                        }
                    ) {
                        Text("Reset")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismiss) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val finalConfig = if (activeTarget == CustomThemeEditorTarget.COMMANDER_BACKDROP) {
                                    draftConfig.copy(useCustomColorsOnImagePlaymat = true)
                                } else {
                                    draftConfig
                                }
                                onApply(activeTarget, finalConfig)
                            }
                        ) {
                            Text(
                                text = when (activeTarget) {
                                    CustomThemeEditorTarget.MENU -> "Apply Menu Theme"
                                    CustomThemeEditorTarget.PLAYMAT -> "Apply Playmat"
                                    CustomThemeEditorTarget.COMMANDER_BACKDROP -> "Apply Cmdr Backdrop"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    val pendingDeleteSlot = slotPendingDeletion
    if (pendingDeleteSlot != null) {
        AlertDialog(
            onDismissRequest = { slotPendingDeletion = null },
            title = {
                Text(
                    text = "Delete Theme \"${pendingDeleteSlot.name}\"?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Permanently remove this saved custom theme preset?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomThemeSlot(pendingDeleteSlot.id)
                        statusNote = "Removed slot \"${pendingDeleteSlot.name}\""
                        slotPendingDeletion = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete Theme", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { slotPendingDeletion = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun MenuThemeSamplePreview(config: CustomThemePaletteConfig) {
    val (scheme, isDark) = remember(config) { buildCustomMenuColorScheme(config) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIVE MENU PREVIEW",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = if (isDark) "Auto Contrast: Light Text" else "Auto Contrast: Dark Text",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = scheme.background,
            border = BorderStroke(1.2.dp, scheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.verticalGradient(
                                    listOf(scheme.surfaceContainerHigh, scheme.surfaceContainerLow)
                                )
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = scheme.primaryContainer
                            ) {
                                Text(
                                    text = "ACTIVE DECK",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = scheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = scheme.secondaryContainer
                            ) {
                                Text(
                                    text = "Code: 8K4P",
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Text(
                            text = "Atraxa, Praetors' Voice",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Commander (EDH) • 100 cards • Ready for tabletop play",
                            fontSize = 11.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = scheme.primary
                            ) {
                                Text(
                                    text = "Launch Match",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = scheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = scheme.surfaceContainer,
                                border = BorderStroke(1.dp, scheme.secondary.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = "Edit Deck",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.secondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaymatThemeSamplePreview(
    config: CustomThemePaletteConfig,
    commanderBackdropUri: String?,
    playmatDimAlpha: Float,
    showCommanderBackdrop: Boolean = false
) {
    val palette = remember(config, showCommanderBackdrop) {
        buildCustomTabletopPalette(
            config = config,
            themeId = if (showCommanderBackdrop) TabletopThemeId.COMMANDER_ART else TabletopThemeId.CUSTOM_COLOR
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (showCommanderBackdrop) {
                    "LIVE COMMANDER BACKDROP PREVIEW"
                } else {
                    "LIVE MATCH PLAYMAT PREVIEW"
                },
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = if (showCommanderBackdrop && commanderBackdropUri.isNullOrBlank()) {
                    "Equip a deck to preview art"
                } else {
                    "Battlefield, HUD & Log Contrast"
                },
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(listOf(palette.bgTop, palette.bgMiddle, palette.bgBottom))
                )
                .border(1.2.dp, palette.outline, RoundedCornerShape(14.dp))
        ) {
            if (showCommanderBackdrop && !commanderBackdropUri.isNullOrBlank()) {
                val artCropUri = remember(commanderBackdropUri) {
                    deriveScryfallArtCropUri(commanderBackdropUri)
                }
                var artCropFailed by remember(commanderBackdropUri) { mutableStateOf(false) }
                if (artCropUri != null && !artCropFailed) {
                    AsyncImage(
                        model = artCropUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(0f, -0.35f),
                        onError = { artCropFailed = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(1.5.dp)
                    )
                } else {
                    AsyncImage(
                        model = commanderBackdropUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(0f, -0.68f),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.38f
                                scaleY = 1.38f
                            }
                            .blur(1.5.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = playmatDimAlpha.coerceIn(0.25f, 0.88f)))
                )
            }
            PlaymatPatternCanvas(palette = palette, modifier = Modifier.fillMaxSize())
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(7.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Mini Phase Rail
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.hudSurface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, palette.outlineVariant),
                    modifier = Modifier
                        .width(34.dp)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.padding(3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = palette.accentPrimaryContainer
                        ) {
                            Text(
                                text = "T3",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.accentPrimary,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "M1",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accentPrimary
                        )
                        Text(
                            text = "CMB",
                            fontSize = 7.5.sp,
                            color = palette.onSurfaceVariant
                        )
                        Text(
                            text = "END",
                            fontSize = 7.5.sp,
                            color = palette.onSurfaceVariant
                        )
                    }
                }

                // Mini Playmat Center
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.playmatSurface.copy(
                        alpha = if (showCommanderBackdrop) 0.58f else 0.86f
                    ),
                    border = BorderStroke(1.dp, palette.accentPrimary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(7.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "BATTLEFIELD",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                                color = palette.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = palette.hudSurfaceContainer,
                                border = BorderStroke(0.8.dp, palette.accentSecondary.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = "T3 • Cast Sol Ring",
                                    fontSize = 8.5.sp,
                                    color = palette.accentSecondary,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = palette.hudSurfaceLow,
                                border = BorderStroke(1.dp, palette.accentPrimary.copy(alpha = 0.7f))
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)) {
                                    Text(
                                        text = "Atraxa",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.onSurface
                                    )
                                    Text(
                                        text = "4/4 • Flying",
                                        fontSize = 8.sp,
                                        color = palette.accentPrimary
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = palette.hudSurfaceLow,
                                border = BorderStroke(0.8.dp, palette.outline)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)) {
                                    Text(
                                        text = "Sol Ring",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.onSurface
                                    )
                                    Text(
                                        text = "Artifact",
                                        fontSize = 8.sp,
                                        color = palette.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Tap cards to act • Long-press to inspect",
                            fontSize = 8.5.sp,
                            color = palette.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Mini Command Hub
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.hudSurface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, palette.outlineVariant),
                    modifier = Modifier
                        .width(68.dp)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "40",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = palette.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = palette.accentPrimary
                        ) {
                            val btnText = if (palette.accentPrimary.luminance() > 0.42f) {
                                Color(0xFF14110E)
                            } else {
                                Color.White
                            }
                            Text(
                                text = "Next Step",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = btnText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "Draw • Untap",
                            fontSize = 8.sp,
                            color = palette.accentSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HsvSaturationValuePad(
    hue: Float,
    saturation: Float,
    value: Float,
    onSatValChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val hueColor = remember(hue) { hsvToColor(hue, 1f, 1f) }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .pointerInput(hue) {
                detectTapGestures { offset ->
                    val newSat = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val newVal = (1f - (offset.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                    onSatValChange(newSat, newVal)
                }
            }
            .pointerInput(hue) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val pos = change.position
                    val newSat = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val newVal = (1f - (pos.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                    onSatValChange(newSat, newVal)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Horizontal white -> pure hue gradient
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.White, hueColor)
                )
            )
            // Vertical transparent -> black gradient
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black)
                )
            )
            // Reticle circle
            val cx = saturation.coerceIn(0f, 1f) * size.width
            val cy = (1f - value.coerceIn(0f, 1f)) * size.height
            drawCircle(
                color = Color.Black.copy(alpha = 0.65f),
                radius = 10.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = Color.White,
                radius = 9.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}

@Composable
private fun HsvHueBar(
    hue: Float,
    onHueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val rainbow = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000)
        )
    }
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val newHue = ((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * 360f)
                        .roundToInt()
                        .toFloat()
                    onHueChange(newHue)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val newHue = ((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * 360f)
                        .roundToInt()
                        .toFloat()
                    onHueChange(newHue)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                brush = Brush.horizontalGradient(rainbow),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
            )
            val cx = (hue.coerceIn(0f, 360f) / 360f) * size.width
            val cy = size.height / 2f
            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = (size.height * 0.44f),
                center = Offset(cx, cy),
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = Color.White,
                radius = (size.height * 0.40f),
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}
