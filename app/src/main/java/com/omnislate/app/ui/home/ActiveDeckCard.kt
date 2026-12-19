package com.omnislate.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.omnislate.app.data.persistence.MatchSummary
import com.omnislate.app.domain.deck.DeckParseResult
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.ui.AppLoadingKind
import com.omnislate.app.ui.ArenaCardOrbitLoader
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaSegmentedSelector
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.arenaLazyVerticalScrollbar
import com.omnislate.app.ui.deck.DeckArtworkCache

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HeroPlayAndDeckCard(
    deckNameInput: String,
    parseResult: DeckParseResult?,
    isStartupDeckLoading: Boolean,
    selectedCommanderName: String?,
    customCoverImageUri: String?,
    savedDecksCount: Int,
    soloFormatIndex: Int,
    onSelectSoloFormat: (Int) -> Unit,
    soloPodSizeIndex: Int,
    onSelectSoloPodSize: (Int) -> Unit,
    opponentDeckName: String?,
    savedGoldfishMatch: MatchSummary?,
    onStartSoloMatch: () -> Unit,
    onResumeSoloMatch: () -> Unit,
    onOpenCommanderPicker: () -> Unit,
    onClearCommander: () -> Unit,
    onViewDecklist: () -> Unit,
    onEditDeck: () -> Unit,
    onOpenPreconImporter: () -> Unit,
    onOpenSavedDecksPopup: () -> Unit,
    artworkCache: DeckArtworkCache
) {
    val totalCardCount = if (parseResult != null) {
        parseResult.totalResolvedCount + parseResult.unrecognizedCards.sumOf { it.quantity }
    } else {
        0
    }
    val hasActiveDeck = parseResult != null && totalCardCount > 0
    val activeDeckTitle = if (hasActiveDeck) {
        deckNameInput.trim().ifEmpty { parseResult.deckName ?: "Loaded Deck" }
    } else {
        "No Active Deck Selected"
    }

    // Try to find commander card art, or fallback to first resolved card art
    val spotlightCard = remember(parseResult, selectedCommanderName) {
        if (parseResult == null) null
        else {
            val cmdrMatch = selectedCommanderName?.let { cmdName ->
                parseResult.resolvedCards.firstOrNull {
                    it.card.name.equals(cmdName, ignoreCase = true)
                }?.card
            }
            cmdrMatch ?: parseResult.resolvedCards.firstOrNull { it.card.imageUriNormal != null }?.card
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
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
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!hasActiveDeck && isStartupDeckLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArenaCardOrbitLoader(
                        kind = AppLoadingKind.DECK,
                        size = 54.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ArenaStatusPill(
                            text = "LOADING DECK",
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = deckNameInput.trim().ifEmpty { "Loading Saved Deck..." },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    }
                }
            } else if (!hasActiveDeck) {
                // Empty / No Active Deck Selector State
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(58.dp)
                            .aspectRatio(0.714f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Cards,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ArenaStatusPill(
                            text = if (savedDecksCount > 0) "SELECT A DECK" else "NO DECK EQUIPPED",
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = activeDeckTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (savedDecksCount > 0) {
                                "Open Saved Decks to equip one of your $savedDecksCount saved deck(s), or open Deck Builder to build or import a deck."
                            } else {
                                "Grab an official precon right away, or open Deck Builder to build or import from a file, clipboard, or URL."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (savedDecksCount > 0) {
                        FilledTonalButton(
                            onClick = onOpenSavedDecksPopup,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Choose Saved Deck ($savedDecksCount)", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onOpenPreconImporter,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Crown,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Import Precon",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onEditDeck,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Deck Builder & Import", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                // Top Deck Spotlight Row when an Active Deck is present (only shows active deck!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Card Art Thumbnail
                    val spotlightArtUri = customCoverImageUri ?: spotlightCard?.imageUriNormal
                    Box(
                        modifier = Modifier
                            .width(66.dp)
                            .aspectRatio(0.714f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { onViewDecklist() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (spotlightArtUri != null) {
                            AsyncImage(
                                model = spotlightArtUri,
                                contentDescription = spotlightCard?.name ?: activeDeckTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = ArenaIcons.Cards,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ArenaStatusPill(
                                text = "ACTIVE DECK",
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = parseResult.detectedFormat.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = activeDeckTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        val unrecognizedQty = parseResult.unrecognizedCards.sumOf { it.quantity }
                        Text(
                            text = buildString {
                                append("$totalCardCount cards • Main ${parseResult.mainboardCount}")
                                if (parseResult.sideboardCount > 0) append(" • SB ${parseResult.sideboardCount}")
                                if (unrecognizedQty > 0) append(" • $unrecognizedQty fallback")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        FilledTonalButton(
                            onClick = onEditDeck,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = onViewDecklist,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Cards", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Collapsible Active Deck / Test Deck Options (Commander, Format, Pod Size, Opponent Deck, Offline Art)
                var testOptionsExpanded by rememberSaveable { mutableStateOf(false) }
                val artworkProgress by artworkCache.progress.collectAsStateWithLifecycle()
                val activeArtDownload = artworkProgress?.takeIf { it.running }
                val formatShort = if (soloFormatIndex == 0) "40 Life" else "20 Life"
                val podShort = when (soloPodSizeIndex) {
                    0 -> "1v1"
                    1 -> "3P Pod"
                    else -> "4P Pod"
                }
                val optionsSummary = buildString {
                    if (activeArtDownload != null) {
                        append("Downloading art ${activeArtDownload.checked}/${activeArtDownload.total} • ")
                    }
                    append("$formatShort • $podShort")
                    if (!selectedCommanderName.isNullOrBlank()) {
                        append(" • ${selectedCommanderName.take(20)}")
                    } else if (!opponentDeckName.isNullOrBlank()) {
                        append(" • vs $opponentDeckName")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.65f),
                    border = BorderStroke(
                        1.dp,
                        if (testOptionsExpanded) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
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
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { testOptionsExpanded = !testOptionsExpanded }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Settings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Test Deck Options",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = optionsSummary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (testOptionsExpanded) ArenaIcons.ChevronUp else ArenaIcons.ChevronDown,
                                contentDescription = if (testOptionsExpanded) "Collapse test deck options" else "Expand test deck options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        AnimatedVisibility(visible = testOptionsExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                )

                                // Commander Designation Bar
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenCommanderPicker() }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = ArenaIcons.Crown,
                                                contentDescription = null,
                                                tint = if (selectedCommanderName != null) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Commander (Command Zone)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = selectedCommanderName ?: "None — Standard 60-Card Mode",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selectedCommanderName != null) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (selectedCommanderName != null) {
                                                TextButton(
                                                    onClick = onClearCommander,
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                    modifier = Modifier.height(28.dp)
                                                ) {
                                                    Text("Clear", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                            FilledTonalButton(
                                                onClick = onOpenCommanderPicker,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                modifier = Modifier.height(28.dp)
                                            ) {
                                                Text("Change", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }

                                // Starting Life / Format Segmented Selector
                                ArenaSegmentedSelector(
                                    options = listOf("Commander • 40 Life", "Constructed • 20 Life"),
                                    selectedIndex = soloFormatIndex,
                                    onSelect = onSelectSoloFormat
                                )

                                // Solo Goldfish Pod Size Selector (1v1, 3P Pod, 4P Pod)
                                ArenaSegmentedSelector(
                                    options = listOf("1v1 (2P)", "3P Pod", "4P Pod"),
                                    selectedIndex = soloPodSizeIndex,
                                    onSelect = onSelectSoloPodSize
                                )

                                Text(
                                    text = if (opponentDeckName != null) {
                                        "Solo Opponent Deck: $opponentDeckName"
                                    } else {
                                        "Solo Opponent Deck: Random (from saved decks)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (opponentDeckName != null) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    fontWeight = if (opponentDeckName != null) FontWeight.SemiBold else FontWeight.Normal
                                )

                                DeckArtworkButton(
                                    name = activeDeckTitle,
                                    deck = parseResult,
                                    cache = artworkCache
                                )
                            }
                        }

                        if (!testOptionsExpanded && activeArtDownload != null && activeArtDownload.total > 0) {
                            LinearProgressIndicator(
                                progress = { activeArtDownload.checked.toFloat() / activeArtDownload.total },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                            )
                        }
                    }
                }
            }

            // Primary Launch Actions: Test Deck + Resume Saved Goldfish Test
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStartSoloMatch,
                    enabled = hasActiveDeck,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Play,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Test Deck",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }

                FilledTonalButton(
                    onClick = onResumeSoloMatch,
                    enabled = savedGoldfishMatch != null,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (savedGoldfishMatch != null) {
                            "Resume (Turn ${savedGoldfishMatch.turnNumber})"
                        } else {
                            "Resume"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun DecklistSummaryModal(
    deckTitle: String,
    parseResult: DeckParseResult,
    onDismiss: () -> Unit
) {
    val allEntries = remember(parseResult) {
        val resolved = parseResult.resolvedCards.map {
            Triple(it.zone, it.quantity, "${it.card.name} — ${it.card.typeLine}")
        }
        val unrecognized = parseResult.unrecognizedCards.map {
            Triple(it.zone, it.quantity, "${it.name} (Unrecognized)")
        }
        resolved + unrecognized
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = deckTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${parseResult.detectedFormat.displayName} • " +
                        "Main: ${parseResult.mainboardCount} • Sideboard: ${parseResult.sideboardCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            val deckPreviewListState = rememberLazyListState()
            LazyColumn(
                state = deckPreviewListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.7f)
                    .arenaLazyVerticalScrollbar(deckPreviewListState),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(allEntries) { (zone, qty, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (zone != DeckZone.MAIN) {
                            ArenaStatusPill(
                                text = if (zone == DeckZone.COMMANDER) "CMDR" else "SB",
                                color = if (zone == DeckZone.COMMANDER) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                }
                            )
                        }
                        Text(
                            text = "${qty}x",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
