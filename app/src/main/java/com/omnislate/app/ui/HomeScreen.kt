package com.omnislate.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.data.remote.PreconCategory
import com.omnislate.app.data.remote.SyncProgress
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.domain.deck.PlayFormat
import com.omnislate.app.ui.home.AppSettingsDialog
import com.omnislate.app.ui.home.ArenaDeckBoxCard
import com.omnislate.app.ui.home.ChangeDeckCoverCardDialog
import com.omnislate.app.ui.home.CommanderPickerDialog
import com.omnislate.app.ui.home.DeckBoxFilterOption
import com.omnislate.app.ui.home.DeckBoxSortOption
import com.omnislate.app.ui.home.DeckThemeProfileDialog
import com.omnislate.app.ui.home.DecklistSummaryModal
import com.omnislate.app.ui.home.HeroPlayAndDeckCard
import com.omnislate.app.ui.home.RenameSavedDeckDialog
import com.omnislate.app.ui.home.SavedDecksPopupModal
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onStartPractice: () -> Unit,
    bottomBar: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val session = viewModel.session
    val decks = viewModel.decks
    val backups = decks.backups
    val settings = viewModel.settings

    val clipboardManager = LocalClipboardManager.current

    val cardCount by viewModel.catalog.cardCount.collectAsStateWithLifecycle()
    val syncProgress by viewModel.catalog.syncProgress.collectAsStateWithLifecycle()
    val deckNameInput by decks.deckNameInput.collectAsStateWithLifecycle()
    val deckParseResult by decks.deckParseResult.collectAsStateWithLifecycle()
    val isStartupDeckLoading by decks.isStartupDeckLoading.collectAsStateWithLifecycle()
    val selectedCommanderName by decks.selectedCommanderName.collectAsStateWithLifecycle()
    val savedDecks by decks.savedDecks.collectAsStateWithLifecycle()
    val backupFolderInfo by backups.backupFolderInfo.collectAsStateWithLifecycle()
    val deckBackupStatus by backups.deckBackupStatus.collectAsStateWithLifecycle()
    val isSyncingBackupFolder by backups.isSyncingBackupFolder.collectAsStateWithLifecycle()
    val selectedOpponentDeckId by decks.selectedOpponentDeckId.collectAsStateWithLifecycle()
    val savedMatches by session.board.savedMatches.collectAsStateWithLifecycle()
    val localFriendCode by session.localFriendCode.collectAsStateWithLifecycle()
    val localPlayerDisplayName by session.friends.localPlayerDisplayName.collectAsStateWithLifecycle()
    val appSettings by settings.appSettings.collectAsStateWithLifecycle()
    val incomingInvite by session.incomingInvite.collectAsStateWithLifecycle()

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            backups.linkAndSyncBackupFolder(treeUri)
        }
    }
    var playmatStatusMessage by remember { mutableStateOf<String?>(null) }
    val customPlaymatLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { imageUri ->
        if (imageUri != null) {
            settings.importCustomPlaymatFromUri(imageUri) { msg ->
                playmatStatusMessage = msg
            }
        }
    }

    var soloFormatIndex by rememberSaveable {
        mutableIntStateOf(if (appSettings.defaultStartingLife == 20) 1 else 0)
    }
    var soloPodSizeIndex by rememberSaveable {
        mutableIntStateOf((appSettings.defaultSoloPodSize - 2).coerceIn(0, 2))
    }

    LaunchedEffect(appSettings.defaultStartingLife) {
        soloFormatIndex = if (appSettings.defaultStartingLife == 20) 1 else 0
    }
    LaunchedEffect(appSettings.defaultSoloPodSize) {
        soloPodSizeIndex = (appSettings.defaultSoloPodSize - 2).coerceIn(0, 2)
    }

    var showSettingsDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var helpDialogInitialTab by remember { mutableStateOf(HelpGuideTab.BASICS) }
    var showIntroDialog by remember { mutableStateOf(false) }
    var showPreconImporterDialog by remember { mutableStateOf(false) }
    var showCommanderPickerDialog by remember { mutableStateOf(false) }
    var showDecklistPreviewDialog by remember { mutableStateOf(false) }
    var showSavedDecksPopup by remember { mutableStateOf(false) }
    var deckBoxSortName by rememberSaveable { mutableStateOf(DeckBoxSortOption.RECENTLY_UPDATED.name) }
    var deckBoxFilterName by rememberSaveable { mutableStateOf(DeckBoxFilterOption.ALL.name) }
    var deckPendingDeletion by remember { mutableStateOf<SavedDeck?>(null) }
    var deckPendingRename by remember { mutableStateOf<SavedDeck?>(null) }
    var deckPendingCoverChange by remember { mutableStateOf<SavedDeck?>(null) }
    var deckPendingThemeProfile by remember { mutableStateOf<SavedDeck?>(null) }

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
                                text = "OmniSlate",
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
                    IconButton(onClick = onStartPractice) {
                        Icon(
                            ArenaIcons.Target, contentDescription = "Practice controls",
                            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            helpDialogInitialTab = HelpGuideTab.BASICS
                            showHelpDialog = true
                        }
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Help,
                            contentDescription = "Controls & Help",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = { showSettingsDialog = true },
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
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
                    onAccept = { session.acceptIncomingInvite(activeInvite) },
                    onDismiss = session::dismissIncomingInvite
                )
            }

            // Quick DB Sync Banner (auto-updating progress OR empty DB prompt)
            val parseResult = deckParseResult
            val hasActiveDeckForChecklist = parseResult != null &&
                (parseResult.totalResolvedCount + parseResult.unrecognizedCards.sumOf { it.quantity }) > 0
            val hasLearnedControls = appSettings.hasCompletedPractice ||
                appSettings.hasStartedFirstMatch || savedMatches.isNotEmpty()
            val allGettingStartedDone = cardCount > 0 &&
                (savedDecks.isNotEmpty() || hasActiveDeckForChecklist) &&
                hasLearnedControls
            val showGettingStartedCard = !isStartupDeckLoading &&
                !appSettings.hasDismissedGettingStarted &&
                !allGettingStartedDone

            val isSyncingOracleHome = syncProgress.isSyncing
            if (isSyncingOracleHome) {
                val statusLine = syncProgress.statusLabel()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { session.navigateTo(AppDestination.ORACLE_TOOLS) }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Database,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Updating Oracle Card Database",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = statusLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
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
                    }
                }
            } else if (cardCount == 0 && !showGettingStartedCard) {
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
                        .clickable { session.navigateTo(AppDestination.ORACLE_TOOLS) }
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
                            onClick = { session.navigateTo(AppDestination.ORACLE_TOOLS) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Sync", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (showGettingStartedCard) {
                GettingStartedChecklistCard(
                    cardCount = cardCount,
                    isSyncingOracle = isSyncingOracleHome,
                    savedDecksCount = savedDecks.size,
                    hasActiveDeck = hasActiveDeckForChecklist,
                    hasLearnedControls = hasLearnedControls,
                    isBackupFolderLinked = backupFolderInfo.isCustomLinkedFolder,
                    onSyncOracle = { session.navigateTo(AppDestination.ORACLE_TOOLS) },
                    onAddDeck = session::openDeckBuilderWithActiveDeck,
                    onStartPractice = onStartPractice,
                    onLinkBackupFolder = { backupFolderLauncher.launch(backupFolderInfo.treeUri) },
                    onOpenHelpGuide = {
                        helpDialogInitialTab = HelpGuideTab.TABLETOP
                        showHelpDialog = true
                    },
                    onDismiss = {
                        settings.updateAppSettings { it.copy(hasDismissedGettingStarted = true) }
                    }
                )
            }

            // 1. Active Deck Spotlight & Launch Hero Card
            val activeSavedDeck = remember(savedDecks, deckNameInput) {
                savedDecks.firstOrNull { deckNameInput.equals(it.name, ignoreCase = true) }
            }
            HeroPlayAndDeckCard(
                deckNameInput = deckNameInput,
                parseResult = parseResult,
                isStartupDeckLoading = isStartupDeckLoading,
                selectedCommanderName = selectedCommanderName,
                customCoverImageUri = activeSavedDeck?.coverCardImageUri,
                savedDecksCount = savedDecks.size,
                soloFormatIndex = soloFormatIndex,
                onSelectSoloFormat = { soloFormatIndex = it },
                soloPodSizeIndex = soloPodSizeIndex,
                onSelectSoloPodSize = { soloPodSizeIndex = it },
                opponentDeckName = savedDecks.firstOrNull { it.deckId == selectedOpponentDeckId }?.name,
                savedGoldfishMatch = savedGoldfishMatch,
                onStartSoloMatch = {
                    val startingLife = if (soloFormatIndex == 0) 40 else 20
                    val playerCount = soloPodSizeIndex + 2
                    session.startNewGoldfishMatch(
                        startingLife = startingLife,
                        playerCount = playerCount
                    )
                },
                onResumeSoloMatch = {
                    savedGoldfishMatch?.let { session.resumeMatch(it.matchId) }
                },
                onOpenCommanderPicker = { showCommanderPickerDialog = true },
                onClearCommander = { decks.selectCommanderName(null) },
                onViewDecklist = { showDecklistPreviewDialog = true },
                onEditDeck = session::openDeckBuilderWithActiveDeck,
                onOpenPreconImporter = { showPreconImporterDialog = true },
                onOpenSavedDecksPopup = { showSavedDecksPopup = true },
                artworkCache = viewModel.artwork
            )

            // 2. Saved Decks Arena Deck Box Grid (All Decks + Sort / Filter Dropdowns)
            val deckBoxSort = remember(deckBoxSortName) {
                DeckBoxSortOption.entries.firstOrNull { it.name == deckBoxSortName }
                    ?: DeckBoxSortOption.RECENTLY_UPDATED
            }
            val deckBoxFilter = remember(deckBoxFilterName) {
                DeckBoxFilterOption.entries.firstOrNull { it.name == deckBoxFilterName }
                    ?: DeckBoxFilterOption.ALL
            }
            val visibleSavedDecks = remember(
                savedDecks,
                deckNameInput,
                selectedOpponentDeckId,
                deckBoxSort,
                deckBoxFilter
            ) {
                val filtered = savedDecks.filter { saved ->
                    when (deckBoxFilter) {
                        DeckBoxFilterOption.ALL -> true
                        DeckBoxFilterOption.EQUIPPED_ONLY -> {
                            deckNameInput.equals(saved.name, ignoreCase = true) ||
                                selectedOpponentDeckId == saved.deckId
                        }
                        DeckBoxFilterOption.COMMANDER -> {
                            !saved.commanderName.isNullOrBlank() || saved.cardCount >= 99
                        }
                        DeckBoxFilterOption.NON_COMMANDER -> {
                            saved.commanderName.isNullOrBlank() && saved.cardCount < 99
                        }
                        DeckBoxFilterOption.COLOR_W -> saved.colorIdentity.any { it.equals("W", ignoreCase = true) }
                        DeckBoxFilterOption.COLOR_U -> saved.colorIdentity.any { it.equals("U", ignoreCase = true) }
                        DeckBoxFilterOption.COLOR_B -> saved.colorIdentity.any { it.equals("B", ignoreCase = true) }
                        DeckBoxFilterOption.COLOR_R -> saved.colorIdentity.any { it.equals("R", ignoreCase = true) }
                        DeckBoxFilterOption.COLOR_G -> saved.colorIdentity.any { it.equals("G", ignoreCase = true) }
                        DeckBoxFilterOption.COLOR_MULTICOLOR -> {
                            saved.colorIdentity.distinctBy { it.uppercase() }.size >= 2
                        }
                        DeckBoxFilterOption.COLOR_COLORLESS -> {
                            saved.colorIdentity.isEmpty() ||
                                saved.colorIdentity.all { it.equals("C", ignoreCase = true) }
                        }
                    }
                }
                // Always pin the equipped player deck (and assigned opponent deck) on top regardless of sort order
                val equippedFirstComparator = compareBy<SavedDeck> { saved ->
                    when {
                        deckNameInput.equals(saved.name, ignoreCase = true) -> 0
                        selectedOpponentDeckId == saved.deckId -> 1
                        else -> 2
                    }
                }
                when (deckBoxSort) {
                    DeckBoxSortOption.RECENTLY_UPDATED -> filtered.sortedWith(
                        equippedFirstComparator
                            .thenByDescending { it.lastUpdatedTimestamp }
                            .thenBy { it.name.lowercase() }
                    )
                    DeckBoxSortOption.NAME_ASC -> filtered.sortedWith(
                        equippedFirstComparator
                            .thenBy { it.name.lowercase() }
                    )
                    DeckBoxSortOption.NAME_DESC -> filtered.sortedWith(
                        equippedFirstComparator
                            .thenByDescending { it.name.lowercase() }
                    )
                    DeckBoxSortOption.CARD_COUNT_DESC -> filtered.sortedWith(
                        equippedFirstComparator
                            .thenByDescending { it.cardCount }
                            .thenBy { it.name.lowercase() }
                    )
                    DeckBoxSortOption.AVG_CMC_ASC -> filtered.sortedWith(
                        equippedFirstComparator
                            .thenBy { if (it.averageCmc > 0f) 0 else 1 }
                            .thenBy { it.averageCmc }
                            .thenBy { it.name.lowercase() }
                    )
                }
            }
            var filterMenuExpanded by remember { mutableStateOf(false) }
            var sortMenuExpanded by remember { mutableStateOf(false) }

            ArenaSectionCard {
                ArenaSectionHeader(
                    title = "Saved Decks (${savedDecks.size})",
                    subtitle = if (deckBoxFilter == DeckBoxFilterOption.ALL) {
                        "Showing all ${visibleSavedDecks.size} deck boxes • Tap a box to equip"
                    } else {
                        "Showing ${visibleSavedDecks.size} of ${savedDecks.size} • ${deckBoxFilter.label}"
                    },
                    icon = ArenaIcons.Folder,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    trailing = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = { showPreconImporterDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp),
                                shape = RoundedCornerShape(9.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Crown,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Precons",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (savedDecks.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showSavedDecksPopup = true },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(30.dp),
                                    shape = RoundedCornerShape(9.dp)
                                ) {
                                    Icon(
                                        imageVector = ArenaIcons.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "List",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                )

                if (savedDecks.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "No saved decks yet. Open the Deck Builder tab in Cards & DB to build or import a deck, or restore backups from ${backupFolderInfo.displayPath}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { backupFolderLauncher.launch(backupFolderInfo.treeUri) },
                                enabled = !isSyncingBackupFolder,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Folder,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isSyncingBackupFolder) "Restoring..." else "Restore Decks from Folder",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (!deckBackupStatus.isNullOrBlank()) {
                                Text(
                                    text = deckBackupStatus.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                } else {
                    // Filter & Sort Dropdown Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Filter Dropdown
                        val isFilterActive = deckBoxFilter != DeckBoxFilterOption.ALL
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isFilterActive) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isFilterActive) {
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { filterMenuExpanded = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (deckBoxFilter.colorSymbol != null) {
                                        ManaSymbolPip(symbol = deckBoxFilter.colorSymbol, size = 15.dp)
                                    } else {
                                        Icon(
                                            imageVector = ArenaIcons.Filter,
                                            contentDescription = null,
                                            tint = if (isFilterActive) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = deckBoxFilter.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isFilterActive) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = ArenaIcons.ChevronDown,
                                        contentDescription = "Filter decks",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = filterMenuExpanded,
                                onDismissRequest = { filterMenuExpanded = false }
                            ) {
                                listOf(
                                    DeckBoxFilterOption.ALL,
                                    DeckBoxFilterOption.EQUIPPED_ONLY,
                                    DeckBoxFilterOption.COMMANDER,
                                    DeckBoxFilterOption.NON_COMMANDER
                                ).forEach { option ->
                                    val selected = option == deckBoxFilter
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        },
                                        trailingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = ArenaIcons.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            deckBoxFilterName = option.name
                                            filterMenuExpanded = false
                                        }
                                    )
                                }
                                HorizontalDivider()
                                listOf(
                                    DeckBoxFilterOption.COLOR_W,
                                    DeckBoxFilterOption.COLOR_U,
                                    DeckBoxFilterOption.COLOR_B,
                                    DeckBoxFilterOption.COLOR_R,
                                    DeckBoxFilterOption.COLOR_G,
                                    DeckBoxFilterOption.COLOR_MULTICOLOR,
                                    DeckBoxFilterOption.COLOR_COLORLESS
                                ).forEach { option ->
                                    val selected = option == deckBoxFilter
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        },
                                        leadingIcon = if (option.colorSymbol != null) {
                                            { ManaSymbolPip(symbol = option.colorSymbol, size = 18.dp) }
                                        } else {
                                            {
                                                Icon(
                                                    imageVector = ArenaIcons.Sparkles,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        },
                                        trailingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = ArenaIcons.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            deckBoxFilterName = option.name
                                            filterMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Sort Dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { sortMenuExpanded = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "Sort:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = deckBoxSort.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = ArenaIcons.ChevronDown,
                                        contentDescription = "Sort decks",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                DeckBoxSortOption.entries.forEach { option ->
                                    val selected = option == deckBoxSort
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        },
                                        trailingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = ArenaIcons.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            deckBoxSortName = option.name
                                            sortMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (selectedOpponentDeckId != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { decks.selectOpponentDeckId(null) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Text(
                                    text = "Reset Opponent Deck",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    if (visibleSavedDecks.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "No saved decks match \"${deckBoxFilter.label}\".",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedButton(
                                    onClick = { deckBoxFilterName = DeckBoxFilterOption.ALL.name },
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                    modifier = Modifier.height(32.dp),
                                    shape = RoundedCornerShape(9.dp)
                                ) {
                                    Text(
                                        text = "Show All Decks",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else {
                        // Arena-Style 2-Column Deck Box Grid (All matching saved decks)
                        val rows = visibleSavedDecks.chunked(2)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rows.forEach { rowDecks ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowDecks.forEach { saved ->
                                        val isActivePlayerDeck = deckNameInput.equals(saved.name, ignoreCase = true)
                                        ArenaDeckBoxCard(
                                            deck = saved,
                                            isActivePlayerDeck = isActivePlayerDeck,
                                            isSelectedAsOpponent = selectedOpponentDeckId == saved.deckId,
                                            onLoadForPlayer = { decks.loadSavedDeck(saved) },
                                            onEditDeck = { session.openDeckBuilderWithSavedDeck(saved) },
                                            onToggleOpponentDeck = {
                                                decks.selectOpponentDeckId(
                                                    if (selectedOpponentDeckId == saved.deckId) null else saved.deckId
                                                )
                                            },
                                            onRename = { deckPendingRename = saved },
                                            onChangeCoverCard = { deckPendingCoverChange = saved },
                                            onConfigureThemeProfile = { deckPendingThemeProfile = saved },
                                            onDelete = { deckPendingDeletion = saved },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rowDecks.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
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
                decks.selectCommanderName(chosenName)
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

    if (showSettingsDialog) {
        val activeCommanderArtUri = remember(
            currentParsedDeck,
            selectedCommanderName,
            savedDecks,
            deckNameInput
        ) {
            val activeSavedDeck = savedDecks.firstOrNull {
                deckNameInput.equals(it.name, ignoreCase = true)
            }
            val fromParsed = currentParsedDeck?.let { parsed ->
                val explicitCmdr = selectedCommanderName?.trim()?.takeIf { it.isNotEmpty() }
                val match = parsed.resolvedCards.firstOrNull { rc ->
                    val uri = rc.customImageUri?.takeIf { it.isNotBlank() } ?: rc.card.imageUriNormal
                    !uri.isNullOrBlank() && (
                        (explicitCmdr != null && rc.card.name.equals(explicitCmdr, ignoreCase = true)) ||
                            rc.zone == DeckZone.COMMANDER
                        )
                }
                match?.let { it.customImageUri?.takeIf { u -> u.isNotBlank() } ?: it.card.imageUriNormal }
                    ?: parsed.resolvedCards
                        .firstNotNullOfOrNull { rc ->
                            rc.customImageUri?.takeIf { it.isNotBlank() }
                                ?: rc.card.imageUriNormal?.takeIf { it.isNotBlank() }
                        }
            }
            activeSavedDeck?.coverCardImageUri?.takeIf { it.isNotBlank() }
                ?: fromParsed
                ?: activeSavedDeck?.commanderImageUri?.takeIf { it.isNotBlank() }
                ?: activeSavedDeck?.effectiveCoverImageUri?.takeIf { it.isNotBlank() }
                ?: savedDecks.firstOrNull { !it.effectiveCoverImageUri.isNullOrBlank() }?.effectiveCoverImageUri
                ?: savedDecks.firstOrNull { !it.commanderImageUri.isNullOrBlank() }?.commanderImageUri
        }
        AppSettingsDialog(
            appSettings = appSettings,
            onUpdateSettings = settings::updateAppSettings,
            onUpdateCustomThemeColors = settings::applyCustomThemeColors,
            onSaveCustomThemeSlot = settings::saveCustomThemeSlot,
            onDeleteCustomThemeSlot = settings::deleteCustomThemeSlot,
            commanderBackdropUri = activeCommanderArtUri,
            displayName = localPlayerDisplayName,
            onDisplayNameChange = session.friends::onLocalPlayerDisplayNameChange,
            friendCode = localFriendCode,
            onCopyFriendCode = {
                if (localFriendCode.isNotEmpty()) {
                    clipboardManager.setText(AnnotatedString(localFriendCode))
                }
            },
            cardCount = cardCount,
            syncProgress = syncProgress,
            onStartOracleSync = viewModel.catalog::startOracleSync,
            onOpenOracleTools = {
                showSettingsDialog = false
                session.navigateTo(AppDestination.ORACLE_TOOLS)
            },
            backupFolderInfo = backupFolderInfo,
            backupStatusMessage = deckBackupStatus,
            isSyncingBackup = isSyncingBackupFolder,
            onPickBackupFolder = { backupFolderLauncher.launch(backupFolderInfo.treeUri) },
            onRestoreFromLinkedFolder = backups::restoreDecksFromLinkedFolder,
            onClearBackupStatus = backups::clearDeckBackupStatus,
            onClearImageCache = viewModel.artwork::clear,
            playmatStatusMessage = playmatStatusMessage,
            onPickCustomPlaymatPhoto = { customPlaymatLauncher.launch("image/*") },
            onClearCustomPlaymatPhoto = {
                settings.clearCustomPlaymat { msg -> playmatStatusMessage = msg }
            },
            onOpenHelpGuide = {
                showSettingsDialog = false
                helpDialogInitialTab = HelpGuideTab.BASICS
                showHelpDialog = true
            },
            onReplayIntro = {
                showSettingsDialog = false
                showIntroDialog = true
            },
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (showPreconImporterDialog) {
        PreconImporterModalHost(
            viewModel = viewModel,
            initialCategory = PreconCategory.defaultForPlayFormat(
                PlayFormat.fromStoredName(appSettings.defaultDeckFormat)
            ),
            onDismiss = { showPreconImporterDialog = false }
        )
    }

    if (showHelpDialog) {
        HelpAndControlsDialog(
            initialTab = helpDialogInitialTab,
            isInMatch = false,
            onStartPractice = onStartPractice,
            onReplayIntro = { showIntroDialog = true },
            onDismiss = { showHelpDialog = false }
        )
    }

    if (showIntroDialog || (!appSettings.hasSeenIntroGuide && !isStartupDeckLoading)) {
        FirstLaunchIntroDialog(
            cardCount = cardCount,
            isSyncingOracle = syncProgress.isSyncing,
            onStartPractice = onStartPractice,
            onOpenCardsAndDb = { session.navigateTo(AppDestination.ORACLE_TOOLS) },
            onOpenFullGuide = {
                helpDialogInitialTab = HelpGuideTab.TABLETOP
                showHelpDialog = true
            },
            onFinish = {
                showIntroDialog = false
                if (!appSettings.hasSeenIntroGuide) {
                    settings.updateAppSettings { it.copy(hasSeenIntroGuide = true) }
                }
            }
        )
    }

    if (showSavedDecksPopup) {
        SavedDecksPopupModal(
            savedDecks = savedDecks,
            activeDeckName = deckNameInput,
            selectedOpponentDeckId = selectedOpponentDeckId,
            onLoadForPlayer = { saved ->
                decks.loadSavedDeck(saved)
            },
            onEditDeck = { saved ->
                showSavedDecksPopup = false
                session.openDeckBuilderWithSavedDeck(saved)
            },
            onToggleOpponentDeck = { saved ->
                decks.selectOpponentDeckId(
                    if (selectedOpponentDeckId == saved.deckId) null else saved.deckId
                )
            },
            onResetOpponentDeck = { decks.selectOpponentDeckId(null) },
            onRenameDeck = { saved -> deckPendingRename = saved },
            onChangeCoverCard = { saved -> deckPendingCoverChange = saved },
            onConfigureThemeProfile = { saved -> deckPendingThemeProfile = saved },
            onDeleteDeck = { saved -> deckPendingDeletion = saved },
            onDismiss = { showSavedDecksPopup = false }
        )
    }

    val pendingRenameDeck = deckPendingRename
    if (pendingRenameDeck != null) {
        RenameSavedDeckDialog(
            deck = pendingRenameDeck,
            existingDeckNames = savedDecks
                .filter { it.deckId != pendingRenameDeck.deckId }
                .map { it.name },
            onConfirmRename = { newName ->
                decks.renameSavedDeck(pendingRenameDeck.deckId, newName)
                deckPendingRename = null
            },
            onDismiss = { deckPendingRename = null }
        )
    }

    val pendingCoverDeck = deckPendingCoverChange
    if (pendingCoverDeck != null) {
        ChangeDeckCoverCardDialog(
            deck = pendingCoverDeck,
            onLoadDeckCards = decks::loadCoverCardOptionsForDeck,
            onSearchDbCards = decks::searchCoverCardOptionsInDb,
            onSelectCoverCard = { cardName, imageUri ->
                decks.updateSavedDeckCoverCard(pendingCoverDeck.deckId, cardName, imageUri)
                deckPendingCoverChange = null
            },
            onDismiss = { deckPendingCoverChange = null }
        )
    }

    val pendingThemeDeck = deckPendingThemeProfile
    if (pendingThemeDeck != null) {
        DeckThemeProfileDialog(
            deck = pendingThemeDeck,
            savedCustomThemes = appSettings.savedCustomThemes,
            onSaveProfile = { tabletopThemeId, pattern, sleeveId, slotId ->
                decks.updateSavedDeckThemeProfile(
                    deckId = pendingThemeDeck.deckId,
                    preferredTabletopThemeId = tabletopThemeId,
                    preferredPlaymatPattern = pattern,
                    preferredCardSleeveId = sleeveId,
                    preferredCustomThemeSlotId = slotId
                )
                deckPendingThemeProfile = null
            },
            onDismiss = { deckPendingThemeProfile = null }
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
                        decks.deleteSavedDeck(pendingDeleteDeck.deckId)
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
