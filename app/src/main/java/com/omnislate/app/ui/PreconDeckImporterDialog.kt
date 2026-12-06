package com.omnislate.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.data.remote.LoadedPreconDeck
import com.omnislate.app.data.remote.MtgjsonPreconRepository
import com.omnislate.app.data.remote.PreconCategory
import com.omnislate.app.data.remote.PreconDeckSummary
import com.omnislate.app.data.remote.SyncProgress
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

private enum class PreconSortMode(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    NAME_ASC("A–Z");

    fun next(): PreconSortMode = when (this) {
        NEWEST -> OLDEST
        OLDEST -> NAME_ASC
        NAME_ASC -> NEWEST
    }
}

private enum class PreconViewMode(val label: String) {
    BOXES("Boxes"),
    LIST("List");

    fun toggle(): PreconViewMode = if (this == BOXES) LIST else BOXES
}

/**
 * Purely factual, non-copyrighted deck stats merged from either a locally cached MTGJSON deck
 * file or an already-saved deck with the matching name.
 */
private data class PreconBoxStats(
    val totalCards: Int,
    val playableCards: Int,
    val sideboardCards: Int,
    val colorIdentity: List<String>,
    val commanderLabel: String?,
    val spotlightCardName: String?,
    val spotlightArtCropUri: String?,
    val fallbackCardImageUri: String?,
    val creatureCount: Int,
    val spellCount: Int,
    val artifactEnchantmentCount: Int,
    val landCount: Int,
    val averageManaValue: Float,
    val uniqueCardCount: Int,
    val fromDiskCache: Boolean
) {
    val hasArtwork: Boolean
        get() = !spotlightArtCropUri.isNullOrBlank() || !fallbackCardImageUri.isNullOrBlank()

    val hasComposition: Boolean
        get() = (creatureCount + spellCount + artifactEnchantmentCount + landCount) > 0

    val exactCountLabel: String
        get() = if (sideboardCards > 0) {
            "$playableCards + $sideboardCards SB"
        } else {
            "$totalCards cards"
        }
}

private data class ProceduralBoxPalette(
    val lidTop: Color,
    val faceTop: Color,
    val faceMid: Color,
    val faceBottom: Color,
    val accent: Color
)

private val SET_BOX_PALETTES = listOf(
    ProceduralBoxPalette(Color(0xFF2C261D), Color(0xFF3E311D), Color(0xFF1F1A14), Color(0xFF0B0E16), Color(0xFFF5B041)),
    ProceduralBoxPalette(Color(0xFF1A2A3B), Color(0xFF1C3B57), Color(0xFF122133), Color(0xFF0A0F18), Color(0xFF38BDF8)),
    ProceduralBoxPalette(Color(0xFF1B2E28), Color(0xFF1A4335), Color(0xFF112620), Color(0xFF0A1016), Color(0xFF34D399)),
    ProceduralBoxPalette(Color(0xFF2F1E28), Color(0xFF472133), Color(0xFF26141F), Color(0xFF0D0D16), Color(0xFFFB7185)),
    ProceduralBoxPalette(Color(0xFF262038), Color(0xFF362859), Color(0xFF1C1730), Color(0xFF0B0D18), Color(0xFFA78BFA)),
    ProceduralBoxPalette(Color(0xFF2E221B), Color(0xFF4A2E1C), Color(0xFF261913), Color(0xFF0D0F16), Color(0xFFFB923C)),
    ProceduralBoxPalette(Color(0xFF192D32), Color(0xFF1B444E), Color(0xFF11262D), Color(0xFF090F17), Color(0xFF2DD4BF)),
    ProceduralBoxPalette(Color(0xFF222738), Color(0xFF2C3654), Color(0xFF171D2E), Color(0xFF0A0E17), Color(0xFF818CF8))
)

private val COLOR_COMP_CREATURE = Color(0xFF34D399)
private val COLOR_COMP_SPELL = Color(0xFF38BDF8)
private val COLOR_COMP_ART_ENCH = Color(0xFFF5B041)
private val COLOR_COMP_LAND = Color(0xFF94A3B8)

private fun tintForColorCode(symbol: String): Color = when (symbol.trim().uppercase(Locale.US)) {
    "W" -> Color(0xFFD6C38E)
    "U" -> Color(0xFF38BDF8)
    "B" -> Color(0xFFA78BFA)
    "R" -> Color(0xFFF87171)
    "G" -> Color(0xFF34D399)
    else -> Color(0xFF94A3B8)
}

private fun darkenToward(color: Color, factor: Float, base: Color = Color(0xFF0B101A)): Color =
    Color(
        red = base.red + (color.red - base.red) * factor,
        green = base.green + (color.green - base.green) * factor,
        blue = base.blue + (color.blue - base.blue) * factor,
        alpha = 1f
    )

private fun resolveBoxPalette(
    deck: PreconDeckSummary,
    stats: PreconBoxStats?
): ProceduralBoxPalette {
    val colors = stats?.colorIdentity?.filter { it.isNotBlank() }.orEmpty()
    if (colors.isNotEmpty()) {
        val primary = tintForColorCode(colors.first())
        val secondary = if (colors.size >= 2) tintForColorCode(colors.last()) else primary
        return ProceduralBoxPalette(
            lidTop = darkenToward(primary, 0.24f, Color(0xFF151B27)),
            faceTop = darkenToward(primary, 0.36f, Color(0xFF111826)),
            faceMid = darkenToward(secondary, 0.22f, Color(0xFF0E1420)),
            faceBottom = Color(0xFF090D16),
            accent = primary
        )
    }
    val hash = abs("${deck.code.uppercase(Locale.US)}:${deck.category?.name.orEmpty()}".hashCode())
    return SET_BOX_PALETTES[hash % SET_BOX_PALETTES.size]
}

private fun resolvePreconBoxStats(
    cached: LoadedPreconDeck?,
    saved: SavedDeck?
): PreconBoxStats? {
    if (cached != null) {
        return PreconBoxStats(
            totalCards = cached.totalCardCount,
            playableCards = cached.playableCardCount,
            sideboardCards = cached.sideboardCount,
            colorIdentity = cached.colorIdentity,
            commanderLabel = cached.commanderNames.takeIf { it.isNotEmpty() }?.joinToString(" & "),
            spotlightCardName = cached.spotlightCardName ?: cached.commanderNames.firstOrNull(),
            spotlightArtCropUri = cached.spotlightArtCropUri,
            fallbackCardImageUri = saved?.effectiveCoverImageUri,
            creatureCount = cached.creatureCount,
            spellCount = cached.spellCount,
            artifactEnchantmentCount = cached.artifactEnchantmentCount,
            landCount = cached.landCount,
            averageManaValue = cached.averageManaValue,
            uniqueCardCount = cached.uniqueCardCount,
            fromDiskCache = true
        )
    }
    if (saved != null) {
        return PreconBoxStats(
            totalCards = saved.cardCount,
            playableCards = (saved.cardCount - saved.sideboardCount).coerceAtLeast(0),
            sideboardCards = saved.sideboardCount,
            colorIdentity = saved.colorIdentity,
            commanderLabel = saved.commanderName?.takeIf { it.isNotBlank() },
            spotlightCardName = saved.coverCardName ?: saved.commanderName,
            spotlightArtCropUri = null,
            fallbackCardImageUri = saved.effectiveCoverImageUri,
            creatureCount = saved.creatureCount,
            spellCount = saved.spellCount,
            artifactEnchantmentCount = saved.artifactEnchantmentCount,
            landCount = saved.landCount,
            averageManaValue = saved.averageCmc,
            uniqueCardCount = 0,
            fromDiskCache = false
        )
    }
    return null
}

@Composable
fun PreconImporterModalHost(
    viewModel: MainViewModel,
    initialCategory: PreconCategory = PreconCategory.COMMANDER,
    onDismiss: () -> Unit,
    onImported: ((String) -> Unit)? = null
) {
    val catalog by viewModel.preconCatalog.collectAsStateWithLifecycle()
    val catalogDate by viewModel.preconCatalogDate.collectAsStateWithLifecycle()
    val isLoadingCatalog by viewModel.isLoadingPreconCatalog.collectAsStateWithLifecycle()
    val catalogError by viewModel.preconCatalogError.collectAsStateWithLifecycle()
    val setNames by viewModel.preconSetNames.collectAsStateWithLifecycle()
    val cachedDecks by viewModel.cachedPreconDecks.collectAsStateWithLifecycle()
    val isImportingDeck by viewModel.isImportingDeck.collectAsStateWithLifecycle()
    val savedDecks by viewModel.savedDecks.collectAsStateWithLifecycle()
    val cardCount by viewModel.cardCount.collectAsStateWithLifecycle()
    val syncProgress by viewModel.syncProgress.collectAsStateWithLifecycle()

    val isSyncingOracle = syncProgress is SyncProgress.FetchingMetadata ||
        syncProgress is SyncProgress.Streaming ||
        syncProgress is SyncProgress.RebuildingSearchIndex
    val savedDecksByNameLower = remember(savedDecks) {
        savedDecks.associateBy { it.name.trim().lowercase(Locale.US) }
    }

    PreconDeckImporterDialog(
        catalog = catalog,
        catalogDate = catalogDate,
        setNamesByCode = setNames,
        cachedDecksByFileName = cachedDecks,
        isLoadingCatalog = isLoadingCatalog,
        catalogError = catalogError,
        isImportingDeck = isImportingDeck,
        savedDecksByNameLower = savedDecksByNameLower,
        oracleCardCount = cardCount,
        isSyncingOracle = isSyncingOracle,
        initialCategory = initialCategory,
        onLoadCatalog = viewModel::loadPreconCatalog,
        onPrefetchDeck = viewModel::prefetchPreconDeckMetadata,
        onPreviewDeck = viewModel::previewPreconDeck,
        onImportDeck = { summary, preloaded, onResult ->
            viewModel.importPreconDeck(
                summary = summary,
                preloaded = preloaded
            ) { success, message ->
                onResult(success, message)
                if (success) {
                    onImported?.invoke(message)
                    onDismiss()
                }
            }
        },
        onStartOracleSync = viewModel::startOracleSync,
        onDismiss = onDismiss
    )
}

@Composable
fun PreconDeckImporterDialog(
    catalog: List<PreconDeckSummary>,
    catalogDate: String?,
    setNamesByCode: Map<String, String>,
    cachedDecksByFileName: Map<String, LoadedPreconDeck>,
    isLoadingCatalog: Boolean,
    catalogError: String?,
    isImportingDeck: Boolean,
    savedDecksByNameLower: Map<String, SavedDeck>,
    oracleCardCount: Int,
    isSyncingOracle: Boolean,
    initialCategory: PreconCategory = PreconCategory.COMMANDER,
    onLoadCatalog: (forceRefresh: Boolean) -> Unit,
    onPrefetchDeck: (PreconDeckSummary) -> Unit = {},
    onPreviewDeck: suspend (PreconDeckSummary) -> Result<LoadedPreconDeck>,
    onImportDeck: (
        summary: PreconDeckSummary,
        preloaded: LoadedPreconDeck?,
        onResult: (Boolean, String) -> Unit
    ) -> Unit,
    onStartOracleSync: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryName by rememberSaveable(initialCategory) {
        mutableStateOf(initialCategory.name)
    }
    var sortModeName by rememberSaveable { mutableStateOf(PreconSortMode.NEWEST.name) }
    var viewModeName by rememberSaveable { mutableStateOf(PreconViewMode.BOXES.name) }
    var hideCollectorDupes by rememberSaveable { mutableStateOf(true) }
    var inlineImportError by remember { mutableStateOf<String?>(null) }

    var previewTarget by remember { mutableStateOf<PreconDeckSummary?>(null) }
    var previewOpenedFromRandom by remember { mutableStateOf(false) }

    val selectedCategory = PreconCategory.entries.firstOrNull { it.name == selectedCategoryName }
        ?: PreconCategory.COMMANDER
    val sortMode = PreconSortMode.entries.firstOrNull { it.name == sortModeName }
        ?: PreconSortMode.NEWEST
    val viewMode = PreconViewMode.entries.firstOrNull { it.name == viewModeName }
        ?: PreconViewMode.BOXES

    LaunchedEffect(Unit) {
        onLoadCatalog(false)
    }

    val dedupedCatalog = remember(catalog, hideCollectorDupes) {
        if (hideCollectorDupes) {
            MtgjsonPreconRepository.filterCollectorEditionDuplicates(catalog)
        } else {
            catalog
        }
    }

    val collectorDupeCount = remember(catalog) {
        catalog.size - MtgjsonPreconRepository.filterCollectorEditionDuplicates(catalog).size
    }

    val categoryCounts = remember(dedupedCatalog) {
        val counts = mutableMapOf<PreconCategory, Int>()
        counts[PreconCategory.ALL] = dedupedCatalog.size
        for (deck in dedupedCatalog) {
            val cat = deck.category ?: continue
            counts[cat] = (counts[cat] ?: 0) + 1
        }
        counts
    }

    val filteredDecks = remember(
        dedupedCatalog,
        setNamesByCode,
        cachedDecksByFileName,
        selectedCategory,
        searchQuery,
        sortMode
    ) {
        val tokens = searchQuery.trim().lowercase(Locale.US)
            .split(Regex("""\s+"""))
            .filter { it.isNotEmpty() }

        val matched = dedupedCatalog.filter { deck ->
            val categoryOk = selectedCategory == PreconCategory.ALL ||
                deck.category == selectedCategory
            if (!categoryOk) return@filter false
            if (tokens.isEmpty()) return@filter true
            val fullSetName = setNamesByCode[deck.code.uppercase(Locale.US)].orEmpty()
            val cachedCmdr = cachedDecksByFileName[deck.fileName]
                ?.commanderNames
                ?.joinToString(" ")
                .orEmpty()
            val haystack = "${deck.name} ${deck.code} $fullSetName ${deck.releaseDate} ${deck.type} $cachedCmdr"
                .lowercase(Locale.US)
            tokens.all { token -> haystack.contains(token) }
        }

        when (sortMode) {
            PreconSortMode.NEWEST -> matched.sortedWith(
                compareByDescending<PreconDeckSummary> { it.releaseDate }
                    .thenBy { it.code.uppercase(Locale.US) }
                    .thenBy { it.name.lowercase(Locale.US) }
            )
            PreconSortMode.OLDEST -> matched.sortedWith(
                compareBy<PreconDeckSummary> { it.releaseDate.ifBlank { "9999" } }
                    .thenBy { it.code.uppercase(Locale.US) }
                    .thenBy { it.name.lowercase(Locale.US) }
            )
            PreconSortMode.NAME_ASC -> matched.sortedWith(
                compareBy<PreconDeckSummary> { it.name.lowercase(Locale.US) }
                    .thenByDescending { it.releaseDate }
            )
        }
    }

    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val tabsScrollState = rememberScrollState()
    LaunchedEffect(selectedCategory, sortMode, searchQuery, viewMode) {
        if (viewMode == PreconViewMode.BOXES && gridState.firstVisibleItemIndex > 0) {
            gridState.scrollToItem(0)
        } else if (viewMode == PreconViewMode.LIST && listState.firstVisibleItemIndex > 0) {
            listState.scrollToItem(0)
        }
    }

    Dialog(
        onDismissRequest = { if (!isImportingDeck) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val gridColumns = when {
                maxWidth >= 820.dp -> 4
                maxWidth >= 560.dp -> 3
                else -> 2
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
                tonalElevation = 8.dp,
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth(0.96f)
                    .widthIn(max = 900.dp)
                    .fillMaxHeight(0.92f)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f)
                                    )
                                )
                            )
                            .padding(start = 16.dp, end = 8.dp, top = 11.dp, bottom = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = ArenaIcons.Crown,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Precon Deck Importer",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = when {
                                    dedupedCatalog.isNotEmpty() && !catalogDate.isNullOrBlank() -> String.format(
                                        Locale.US,
                                        "%,d preconstructed decks • Updated %s",
                                        dedupedCatalog.size,
                                        catalogDate
                                    )
                                    dedupedCatalog.isNotEmpty() -> String.format(
                                        Locale.US,
                                        "%,d preconstructed decks",
                                        dedupedCatalog.size
                                    )
                                    isLoadingCatalog -> "Fetching decklist index..."
                                    else -> "Browse ready-to-play preconstructed decks"
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onLoadCatalog(true) },
                                enabled = !isLoadingCatalog && !isImportingDeck
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Refresh,
                                    contentDescription = "Refresh precon catalog",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                enabled = !isImportingDeck
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Close,
                                    contentDescription = "Close precon importer",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (isLoadingCatalog && catalog.isNotEmpty()) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                        )
                    } else {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    }

                    // Search, filter chips, sort, view mode & random controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        if (oracleCardCount == 0) {
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = ArenaIcons.Database,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (isSyncingOracle) {
                                            "Local card DB is syncing — full card metadata populates once complete."
                                        } else {
                                            "Local card DB isn't synced yet. Sync it so imported cards resolve completely."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!isSyncingOracle) {
                                        TextButton(
                                            onClick = onStartOracleSync,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.height(26.dp)
                                        ) {
                                            Text(
                                                text = "Sync DB",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        inlineImportError?.let { err ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = ArenaIcons.Close,
                                        contentDescription = "Dismiss error",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier
                                            .size(15.dp)
                                            .clickable { inlineImportError = null }
                                    )
                                }
                            }
                        }

                        if (catalogError != null && catalog.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Showing cached index — $catalogError",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = "Search deck, set name, code (BLC, MH3), or year...",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = ArenaIcons.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = ArenaIcons.Close,
                                            contentDescription = "Clear search",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Category filter pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScrollWithIndicator(
                                    state = tabsScrollState,
                                    thickness = 2.dp,
                                    thumbColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                )
                                .padding(bottom = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PreconCategory.entries.forEach { category ->
                                val isSelected = category == selectedCategory
                                val count = categoryCounts[category] ?: 0
                                Surface(
                                    onClick = { selectedCategoryName = category.name },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.2.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    )
                                ) {
                                    Text(
                                        text = if (dedupedCatalog.isNotEmpty()) {
                                            "${category.label} ($count)"
                                        } else {
                                            category.label
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        // Count, View toggle, Sort & Random bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (catalog.isEmpty()) {
                                    "Tap any box for stats & list"
                                } else {
                                    String.format(
                                        Locale.US,
                                        "%,d deck%s",
                                        filteredDecks.size,
                                        if (filteredDecks.size == 1) "" else "s"
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = { viewModeName = viewMode.toggle().name },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (viewMode == PreconViewMode.BOXES) {
                                                ArenaIcons.SpreadGrid
                                            } else {
                                                ArenaIcons.Menu
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = viewMode.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { sortModeName = sortMode.next().name },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = sortMode.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    onClick = {
                                        if (filteredDecks.isNotEmpty() && !isImportingDeck) {
                                            previewOpenedFromRandom = true
                                            previewTarget = filteredDecks.random()
                                        }
                                    },
                                    enabled = filteredDecks.isNotEmpty() && !isImportingDeck,
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                                    )
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = ArenaIcons.Dice,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "Random",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    // Body
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        when {
                            catalog.isEmpty() && isLoadingCatalog -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                                ) {
                                    ArenaCardOrbitLoader(
                                        kind = AppLoadingKind.DECK,
                                        size = 56.dp
                                    )
                                    Text(
                                        text = "Loading Precon Deck Index...",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Fetching MTGJSON's factual deck index (cached locally afterward for instant browsing).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            catalog.isEmpty() && catalogError != null -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                                ) {
                                    Icon(
                                        imageVector = ArenaIcons.Globe,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = "Couldn't Load Precon Index",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = catalogError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(onClick = { onLoadCatalog(true) }) {
                                        Icon(
                                            imageVector = ArenaIcons.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Retry", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            filteredDecks.isEmpty() -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
                                ) {
                                    Text(
                                        text = "No matching precons found",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Try clearing your search or switching to the All tab.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (searchQuery.isNotEmpty() || selectedCategory != PreconCategory.ALL) {
                                        OutlinedButton(
                                            onClick = {
                                                searchQuery = ""
                                                selectedCategoryName = PreconCategory.ALL.name
                                            }
                                        ) {
                                            Text("Reset Filters", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            viewMode == PreconViewMode.BOXES -> {
                                LazyVerticalGrid(
                                    state = gridState,
                                    columns = GridCells.Fixed(gridColumns),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(
                                        items = filteredDecks,
                                        key = { it.fileName }
                                    ) { deck ->
                                        val savedMatch = savedDecksByNameLower[deck.name.trim().lowercase(Locale.US)]
                                        val cachedMatch = cachedDecksByFileName[deck.fileName]
                                        val needsPrefetch = cachedMatch == null ||
                                            cachedMatch.schemaVersion < LoadedPreconDeck.CURRENT_SCHEMA_VERSION
                                        if (needsPrefetch) {
                                            LaunchedEffect(deck.fileName) {
                                                delay(120L)
                                                onPrefetchDeck(deck)
                                            }
                                        }
                                        val stats = resolvePreconBoxStats(cachedMatch, savedMatch)
                                        val fullSetName = setNamesByCode[deck.code.uppercase(Locale.US)]
                                        PreconDeckBoxCard(
                                            deck = deck,
                                            setName = fullSetName,
                                            stats = stats,
                                            isAlreadySaved = savedMatch != null,
                                            enabled = !isImportingDeck,
                                            onPreview = {
                                                previewOpenedFromRandom = false
                                                previewTarget = deck
                                            },
                                            onImport = {
                                                inlineImportError = null
                                                onImportDeck(deck, cachedMatch) { success, msg ->
                                                    if (!success) inlineImportError = msg
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            else -> {
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(
                                        items = filteredDecks,
                                        key = { it.fileName }
                                    ) { deck ->
                                        val savedMatch = savedDecksByNameLower[deck.name.trim().lowercase(Locale.US)]
                                        val cachedMatch = cachedDecksByFileName[deck.fileName]
                                        val needsPrefetch = cachedMatch == null ||
                                            cachedMatch.schemaVersion < LoadedPreconDeck.CURRENT_SCHEMA_VERSION
                                        if (needsPrefetch) {
                                            LaunchedEffect(deck.fileName) {
                                                delay(120L)
                                                onPrefetchDeck(deck)
                                            }
                                        }
                                        val stats = resolvePreconBoxStats(cachedMatch, savedMatch)
                                        val fullSetName = setNamesByCode[deck.code.uppercase(Locale.US)]
                                        PreconDeckListRow(
                                            deck = deck,
                                            setName = fullSetName,
                                            stats = stats,
                                            isAlreadySaved = savedMatch != null,
                                            enabled = !isImportingDeck,
                                            onPreview = {
                                                previewOpenedFromRandom = false
                                                previewTarget = deck
                                            },
                                            onImport = {
                                                inlineImportError = null
                                                onImportDeck(deck, cachedMatch) { success, msg ->
                                                    if (!success) inlineImportError = msg
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                    // Footer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Deck index via MTGJSON • Set names & card art via Scryfall",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (collectorDupeCount > 0 &&
                                (selectedCategory == PreconCategory.COMMANDER || selectedCategory == PreconCategory.ALL)
                            ) {
                                Text(
                                    text = if (hideCollectorDupes) {
                                        "Show $collectorDupeCount Collector's Edition copies ›"
                                    } else {
                                        "Hide duplicate Collector's Editions ›"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { hideCollectorDupes = !hideCollectorDupes }
                                        .padding(vertical = 1.dp)
                                )
                            }
                        }
                        TextButton(
                            onClick = onDismiss,
                            enabled = !isImportingDeck
                        ) {
                            Text("Close", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    val activePreview = previewTarget
    if (activePreview != null) {
        val fullSetName = setNamesByCode[activePreview.code.uppercase(Locale.US)]
        PreconDeckPreviewDialog(
            summary = activePreview,
            setName = fullSetName,
            initialCachedDeck = cachedDecksByFileName[activePreview.fileName],
            isAlreadySaved = activePreview.name.trim().lowercase(Locale.US) in savedDecksByNameLower,
            isImportingDeck = isImportingDeck,
            canReroll = previewOpenedFromRandom && filteredDecks.size > 1,
            onLoadPreview = { onPreviewDeck(activePreview) },
            onReroll = {
                val alternatives = filteredDecks.filter { it.fileName != activePreview.fileName }
                previewTarget = (alternatives.ifEmpty { filteredDecks }).random()
            },
            onImport = { loaded ->
                inlineImportError = null
                onImportDeck(activePreview, loaded) { success, msg ->
                    if (success) {
                        previewTarget = null
                    } else {
                        inlineImportError = msg
                        previewTarget = null
                    }
                }
            },
            onDismiss = { previewTarget = null }
        )
    }
}

/**
 * Sculpted 3D deck box matching `ArenaDeckBoxCard` in Saved Decks: trapezoidal thumb-notch lid,
 * centered commander / spotlight card artwork fetched via Scryfall (with a procedural geometric
 * crest fallback while loading or offline), app `ManaSymbolPip` badges, and factual deck metadata
 * (no flavor text or marketing copy).
 */
@Composable
private fun PreconDeckBoxCard(
    deck: PreconDeckSummary,
    setName: String?,
    stats: PreconBoxStats?,
    isAlreadySaved: Boolean,
    enabled: Boolean,
    onPreview: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = remember(deck.code, deck.category, stats?.colorIdentity) {
        resolveBoxPalette(deck, stats)
    }
    val borderColor = when {
        isAlreadySaved -> MaterialTheme.colorScheme.primary
        stats != null -> palette.accent.copy(alpha = 0.72f)
        else -> palette.accent.copy(alpha = 0.42f)
    }
    val cleanCode = deck.code.uppercase(Locale.US).ifBlank { "MTG" }
    val displaySetName = setName?.takeIf { it.isNotBlank() } ?: "Set $cleanCode"

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0E1420),
        border = BorderStroke(
            width = if (isAlreadySaved) 1.6.dp else 1.dp,
            color = borderColor
        ),
        shadowElevation = if (isAlreadySaved) 7.dp else 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onPreview)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Sculpted Deck Box Top Lid with Centered Thumb-Notch Cutout (matching Saved Decks)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(15.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(palette.lidTop, Color(0xFF101624))
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    drawLine(
                        color = palette.accent.copy(alpha = if (isAlreadySaved) 0.75f else 0.45f),
                        start = Offset(0f, 1.dp.toPx()),
                        end = Offset(w, 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                    val notchHalfW = 17.dp.toPx()
                    val notchDepth = 6.5.dp.toPx()
                    val cx = w * 0.5f
                    val seamPath = Path().apply {
                        moveTo(0f, h - 1f)
                        lineTo(cx - notchHalfW, h - 1f)
                        lineTo(cx - notchHalfW * 0.65f, h - notchDepth)
                        lineTo(cx + notchHalfW * 0.65f, h - notchDepth)
                        lineTo(cx + notchHalfW, h - 1f)
                        lineTo(w, h - 1f)
                    }
                    drawPath(
                        path = seamPath,
                        color = Color.Black.copy(alpha = 0.78f),
                        style = Stroke(width = 1.7.dp.toPx())
                    )
                    val notchFill = Path().apply {
                        moveTo(cx - notchHalfW, h)
                        lineTo(cx - notchHalfW * 0.65f, h - notchDepth)
                        lineTo(cx + notchHalfW * 0.65f, h - notchDepth)
                        lineTo(cx + notchHalfW, h)
                        close()
                    }
                    drawPath(path = notchFill, color = Color(0xFF070B12))
                }
            }

            // 2. Deck Box Front Face: Centered Commander Art Window (procedural crest while loading)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.08f)
                    .clip(RoundedCornerShape(0.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(palette.faceTop, palette.faceMid, palette.faceBottom)
                        )
                    )
            ) {
                // Procedural geometric crest + diagonal micro-hatch texture (fallback & loading state)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val step = 12.dp.toPx()
                    var x = -h
                    while (x < w + h) {
                        drawLine(
                            color = palette.accent.copy(alpha = 0.055f),
                            start = Offset(x, 0f),
                            end = Offset(x + h * 0.65f, h),
                            strokeWidth = 0.8.dp.toPx()
                        )
                        x += step
                    }

                    val emblemCenter = Offset(w * 0.5f, h * 0.34f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.accent.copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            center = emblemCenter,
                            radius = w * 0.42f
                        ),
                        radius = w * 0.42f,
                        center = emblemCenter
                    )

                    val rOuter = 26.dp.toPx()
                    val rInner = 21.dp.toPx()
                    val outerDiamond = Path().apply {
                        moveTo(emblemCenter.x, emblemCenter.y - rOuter)
                        lineTo(emblemCenter.x + rOuter * 1.18f, emblemCenter.y)
                        lineTo(emblemCenter.x, emblemCenter.y + rOuter)
                        lineTo(emblemCenter.x - rOuter * 1.18f, emblemCenter.y)
                        close()
                    }
                    val innerDiamond = Path().apply {
                        moveTo(emblemCenter.x, emblemCenter.y - rInner)
                        lineTo(emblemCenter.x + rInner * 1.18f, emblemCenter.y)
                        lineTo(emblemCenter.x, emblemCenter.y + rInner)
                        lineTo(emblemCenter.x - rInner * 1.18f, emblemCenter.y)
                        close()
                    }
                    drawPath(
                        path = outerDiamond,
                        color = palette.accent.copy(alpha = 0.32f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                    drawPath(
                        path = innerDiamond,
                        color = Color.White.copy(alpha = 0.14f),
                        style = Stroke(width = 0.7.dp.toPx())
                    )
                }

                // Pure typographic set code monogram shown while commander art loads or offline
                if (stats?.hasArtwork != true) {
                    Text(
                        text = cleanCode,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 42.dp)
                    )
                }

                // Centered Commander / Spotlight Card Artwork
                val artCropUri = stats?.spotlightArtCropUri
                val fallbackCardUri = stats?.fallbackCardImageUri
                if (!artCropUri.isNullOrBlank()) {
                    AsyncImage(
                        model = artCropUri,
                        contentDescription = stats?.spotlightCardName ?: deck.name,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (!fallbackCardUri.isNullOrBlank()) {
                    AsyncImage(
                        model = fallbackCardUri,
                        contentDescription = stats?.spotlightCardName ?: deck.name,
                        contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(0f, -0.92f),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.52f
                                scaleY = 1.52f
                            }
                    )
                }

                // Top lid drop-shadow for 3D box depth
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.68f), Color.Transparent)
                            )
                        )
                )

                // Bottom scrim for sharp nameplate legibility over artwork
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.62f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xAA080D17),
                                    Color(0xF2080D17)
                                )
                            )
                        )
                )

                // Top-Left Format + Set Code + Saved Status Pills
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = Color(0xCC0B111E),
                        border = BorderStroke(0.7.dp, palette.accent.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = deck.formatShortBadge,
                            fontSize = 7.8.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 4.5.dp, vertical = 1.5.dp)
                        )
                    }
                    if (stats?.hasArtwork == true) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = Color(0xBA0B101B),
                            border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.22f))
                        ) {
                            Text(
                                text = cleanCode,
                                fontSize = 7.6.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE2E8F0),
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.5.dp)
                            )
                        }
                    }
                    if (isAlreadySaved) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.94f)
                        ) {
                            Text(
                                text = "SAVED",
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 4.5.dp, vertical = 1.5.dp)
                            )
                        }
                    }
                }

                // Top-Right Release Year Pill
                if (deck.releaseYear.length == 4) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = Color(0xBA0B101B),
                        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = deck.releaseYear,
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE2E8F0),
                            modifier = Modifier.padding(horizontal = 4.5.dp, vertical = 1.5.dp)
                        )
                    }
                }

                // Floating Centered Nameplate
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (stats != null && stats.colorIdentity.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            stats.colorIdentity.forEach { sym ->
                                ManaSymbolPip(symbol = sym, size = 15.dp)
                            }
                        }
                    } else if (deck.type.isNotBlank()) {
                        Text(
                            text = deck.type.uppercase(Locale.US),
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                            color = palette.accent.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    Text(
                        text = deck.name,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 14.5.sp,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.92f),
                                offset = Offset(0f, 1.5f),
                                blurRadius = 4f
                            )
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        minLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = displaySetName,
                        fontSize = 9.2.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFCBD5E1),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 3. Factual Metadata & Composition Strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0C121E))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = deck.formattedReleaseDate.ifBlank { "Release N/A" },
                        fontSize = 8.7.sp,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${deck.suggestedPlayFormat.defaultStartingLife} life • ${deck.structureLabel}",
                        fontSize = 8.3.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFCBD5E1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (stats != null) {
                    val mvText = if (stats.averageManaValue > 0f) {
                        String.format(Locale.US, " • MV %.1f", stats.averageManaValue)
                    } else {
                        ""
                    }
                    Text(
                        text = "${stats.exactCountLabel}$mvText",
                        fontSize = 9.2.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stats.commanderLabel?.let { "Cmdr: $it" }
                            ?: if (stats.uniqueCardCount > 0) "${stats.uniqueCardCount} unique cards" else deck.type,
                        fontSize = 8.4.sp,
                        color = if (stats.commanderLabel != null) palette.accent else Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (stats.hasComposition) {
                        DeckCompositionBar(
                            creatures = stats.creatureCount,
                            spells = stats.spellCount,
                            artEnch = stats.artifactEnchantmentCount,
                            lands = stats.landCount,
                            height = 4.dp
                        )
                        Text(
                            text = "${stats.creatureCount}Cr · ${stats.spellCount}Sp · ${stats.artifactEnchantmentCount}A/E · ${stats.landCount}L",
                            fontSize = 7.7.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF94A3B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                        )
                        Text(
                            text = "Tap Details for full list",
                            fontSize = 7.7.sp,
                            color = Color(0xFF64748B),
                            maxLines = 1
                        )
                    }
                } else {
                    Text(
                        text = "${deck.typicalSizeLabel} • ${deck.suggestedPlayFormat.shortLabel}",
                        fontSize = 9.2.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE2E8F0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Code: $cleanCode",
                        fontSize = 8.4.sp,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                    Text(
                        text = "Loading art & deck stats...",
                        fontSize = 7.7.sp,
                        color = Color(0xFF64748B),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 4. Compact Bottom Action Tray (matching ArenaDeckBoxCard)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF101726))
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onPreview,
                    enabled = enabled,
                    shape = RoundedCornerShape(7.dp),
                    color = Color(0xFF182235),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .weight(0.85f)
                        .height(27.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Details",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE2E8F0),
                            maxLines = 1
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onImport,
                    enabled = enabled,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(27.dp),
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Download,
                        contentDescription = null,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = if (isAlreadySaved) "Update" else "Import",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PreconDeckListRow(
    deck: PreconDeckSummary,
    setName: String?,
    stats: PreconBoxStats?,
    isAlreadySaved: Boolean,
    enabled: Boolean,
    onPreview: () -> Unit,
    onImport: () -> Unit
) {
    val palette = remember(deck.code, deck.category, stats?.colorIdentity) {
        resolveBoxPalette(deck, stats)
    }
    val cleanCode = deck.code.uppercase(Locale.US).ifBlank { "MTG" }
    val displaySet = setName?.takeIf { it.isNotBlank() } ?: "Set $cleanCode"

    Surface(
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (isAlreadySaved) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .clickable(enabled = enabled, onClick = onPreview)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = palette.faceTop,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                modifier = Modifier.size(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    val rowArtCrop = stats?.spotlightArtCropUri
                    val rowFallbackArt = stats?.fallbackCardImageUri
                    if (!rowArtCrop.isNullOrBlank()) {
                        AsyncImage(
                            model = rowArtCrop,
                            contentDescription = stats?.spotlightCardName ?: deck.name,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(Color(0xC8080D17))
                                .padding(vertical = 1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cleanCode,
                                fontSize = 7.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    } else if (!rowFallbackArt.isNullOrBlank()) {
                        AsyncImage(
                            model = rowFallbackArt,
                            contentDescription = stats?.spotlightCardName ?: deck.name,
                            contentScale = ContentScale.Crop,
                            alignment = BiasAlignment(0f, -0.92f),
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = 1.52f
                                    scaleY = 1.52f
                                }
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = cleanCode,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.accent,
                                maxLines = 1
                            )
                            if (deck.releaseYear.length == 4) {
                                Text(
                                    text = deck.releaseYear,
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFFCBD5E1),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = deck.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isAlreadySaved) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "✓ Saved",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "$displaySet • ${deck.type}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (stats != null && stats.colorIdentity.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            stats.colorIdentity.forEach { sym ->
                                ManaSymbolPip(symbol = sym, size = 14.dp)
                            }
                        }
                    }
                    val detailText = if (stats != null) {
                        val mv = if (stats.averageManaValue > 0f) {
                            String.format(Locale.US, " • MV %.1f", stats.averageManaValue)
                        } else {
                            ""
                        }
                        "${stats.exactCountLabel}$mv • ${deck.formattedReleaseDate}"
                    } else {
                        "${deck.typicalSizeLabel} • ${deck.suggestedPlayFormat.defaultStartingLife} life • ${deck.formattedReleaseDate}"
                    }
                    Text(
                        text = detailText,
                        fontSize = 9.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FilledTonalButton(
                onClick = onImport,
                enabled = enabled,
                shape = RoundedCornerShape(9.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier.height(33.dp)
            ) {
                Icon(
                    imageVector = ArenaIcons.Download,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isAlreadySaved) "Update" else "Import",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DeckCompositionBar(
    creatures: Int,
    spells: Int,
    artEnch: Int,
    lands: Int,
    height: Dp = 5.dp,
    modifier: Modifier = Modifier
) {
    val total = (creatures + spells + artEnch + lands).coerceAtLeast(1)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.10f)),
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        if (creatures > 0) {
            Box(
                modifier = Modifier
                    .weight(creatures.toFloat() / total)
                    .fillMaxHeight()
                    .background(COLOR_COMP_CREATURE)
            )
        }
        if (spells > 0) {
            Box(
                modifier = Modifier
                    .weight(spells.toFloat() / total)
                    .fillMaxHeight()
                    .background(COLOR_COMP_SPELL)
            )
        }
        if (artEnch > 0) {
            Box(
                modifier = Modifier
                    .weight(artEnch.toFloat() / total)
                    .fillMaxHeight()
                    .background(COLOR_COMP_ART_ENCH)
            )
        }
        if (lands > 0) {
            Box(
                modifier = Modifier
                    .weight(lands.toFloat() / total)
                    .fillMaxHeight()
                    .background(COLOR_COMP_LAND)
            )
        }
    }
}

@Composable
private fun CompositionStatChip(
    label: String,
    count: Int,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.8.dp, dotColor.copy(alpha = 0.42f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = count.toString(),
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = label,
                fontSize = 8.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreconDeckPreviewDialog(
    summary: PreconDeckSummary,
    setName: String?,
    initialCachedDeck: LoadedPreconDeck?,
    isAlreadySaved: Boolean,
    isImportingDeck: Boolean,
    canReroll: Boolean,
    onLoadPreview: suspend () -> Result<LoadedPreconDeck>,
    onReroll: () -> Unit,
    onImport: (LoadedPreconDeck) -> Unit,
    onDismiss: () -> Unit
) {
    var loadedDeck by remember(summary.fileName) { mutableStateOf(initialCachedDeck) }
    var loadError by remember(summary.fileName) { mutableStateOf<String?>(null) }
    var isLoading by remember(summary.fileName) { mutableStateOf(initialCachedDeck == null) }
    var retryCounter by remember(summary.fileName) { mutableIntStateOf(0) }

    LaunchedEffect(summary.fileName, retryCounter) {
        if (loadedDeck != null && retryCounter == 0) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        loadError = null
        val res = onLoadPreview()
        res.onSuccess { deck ->
            loadedDeck = deck
        }.onFailure { err ->
            loadError = err.message ?: "Could not load decklist"
        }
        isLoading = false
    }

    val cleanCode = summary.code.uppercase(Locale.US).ifBlank { "MTG" }
    val setHeader = if (!setName.isNullOrBlank()) "$setName ($cleanCode)" else "Set $cleanCode"

    Dialog(
        onDismissRequest = { if (!isImportingDeck) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
            tonalElevation = 10.dp,
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
                .fillMaxHeight(0.82f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                val headerArtUri = loadedDeck?.spotlightArtCropUri
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (!headerArtUri.isNullOrBlank()) {
                        AsyncImage(
                            model = headerArtUri,
                            contentDescription = loadedDeck?.spotlightCardName ?: summary.name,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.Center,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0x990A0F1A),
                                            Color(0xE60A0F1A)
                                        )
                                    )
                                )
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = summary.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (!headerArtUri.isNullOrBlank()) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = setHeader,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (!headerArtUri.isNullOrBlank()) Color(0xFFFDE68A) else MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOfNotNull(
                                    summary.type.takeIf { it.isNotBlank() },
                                    summary.formattedReleaseDate.takeIf { it.isNotBlank() },
                                    "${summary.suggestedPlayFormat.defaultStartingLife} life • ${summary.structureLabel}"
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (!headerArtUri.isNullOrBlank()) Color(0xFFCBD5E1) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onDismiss, enabled = !isImportingDeck) {
                            Icon(
                                imageVector = ArenaIcons.Close,
                                contentDescription = "Close details",
                                tint = if (!headerArtUri.isNullOrBlank()) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val deck = loadedDeck
                    when {
                        isLoading -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.6.dp)
                                Text(
                                    text = "Fetching factual stats & decklist...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        loadError != null || deck == null -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                            ) {
                                Text(
                                    text = loadError ?: "Could not load details for this deck.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedButton(onClick = { retryCounter++ }) {
                                    Text("Retry", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        else -> {
                            val scroll = rememberScrollState()
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    ArenaStatusPill(
                                        text = deck.playFormat.shortLabel,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    ArenaStatusPill(
                                        text = "${deck.totalCardCount} Cards",
                                        color = MaterialTheme.colorScheme.secondary,
                                        monospace = true
                                    )
                                    if (deck.sideboardCount > 0) {
                                        ArenaStatusPill(
                                            text = "SB: ${deck.sideboardCount}",
                                            color = MaterialTheme.colorScheme.tertiary,
                                            monospace = true
                                        )
                                    }
                                    if (deck.uniqueCardCount > 0) {
                                        ArenaStatusPill(
                                            text = "${deck.uniqueCardCount} Unique",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            monospace = true
                                        )
                                    }
                                    if (deck.averageManaValue > 0f) {
                                        ArenaStatusPill(
                                            text = String.format(Locale.US, "Avg MV %.2f", deck.averageManaValue),
                                            color = MaterialTheme.colorScheme.secondary,
                                            monospace = true
                                        )
                                    }
                                    if (deck.colorIdentity.isNotEmpty()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier.padding(start = 2.dp, top = 2.dp)
                                        ) {
                                            deck.colorIdentity.forEach { sym ->
                                                ManaSymbolPip(symbol = sym, size = 17.dp)
                                            }
                                        }
                                    }
                                }

                                if (deck.commanderNames.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            Icon(
                                                imageVector = ArenaIcons.Crown,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "Commander: ${deck.commanderNames.joinToString(" & ")}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                if (deck.hasCompositionStats) {
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        DeckCompositionBar(
                                            creatures = deck.creatureCount,
                                            spells = deck.spellCount,
                                            artEnch = deck.artifactEnchantmentCount,
                                            lands = deck.landCount,
                                            height = 6.dp
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            CompositionStatChip(
                                                label = "Creatures",
                                                count = deck.creatureCount,
                                                dotColor = COLOR_COMP_CREATURE,
                                                modifier = Modifier.weight(1f)
                                            )
                                            CompositionStatChip(
                                                label = "Spells",
                                                count = deck.spellCount,
                                                dotColor = COLOR_COMP_SPELL,
                                                modifier = Modifier.weight(1f)
                                            )
                                            CompositionStatChip(
                                                label = "Art/Ench",
                                                count = deck.artifactEnchantmentCount,
                                                dotColor = COLOR_COMP_ART_ENCH,
                                                modifier = Modifier.weight(1f)
                                            )
                                            CompositionStatChip(
                                                label = "Lands",
                                                count = deck.landCount,
                                                dotColor = COLOR_COMP_LAND,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                if (deck.hasRarityStats) {
                                    Text(
                                        text = "Rarity breakdown: ${deck.mythicCount} Mythic • ${deck.rareCount} Rare • ${deck.uncommonCount} Uncommon • ${deck.commonCount} Common",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScrollWithIndicator(
                                                state = scroll,
                                                thumbColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                                            )
                                            .padding(horizontal = 11.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        deck.previewLines.forEach { line ->
                                            val isCmdr = line.endsWith("[CMDR]")
                                            val isSb = line.endsWith("[SB]")
                                            Text(
                                                text = line,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = if (isCmdr) FontWeight.Bold else FontWeight.Normal,
                                                color = when {
                                                    isCmdr -> MaterialTheme.colorScheme.primary
                                                    isSb -> MaterialTheme.colorScheme.tertiary
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (canReroll) {
                        OutlinedButton(
                            onClick = onReroll,
                            enabled = !isImportingDeck,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Dice,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Reroll",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        TextButton(onClick = onDismiss, enabled = !isImportingDeck) {
                            Text("Back", fontWeight = FontWeight.Bold)
                        }
                    }

                    val readyDeck = loadedDeck
                    Button(
                        onClick = { readyDeck?.let(onImport) },
                        enabled = readyDeck != null && !isLoading && !isImportingDeck,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Download,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isAlreadySaved) "Re-Import & Equip" else "Import & Equip",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
