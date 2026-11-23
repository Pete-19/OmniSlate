package com.phaseshift.app.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.phaseshift.app.data.persistence.MatchSummary
import com.phaseshift.app.data.persistence.SavedDeck
import com.phaseshift.app.domain.deck.DeckParseResult
import com.phaseshift.app.domain.deck.DeckZone
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    bottomBar: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current

    val cardCount by viewModel.cardCount.collectAsStateWithLifecycle()
    val deckNameInput by viewModel.deckNameInput.collectAsStateWithLifecycle()
    val deckParseResult by viewModel.deckParseResult.collectAsStateWithLifecycle()
    val selectedCommanderName by viewModel.selectedCommanderName.collectAsStateWithLifecycle()
    val savedDecks by viewModel.savedDecks.collectAsStateWithLifecycle()
    val selectedOpponentDeckId by viewModel.selectedOpponentDeckId.collectAsStateWithLifecycle()
    val savedMatches by viewModel.savedMatches.collectAsStateWithLifecycle()
    val localFriendCode by viewModel.localFriendCode.collectAsStateWithLifecycle()
    val incomingInvite by viewModel.incomingInvite.collectAsStateWithLifecycle()

    var soloFormatIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = 40 Life EDH, 1 = 20 Life 60-Card
    var copiedFriendCode by remember { mutableStateOf(false) }

    var showCommanderPickerDialog by remember { mutableStateOf(false) }
    var showDecklistPreviewDialog by remember { mutableStateOf(false) }
    var showSavedDecksPopup by remember { mutableStateOf(false) }
    var deckPendingDeletion by remember { mutableStateOf<SavedDeck?>(null) }

    val savedGoldfishMatch = remember(savedMatches) {
        savedMatches.firstOrNull { !it.isMultiplayerMatch }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                    imageVector = ArenaIcons.Cards,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "PhaseShift",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "MTG Sandbox & P2P Simulator",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    Row(
                        modifier = Modifier.padding(end = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArenaStatusPill(
                            text = if (copiedFriendCode) "Copied!" else localFriendCode.ifEmpty { "..." },
                            color = MaterialTheme.colorScheme.secondary,
                            icon = ArenaIcons.Copy,
                            monospace = true,
                            onClick = {
                                if (localFriendCode.isNotEmpty()) {
                                    clipboardManager.setText(AnnotatedString(localFriendCode))
                                    copiedFriendCode = true
                                }
                            }
                        )
                        ArenaStatusPill(
                            text = if (cardCount > 0) {
                                "${String.format(Locale.US, "%,d", cardCount)} DB"
                            } else {
                                "Sync DB"
                            },
                            color = if (cardCount > 0) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            icon = ArenaIcons.Database,
                            onClick = { viewModel.navigateTo(AppDestination.ORACLE_TOOLS) }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = { bottomBar?.invoke() }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScrollWithIndicator(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val activeInvite = incomingInvite
            if (activeInvite != null) {
                IncomingInviteBanner(
                    invite = activeInvite,
                    onAccept = { viewModel.acceptIncomingInvite(activeInvite) },
                    onDismiss = viewModel::dismissIncomingInvite
                )
            }

            // Quick DB Sync Prompt if Room DB is empty
            if (cardCount == 0) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { viewModel.navigateTo(AppDestination.ORACLE_TOOLS) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Database,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Oracle Card Database Not Synced Yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Sync Scryfall Oracle cards in Cards & DB for full card art, rules text, and tokens.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        FilledTonalButton(
                            onClick = { viewModel.navigateTo(AppDestination.ORACLE_TOOLS) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Sync", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // 1. Active Deck Spotlight & Launch Hero Card
            val parseResult = deckParseResult
            HeroPlayAndDeckCard(
                deckNameInput = deckNameInput,
                parseResult = parseResult,
                selectedCommanderName = selectedCommanderName,
                savedDecksCount = savedDecks.size,
                soloFormatIndex = soloFormatIndex,
                onSelectSoloFormat = { soloFormatIndex = it },
                opponentDeckName = savedDecks.firstOrNull { it.deckId == selectedOpponentDeckId }?.name,
                savedGoldfishMatch = savedGoldfishMatch,
                onStartSoloMatch = {
                    val startingLife = if (soloFormatIndex == 0) 40 else 20
                    viewModel.startNewGoldfishMatch(startingLife = startingLife)
                },
                onResumeSoloMatch = {
                    savedGoldfishMatch?.let { viewModel.resumeMatch(it.matchId) }
                },
                onOpenCommanderPicker = { showCommanderPickerDialog = true },
                onClearCommander = { viewModel.selectCommanderName(null) },
                onViewDecklist = { showDecklistPreviewDialog = true },
                onEditDeck = viewModel::openDeckBuilderWithActiveDeck,
                onOpenSavedDecksPopup = { showSavedDecksPopup = true }
            )

            // 2. Saved Decks Selector Card (Lists only Equipped / Opponent Decks inline + Popup for All Saved Decks)
            val equippedSavedDecks = remember(savedDecks, deckNameInput, selectedOpponentDeckId) {
                savedDecks.filter { saved ->
                    deckNameInput.equals(saved.name, ignoreCase = true) ||
                        selectedOpponentDeckId == saved.deckId
                }
            }

            ArenaSectionCard {
                ArenaSectionHeader(
                    title = "Saved Decks (${savedDecks.size})",
                    subtitle = "Showing equipped & opponent decks • Use selector below to browse all",
                    icon = ArenaIcons.Folder,
                    accentColor = MaterialTheme.colorScheme.secondary
                )

                if (savedDecks.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No saved decks yet. Open the Deck Builder tab in Cards & DB to build or import a deck from a file, clipboard, or URL.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    if (selectedOpponentDeckId != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { viewModel.selectOpponentDeckId(null) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text(
                                    text = "Reset Opponent Deck",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    if (equippedSavedDecks.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No saved deck is currently equipped for you or your opponent. Use the deck selector below to equip one.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            equippedSavedDecks.forEach { saved ->
                                val isActivePlayerDeck = deckNameInput.equals(saved.name, ignoreCase = true)
                                SavedDeckRow(
                                    deck = saved,
                                    isActivePlayerDeck = isActivePlayerDeck,
                                    isSelectedAsOpponent = selectedOpponentDeckId == saved.deckId,
                                    onLoadForPlayer = { viewModel.loadSavedDeck(saved) },
                                    onEditDeck = { viewModel.openDeckBuilderWithSavedDeck(saved) },
                                    onToggleOpponentDeck = {
                                        viewModel.selectOpponentDeckId(
                                            if (selectedOpponentDeckId == saved.deckId) null else saved.deckId
                                        )
                                    },
                                    onDelete = { deckPendingDeletion = saved }
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showSavedDecksPopup = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Browse All Saved Decks (${savedDecks.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    val currentParsedDeck = deckParseResult
    if (currentParsedDeck != null && showCommanderPickerDialog) {
        CommanderPickerDialog(
            parseResult = currentParsedDeck,
            selectedCommanderName = selectedCommanderName,
            onSelectCommander = { chosenName ->
                viewModel.selectCommanderName(chosenName)
                showCommanderPickerDialog = false
            },
            onDismiss = { showCommanderPickerDialog = false }
        )
    }

    if (currentParsedDeck != null && showDecklistPreviewDialog) {
        val activeDeckTitle = deckNameInput.trim()
            .ifEmpty { currentParsedDeck.deckName ?: "Loaded Deck" }
        DecklistSummaryModal(
            deckTitle = activeDeckTitle,
            parseResult = currentParsedDeck,
            onDismiss = { showDecklistPreviewDialog = false }
        )
    }

    if (showSavedDecksPopup) {
        SavedDecksPopupModal(
            savedDecks = savedDecks,
            activeDeckName = deckNameInput,
            selectedOpponentDeckId = selectedOpponentDeckId,
            onLoadForPlayer = { saved ->
                viewModel.loadSavedDeck(saved)
            },
            onEditDeck = { saved ->
                showSavedDecksPopup = false
                viewModel.openDeckBuilderWithSavedDeck(saved)
            },
            onToggleOpponentDeck = { saved ->
                viewModel.selectOpponentDeckId(
                    if (selectedOpponentDeckId == saved.deckId) null else saved.deckId
                )
            },
            onResetOpponentDeck = { viewModel.selectOpponentDeckId(null) },
            onDeleteDeck = { saved -> deckPendingDeletion = saved },
            onBuildOrImportNew = {
                showSavedDecksPopup = false
                viewModel.openDeckBuilderWithActiveDeck()
            },
            onDismiss = { showSavedDecksPopup = false }
        )
    }

    val pendingDeleteDeck = deckPendingDeletion
    if (pendingDeleteDeck != null) {
        AlertDialog(
            onDismissRequest = { deckPendingDeletion = null },
            title = {
                Text(
                    text = "Delete \"${pendingDeleteDeck.name}\"?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to permanently delete this saved deck (${pendingDeleteDeck.cardCount} cards • ${pendingDeleteDeck.formatLabel})?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSavedDeck(pendingDeleteDeck.deckId)
                        deckPendingDeletion = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Icon(
                        imageVector = ArenaIcons.Trash,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Deck", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deckPendingDeletion = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroPlayAndDeckCard(
    deckNameInput: String,
    parseResult: DeckParseResult?,
    selectedCommanderName: String?,
    savedDecksCount: Int,
    soloFormatIndex: Int,
    onSelectSoloFormat: (Int) -> Unit,
    opponentDeckName: String?,
    savedGoldfishMatch: MatchSummary?,
    onStartSoloMatch: () -> Unit,
    onResumeSoloMatch: () -> Unit,
    onOpenCommanderPicker: () -> Unit,
    onClearCommander: () -> Unit,
    onViewDecklist: () -> Unit,
    onEditDeck: () -> Unit,
    onOpenSavedDecksPopup: () -> Unit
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
                            Color(0xFF1E293B),
                            Color(0xFF131C2D)
                        )
                    )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!hasActiveDeck) {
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
                                "Open Deck Builder to build a new deck or import one from a file, clipboard, or URL."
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
                    Box(
                        modifier = Modifier
                            .width(66.dp)
                            .aspectRatio(0.714f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { onViewDecklist() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (spotlightCard?.imageUriNormal != null) {
                            AsyncImage(
                                model = spotlightCard.imageUriNormal,
                                contentDescription = spotlightCard.name,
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

                // Commander Designation Bar
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenCommanderPicker() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Crown,
                                contentDescription = null,
                                tint = if (selectedCommanderName != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Commander (Command Zone)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = selectedCommanderName ?: "None — Standard 60-Card Mode",
                                    style = MaterialTheme.typography.bodyMedium,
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
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("Clear", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            FilledTonalButton(
                                onClick = onOpenCommanderPicker,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("Change", style = MaterialTheme.typography.labelSmall)
                            }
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

            if (opponentDeckName != null) {
                Text(
                    text = "Solo Goldfish Opponent Deck: $opponentDeckName",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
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
private fun DecklistSummaryModal(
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

@Composable
internal fun SavedDeckCompactRow(
    deck: SavedDeck,
    isActivePlayerDeck: Boolean,
    isSelectedAsOpponent: Boolean,
    showOpponentToggle: Boolean = true,
    showEditButton: Boolean = true,
    primaryActionLabel: String = "Equip",
    onLoadForPlayer: () -> Unit,
    onEditDeck: () -> Unit,
    onToggleOpponentDeck: () -> Unit = {},
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isActivePlayerDeck) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isActivePlayerDeck -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                isSelectedAsOpponent -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onLoadForPlayer() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = deck.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (deck.colorIdentity.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            deck.colorIdentity.forEach { sym ->
                                ManaSymbolPip(symbol = sym, size = 14.dp)
                            }
                        }
                    }
                    if (isActivePlayerDeck) {
                        ArenaStatusPill(
                            text = "Equipped",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (isSelectedAsOpponent) {
                        ArenaStatusPill(
                            text = "Opponent",
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Text(
                    text = "${deck.cardCount} cards • ${deck.formatLabel}" +
                        (deck.commanderName?.let { " • $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!isActivePlayerDeck) {
                    FilledTonalButton(
                        onClick = onLoadForPlayer,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text(primaryActionLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
                if (showEditButton) {
                    OutlinedButton(
                        onClick = onEditDeck,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("Edit", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (showOpponentToggle) {
                    OutlinedButton(
                        onClick = onToggleOpponentDeck,
                        border = BorderStroke(
                            1.dp,
                            if (isSelectedAsOpponent) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text(
                            text = if (isSelectedAsOpponent) "✓ Opp" else "Opp",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelectedAsOpponent) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Trash,
                        contentDescription = "Delete deck",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SavedDeckRow(
    deck: SavedDeck,
    isActivePlayerDeck: Boolean,
    isSelectedAsOpponent: Boolean,
    showOpponentToggle: Boolean = true,
    showEditButton: Boolean = true,
    primaryActionLabel: String = "Equip",
    onLoadForPlayer: () -> Unit,
    onEditDeck: () -> Unit,
    onToggleOpponentDeck: () -> Unit = {},
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActivePlayerDeck) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isActivePlayerDeck -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                isSelectedAsOpponent -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Card Art Thumbnail
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .aspectRatio(0.714f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (deck.commanderImageUri != null) {
                    AsyncImage(
                        model = deck.commanderImageUri,
                        contentDescription = deck.commanderName ?: deck.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = ArenaIcons.Cards,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = deck.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isActivePlayerDeck) {
                                ArenaStatusPill(
                                    text = "Equipped (You)",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (isSelectedAsOpponent) {
                                ArenaStatusPill(
                                    text = "Opponent",
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        Text(
                            text = "${deck.cardCount} cards • ${deck.formatLabel}" +
                                (if (deck.sideboardCount > 0) " • ${deck.sideboardCount} SB" else "") +
                                (deck.commanderName?.let { " • $it" } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Trash,
                            contentDescription = "Delete deck",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                if (deck.colorIdentity.isNotEmpty() || deck.averageCmc > 0f) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (deck.colorIdentity.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                deck.colorIdentity.forEach { sym ->
                                    ManaSymbolPip(symbol = sym, size = 16.dp)
                                }
                            }
                        }
                        if (deck.averageCmc > 0f) {
                            ArenaStatusPill(
                                text = "Avg MV ${deck.averageCmc}",
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isActivePlayerDeck) {
                        FilledTonalButton(
                            onClick = onLoadForPlayer,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(primaryActionLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (showEditButton) {
                        OutlinedButton(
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
                            Text("Edit", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (showOpponentToggle) {
                        OutlinedButton(
                            onClick = onToggleOpponentDeck,
                            border = BorderStroke(
                                1.dp,
                                if (isSelectedAsOpponent) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(
                                text = if (isSelectedAsOpponent) "✓ Opponent" else "Opponent",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelectedAsOpponent) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SavedDeckLargeCard(
    deck: SavedDeck,
    isActivePlayerDeck: Boolean,
    isSelectedAsOpponent: Boolean,
    showOpponentToggle: Boolean = true,
    showEditButton: Boolean = true,
    primaryActionLabel: String = "Equip",
    onLoadForPlayer: () -> Unit,
    onEditDeck: () -> Unit,
    onToggleOpponentDeck: () -> Unit = {},
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isActivePlayerDeck) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = 1.5.dp,
            color = when {
                isActivePlayerDeck -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                isSelectedAsOpponent -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Large Card Art Preview
                Box(
                    modifier = Modifier
                        .width(102.dp)
                        .aspectRatio(0.714f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    if (deck.commanderImageUri != null) {
                        AsyncImage(
                            model = deck.commanderImageUri,
                            contentDescription = deck.commanderName ?: deck.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = ArenaIcons.Cards,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = deck.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ArenaStatusPill(
                                    text = deck.formatLabel,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                ArenaStatusPill(
                                    text = "${deck.cardCount} Cards" +
                                        (if (deck.sideboardCount > 0) " (${deck.sideboardCount} SB)" else ""),
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                                if (isActivePlayerDeck) {
                                    ArenaStatusPill(
                                        text = "Equipped (You)",
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (isSelectedAsOpponent) {
                                    ArenaStatusPill(
                                        text = "Opponent",
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Trash,
                                contentDescription = "Delete deck",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    if (!deck.commanderName.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Crown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = deck.commanderName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Color Identity & Avg MV
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (deck.colorIdentity.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Colors:",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                deck.colorIdentity.forEach { sym ->
                                    ManaSymbolPip(symbol = sym, size = 18.dp)
                                }
                            }
                        }
                        if (deck.averageCmc > 0f) {
                            ArenaStatusPill(
                                text = "Avg Mana Value: ${deck.averageCmc}",
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    // Card Type Composition Breakdown
                    val hasComposition = (deck.creatureCount + deck.spellCount + deck.artifactEnchantmentCount + deck.landCount) > 0
                    if (hasComposition) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ArenaStatusPill("Creatures: ${deck.creatureCount}", MaterialTheme.colorScheme.tertiary)
                            ArenaStatusPill("Spells: ${deck.spellCount}", MaterialTheme.colorScheme.secondary)
                            ArenaStatusPill("Artifacts/Ench: ${deck.artifactEnchantmentCount}", MaterialTheme.colorScheme.primary)
                            ArenaStatusPill("Lands: ${deck.landCount}", MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isActivePlayerDeck) {
                    Button(
                        onClick = onLoadForPlayer,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(primaryActionLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
                if (showEditButton) {
                    OutlinedButton(
                        onClick = onEditDeck,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Edit in Builder", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
                if (showOpponentToggle) {
                    OutlinedButton(
                        onClick = onToggleOpponentDeck,
                        border = BorderStroke(
                            1.dp,
                            if (isSelectedAsOpponent) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (isSelectedAsOpponent) "✓ Opponent" else "Opponent",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelectedAsOpponent) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SavedDecksPopupModal(
    savedDecks: List<SavedDeck>,
    activeDeckName: String,
    selectedOpponentDeckId: String? = null,
    showOpponentControls: Boolean = true,
    showEditButton: Boolean = true,
    primaryActionLabel: String = "Equip",
    onLoadForPlayer: (SavedDeck) -> Unit,
    onEditDeck: (SavedDeck) -> Unit,
    onToggleOpponentDeck: (SavedDeck) -> Unit = {},
    onResetOpponentDeck: () -> Unit = {},
    onDeleteDeck: (SavedDeck) -> Unit,
    onBuildOrImportNew: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var viewModeIndex by rememberSaveable { mutableIntStateOf(1) } // 0 = Compact, 1 = Detailed, 2 = Large

    val filteredDecks = remember(savedDecks, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            savedDecks
        } else {
            savedDecks.filter { deck ->
                deck.name.contains(trimmed, ignoreCase = true) ||
                    (deck.commanderName?.contains(trimmed, ignoreCase = true) == true) ||
                    deck.formatLabel.contains(trimmed, ignoreCase = true)
            }
        }
    }
    val listState = rememberLazyListState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .padding(vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Saved Decks (${savedDecks.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (showOpponentControls) {
                                "Equip a deck for yourself or assign an opponent deck"
                            } else {
                                "Choose a saved deck to load"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = onBuildOrImportNew,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New / Import", style = MaterialTheme.typography.labelSmall)
                        }
                        Button(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("Done", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 2. View Mode Switcher (Compact, Detailed, Large)
                ArenaSegmentedSelector(
                    options = listOf("Compact", "Detailed", "Large"),
                    selectedIndex = viewModeIndex,
                    onSelect = { viewModeIndex = it }
                )

                // 3. Search & Opponent Reset Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search saved decks, formats, or commanders...", style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = {
                            Icon(
                                imageVector = ArenaIcons.Search,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = ArenaIcons.Close,
                                        contentDescription = "Clear",
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )

                    if (showOpponentControls && selectedOpponentDeckId != null) {
                        OutlinedButton(
                            onClick = onResetOpponentDeck,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text(
                                text = "Reset Opp",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // 4. Saved Decks List (Compact, Detailed, or Large)
                if (filteredDecks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (savedDecks.isEmpty()) {
                                "No saved decks yet."
                            } else {
                                "No saved decks matching \"$searchQuery\"."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .arenaLazyVerticalScrollbar(listState),
                        verticalArrangement = Arrangement.spacedBy(
                            when (viewModeIndex) {
                                0 -> 6.dp
                                1 -> 8.dp
                                else -> 12.dp
                            }
                        )
                    ) {
                        items(filteredDecks, key = { it.deckId }) { saved ->
                            val isActivePlayerDeck = activeDeckName.equals(saved.name, ignoreCase = true)
                            val isSelectedAsOpponent = showOpponentControls && selectedOpponentDeckId == saved.deckId
                            when (viewModeIndex) {
                                0 -> {
                                    SavedDeckCompactRow(
                                        deck = saved,
                                        isActivePlayerDeck = isActivePlayerDeck,
                                        isSelectedAsOpponent = isSelectedAsOpponent,
                                        showOpponentToggle = showOpponentControls,
                                        showEditButton = showEditButton,
                                        primaryActionLabel = primaryActionLabel,
                                        onLoadForPlayer = { onLoadForPlayer(saved) },
                                        onEditDeck = { onEditDeck(saved) },
                                        onToggleOpponentDeck = { onToggleOpponentDeck(saved) },
                                        onDelete = { onDeleteDeck(saved) }
                                    )
                                }
                                1 -> {
                                    SavedDeckRow(
                                        deck = saved,
                                        isActivePlayerDeck = isActivePlayerDeck,
                                        isSelectedAsOpponent = isSelectedAsOpponent,
                                        showOpponentToggle = showOpponentControls,
                                        showEditButton = showEditButton,
                                        primaryActionLabel = primaryActionLabel,
                                        onLoadForPlayer = { onLoadForPlayer(saved) },
                                        onEditDeck = { onEditDeck(saved) },
                                        onToggleOpponentDeck = { onToggleOpponentDeck(saved) },
                                        onDelete = { onDeleteDeck(saved) }
                                    )
                                }
                                else -> {
                                    SavedDeckLargeCard(
                                        deck = saved,
                                        isActivePlayerDeck = isActivePlayerDeck,
                                        isSelectedAsOpponent = isSelectedAsOpponent,
                                        showOpponentToggle = showOpponentControls,
                                        showEditButton = showEditButton,
                                        primaryActionLabel = primaryActionLabel,
                                        onLoadForPlayer = { onLoadForPlayer(saved) },
                                        onEditDeck = { onEditDeck(saved) },
                                        onToggleOpponentDeck = { onToggleOpponentDeck(saved) },
                                        onDelete = { onDeleteDeck(saved) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class CommanderPickerItem(
    val name: String,
    val quantity: Int,
    val typeLine: String,
    val manaCost: String?,
    val zone: DeckZone
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CommanderPickerDialog(
    parseResult: DeckParseResult,
    selectedCommanderName: String?,
    onSelectCommander: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedZoneFilter by remember { mutableStateOf<DeckZone?>(null) }

    val allItems = remember(parseResult) {
        val resolvedItems = parseResult.resolvedCards.map { entry ->
            CommanderPickerItem(
                name = entry.card.name,
                quantity = entry.quantity,
                typeLine = entry.card.typeLine,
                manaCost = entry.card.manaCost,
                zone = entry.zone
            )
        }
        val unrecognizedItems = parseResult.unrecognizedCards.map { unknown ->
            CommanderPickerItem(
                name = unknown.name,
                quantity = unknown.quantity,
                typeLine = "Unrecognized Card",
                manaCost = null,
                zone = unknown.zone
            )
        }
        resolvedItems + unrecognizedItems
    }

    val filteredItems = remember(allItems, searchQuery, selectedZoneFilter) {
        val trimmed = searchQuery.trim()
        allItems.filter { item ->
            val matchesZone = when (selectedZoneFilter) {
                null -> true
                DeckZone.MAIN -> item.zone == DeckZone.MAIN || item.zone == DeckZone.COMMANDER
                DeckZone.SIDEBOARD -> item.zone == DeckZone.SIDEBOARD
                DeckZone.COMMANDER -> item.zone == DeckZone.COMMANDER
            }
            val matchesQuery = trimmed.isEmpty() ||
                item.name.contains(trimmed, ignoreCase = true) ||
                item.typeLine.contains(trimmed, ignoreCase = true)
            matchesZone && matchesQuery
        }
    }

    val libraryEntryCount = remember(allItems) {
        allItems.count { it.zone == DeckZone.MAIN || it.zone == DeckZone.COMMANDER }
    }
    val sideboardEntryCount = remember(allItems) {
        allItems.count { it.zone == DeckZone.SIDEBOARD }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Designate Commander",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.75f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search Library or Sideboard...") },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = ArenaIcons.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = ArenaIcons.Close,
                                    contentDescription = "Clear",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = selectedZoneFilter == null,
                        onClick = { selectedZoneFilter = null },
                        label = { Text("All (${allItems.size})") }
                    )
                    FilterChip(
                        selected = selectedZoneFilter == DeckZone.MAIN,
                        onClick = { selectedZoneFilter = DeckZone.MAIN },
                        label = { Text("Library ($libraryEntryCount)") }
                    )
                    FilterChip(
                        selected = selectedZoneFilter == DeckZone.SIDEBOARD,
                        onClick = { selectedZoneFilter = DeckZone.SIDEBOARD },
                        label = { Text("Sideboard ($sideboardEntryCount)") }
                    )
                }

                OutlinedButton(
                    onClick = { onSelectCommander(null) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (selectedCommanderName == null) {
                            "✓ No Commander (60-Card Match)"
                        } else {
                            "No Commander (60-Card Match)"
                        }
                    )
                }

                HorizontalDivider()

                if (filteredItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No matching cards in Library or Sideboard.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val commanderPickerListState = rememberLazyListState()
                    LazyColumn(
                        state = commanderPickerListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .arenaLazyVerticalScrollbar(commanderPickerListState),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredItems, key = { "${it.zone.name}_${it.name}" }) { item ->
                            val isSelected = selectedCommanderName != null &&
                                selectedCommanderName.equals(item.name, ignoreCase = true)
                            val zoneLabel = when (item.zone) {
                                DeckZone.SIDEBOARD -> "SIDEBOARD"
                                DeckZone.COMMANDER -> "COMMANDER"
                                DeckZone.MAIN -> "LIBRARY"
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = if (isSelected) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectCommander(item.name) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = (if (isSelected) "✓ " else "") +
                                                "${item.quantity}x ${item.name}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "$zoneLabel • ${item.typeLine}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (!item.manaCost.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        ManaCostPipsRow(
                                            manaCost = item.manaCost,
                                            pipSize = 18.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
