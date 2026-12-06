package com.omnislate.app.ui

import com.omnislate.app.ads.OmniSlateAdPrivacySettingsRow
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import com.omnislate.app.BuildConfig
import kotlin.math.roundToInt
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.omnislate.app.data.persistence.BackupFolderInfo
import com.omnislate.app.data.persistence.MatchSummary
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.data.remote.PreconCategory
import com.omnislate.app.data.remote.SyncProgress
import com.omnislate.app.domain.deck.DeckParseResult
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.domain.deck.PlayFormat
import com.omnislate.app.ui.theme.AppThemeId
import com.omnislate.app.ui.theme.ArenaCardBackView
import com.omnislate.app.ui.theme.CardSleeveId
import com.omnislate.app.ui.theme.CollapsibleThemeSubsection
import com.omnislate.app.ui.theme.CustomThemeEditorTarget
import com.omnislate.app.ui.theme.CustomThemePaletteConfig
import com.omnislate.app.ui.theme.PlaymatPattern
import com.omnislate.app.ui.theme.SavedCustomThemeSlot
import com.omnislate.app.ui.theme.SleeveCategory
import com.omnislate.app.ui.theme.TabletopThemeId
import com.omnislate.app.ui.theme.ThemeAppearanceSelectorSection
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
    val syncProgress by viewModel.syncProgress.collectAsStateWithLifecycle()
    val deckNameInput by viewModel.deckNameInput.collectAsStateWithLifecycle()
    val deckParseResult by viewModel.deckParseResult.collectAsStateWithLifecycle()
    val isStartupDeckLoading by viewModel.isStartupDeckLoading.collectAsStateWithLifecycle()
    val selectedCommanderName by viewModel.selectedCommanderName.collectAsStateWithLifecycle()
    val savedDecks by viewModel.savedDecks.collectAsStateWithLifecycle()
    val backupFolderInfo by viewModel.backupFolderInfo.collectAsStateWithLifecycle()
    val deckBackupStatus by viewModel.deckBackupStatus.collectAsStateWithLifecycle()
    val isSyncingBackupFolder by viewModel.isSyncingBackupFolder.collectAsStateWithLifecycle()
    val selectedOpponentDeckId by viewModel.selectedOpponentDeckId.collectAsStateWithLifecycle()
    val savedMatches by viewModel.savedMatches.collectAsStateWithLifecycle()
    val localFriendCode by viewModel.localFriendCode.collectAsStateWithLifecycle()
    val localPlayerDisplayName by viewModel.localPlayerDisplayName.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val incomingInvite by viewModel.incomingInvite.collectAsStateWithLifecycle()

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.linkAndSyncBackupFolder(treeUri)
        }
    }
    var playmatStatusMessage by remember { mutableStateOf<String?>(null) }
    val customPlaymatLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { imageUri ->
        if (imageUri != null) {
            viewModel.importCustomPlaymatFromUri(imageUri) { msg ->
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
                    onAccept = { viewModel.acceptIncomingInvite(activeInvite) },
                    onDismiss = viewModel::dismissIncomingInvite
                )
            }

            // Quick DB Sync Banner (auto-updating progress OR empty DB prompt)
            val parseResult = deckParseResult
            val hasActiveDeckForChecklist = parseResult != null &&
                (parseResult.totalResolvedCount + parseResult.unrecognizedCards.sumOf { it.quantity }) > 0
            val hasStartedAnyMatch = appSettings.hasStartedFirstMatch || savedMatches.isNotEmpty()
            val allGettingStartedDone = cardCount > 0 &&
                (savedDecks.isNotEmpty() || hasActiveDeckForChecklist) &&
                hasStartedAnyMatch
            val showGettingStartedCard = !isStartupDeckLoading &&
                !appSettings.hasDismissedGettingStarted &&
                !allGettingStartedDone

            val isSyncingOracleHome = syncProgress is SyncProgress.FetchingMetadata ||
                syncProgress is SyncProgress.Streaming ||
                syncProgress is SyncProgress.RebuildingSearchIndex
            if (isSyncingOracleHome) {
                val streamingProgress = syncProgress as? SyncProgress.Streaming
                val statusLine = when (val prog = syncProgress) {
                    is SyncProgress.FetchingMetadata -> "Checking Scryfall Oracle catalog..."
                    is SyncProgress.Streaming -> String.format(
                        Locale.US,
                        "Updating card database — %,d cards synced...",
                        prog.cardsSynced
                    )
                    is SyncProgress.RebuildingSearchIndex -> "Finishing search index rebuild..."
                    else -> "Updating Oracle card database..."
                }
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
                        .clickable { viewModel.navigateTo(AppDestination.ORACLE_TOOLS) }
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
                        val fraction = streamingProgress?.fraction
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

            if (showGettingStartedCard) {
                GettingStartedChecklistCard(
                    cardCount = cardCount,
                    isSyncingOracle = isSyncingOracleHome,
                    savedDecksCount = savedDecks.size,
                    hasActiveDeck = hasActiveDeckForChecklist,
                    hasStartedMatch = hasStartedAnyMatch,
                    isBackupFolderLinked = backupFolderInfo.isCustomLinkedFolder,
                    onSyncOracle = { viewModel.navigateTo(AppDestination.ORACLE_TOOLS) },
                    onAddDeck = viewModel::openDeckBuilderWithActiveDeck,
                    onStartSoloMatch = {
                        val startingLife = if (soloFormatIndex == 0) 40 else 20
                        val playerCount = soloPodSizeIndex + 2
                        viewModel.startNewGoldfishMatch(
                            startingLife = startingLife,
                            playerCount = playerCount
                        )
                    },
                    onLinkBackupFolder = { backupFolderLauncher.launch(backupFolderInfo.treeUri) },
                    onOpenHelpGuide = {
                        helpDialogInitialTab = HelpGuideTab.TABLETOP
                        showHelpDialog = true
                    },
                    onDismiss = {
                        viewModel.updateAppSettings { it.copy(hasDismissedGettingStarted = true) }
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
                    viewModel.startNewGoldfishMatch(
                        startingLife = startingLife,
                        playerCount = playerCount
                    )
                },
                onResumeSoloMatch = {
                    savedGoldfishMatch?.let { viewModel.resumeMatch(it.matchId) }
                },
                onOpenCommanderPicker = { showCommanderPickerDialog = true },
                onClearCommander = { viewModel.selectCommanderName(null) },
                onViewDecklist = { showDecklistPreviewDialog = true },
                onEditDeck = viewModel::openDeckBuilderWithActiveDeck,
                onOpenPreconImporter = { showPreconImporterDialog = true },
                onOpenSavedDecksPopup = { showSavedDecksPopup = true }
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
                                onClick = { viewModel.selectOpponentDeckId(null) },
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
                                            onLoadForPlayer = { viewModel.loadSavedDeck(saved) },
                                            onEditDeck = { viewModel.openDeckBuilderWithSavedDeck(saved) },
                                            onToggleOpponentDeck = {
                                                viewModel.selectOpponentDeckId(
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
            onUpdateSettings = viewModel::updateAppSettings,
            onUpdateCustomThemeColors = viewModel::applyCustomThemeColors,
            onSaveCustomThemeSlot = viewModel::saveCustomThemeSlot,
            onDeleteCustomThemeSlot = viewModel::deleteCustomThemeSlot,
            commanderBackdropUri = activeCommanderArtUri,
            displayName = localPlayerDisplayName,
            onDisplayNameChange = viewModel::onLocalPlayerDisplayNameChange,
            friendCode = localFriendCode,
            onCopyFriendCode = {
                if (localFriendCode.isNotEmpty()) {
                    clipboardManager.setText(AnnotatedString(localFriendCode))
                }
            },
            cardCount = cardCount,
            syncProgress = syncProgress,
            onStartOracleSync = viewModel::startOracleSync,
            onOpenOracleTools = {
                showSettingsDialog = false
                viewModel.navigateTo(AppDestination.ORACLE_TOOLS)
            },
            backupFolderInfo = backupFolderInfo,
            backupStatusMessage = deckBackupStatus,
            isSyncingBackup = isSyncingBackupFolder,
            onPickBackupFolder = { backupFolderLauncher.launch(backupFolderInfo.treeUri) },
            onRestoreFromLinkedFolder = viewModel::restoreDecksFromLinkedFolder,
            onClearBackupStatus = viewModel::clearDeckBackupStatus,
            onClearImageCache = viewModel::clearCardImageCache,
            playmatStatusMessage = playmatStatusMessage,
            onPickCustomPlaymatPhoto = { customPlaymatLauncher.launch("image/*") },
            onClearCustomPlaymatPhoto = {
                viewModel.clearCustomPlaymat { msg -> playmatStatusMessage = msg }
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
            onReplayIntro = { showIntroDialog = true },
            onDismiss = { showHelpDialog = false }
        )
    }

    val isSyncingOracleForIntro = syncProgress is SyncProgress.FetchingMetadata ||
        syncProgress is SyncProgress.Streaming ||
        syncProgress is SyncProgress.RebuildingSearchIndex
    if (showIntroDialog || (!appSettings.hasSeenIntroGuide && !isStartupDeckLoading)) {
        FirstLaunchIntroDialog(
            cardCount = cardCount,
            isSyncingOracle = isSyncingOracleForIntro,
            onOpenCardsAndDb = { viewModel.navigateTo(AppDestination.ORACLE_TOOLS) },
            onOpenFullGuide = {
                helpDialogInitialTab = HelpGuideTab.TABLETOP
                showHelpDialog = true
            },
            onFinish = {
                showIntroDialog = false
                if (!appSettings.hasSeenIntroGuide) {
                    viewModel.updateAppSettings { it.copy(hasSeenIntroGuide = true) }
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
                viewModel.renameSavedDeck(pendingRenameDeck.deckId, newName)
                deckPendingRename = null
            },
            onDismiss = { deckPendingRename = null }
        )
    }

    val pendingCoverDeck = deckPendingCoverChange
    if (pendingCoverDeck != null) {
        ChangeDeckCoverCardDialog(
            deck = pendingCoverDeck,
            onLoadDeckCards = viewModel::loadCoverCardOptionsForDeck,
            onSearchDbCards = viewModel::searchCoverCardOptionsInDb,
            onSelectCoverCard = { cardName, imageUri ->
                viewModel.updateSavedDeckCoverCard(pendingCoverDeck.deckId, cardName, imageUri)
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
                viewModel.updateSavedDeckThemeProfile(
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

                // Collapsible Active Deck / Test Deck Options (Commander, Format, Pod Size, Opponent Deck)
                var testOptionsExpanded by rememberSaveable { mutableStateOf(false) }
                val formatShort = if (soloFormatIndex == 0) "40 Life" else "20 Life"
                val podShort = when (soloPodSizeIndex) {
                    0 -> "1v1"
                    1 -> "3P Pod"
                    else -> "4P Pod"
                }
                val optionsSummary = buildString {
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
                            }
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
private fun SavedDeckOptionsGearButton(
    onRename: () -> Unit,
    onChangeCoverCard: () -> Unit,
    onConfigureThemeProfile: (() -> Unit)? = null,
    onDelete: () -> Unit,
    buttonSize: androidx.compose.ui.unit.Dp = 30.dp,
    iconSize: androidx.compose.ui.unit.Dp = 16.dp
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box {
        IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.size(buttonSize)
        ) {
            Icon(
                imageVector = ArenaIcons.Settings,
                contentDescription = "Deck options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize)
            )
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Rename Deck", style = MaterialTheme.typography.bodyMedium) },
                leadingIcon = {
                    Icon(
                        imageVector = ArenaIcons.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onRename()
                }
            )
            DropdownMenuItem(
                text = { Text("Change Cover Card", style = MaterialTheme.typography.bodyMedium) },
                leadingIcon = {
                    Icon(
                        imageVector = ArenaIcons.Image,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onChangeCoverCard()
                }
            )
            if (onConfigureThemeProfile != null) {
                DropdownMenuItem(
                    text = { Text("Deck Theme & Sleeve", style = MaterialTheme.typography.bodyMedium) },
                    leadingIcon = {
                        Icon(
                            imageVector = ArenaIcons.Sparkles,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onConfigureThemeProfile()
                    }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Delete Deck",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = ArenaIcons.Trash,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onDelete()
                }
            )
        }
    }
}

@Composable
private fun ArenaDeckBoxCard(
    deck: SavedDeck,
    isActivePlayerDeck: Boolean,
    isSelectedAsOpponent: Boolean,
    onLoadForPlayer: () -> Unit,
    onEditDeck: () -> Unit,
    onToggleOpponentDeck: () -> Unit,
    onRename: () -> Unit,
    onChangeCoverCard: () -> Unit,
    onConfigureThemeProfile: () -> Unit = {},
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentBorder = when {
        isActivePlayerDeck -> MaterialTheme.colorScheme.primary
        isSelectedAsOpponent -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val lidTopColor = when {
        isActivePlayerDeck -> Color(0xFF2B3446)
        isSelectedAsOpponent -> Color(0xFF1A3142)
        else -> Color(0xFF1F2736)
    }
    val lidBottomColor = Color(0xFF121826)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0E1420),
        border = BorderStroke(
            width = if (isActivePlayerDeck || isSelectedAsOpponent) 1.6.dp else 1.dp,
            color = accentBorder.copy(alpha = if (isActivePlayerDeck || isSelectedAsOpponent) 0.85f else 0.7f)
        ),
        shadowElevation = if (isActivePlayerDeck) 8.dp else 4.dp,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onLoadForPlayer() }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Sculpted MTG Arena Deck Box Top Lid with Centered Thumb-Notch Cutout
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(lidTopColor, lidBottomColor)
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    // Subtle metallic highlight along lid top
                    drawLine(
                        color = accentBorder.copy(alpha = 0.45f),
                        start = Offset(0f, 1.dp.toPx()),
                        end = Offset(w, 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                    // Lid seam line with Arena-style center trapezoidal/curved thumb notch
                    val notchHalfW = 18.dp.toPx()
                    val notchDepth = 7.dp.toPx()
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
                        color = Color.Black.copy(alpha = 0.75f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx())
                    )
                    // Dark recess inside notch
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

            // 2. Deck Box Front Face: Zoomed Card Artwork Window + Floating Nameplate
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.08f)
                    .clip(RoundedCornerShape(0.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1A2334), Color(0xFF0B101A))
                        )
                    )
            ) {
                val coverUri = deck.effectiveCoverImageUri
                if (!coverUri.isNullOrBlank()) {
                    // Zoom directly into MTG card illustration window (~12%..54% vertical, 17%..83% horizontal)
                    AsyncImage(
                        model = coverUri,
                        contentDescription = deck.coverCardName ?: deck.commanderName ?: deck.name,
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
                    Icon(
                        imageVector = ArenaIcons.Cards,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .size(54.dp)
                            .align(Alignment.Center)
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
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.68f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Deep bottom scrim for razor-sharp nameplate readability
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
                                    Color(0xF0080D17)
                                )
                            )
                        )
                )

                // Top-Left Active Status Pill(s)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isActivePlayerDeck) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)
                        ) {
                            Text(
                                text = "EQUIPPED",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (isSelectedAsOpponent) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.92f)
                        ) {
                            Text(
                                text = "OPP",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (deck.hasCustomThemeProfile) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.92f)
                        ) {
                            Text(
                                text = "THEMED",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Top-Right Options Gear (Rename, Change Cover Card, Deck Theme & Sleeve, Delete)
                Surface(
                    shape = CircleShape,
                    color = Color(0xAA0B101B),
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    SavedDeckOptionsGearButton(
                        onRename = onRename,
                        onChangeCoverCard = onChangeCoverCard,
                        onConfigureThemeProfile = onConfigureThemeProfile,
                        onDelete = onDelete,
                        buttonSize = 26.dp,
                        iconSize = 14.dp
                    )
                }

                // Bottom Centered Arena Nameplate: Mana Pips + Deck Name + Card Count
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (deck.colorIdentity.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            deck.colorIdentity.forEach { sym ->
                                ManaSymbolPip(symbol = sym, size = 15.dp)
                            }
                        }
                    }

                    Text(
                        text = deck.name,
                        style = MaterialTheme.typography.titleSmall.copy(
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.9f),
                                offset = Offset(0f, 1.5f),
                                blurRadius = 4f
                            )
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "${deck.cardCount} cards • ${deck.formatLabel}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFCBD5E1),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 3. Compact Action Tray at Base of Deck Box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF101726))
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isActivePlayerDeck) {
                    FilledTonalButton(
                        onClick = onLoadForPlayer,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp),
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Text("Equip", fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onEditDeck,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp),
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Text("Edit", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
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
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp),
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Text(
                        text = if (isSelectedAsOpponent) "✓ Opp" else "Opp",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelectedAsOpponent) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private enum class DeckBoxSortOption(val label: String) {
    RECENTLY_UPDATED("Recently Updated"),
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    CARD_COUNT_DESC("Most Cards"),
    AVG_CMC_ASC("Lowest Avg Mana")
}

private enum class DeckBoxFilterOption(
    val label: String,
    val colorSymbol: String? = null
) {
    ALL("All Decks"),
    EQUIPPED_ONLY("Equipped / Opp"),
    COMMANDER("Commander (EDH)"),
    NON_COMMANDER("60-Card / Other"),
    COLOR_W("White", "W"),
    COLOR_U("Blue", "U"),
    COLOR_B("Black", "B"),
    COLOR_R("Red", "R"),
    COLOR_G("Green", "G"),
    COLOR_MULTICOLOR("Multicolor (2+)"),
    COLOR_COLORLESS("Colorless", "C")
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
    onRename: () -> Unit = {},
    onChangeCoverCard: () -> Unit = {},
    onConfigureThemeProfile: (() -> Unit)? = null,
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Row: Full-width readable deck name + mana color pips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = deck.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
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
            }

            // Bottom Row: Compact metadata on left + quick action buttons on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${deck.cardCount} cards • ${deck.formatLabel}" +
                        (deck.commanderName?.let { " • $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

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
                    SavedDeckOptionsGearButton(
                        onRename = onRename,
                        onChangeCoverCard = onChangeCoverCard,
                        onConfigureThemeProfile = onConfigureThemeProfile,
                        onDelete = onDelete,
                        buttonSize = 28.dp,
                        iconSize = 15.dp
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
    onRename: () -> Unit = {},
    onChangeCoverCard: () -> Unit = {},
    onConfigureThemeProfile: (() -> Unit)? = null,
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
                val coverArtUri = deck.effectiveCoverImageUri
                if (coverArtUri != null) {
                    AsyncImage(
                        model = coverArtUri,
                        contentDescription = deck.coverCardName ?: deck.commanderName ?: deck.name,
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
                    SavedDeckOptionsGearButton(
                        onRename = onRename,
                        onChangeCoverCard = onChangeCoverCard,
                        onConfigureThemeProfile = onConfigureThemeProfile,
                        onDelete = onDelete,
                        buttonSize = 30.dp,
                        iconSize = 16.dp
                    )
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
    onRename: () -> Unit = {},
    onChangeCoverCard: () -> Unit = {},
    onConfigureThemeProfile: (() -> Unit)? = null,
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
                    val coverArtUri = deck.effectiveCoverImageUri
                    if (coverArtUri != null) {
                        AsyncImage(
                            model = coverArtUri,
                            contentDescription = deck.coverCardName ?: deck.commanderName ?: deck.name,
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
                                if (deck.hasCustomThemeProfile) {
                                    ArenaStatusPill(
                                        text = "Themed",
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }

                        SavedDeckOptionsGearButton(
                            onRename = onRename,
                            onChangeCoverCard = onChangeCoverCard,
                            onConfigureThemeProfile = onConfigureThemeProfile,
                            onDelete = onDelete,
                            buttonSize = 32.dp,
                            iconSize = 17.dp
                        )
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
    onRenameDeck: (SavedDeck) -> Unit = {},
    onChangeCoverCard: (SavedDeck) -> Unit = {},
    onConfigureThemeProfile: ((SavedDeck) -> Unit)? = null,
    onDeleteDeck: (SavedDeck) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var viewModeIndex by rememberSaveable { mutableIntStateOf(1) } // 0 = Compact, 1 = Detailed, 2 = Large

    val filteredDecks = remember(savedDecks, searchQuery, activeDeckName, selectedOpponentDeckId, showOpponentControls) {
        val trimmed = searchQuery.trim()
        val matched = if (trimmed.isEmpty()) {
            savedDecks
        } else {
            savedDecks.filter { deck ->
                deck.name.contains(trimmed, ignoreCase = true) ||
                    (deck.commanderName?.contains(trimmed, ignoreCase = true) == true) ||
                    deck.formatLabel.contains(trimmed, ignoreCase = true)
            }
        }
        matched.sortedBy { deck ->
            when {
                activeDeckName.equals(deck.name, ignoreCase = true) -> 0
                showOpponentControls && selectedOpponentDeckId == deck.deckId -> 1
                else -> 2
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

                    Button(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Done", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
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
                                        onRename = { onRenameDeck(saved) },
                                        onChangeCoverCard = { onChangeCoverCard(saved) },
                                        onConfigureThemeProfile = onConfigureThemeProfile?.let { cb -> { cb(saved) } },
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
                                        onRename = { onRenameDeck(saved) },
                                        onChangeCoverCard = { onChangeCoverCard(saved) },
                                        onConfigureThemeProfile = onConfigureThemeProfile?.let { cb -> { cb(saved) } },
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
                                        onRename = { onRenameDeck(saved) },
                                        onChangeCoverCard = { onChangeCoverCard(saved) },
                                        onConfigureThemeProfile = onConfigureThemeProfile?.let { cb -> { cb(saved) } },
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

@Composable
internal fun RenameSavedDeckDialog(
    deck: SavedDeck,
    existingDeckNames: List<String>,
    onConfirmRename: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var nameInput by remember(deck.deckId, deck.name) { mutableStateOf(deck.name) }
    val trimmed = nameInput.trim()
    val isDuplicate = trimmed.isNotEmpty() && existingDeckNames.any { it.equals(trimmed, ignoreCase = true) }
    val canSave = trimmed.isNotEmpty() && trimmed != deck.name && !isDuplicate

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Rename Deck",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Deck Name") },
                    singleLine = true,
                    isError = isDuplicate,
                    supportingText = if (isDuplicate) {
                        { Text("Another saved deck already uses this name.") }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmRename(trimmed) },
                enabled = canSave
            ) {
                Text("Save Name", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun ChangeDeckCoverCardDialog(
    deck: SavedDeck,
    onLoadDeckCards: suspend (SavedDeck) -> List<CoverCardOption>,
    onSearchDbCards: suspend (String) -> List<CoverCardOption>,
    onSelectCoverCard: (cardName: String?, imageUri: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var sourceTabIndex by rememberSaveable(deck.deckId) { mutableIntStateOf(0) } // 0 = In Deck, 1 = All Cards DB
    var searchQuery by remember(deck.deckId) { mutableStateOf("") }
    var deckOptions by remember(deck.deckId) { mutableStateOf<List<CoverCardOption>>(emptyList()) }
    var dbOptions by remember(deck.deckId) { mutableStateOf<List<CoverCardOption>>(emptyList()) }
    var isLoadingDeck by remember(deck.deckId) { mutableStateOf(true) }
    var isSearchingDb by remember(deck.deckId) { mutableStateOf(false) }

    LaunchedEffect(deck.deckId, deck.rawContent) {
        isLoadingDeck = true
        deckOptions = onLoadDeckCards(deck)
        isLoadingDeck = false
    }

    LaunchedEffect(sourceTabIndex, searchQuery) {
        if (sourceTabIndex != 1) return@LaunchedEffect
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            dbOptions = emptyList()
            isSearchingDb = false
            return@LaunchedEffect
        }
        isSearchingDb = true
        delay(200)
        dbOptions = onSearchDbCards(trimmed)
        isSearchingDb = false
    }

    val displayedOptions = remember(sourceTabIndex, searchQuery, deckOptions, dbOptions) {
        if (sourceTabIndex == 0) {
            val q = searchQuery.trim()
            if (q.isEmpty()) deckOptions
            else deckOptions.filter {
                it.name.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true)
            }
        } else {
            dbOptions
        }
    }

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
                .fillMaxHeight(0.86f)
                .padding(vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Change Cover Card",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = deck.coverCardName?.let { "${deck.name} • Current: $it" }
                                ?: "${deck.name} • Using default cover",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (deck.coverCardImageUri != null) {
                            OutlinedButton(
                                onClick = { onSelectCoverCard(null, null) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Reset", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Button(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Close", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                ArenaSegmentedSelector(
                    options = listOf("In This Deck (${deckOptions.size})", "Search All Cards"),
                    selectedIndex = sourceTabIndex,
                    onSelect = { sourceTabIndex = it }
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = if (sourceTabIndex == 0) {
                                "Filter cards in this deck..."
                            } else {
                                "Type a card name to search Oracle DB..."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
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
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                val isLoading = (sourceTabIndex == 0 && isLoadingDeck) || (sourceTabIndex == 1 && isSearchingDb)
                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                    displayedOptions.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    sourceTabIndex == 1 && searchQuery.isBlank() ->
                                        "Search for any card in the Oracle DB to use its art as this deck's cover."
                                    searchQuery.isNotBlank() ->
                                        "No cards with artwork found matching \"$searchQuery\"."
                                    else ->
                                        "No cards with artwork found in this deck. Try searching All Cards."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        val coverGridState = rememberLazyGridState()
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            state = coverGridState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .arenaLazyGridVerticalScrollbar(state = coverGridState, columns = 3),
                            contentPadding = PaddingValues(end = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            gridItems(displayedOptions, key = { "${it.name}|${it.imageUri}" }) { option ->
                                val isCurrentCover = deck.effectiveCoverImageUri == option.imageUri ||
                                    (deck.coverCardName != null && deck.coverCardName.equals(option.name, ignoreCase = true))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isCurrentCover) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    border = BorderStroke(
                                        width = if (isCurrentCover) 2.dp else 1.dp,
                                        color = if (isCurrentCover) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onSelectCoverCard(option.name, option.imageUri)
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(5.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(0.714f)
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                        ) {
                                            AsyncImage(
                                                model = option.imageUri,
                                                contentDescription = option.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            if (isCurrentCover) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(4.dp)
                                                        .size(20.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = ArenaIcons.Check,
                                                            contentDescription = "Selected",
                                                            tint = MaterialTheme.colorScheme.onPrimary,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            text = option.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = option.subtitle,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    CardNameAndManaHeader(
                                        modifier = Modifier.fillMaxWidth(),
                                        name = {
                                            Text(
                                                text = (if (isSelected) "✓ " else "") +
                                                    "${item.quantity}x ${item.name}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        mana = {
                                            if (!item.manaCost.isNullOrBlank()) {
                                                ManaCostPipsRow(
                                                    manaCost = item.manaCost,
                                                    pipSize = 18.dp
                                                )
                                            }
                                        }
                                    )
                                    Text(
                                        text = "$zoneLabel • ${item.typeLine}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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

@Composable
private fun AppSettingsDialog(
    appSettings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onUpdateCustomThemeColors: (CustomThemeEditorTarget, CustomThemePaletteConfig) -> Unit,
    onSaveCustomThemeSlot: (String, CustomThemePaletteConfig) -> Unit,
    onDeleteCustomThemeSlot: (String) -> Unit,
    commanderBackdropUri: String?,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    friendCode: String,
    onCopyFriendCode: () -> Unit,
    cardCount: Int,
    syncProgress: SyncProgress,
    onStartOracleSync: () -> Unit,
    onOpenOracleTools: () -> Unit,
    backupFolderInfo: BackupFolderInfo,
    backupStatusMessage: String?,
    isSyncingBackup: Boolean,
    onPickBackupFolder: () -> Unit,
    onRestoreFromLinkedFolder: () -> Unit,
    onClearBackupStatus: () -> Unit,
    onClearImageCache: ((String) -> Unit) -> Unit,
    playmatStatusMessage: String?,
    onPickCustomPlaymatPhoto: () -> Unit,
    onClearCustomPlaymatPhoto: () -> Unit,
    onOpenHelpGuide: () -> Unit,
    onReplayIntro: () -> Unit,
    onDismiss: () -> Unit
) {
    var copiedFriendCode by remember { mutableStateOf(false) }
    var cacheStatusMessage by remember { mutableStateOf<String?>(null) }
    var showClearCacheConfirm by remember { mutableStateOf(false) }

    var backupExpanded by rememberSaveable { mutableStateOf(false) }
    var profileExpanded by rememberSaveable { mutableStateOf(false) }
    var oracleExpanded by rememberSaveable { mutableStateOf(false) }
    var themesExpanded by rememberSaveable { mutableStateOf(false) }
    var matchPrefsExpanded by rememberSaveable { mutableStateOf(false) }
    var cacheExpanded by rememberSaveable { mutableStateOf(false) }
    var legalExpanded by rememberSaveable { mutableStateOf(false) }
    var showLicensesDialog by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(copiedFriendCode) {
        if (copiedFriendCode) {
            delay(1_800L)
            copiedFriendCode = false
        }
    }

    val isSyncingOracle = syncProgress is SyncProgress.FetchingMetadata ||
        syncProgress is SyncProgress.Streaming ||
        syncProgress is SyncProgress.RebuildingSearchIndex

    val selectedMenuTheme = AppThemeId.fromStoredName(appSettings.appThemeId)
    val selectedTabletopTheme = TabletopThemeId.fromStoredName(appSettings.tabletopThemeId)
    val selectedDefaultFormat = remember(appSettings.defaultDeckFormat) {
        PlayFormat.fromStoredName(appSettings.defaultDeckFormat)
    }
    val allExpanded = backupExpanded && profileExpanded && oracleExpanded &&
        themesExpanded && matchPrefsExpanded && cacheExpanded && legalExpanded

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Tap any section below to expand or collapse",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                val next = !allExpanded
                                backupExpanded = next
                                profileExpanded = next
                                oracleExpanded = next
                                themesExpanded = next
                                matchPrefsExpanded = next
                                cacheExpanded = next
                                legalExpanded = next
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(
                                text = if (allExpanded) "Collapse All" else "Expand All",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScrollWithIndicator(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Deck Sync & Backup Folder
                    CollapsibleSettingsSection(
                        title = "Deck Backup & Sync Folder",
                        summary = if (backupFolderInfo.isCustomLinkedFolder) {
                            "Synced User Folder • ${backupFolderInfo.displayPath}"
                        } else {
                            "Automatic User-Space Backup Folder"
                        },
                        icon = ArenaIcons.Folder,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        expanded = backupExpanded,
                        onToggle = { backupExpanded = !backupExpanded }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = backupFolderInfo.displayPath,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }

                        Text(
                            text = "Every saved deck is mirrored to this folder as .cod/.txt files so decks survive uninstalls and different builds.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (backupFolderInfo.isCustomLinkedFolder) {
                                FilledTonalButton(
                                    onClick = onRestoreFromLinkedFolder,
                                    enabled = !isSyncingBackup,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                ) {
                                    Text(
                                        text = if (isSyncingBackup) "Syncing..." else "Sync / Restore Now",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onPickBackupFolder,
                                enabled = !isSyncingBackup,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                            ) {
                                Text(
                                    text = if (backupFolderInfo.isCustomLinkedFolder) {
                                        "Change Folder"
                                    } else {
                                        "Link / Restore Folder"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (!backupStatusMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = backupStatusMessage,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = onClearBackupStatus,
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(
                                            imageVector = ArenaIcons.Close,
                                            contentDescription = "Dismiss",
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Player Profile & Friend Code
                    CollapsibleSettingsSection(
                        title = "Player Profile & Multiplayer Identity",
                        summary = buildString {
                            append(displayName.ifBlank { "Unnamed Player" })
                            if (friendCode.isNotBlank()) {
                                append(" • ")
                                append(friendCode)
                            }
                        },
                        icon = ArenaIcons.People,
                        iconTint = MaterialTheme.colorScheme.primary,
                        expanded = profileExpanded,
                        onToggle = { profileExpanded = !profileExpanded }
                    ) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = onDisplayNameChange,
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Your Friend Code",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Share this code so friends can add and invite you",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ArenaStatusPill(
                                text = if (copiedFriendCode) "Copied!" else friendCode.ifEmpty { "..." },
                                color = MaterialTheme.colorScheme.secondary,
                                icon = ArenaIcons.Copy,
                                monospace = true,
                                onClick = {
                                    if (friendCode.isNotEmpty()) {
                                        onCopyFriendCode()
                                        copiedFriendCode = true
                                    }
                                }
                            )
                        }
                    }

                    // 3. Scryfall Oracle Card Database
                    CollapsibleSettingsSection(
                        title = "Scryfall Oracle Database",
                        summary = when {
                            isSyncingOracle -> "Syncing Oracle card database..."
                            cardCount > 0 -> "${String.format(Locale.US, "%,d", cardCount)} cards stored offline"
                            else -> "Not synced yet"
                        },
                        icon = ArenaIcons.Database,
                        iconTint = MaterialTheme.colorScheme.tertiary,
                        expanded = oracleExpanded || isSyncingOracle,
                        onToggle = { oracleExpanded = !oracleExpanded }
                    ) {
                        if (isSyncingOracle) {
                            val progressFraction = (syncProgress as? SyncProgress.Streaming)?.fraction
                            if (progressFraction != null) {
                                LinearProgressIndicator(
                                    progress = { progressFraction },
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
                            val syncLabel = when (syncProgress) {
                                is SyncProgress.FetchingMetadata -> "Fetching Scryfall bulk catalog..."
                                is SyncProgress.Streaming -> "Synced ${String.format(Locale.US, "%,d", syncProgress.cardsSynced)} cards..."
                                is SyncProgress.RebuildingSearchIndex -> "Rebuilding local search index..."
                                else -> "Syncing..."
                            }
                            Text(
                                text = syncLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (syncProgress is SyncProgress.Error) {
                            Text(
                                text = "Sync error: ${syncProgress.message}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onStartOracleSync,
                                enabled = !isSyncingOracle,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                            ) {
                                Text(
                                    text = if (isSyncingOracle) "Syncing..." else "Sync Oracle DB",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenOracleTools,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                            ) {
                                Text(
                                    text = "Open Cards & DB",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // 4. Appearance & Themes (Menu + In-Match Playmat)
                    CollapsibleSettingsSection(
                        title = "Appearance & Themes",
                        summary = buildString {
                            append(selectedMenuTheme.displayName)
                            append(" • ")
                            append(selectedTabletopTheme.displayName)
                            if (
                                (selectedTabletopTheme == TabletopThemeId.COMMANDER_ART ||
                                    selectedTabletopTheme == TabletopThemeId.CUSTOM_IMAGE) &&
                                appSettings.useCustomColorsOnImagePlaymat
                            ) {
                                append(" (Custom HUD)")
                            }
                        },
                        icon = ArenaIcons.Sparkles,
                        iconTint = MaterialTheme.colorScheme.primary,
                        expanded = themesExpanded,
                        onToggle = { themesExpanded = !themesExpanded }
                    ) {
                        Text(
                            text = "Customize menu colors, in-match playmats, and Commander Art HUD accents independently.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ThemeAppearanceSelectorSection(
                            selectedMenuTheme = selectedMenuTheme,
                            selectedTabletopTheme = selectedTabletopTheme,
                            customPlaymatPath = appSettings.customPlaymatPath,
                            playmatDimAlpha = appSettings.playmatDimAlpha,
                            playmatStatusMessage = playmatStatusMessage,
                            customThemeColors = appSettings.toCustomThemePaletteConfig(),
                            commanderBackdropUri = commanderBackdropUri,
                            selectedCardSleeve = CardSleeveId.fromStoredName(appSettings.cardSleeveId),
                            onSelectCardSleeve = { sleeve ->
                                onUpdateSettings { it.copy(cardSleeveId = sleeve.name) }
                            },
                            playmatPatternOverride = PlaymatPattern.fromNullableStoredName(
                                appSettings.playmatPatternOverride
                            ),
                            onSelectPlaymatPattern = { pattern ->
                                onUpdateSettings { it.copy(playmatPatternOverride = pattern?.name) }
                            },
                            playmatPatternIntensity = appSettings.playmatPatternIntensity,
                            onPlaymatPatternIntensityChange = { intensity ->
                                onUpdateSettings {
                                    it.copy(playmatPatternIntensity = intensity.coerceIn(0.25f, 2.0f))
                                }
                            },
                            savedCustomThemes = appSettings.savedCustomThemes,
                            onSaveCustomThemeSlot = onSaveCustomThemeSlot,
                            onDeleteCustomThemeSlot = onDeleteCustomThemeSlot,
                            onSelectMenuTheme = { theme ->
                                onUpdateSettings { it.copy(appThemeId = theme.name) }
                            },
                            onSelectTabletopTheme = { theme ->
                                onUpdateSettings { it.copy(tabletopThemeId = theme.name) }
                            },
                            onUpdateCustomThemeColors = onUpdateCustomThemeColors,
                            onPickCustomPlaymatPhoto = onPickCustomPlaymatPhoto,
                            onClearCustomPlaymatPhoto = onClearCustomPlaymatPhoto,
                            onPlaymatDimAlphaChange = { alpha ->
                                onUpdateSettings { it.copy(playmatDimAlpha = alpha) }
                            }
                        )
                    }

                    // 5. Match & Tabletop Defaults
                    CollapsibleSettingsSection(
                        title = "Match & Tabletop Preferences",
                        summary = "${selectedDefaultFormat.shortLabel} • ${appSettings.defaultStartingLife} Life • ${appSettings.defaultSoloPodSize}P Pod",
                        icon = ArenaIcons.Swords,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        expanded = matchPrefsExpanded,
                        onToggle = { matchPrefsExpanded = !matchPrefsExpanded }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Default Deck Builder Format",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            var defaultFormatExpanded by remember { mutableStateOf(false) }
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { defaultFormatExpanded = true }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = selectedDefaultFormat.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Icon(
                                            imageVector = ArenaIcons.ChevronDown,
                                            contentDescription = "Select default deck format",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = defaultFormatExpanded,
                                    onDismissRequest = { defaultFormatExpanded = false }
                                ) {
                                    PlayFormat.entries.forEach { format ->
                                        val isChosen = format == selectedDefaultFormat
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = format.displayName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isChosen) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    }
                                                )
                                            },
                                            trailingIcon = if (isChosen) {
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
                                                onUpdateSettings {
                                                    it.copy(defaultDeckFormat = format.name)
                                                }
                                                defaultFormatExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Default Starting Life / Format",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ArenaSegmentedSelector(
                                options = listOf("Commander • 40 Life", "Constructed • 20 Life"),
                                selectedIndex = if (appSettings.defaultStartingLife == 20) 1 else 0,
                                onSelect = { idx ->
                                    onUpdateSettings {
                                        it.copy(defaultStartingLife = if (idx == 1) 20 else 40)
                                    }
                                }
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Default Solo Goldfish Pod Size",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ArenaSegmentedSelector(
                                options = listOf("1v1 (2P)", "3P Pod", "4P Pod"),
                                selectedIndex = (appSettings.defaultSoloPodSize - 2).coerceIn(0, 2),
                                onSelect = { idx ->
                                    onUpdateSettings {
                                        it.copy(defaultSoloPodSize = idx + 2)
                                    }
                                }
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingsToggleRow(
                            title = "Keep Screen Awake During Matches",
                            subtitle = "Prevent your screen from dimming or locking on the tabletop",
                            checked = appSettings.keepScreenOnTabletop,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(keepScreenOnTabletop = enabled) }
                            }
                        )

                        SettingsToggleRow(
                            title = "Show Live Action Ticker on Tabletop",
                            subtitle = "Display the latest game action on the center battle divider",
                            checked = appSettings.showActionTickerOnTabletop,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(showActionTickerOnTabletop = enabled) }
                            }
                        )

                        val settingsView = LocalView.current
                        val selectedRippleStyle = remember(appSettings.tapRippleStyle) {
                            TapRippleStyle.fromStoredName(appSettings.tapRippleStyle)
                        }

                        SettingsToggleRow(
                            title = "Haptic Touch Feedback",
                            subtitle = "Vibration confirmation on taps & incoming chat popups",
                            checked = appSettings.hapticFeedbackEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(hapticFeedbackEnabled = enabled) }
                                if (enabled) {
                                    performArenaClickHaptic(
                                        settingsView,
                                        strengthOverride = appSettings.hapticStrength
                                    )
                                }
                            }
                        )

                        AnimatedVisibility(visible = appSettings.hapticFeedbackEnabled) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 6.dp, end = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Haptic Strength",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${(appSettings.hapticStrength * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = appSettings.hapticStrength.coerceIn(0.15f, 1.0f),
                                    onValueChange = { strength ->
                                        onUpdateSettings { it.copy(hapticStrength = strength.coerceIn(0.15f, 1.0f)) }
                                    },
                                    onValueChangeFinished = {
                                        performArenaClickHaptic(
                                            settingsView,
                                            strengthOverride = appSettings.hapticStrength
                                        )
                                    },
                                    valueRange = 0.15f..1.0f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        SettingsToggleRow(
                            title = "Visual Tap Ripple Flash",
                            subtitle = "Show an animated touch ripple wherever you tap",
                            checked = appSettings.tapFlashEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(tapFlashEnabled = enabled) }
                            }
                        )

                        AnimatedVisibility(visible = appSettings.tapFlashEnabled) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 6.dp, end = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Tap Ripple Intensity",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${(appSettings.tapRippleIntensity * 100f).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Slider(
                                        value = appSettings.tapRippleIntensity.coerceIn(0.20f, 1.50f),
                                        onValueChange = { intensity ->
                                            onUpdateSettings {
                                                it.copy(tapRippleIntensity = intensity.coerceIn(0.20f, 1.50f))
                                            }
                                        },
                                        valueRange = 0.20f..1.50f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.secondary,
                                            activeTrackColor = MaterialTheme.colorScheme.secondary
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Text(
                                    text = "Ripple Style",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(TapRippleStyle.entries, key = { it.name }) { style ->
                                        val isSelected = style == selectedRippleStyle
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                onUpdateSettings { it.copy(tapRippleStyle = style.name) }
                                            },
                                            label = {
                                                Text(
                                                    text = style.displayName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = appSettings.hapticFeedbackEnabled || appSettings.tapFlashEnabled
                        ) {
                            ArenaTouchFeedbackPreviewPad(
                                enableHapticFeedback = appSettings.hapticFeedbackEnabled,
                                hapticStrength = appSettings.hapticStrength,
                                enableVisualTapFlash = appSettings.tapFlashEnabled,
                                tapRippleIntensity = appSettings.tapRippleIntensity,
                                tapRippleStyle = selectedRippleStyle,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }

                    // 6. Storage & Cache Maintenance
                    CollapsibleSettingsSection(
                        title = "Storage & Cache",
                        summary = cacheStatusMessage ?: "Offline card image cache (up to 250 MB)",
                        icon = ArenaIcons.Trash,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        expanded = cacheExpanded,
                        onToggle = { cacheExpanded = !cacheExpanded }
                    ) {
                        Text(
                            text = "Card images are cached offline (up to 250 MB) for fast loading during matches.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { showClearCacheConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Trash,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Clear Card Image Cache",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!cacheStatusMessage.isNullOrBlank()) {
                            Text(
                                text = cacheStatusMessage!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    // 7. About, Privacy & Open-Source Licenses
                    val editionLabel = if (BuildConfig.ADS_ENABLED) {
                        "Play Store Edition"
                    } else {
                        "GitHub Edition (Ad-Free)"
                    }
                    CollapsibleSettingsSection(
                        title = "About, Privacy & Licenses",
                        summary = "v${BuildConfig.VERSION_NAME} • $editionLabel",
                        icon = ArenaIcons.Shield,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        expanded = legalExpanded,
                        onToggle = { legalExpanded = !legalExpanded }
                    ) {
                        Text(
                            text = "OmniSlate v${BuildConfig.VERSION_NAME} ($editionLabel). Copyright (c) 2026 Pete-19. All Rights Reserved.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenHelpGuide,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Help,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Controls & Help",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onReplayIntro,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Play,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Replay Quick Tour",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showLicensesDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    text = "Open-Source Licenses",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        uriHandler.openUri(
                                            "https://github.com/Pete-19/OmniSlate/blob/master/PRIVACY.md"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Privacy Policy",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        OmniSlateAdPrivacySettingsRow()
                    }
                }
            }
        }
    }

    if (showLicensesDialog) {
        OpenSourceLicensesDialog(onDismiss = { showLicensesDialog = false })
    }

    if (showClearCacheConfirm) {
        AlertDialog(
            onDismissRequest = { showClearCacheConfirm = false },
            title = {
                Text(
                    text = "Clear Card Image Cache?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Remove all offline cached card art? Card images will need to be re-downloaded when viewed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearCacheConfirm = false
                        onClearImageCache { msg -> cacheStatusMessage = msg }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Clear Cache", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CollapsibleSettingsSection(
    title: String,
    summary: String,
    icon: ImageVector,
    iconTint: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) {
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
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = iconTint.copy(alpha = 0.14f),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) ArenaIcons.ChevronUp else ArenaIcons.ChevronDown,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = if (expanded) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    content()
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeckThemeProfileDialog(
    deck: SavedDeck,
    savedCustomThemes: List<SavedCustomThemeSlot>,
    onSaveProfile: (
        tabletopThemeId: String?,
        playmatPattern: String?,
        cardSleeveId: String?,
        customThemeSlotId: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTabletopThemeId by remember(deck.deckId) {
        mutableStateOf(deck.preferredTabletopThemeId)
    }
    var selectedPlaymatPattern by remember(deck.deckId) {
        mutableStateOf(deck.preferredPlaymatPattern)
    }
    var selectedCardSleeveId by remember(deck.deckId) {
        mutableStateOf(deck.preferredCardSleeveId)
    }
    var selectedCustomSlotId by remember(deck.deckId) {
        mutableStateOf(deck.preferredCustomThemeSlotId)
    }

    var playmatSectionExpanded by remember { mutableStateOf(false) }
    var customSlotSectionExpanded by remember { mutableStateOf(false) }
    var textureSectionExpanded by remember { mutableStateOf(false) }
    var sleeveSectionExpanded by remember { mutableStateOf(false) }
    var sleeveCategoryFilter by remember { mutableStateOf<SleeveCategory?>(null) }

    val hasAnyOverride = selectedTabletopThemeId != null ||
        selectedPlaymatPattern != null ||
        selectedCardSleeveId != null ||
        selectedCustomSlotId != null

    val playmatSummary = selectedTabletopThemeId
        ?.let { TabletopThemeId.fromStoredName(it).displayName }
        ?: "Global Default"
    val customSlotSummary = selectedCustomSlotId
        ?.let { id -> savedCustomThemes.firstOrNull { it.id == id }?.name }
        ?: "None (Global)"
    val textureSummary = PlaymatPattern.fromNullableStoredName(selectedPlaymatPattern)?.displayName
        ?: "Global Default"
    val resolvedSleeveOverride = CardSleeveId.fromNullableStoredName(selectedCardSleeveId)
    val sleeveSummary = resolvedSleeveOverride?.displayName ?: "Global Default"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Deck Theme & Sleeve Profile",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${deck.name} • Automatically applied when this deck is equipped",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = ArenaIcons.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Playmat Theme Override (Collapsible)
                    CollapsibleThemeSubsection(
                        title = "Playmat Theme",
                        summary = playmatSummary,
                        expanded = playmatSectionExpanded,
                        onToggle = { playmatSectionExpanded = !playmatSectionExpanded },
                        accentColor = MaterialTheme.colorScheme.primary
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedTabletopThemeId == null && selectedCustomSlotId == null,
                                onClick = {
                                    selectedTabletopThemeId = null
                                    selectedCustomSlotId = null
                                },
                                label = { Text("Global Default", style = MaterialTheme.typography.labelSmall) }
                            )
                            TabletopThemeId.entries.forEach { theme ->
                                val isSelected = selectedTabletopThemeId == theme.name
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedTabletopThemeId = theme.name
                                        if (theme != TabletopThemeId.CUSTOM_COLOR && theme != TabletopThemeId.COMMANDER_ART) {
                                            selectedCustomSlotId = null
                                        }
                                    },
                                    label = { Text(theme.displayName, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    // 2. Saved Custom Theme Slot (Collapsible, if any saved slots exist)
                    if (savedCustomThemes.isNotEmpty()) {
                        CollapsibleThemeSubsection(
                            title = "Saved Custom Color Slot",
                            summary = customSlotSummary,
                            expanded = customSlotSectionExpanded,
                            onToggle = { customSlotSectionExpanded = !customSlotSectionExpanded },
                            accentColor = MaterialTheme.colorScheme.secondary
                        ) {
                            Text(
                                text = "Bind one of your saved custom palettes directly to this deck.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "slot_global") {
                                    FilterChip(
                                        selected = selectedCustomSlotId == null,
                                        onClick = { selectedCustomSlotId = null },
                                        label = { Text("None (Global)", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                items(savedCustomThemes, key = { it.id }) { slot ->
                                    val isSelected = selectedCustomSlotId == slot.id
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedCustomSlotId = slot.id
                                            if (selectedTabletopThemeId == null) {
                                                selectedTabletopThemeId = TabletopThemeId.CUSTOM_COLOR.name
                                            }
                                        },
                                        leadingIcon = {
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(slot.config.tabletopAccentHex))
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(slot.config.tabletopBgHex))
                                                )
                                            }
                                        },
                                        label = { Text(slot.name, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }

                    // 3. Independent Playmat Surface Texture Override (Collapsible)
                    CollapsibleThemeSubsection(
                        title = "Playmat Surface Texture",
                        summary = textureSummary,
                        expanded = textureSectionExpanded,
                        onToggle = { textureSectionExpanded = !textureSectionExpanded },
                        accentColor = MaterialTheme.colorScheme.primary
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedPlaymatPattern == null,
                                onClick = { selectedPlaymatPattern = null },
                                label = { Text("Global Default", style = MaterialTheme.typography.labelSmall) }
                            )
                            PlaymatPattern.entries.forEach { pattern ->
                                FilterChip(
                                    selected = selectedPlaymatPattern == pattern.name,
                                    onClick = { selectedPlaymatPattern = pattern.name },
                                    label = { Text(pattern.displayName, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    // 4. Card Sleeve / Card Back Override (Collapsible with category filters)
                    CollapsibleThemeSubsection(
                        title = "Card Sleeve & Back",
                        summary = sleeveSummary,
                        expanded = sleeveSectionExpanded,
                        onToggle = { sleeveSectionExpanded = !sleeveSectionExpanded },
                        accentColor = MaterialTheme.colorScheme.primary,
                        leadingPreview = if (resolvedSleeveOverride != null) {
                            {
                                ArenaCardBackView(
                                    sleeveId = resolvedSleeveOverride,
                                    cornerRadius = 3.dp,
                                    modifier = Modifier
                                        .width(18.dp)
                                        .aspectRatio(0.714f)
                                )
                            }
                        } else {
                            null
                        }
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val categoryFilters = listOf(
                                null to "All",
                                SleeveCategory.CLASSIC_AND_ART to "Classic & Art",
                                SleeveCategory.GUILD_CRESTS to "Guilds (10)",
                                SleeveCategory.SOLID_TEXTURED to "Solid Textured"
                            )
                            items(categoryFilters, key = { it.second }) { (cat, label) ->
                                FilterChip(
                                    selected = sleeveCategoryFilter == cat,
                                    onClick = { sleeveCategoryFilter = cat },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        val filteredSleeves = remember(sleeveCategoryFilter) {
                            if (sleeveCategoryFilter == null) {
                                CardSleeveId.entries
                            } else {
                                CardSleeveId.entries.filter { it.category == sleeveCategoryFilter }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item(key = "sleeve_global") {
                                val isGlobal = selectedCardSleeveId == null
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isGlobal) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = BorderStroke(
                                        width = if (isGlobal) 1.5.dp else 1.dp,
                                        color = if (isGlobal) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .width(74.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedCardSleeveId = null }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(42.dp)
                                                .aspectRatio(0.714f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = ArenaIcons.Sparkles,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = "Global",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            items(filteredSleeves, key = { it.name }) { sleeve ->
                                val isSelected = selectedCardSleeveId == sleeve.name
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .width(74.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedCardSleeveId = sleeve.name }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        ArenaCardBackView(
                                            sleeveId = sleeve,
                                            modifier = Modifier
                                                .width(42.dp)
                                                .aspectRatio(0.714f),
                                            cornerRadius = 6.dp
                                        )
                                        Text(
                                            text = sleeve.displayName,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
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

                // Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        enabled = hasAnyOverride,
                        onClick = {
                            selectedTabletopThemeId = null
                            selectedPlaymatPattern = null
                            selectedCardSleeveId = null
                            selectedCustomSlotId = null
                        }
                    ) {
                        Text("Reset to Global")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismiss) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                onSaveProfile(
                                    selectedTabletopThemeId,
                                    selectedPlaymatPattern,
                                    selectedCardSleeveId,
                                    selectedCustomSlotId
                                )
                            }
                        ) {
                            Text("Save Profile", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}


