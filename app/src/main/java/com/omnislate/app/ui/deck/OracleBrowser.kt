package com.omnislate.app.ui.deck

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.omnislate.app.ui.CardArtwork
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.data.remote.SyncProgress
import com.omnislate.app.ui.statusLabel
import com.omnislate.app.domain.deck.CardSearchFilter
import com.omnislate.app.domain.deck.CardSortOption
import com.omnislate.app.domain.deck.ColorFilterMode
import com.omnislate.app.domain.deck.MtgColor
import com.omnislate.app.domain.deck.OracleSqlQueryBuilder
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.CardNameAndManaHeader
import com.omnislate.app.ui.ManaCostPipsRow
import com.omnislate.app.ui.ManaSymbolPip
import com.omnislate.app.ui.arenaLazyVerticalScrollbar
import com.omnislate.app.ui.verticalScrollWithIndicator
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CockatriceDbBrowserTab(
    filter: CardSearchFilter,
    results: List<OracleCard>,
    totalMatchCount: Int,
    isSearching: Boolean,
    onUpdateFilter: ((CardSearchFilter) -> CardSearchFilter) -> Unit,
    onResetFilter: () -> Unit,
    onInspectCard: (OracleCard) -> Unit,
    onQuickAddMain: (OracleCard) -> Unit,
    onQuickAddSideboard: (OracleCard) -> Unit,
    onQuickSetCommander: (OracleCard) -> Unit
) {
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var minCmcText by remember(filter.minCmc) {
        mutableStateOf(filter.minCmc?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty())
    }
    var maxCmcText by remember(filter.maxCmc) {
        mutableStateOf(filter.maxCmc?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty())
    }
    val dbResultsListState = rememberLazyListState()

    LaunchedEffect(filter, results.firstOrNull()?.oracleId, results.size) {
        dbResultsListState.scrollToItem(0)
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Name Bar + Filter Drawer Toggle + Sort Menu
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = filter.nameQuery,
                onValueChange = { q -> onUpdateFilter { it.copy(nameQuery = q) } },
                placeholder = { Text("Card name...") },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = ArenaIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (filter.nameQuery.isNotEmpty()) {
                        IconButton(onClick = { onUpdateFilter { it.copy(nameQuery = "") } }) {
                            Icon(
                                imageVector = ArenaIcons.Close,
                                contentDescription = "Clear",
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )

            FilledTonalButton(
                onClick = { filtersExpanded = !filtersExpanded },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = ArenaIcons.Filter,
                    contentDescription = "Toggle Filters",
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (filter.activeFilterCount > 0) {
                        "Filters (${filter.activeFilterCount})"
                    } else {
                        "Filters"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        // Collapsible Cockatrice Filter Panel
        AnimatedVisibility(visible = filtersExpanded) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 350.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScrollWithIndicator(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header with Reset button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Database Filters",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (!filter.isDefault) {
                                TextButton(
                                    onClick = {
                                        minCmcText = ""
                                        maxCmcText = ""
                                        onResetFilter()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text("Reset All", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            TextButton(
                                onClick = { filtersExpanded = false },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Collapse ▲", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    // 1. Rules Text & Subtype inputs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = filter.oracleTextQuery,
                            onValueChange = { txt -> onUpdateFilter { it.copy(oracleTextQuery = txt) } },
                            label = { Text("Rules / Oracle Text") },
                            placeholder = { Text("flying, draw, {T}...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = filter.typeQuery,
                            onValueChange = { t -> onUpdateFilter { it.copy(typeQuery = t) } },
                            label = { Text("Subtype / Class") },
                            placeholder = { Text("Angel, Aura, Elf...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 2. WUBRG + Colorless + Multicolor Toggles & Color Match Mode
                    Text(
                        text = "Colors & Identity",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MtgColor.entries.forEach { color ->
                            val selected = color in filter.selectedColors
                            ManaColorCircleToggle(
                                symbol = color.symbol,
                                selected = selected,
                                badgeColor = mtgBadgeColor(color),
                                onClick = {
                                    onUpdateFilter { current ->
                                        val next = if (selected) {
                                            current.selectedColors - color
                                        } else {
                                            current.selectedColors + color
                                        }
                                        current.copy(selectedColors = next)
                                    }
                                }
                            )
                        }

                        ManaColorCircleToggle(
                            symbol = "C",
                            selected = filter.includeColorless,
                            badgeColor = Color(0xFF94A3B8),
                            onClick = {
                                onUpdateFilter { it.copy(includeColorless = !it.includeColorless) }
                            }
                        )

                        ManaColorCircleToggle(
                            symbol = "M",
                            selected = filter.multicolorOnly,
                            badgeColor = Color(0xFFF5B041),
                            onClick = {
                                onUpdateFilter { it.copy(multicolorOnly = !it.multicolorOnly) }
                            }
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ColorFilterMode.entries.forEach { mode ->
                            FilterChip(
                                selected = filter.colorMode == mode,
                                onClick = { onUpdateFilter { it.copy(colorMode = mode) } },
                                label = {
                                    Text(mode.label, style = MaterialTheme.typography.labelSmall)
                                }
                            )
                        }
                    }

                    // 3. Card Type Multi-Select Chips
                    Text(
                        text = "Card Types",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OracleSqlQueryBuilder.STANDARD_CARD_TYPES.forEach { cardType ->
                            val isSelected = cardType in filter.selectedCardTypes
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    onUpdateFilter { current ->
                                        val next = if (isSelected) {
                                            current.selectedCardTypes - cardType
                                        } else {
                                            current.selectedCardTypes + cardType
                                        }
                                        current.copy(selectedCardTypes = next)
                                    }
                                },
                                label = { Text(cardType, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        FilterChip(
                            selected = filter.legendaryOnly,
                            onClick = { onUpdateFilter { it.copy(legendaryOnly = !it.legendaryOnly) } },
                            label = { Text("Legendary", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = filter.hasLinkedTokensOnly,
                            onClick = {
                                onUpdateFilter { it.copy(hasLinkedTokensOnly = !it.hasLinkedTokensOnly) }
                            },
                            label = { Text("Creates Tokens", style = MaterialTheme.typography.labelSmall) }
                        )
                    }

                    // 4. Mana Value (CMC) Quick Pills + Min/Max + Power/Toughness
                    Text(
                        text = "Mana Value (MV) & Combat Stats",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        (0..7).forEach { mv ->
                            val label = if (mv == 7) "7+" else mv.toString()
                            val selected = filter.exactCmc == mv
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onUpdateFilter {
                                        it.copy(
                                            exactCmc = if (selected) null else mv,
                                            minCmc = null,
                                            maxCmc = null
                                        )
                                    }
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = minCmcText,
                            onValueChange = { raw ->
                                minCmcText = raw
                                onUpdateFilter {
                                    it.copy(minCmc = raw.toDoubleOrNull(), exactCmc = null)
                                }
                            },
                            label = { Text("Min MV") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxCmcText,
                            onValueChange = { raw ->
                                maxCmcText = raw
                                onUpdateFilter {
                                    it.copy(maxCmc = raw.toDoubleOrNull(), exactCmc = null)
                                }
                            },
                            label = { Text("Max MV") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = filter.powerFilter,
                            onValueChange = { raw -> onUpdateFilter { it.copy(powerFilter = raw) } },
                            label = { Text("Power") },
                            placeholder = { Text("4, >=4") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = filter.toughnessFilter,
                            onValueChange = { raw -> onUpdateFilter { it.copy(toughnessFilter = raw) } },
                            label = { Text("Tough") },
                            placeholder = { Text("4, <=2") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Results Summary Header + Sort Dropdown
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isSearching) {
                    "Searching Oracle DB..."
                } else {
                    "Found ${String.format(Locale.US, "%,d", totalMatchCount)} cards" +
                        if (totalMatchCount > results.size) " (showing top ${results.size})" else ""
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Box {
                TextButton(
                    onClick = { sortMenuExpanded = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(30.dp)
                ) {
                    Text(
                        text = "Sort: ${filter.sortOption.label} ▼",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    CardSortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                onUpdateFilter { it.copy(sortOption = option) }
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        if (isSearching) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
            )
        }

        // Filtered Results List (Tap row to open Large Card Image Modal, or tap + to add to Deck)
        if (results.isEmpty() && !isSearching) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No cards match the active filters. Try loosening colors, card types, or mana value.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyColumn(
                state = dbResultsListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .arenaLazyVerticalScrollbar(dbResultsListState),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(results, key = { it.oracleId }) { card ->
                    DbCardResultRow(
                        card = card,
                        onInspect = { onInspectCard(card) },
                        onAddMain = { onQuickAddMain(card) },
                        onAddSideboard = { onQuickAddSideboard(card) },
                        onSetCommander = { onQuickSetCommander(card) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ManaColorCircleToggle(
    symbol: String,
    selected: Boolean,
    badgeColor: Color,
    onClick: () -> Unit
) {
    val clean = symbol.trim().uppercase()
    val isManaPip = clean in setOf("W", "U", "B", "R", "G", "C")
    Surface(
        shape = CircleShape,
        color = if (selected) {
            badgeColor.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = if (selected) 2.5.dp else 1.dp,
            color = if (selected) Color.White else badgeColor.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isManaPip) {
                ManaSymbolPip(
                    symbol = clean,
                    size = if (selected) 27.dp else 23.dp
                )
            } else {
                Text(
                    text = symbol,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (selected) Color.White else badgeColor
                )
            }
        }
    }
}

private fun mtgBadgeColor(color: MtgColor): Color = when (color) {
    MtgColor.WHITE -> Color(0xFFFEF3C7)
    MtgColor.BLUE -> Color(0xFF60A5FA)
    MtgColor.BLACK -> Color(0xFFA78BFA)
    MtgColor.RED -> Color(0xFFF87171)
    MtgColor.GREEN -> Color(0xFF34D399)
}

@Composable
private fun DbCardResultRow(
    card: OracleCard,
    onInspect: () -> Unit,
    onAddMain: () -> Unit,
    onAddSideboard: () -> Unit,
    onSetCommander: () -> Unit
) {
    var addMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onInspect)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Card Art Mini Thumbnail
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .aspectRatio(0.714f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                CardArtwork(card.imageUriNormal, card.name) {
                    Icon(
                        imageVector = ArenaIcons.Cards,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                CardNameAndManaHeader(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalGap = 6.dp,
                    name = {
                        Text(
                            text = card.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    mana = {
                        if (!card.manaCost.isNullOrBlank()) {
                            ManaCostPipsRow(
                                manaCost = card.manaCost,
                                pipSize = 17.dp,
                                spacing = 2.dp
                            )
                        }
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = card.typeLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (card.power != null && card.toughness != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${card.power}/${card.toughness}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // Quick +1 Maindeck button + long options menu
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                FilledTonalButton(
                    onClick = onAddMain,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Plus,
                        contentDescription = "Add to Maindeck",
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Deck", style = MaterialTheme.typography.labelSmall)
                }

                Box {
                    TextButton(
                        onClick = { addMenuExpanded = true },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Text("⋮", style = MaterialTheme.typography.titleMedium)
                    }
                    DropdownMenu(
                        expanded = addMenuExpanded,
                        onDismissRequest = { addMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("+1 Maindeck") },
                            onClick = {
                                onAddMain()
                                addMenuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("+1 Sideboard") },
                            onClick = {
                                onAddSideboard()
                                addMenuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Set as Commander") },
                            onClick = {
                                onSetCommander()
                                addMenuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Inspect Large Card") },
                            onClick = {
                                onInspect()
                                addMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun OracleSyncSection(
    cardCount: Int,
    syncProgress: SyncProgress,
    onSyncClick: () -> Unit,
    onClose: (() -> Unit)? = null
) {
    val isSyncing = syncProgress.isSyncing

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surfaceContainerHigh,
                            MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SCRYFALL ORACLE DATABASE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${String.format(Locale.US, "%,d", cardCount)} Cards Stored Offline",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Button(
                        onClick = onSyncClick,
                        enabled = !isSyncing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = if (isSyncing) "Syncing..." else "Sync Now",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (onClose != null) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Close,
                                contentDescription = "Hide Sync Panel",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            when (syncProgress) {
                SyncProgress.Idle -> Unit
                SyncProgress.FetchingMetadata, is SyncProgress.Downloading, is SyncProgress.Indexing -> {
                    val fraction = (syncProgress as? SyncProgress.Downloading)?.fraction
                    if (fraction != null) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                    Text(
                        text = syncProgress.statusLabel(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is SyncProgress.Completed -> {
                    Text(
                        text = String.format(
                            Locale.US,
                            "✓ Sync complete — %,d Oracle cards ready for offline search & deckbuilding.",
                            syncProgress.totalCards
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                is SyncProgress.Error -> {
                    Text(
                        text = "Sync error: ${syncProgress.message}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
