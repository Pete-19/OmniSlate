package com.omnislate.app.ui

import android.content.Intent
import android.provider.OpenableColumns
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.data.persistence.BackupFolderInfo
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.data.remote.CardPrintingOption
import com.omnislate.app.data.remote.PreconCategory
import com.omnislate.app.data.remote.SyncProgress
import com.omnislate.app.domain.deck.CardSearchFilter
import com.omnislate.app.domain.deck.CardSortOption
import com.omnislate.app.domain.deck.ColorFilterMode
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckExportFormat
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.domain.deck.MtgColor
import com.omnislate.app.domain.deck.OracleSqlQueryBuilder
import com.omnislate.app.domain.deck.PlayFormat
import com.omnislate.app.domain.deck.PlayFormatValidator
import com.omnislate.app.domain.deck.ValidationSeverity
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Slice1Screen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    onBackToHome: (() -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val cardCount by viewModel.cardCount.collectAsStateWithLifecycle()
    val syncProgress by viewModel.syncProgress.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val incomingInvite by viewModel.incomingInvite.collectAsStateWithLifecycle()

    val dbSearchFilter by viewModel.dbSearchFilter.collectAsStateWithLifecycle()
    val dbFilteredResults by viewModel.dbFilteredResults.collectAsStateWithLifecycle()
    val dbFilteredTotalCount by viewModel.dbFilteredTotalCount.collectAsStateWithLifecycle()
    val isDbSearching by viewModel.isDbSearching.collectAsStateWithLifecycle()

    val deckEditorName by viewModel.deckEditorName.collectAsStateWithLifecycle()
    val equippedDeckName by viewModel.deckNameInput.collectAsStateWithLifecycle()
    val deckEditorFormat by viewModel.deckEditorFormat.collectAsStateWithLifecycle()
    val deckEditorEntries by viewModel.deckEditorEntries.collectAsStateWithLifecycle()
    val deckEditorStatus by viewModel.deckEditorStatus.collectAsStateWithLifecycle()
    val deckImportStatus by viewModel.deckImportStatus.collectAsStateWithLifecycle()
    val isImportingDeck by viewModel.isImportingDeck.collectAsStateWithLifecycle()
    val savedDecks by viewModel.savedDecks.collectAsStateWithLifecycle()
    val backupFolderInfo by viewModel.backupFolderInfo.collectAsStateWithLifecycle()
    val deckBackupStatus by viewModel.deckBackupStatus.collectAsStateWithLifecycle()
    val isSyncingBackupFolder by viewModel.isSyncingBackupFolder.collectAsStateWithLifecycle()
    val selectedSubTab by viewModel.oracleInitialTab.collectAsStateWithLifecycle()

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.linkAndSyncBackupFolder(treeUri)
        }
    }

    val deckFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val fileName = runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && cursor.moveToFirst()) cursor.getString(nameIdx) else null
                }
            }.getOrNull()
            viewModel.importDeckFromUri(uri, fallbackFileName = fileName)
        }
    }

    var pendingExportFileContent by remember { mutableStateOf<Pair<DeckExportFormat, String>?>(null) }
    val deckExportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val pending = pendingExportFileContent
        pendingExportFileContent = null
        if (uri != null && pending != null) {
            val (format, content) = pending
            val result = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(content.toByteArray(Charsets.UTF_8))
                } ?: error("Could not open file for writing")
            }
            if (result.isSuccess) {
                viewModel.setDeckEditorStatus("Saved \"${deckEditorName.ifBlank { "Custom Deck" }}\" as .${format.fileExtension}")
            } else {
                viewModel.setDeckEditorStatus("Failed to save export file: ${result.exceptionOrNull()?.message ?: "Unknown error"}")
            }
        }
    }

    var showSyncModal by remember { mutableStateOf(false) }
    var showPreconImporterDialog by remember { mutableStateOf(false) }
    var inspectedModalCard by remember { mutableStateOf<OracleCard?>(null) }
    var inspectedModalList by remember { mutableStateOf<List<OracleCard>>(emptyList()) }
    var inspectedModalInitialIndex by remember { mutableIntStateOf(0) }
    var versionPickerTarget by remember { mutableStateOf<Pair<String, String?>?>(null) }

    if (onBackToHome != null) {
        BackHandler(onBack = onBackToHome)
    }

    val isSyncing = syncProgress is SyncProgress.FetchingMetadata ||
        syncProgress is SyncProgress.Streaming ||
        syncProgress is SyncProgress.RebuildingSearchIndex

    val editorTotalQty = remember(deckEditorEntries) {
        deckEditorEntries.sumOf { it.quantity }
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
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = ArenaIcons.Database,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Cards & Deck Studio",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Scryfall Oracle DB • Filters & Builder",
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
                            text = if (isSyncing) {
                                "Syncing..."
                            } else if (cardCount > 0) {
                                "${String.format(Locale.US, "%,d", cardCount)} Cards"
                            } else {
                                "Sync DB"
                            },
                            color = if (cardCount > 0) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            icon = ArenaIcons.Refresh,
                            onClick = { showSyncModal = !showSyncModal }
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
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val activeInvite = incomingInvite
            if (activeInvite != null) {
                IncomingInviteBanner(
                    invite = activeInvite,
                    onAccept = { viewModel.acceptIncomingInvite(activeInvite) },
                    onDismiss = viewModel::dismissIncomingInvite
                )
            }

            // Show Oracle Sync Banner if syncing, if user tapped the Sync DB pill, or if DB is empty
            AnimatedVisibility(visible = showSyncModal || isSyncing || cardCount == 0) {
                OracleSyncSection(
                    cardCount = cardCount,
                    syncProgress = syncProgress,
                    onSyncClick = viewModel::startOracleSync,
                    onClose = if (cardCount > 0 && !isSyncing) {
                        { showSyncModal = false }
                    } else {
                        null
                    }
                )
            }

            // 2-Mode Studio Switcher (DB Search & Deck Builder)
            ArenaSegmentedSelector(
                options = listOf(
                    if (dbSearchFilter.activeFilterCount > 0) {
                        "DB Search (${dbSearchFilter.activeFilterCount})"
                    } else {
                        "DB Search"
                    },
                    "Deck Builder ($editorTotalQty)"
                ),
                selectedIndex = selectedSubTab.coerceIn(0, 1),
                onSelect = { viewModel.setOracleTab(it) }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (selectedSubTab.coerceIn(0, 1)) {
                    0 -> {
                        CockatriceDbBrowserTab(
                            filter = dbSearchFilter,
                            results = dbFilteredResults,
                            totalMatchCount = dbFilteredTotalCount,
                            isSearching = isDbSearching,
                            onUpdateFilter = viewModel::updateDbSearchFilter,
                            onResetFilter = viewModel::resetDbSearchFilter,
                            onInspectCard = { card ->
                                viewModel.selectCard(card)
                                val list = dbFilteredResults.ifEmpty { listOf(card) }
                                val idx = list.indexOfFirst { it.oracleId == card.oracleId }.coerceAtLeast(0)
                                inspectedModalList = list
                                inspectedModalInitialIndex = idx
                                inspectedModalCard = card
                            },
                            onQuickAddMain = { card ->
                                viewModel.addCardToDeckEditor(card, zone = DeckZone.MAIN, quantityDelta = 1)
                            },
                            onQuickAddSideboard = { card ->
                                viewModel.addCardToDeckEditor(card, zone = DeckZone.SIDEBOARD, quantityDelta = 1)
                            },
                            onQuickSetCommander = { card ->
                                viewModel.addCardToDeckEditor(card, zone = DeckZone.COMMANDER, quantityDelta = 1)
                            }
                        )
                    }
                    else -> {
                        DeckBuilderEditorTab(
                            deckName = deckEditorName,
                            onDeckNameChange = viewModel::onDeckEditorNameChange,
                            deckFormat = deckEditorFormat,
                            onDeckFormatChange = viewModel::onDeckEditorFormatChange,
                            entries = deckEditorEntries,
                            statusMessage = deckEditorStatus,
                            onClearStatus = viewModel::clearDeckEditorStatus,
                            deckImportStatus = deckImportStatus,
                            onClearDeckImportStatus = viewModel::clearDeckImportStatus,
                            isImportingDeck = isImportingDeck,
                            onImportFromFile = { deckFileLauncher.launch(arrayOf("*/*")) },
                            onImportFromClipboard = viewModel::importDeckFromClipboardText,
                            onImportFromUrl = viewModel::importDeckFromUrl,
                            onOpenPreconImporter = { showPreconImporterDialog = true },
                            savedDecks = savedDecks,
                            onUpdateQuantity = viewModel::updateDeckEditorEntryQuantity,
                            onMoveZone = viewModel::moveDeckEditorEntryToZone,
                            onInspectCard = { card, contextCards ->
                                viewModel.selectCard(card)
                                val list = contextCards.ifEmpty { listOf(card) }
                                val idx = list.indexOfFirst { it.oracleId == card.oracleId }.coerceAtLeast(0)
                                inspectedModalList = list
                                inspectedModalInitialIndex = idx
                                inspectedModalCard = card
                            },
                            onPickVersion = { cardName, oracleId ->
                                versionPickerTarget = cardName to oracleId
                            },
                            onSaveDeck = viewModel::saveEditorDeck,
                    onEquipDeck = viewModel::equipEditorDeck,
                    equippedDeckName = equippedDeckName,
                    onNewBlankDeck = { viewModel.startNewBlankDeckInEditor() },
                            onLoadSavedDeck = viewModel::loadSavedDeckIntoEditor,
                            backupFolderInfo = backupFolderInfo,
                            deckBackupStatus = deckBackupStatus,
                            isSyncingBackupFolder = isSyncingBackupFolder,
                            onPickBackupFolder = { backupFolderLauncher.launch(backupFolderInfo.treeUri) },
                            onRestoreFromLinkedFolder = viewModel::restoreDecksFromLinkedFolder,
                            onClearDeckBackupStatus = viewModel::clearDeckBackupStatus,
                            onRenameSavedDeck = viewModel::renameSavedDeck,
                            onUpdateSavedDeckCoverCard = viewModel::updateSavedDeckCoverCard,
                            onLoadCoverCardOptionsForDeck = viewModel::loadCoverCardOptionsForDeck,
                            onSearchCoverCardOptionsInDb = viewModel::searchCoverCardOptionsInDb,
                            onDeleteSavedDeck = { viewModel.deleteSavedDeck(it.deckId) },
                            onExportDeck = viewModel::exportEditorDeck,
                            onSaveExportToFile = { format, content ->
                                val baseName = deckEditorName.trim()
                                    .ifEmpty { "Custom_Deck" }
                                    .replace(Regex("[^A-Za-z0-9._-]+"), "_")
                                    .trim('_')
                                    .ifEmpty { "Custom_Deck" }
                                pendingExportFileContent = format to content
                                deckExportFileLauncher.launch("$baseName.${format.fileExtension}")
                            },
                            onNotifyExportStatus = viewModel::setDeckEditorStatus,
                            onOpenDbBrowser = { viewModel.setOracleTab(0) }
                        )
                    }
                }
            }
        }
    }

    val modalCard = inspectedModalCard
    if (modalCard != null) {
        val activeCards = inspectedModalList.ifEmpty { listOf(modalCard) }
        CardDetailDialog(
            cards = activeCards,
            initialIndex = inspectedModalInitialIndex.coerceIn(0, (activeCards.size - 1).coerceAtLeast(0)),
            deckEditorName = deckEditorName,
            onPageChanged = { currentCard ->
                viewModel.selectCard(currentCard)
                inspectedModalCard = currentCard
            },
            onAddMain = { targetCard ->
                viewModel.addCardToDeckEditor(targetCard, DeckZone.MAIN, 1)
            },
            onAddSideboard = { targetCard ->
                viewModel.addCardToDeckEditor(targetCard, DeckZone.SIDEBOARD, 1)
            },
            onSetCommander = { targetCard ->
                viewModel.addCardToDeckEditor(targetCard, DeckZone.COMMANDER, 1)
            },
            onPickVersion = { targetCard ->
                versionPickerTarget = targetCard.name to targetCard.oracleId
            },
            onDismiss = {
                inspectedModalCard = null
                inspectedModalList = emptyList()
            }
        )
    }

    val activeVersionTarget = versionPickerTarget
    if (activeVersionTarget != null) {
        val (targetName, targetOracleId) = activeVersionTarget
        val currentEntry = remember(deckEditorEntries, targetName) {
            deckEditorEntries.firstOrNull { it.name.equals(targetName, ignoreCase = true) }
        }
        CardVersionPickerModal(
            cardName = targetName,
            oracleId = targetOracleId,
            currentSetCode = currentEntry?.setCode,
            currentCollectorNumber = currentEntry?.collectorNumber,
            currentImageUri = currentEntry?.customImageUri ?: currentEntry?.card?.imageUriNormal,
            onFetchPrintings = { viewModel.fetchCardPrintings(targetName, targetOracleId) },
            onSelectPrinting = { printing ->
                viewModel.applyPrintingVersionToDeckEditorCard(targetName, printing)
                // Also update any currently open inspected card modal immediately
                inspectedModalCard?.let { currentModal ->
                    if (currentModal.name.equals(targetName, ignoreCase = true)) {
                        inspectedModalCard = currentModal.copy(
                            imageUriNormal = printing.imageUriNormal ?: currentModal.imageUriNormal,
                            backImageUri = printing.backImageUri ?: currentModal.backImageUri
                        )
                    }
                }
                if (inspectedModalList.isNotEmpty()) {
                    inspectedModalList = inspectedModalList.map { c ->
                        if (c.name.equals(targetName, ignoreCase = true)) {
                            c.copy(
                                imageUriNormal = printing.imageUriNormal ?: c.imageUriNormal,
                                backImageUri = printing.backImageUri ?: c.backImageUri
                            )
                        } else {
                            c
                        }
                    }
                }
                versionPickerTarget = null
            },
            onDismiss = { versionPickerTarget = null }
        )
    }

    if (showPreconImporterDialog) {
        PreconImporterModalHost(
            viewModel = viewModel,
            initialCategory = PreconCategory.defaultForPlayFormat(deckEditorFormat),
            onDismiss = { showPreconImporterDialog = false }
        )
    }
}

/**
 * Displays the card image LARGE and centered ABOVE all other card info,
 * with quick actions to flip DFCs, pick Art/Set/Version, or add directly into the active Deck Builder deck.
 */
@Composable
private fun LargeVerticalCardShowcase(
    card: OracleCard,
    deckEditorName: String,
    onAddMain: () -> Unit,
    onAddSideboard: () -> Unit,
    onSetCommander: () -> Unit,
    onPickVersion: (() -> Unit)? = null
) {
    var showBackFace by remember(card.oracleId) { mutableStateOf(false) }
    val activeImageUri = if (showBackFace && card.backImageUri != null) {
        card.backImageUri
    } else {
        card.imageUriNormal
    }

    var isLoadingImage by remember(activeImageUri) { mutableStateOf(false) }
    var imageErrorMessage by remember(activeImageUri) { mutableStateOf<String?>(null) }

    ArenaSectionCard {
        // 1. Large Card Image Centered on Top
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.96f)
                    .widthIn(max = 460.dp)
                    .aspectRatio(0.714f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (activeImageUri != null) {
                    AsyncImage(
                        model = activeImageUri,
                        contentDescription = card.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                        onLoading = {
                            isLoadingImage = true
                            imageErrorMessage = null
                        },
                        onSuccess = {
                            isLoadingImage = false
                            imageErrorMessage = null
                        },
                        onError = { state ->
                            isLoadingImage = false
                            val throwable = state.result.throwable
                            val reason = throwable.localizedMessage
                                ?: throwable.javaClass.simpleName
                            Log.e(
                                "LargeVerticalCardShowcase",
                                "Failed to load card image for '${card.name}' ($activeImageUri)",
                                throwable
                            )
                            imageErrorMessage = reason
                        }
                    )

                    if (isLoadingImage) {
                        CircularProgressIndicator(modifier = Modifier.size(34.dp))
                    } else if (imageErrorMessage != null) {
                        Text(
                            text = "Card image unavailable offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    Text(
                        text = "No Scryfall Image URI\n(Sync Oracle DB for Card Art)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (card.backImageUri != null) {
                    FilledTonalButton(
                        onClick = { showBackFace = !showBackFace },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (showBackFace) "Show Front Face" else "Flip Double-Faced",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (onPickVersion != null) {
                    FilledTonalButton(
                        onClick = onPickVersion,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Cards,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Art / Set / Version",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // 2. Card Details & Oracle Text Below the Large Image
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CardNameAndManaHeader(
                modifier = Modifier.fillMaxWidth(),
                name = {
                    Text(
                        text = card.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                },
                mana = {
                    if (!card.manaCost.isNullOrBlank()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            ManaCostPipsRow(
                                manaCost = card.manaCost,
                                pipSize = 22.dp,
                                spacing = 3.dp
                            )
                            ArenaStatusPill(
                                text = "MV ${card.cmc.toInt()}",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )

            Text(
                text = card.typeLine,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold
            )

            if (!card.oracleText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OracleTextWithInlineMana(
                        oracleText = card.oracleText,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (card.power != null && card.toughness != null) {
                    ArenaStatusPill(
                        text = "P/T ${card.power} / ${card.toughness}",
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (!card.allPartsJson.isNullOrBlank()) {
                    ArenaStatusPill(
                        text = "Has Linked Tokens / Parts",
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // 3. Direct Add-to-Deck Actions
        Text(
            text = "Add to Deck Builder (\"$deckEditorName\")",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onAddMain,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
            ) {
                Icon(
                    imageVector = ArenaIcons.Plus,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Maindeck", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            FilledTonalButton(
                onClick = onAddSideboard,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
            ) {
                Text("+ Sideboard", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            OutlinedButton(
                onClick = onSetCommander,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
            ) {
                Icon(
                    imageVector = ArenaIcons.Crown,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Cmdr", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

// ============================================================================
// TAB 1: FULL COCKATRICE-STYLE DATABASE SEARCH WITH FILTERS
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CockatriceDbBrowserTab(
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
                if (card.imageUriNormal != null) {
                    AsyncImage(
                        model = card.imageUriNormal,
                        contentDescription = card.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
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

// ============================================================================
// TAB 3: INTERACTIVE DECK BUILDER / EDITOR (Cockatrice Deck Studio)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DeckBuilderEditorTab(
    deckName: String,
    onDeckNameChange: (String) -> Unit,
    deckFormat: PlayFormat,
    onDeckFormatChange: (PlayFormat) -> Unit,
    entries: List<DeckEditorEntry>,
    statusMessage: String?,
    onClearStatus: () -> Unit,
    deckImportStatus: String?,
    onClearDeckImportStatus: () -> Unit,
    isImportingDeck: Boolean,
    onImportFromFile: () -> Unit,
    onImportFromClipboard: (String, String?) -> Unit,
    onImportFromUrl: (String, String?) -> Unit,
    onOpenPreconImporter: () -> Unit,
    savedDecks: List<SavedDeck>,
    onUpdateQuantity: (DeckEditorEntry, Int) -> Unit,
    onMoveZone: (DeckEditorEntry, DeckZone) -> Unit,
    onInspectCard: (OracleCard, List<OracleCard>) -> Unit,
    onPickVersion: (cardName: String, oracleId: String?) -> Unit,
    onSaveDeck: () -> Unit,
    onEquipDeck: () -> Unit,
    equippedDeckName: String,
    onNewBlankDeck: () -> Unit,
    onLoadSavedDeck: (SavedDeck) -> Unit,
    backupFolderInfo: BackupFolderInfo,
    deckBackupStatus: String?,
    isSyncingBackupFolder: Boolean,
    onPickBackupFolder: () -> Unit,
    onRestoreFromLinkedFolder: () -> Unit,
    onClearDeckBackupStatus: () -> Unit,
    onRenameSavedDeck: (String, String) -> Unit,
    onUpdateSavedDeckCoverCard: (String, String?, String?) -> Unit,
    onLoadCoverCardOptionsForDeck: suspend (SavedDeck) -> List<CoverCardOption>,
    onSearchCoverCardOptionsInDb: suspend (String) -> List<CoverCardOption>,
    onDeleteSavedDeck: (SavedDeck) -> Unit,
    onExportDeck: (DeckExportFormat) -> String,
    onSaveExportToFile: (DeckExportFormat, String) -> Unit,
    onNotifyExportStatus: (String) -> Unit,
    onOpenDbBrowser: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var editorViewModeIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = List, 1 = Details, 2 = Grid, 3 = Stacks
    var showDeckManagerDialog by remember { mutableStateOf(false) }
    var showFormatMenu by remember { mutableStateOf(false) }
    var showValidationChecklist by remember { mutableStateOf(false) }
    var showLoadDeckMenu by remember { mutableStateOf(false) }
    var deckPendingDeletion by remember { mutableStateOf<SavedDeck?>(null) }
    var deckPendingRename by remember { mutableStateOf<SavedDeck?>(null) }
    var deckPendingCoverChange by remember { mutableStateOf<SavedDeck?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showClipboardImportDialog by remember { mutableStateOf(false) }
    var showUrlImportDialog by remember { mutableStateOf(false) }
    var entryPendingRemoval by remember { mutableStateOf<DeckEditorEntry?>(null) }

    val validationReport = remember(entries, deckFormat) {
        PlayFormatValidator.validate(entries, deckFormat)
    }

    val commanderCount = remember(entries) {
        entries.filter { it.zone == DeckZone.COMMANDER }.sumOf { it.quantity }
    }
    val mainCount = remember(entries) {
        entries.filter { it.zone == DeckZone.MAIN }.sumOf { it.quantity }
    }
    val sideboardCount = remember(entries) {
        entries.filter { it.zone == DeckZone.SIDEBOARD }.sumOf { it.quantity }
    }

    // Mana Curve (0..7+ for non-land cards in Main + Commander)
    val manaCurveCounts = remember(entries) {
        val buckets = IntArray(8)
        entries.forEach { entry ->
            if (entry.zone == DeckZone.SIDEBOARD) return@forEach
            val card = entry.card ?: return@forEach
            if (card.typeLine.contains("Land", ignoreCase = true)) return@forEach
            val bucket = card.cmc.toInt().coerceIn(0, 7)
            buckets[bucket] += entry.quantity
        }
        buckets.toList()
    }

    val groupedEntries = remember(entries) {
        val categoryOrder = listOf(
            "Commander",
            "Creatures",
            "Planeswalkers",
            "Instants & Sorceries",
            "Artifacts",
            "Enchantments",
            "Battles",
            "Other Spells",
            "Lands",
            "Sideboard"
        )
        entries
            .groupBy { it.typeCategory }
            .entries
            .sortedBy { (cat, _) -> categoryOrder.indexOf(cat).let { if (it < 0) 99 else it } }
    }

    val orderedDeckCards = remember(groupedEntries) {
        groupedEntries.flatMap { it.value }.mapNotNull { it.card }
    }

    val isCurrentDeckEquipped = remember(deckName, equippedDeckName) {
        val cleanEditor = deckName.trim()
        cleanEditor.isNotEmpty() && cleanEditor.equals(equippedDeckName.trim(), ignoreCase = true)
    }

    val deckStudioListState = rememberLazyListState()
    LazyColumn(
        state = deckStudioListState,
        modifier = Modifier
            .fillMaxSize()
            .arenaLazyVerticalScrollbar(deckStudioListState),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // 0. Full-Width Deck Menu & Library Banner (Above Current Deck Name & Status)
        item(key = "deck_menu_banner") {
            Surface(
                onClick = { showDeckManagerDialog = true },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = ArenaIcons.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (savedDecks.isNotEmpty()) {
                                "Deck Menu & Library (${savedDecks.size} Saved)"
                            } else {
                                "Deck Menu & Library"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Load & switch decks • New blank • Import • Export",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Open",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Icon(
                                imageVector = ArenaIcons.ChevronDown,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }

        // 1. Current Deck Name, Status & Separate Save / Equip Controls
        item(key = "current_deck_header_card") {
            ArenaSectionCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = deckName.trim().ifEmpty { "Untitled Deck" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showDeckManagerDialog = true }
                                .padding(end = 8.dp)
                        )
                        if (isCurrentDeckEquipped) {
                            ArenaStatusPill(
                                text = "✓ Equipped",
                                color = Color(0xFF10B981)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ArenaStatusPill(
                            text = "Main: $mainCount",
                            color = MaterialTheme.colorScheme.primary
                        )
                        ArenaStatusPill(
                            text = "Cmdr: $commanderCount",
                            color = MaterialTheme.colorScheme.secondary
                        )
                        ArenaStatusPill(
                            text = "SB: $sideboardCount",
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    // Separate Save & Equip Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSaveDeck,
                            enabled = entries.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Save,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Save Deck",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        FilledTonalButton(
                            onClick = onEquipDeck,
                            enabled = entries.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                        ) {
                            Icon(
                                imageVector = if (isCurrentDeckEquipped) ArenaIcons.Check else ArenaIcons.Play,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isCurrentDeckEquipped) "Re-Equip" else "Equip Deck",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Format Selector + Live Legality Badge Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { showFormatMenu = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Format:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = deckFormat.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = ArenaIcons.ChevronDown,
                                    contentDescription = "Choose deck format",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showFormatMenu,
                            onDismissRequest = { showFormatMenu = false }
                        ) {
                            PlayFormat.entries.forEach { fmt ->
                                val selected = fmt == deckFormat
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = fmt.displayName,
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
                                        onDeckFormatChange(fmt)
                                        showFormatMenu = false
                                    }
                                )
                            }
                        }
                    }

                    if (entries.isNotEmpty()) {
                        val badgeColor = when {
                            validationReport.errorCount > 0 -> MaterialTheme.colorScheme.error
                            validationReport.warningCount > 0 -> MaterialTheme.colorScheme.primary
                            else -> Color(0xFF10B981)
                        }
                        val badgeText = when {
                            validationReport.errorCount > 0 ->
                                "${validationReport.errorCount} Issue${if (validationReport.errorCount == 1) "" else "s"}"
                            validationReport.warningCount > 0 ->
                                "${validationReport.warningCount} Note${if (validationReport.warningCount == 1) "" else "s"}"
                            else -> "✓ ${deckFormat.shortLabel} Legal"
                        }
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = badgeColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { showValidationChecklist = !showValidationChecklist }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor
                                )
                                if (validationReport.issues.isNotEmpty()) {
                                    Icon(
                                        imageVector = if (showValidationChecklist) ArenaIcons.ChevronUp else ArenaIcons.ChevronDown,
                                        contentDescription = "Toggle legality checklist",
                                        tint = badgeColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showValidationChecklist && validationReport.issues.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (validationReport.errorCount > 0) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${deckFormat.displayName} Validation Checklist",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            validationReport.issues.forEach { issue ->
                                val issueColor = if (issue.severity == ValidationSeverity.ERROR) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = (if (issue.severity == ValidationSeverity.ERROR) "• " else "◦ ") + issue.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = issueColor
                                    )
                                    Text(
                                        text = issue.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = isImportingDeck) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                    )
                }

                if (!deckImportStatus.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = deckImportStatus,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onClearDeckImportStatus,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Close,
                                    contentDescription = "Dismiss",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onClearStatus,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Close,
                                    contentDescription = "Dismiss",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Comprehensive Deck Analytics & Stats Card
        if (entries.isNotEmpty()) {
            item {
                DeckStatsAndAnalyticsCard(
                    entries = entries,
                    curveCounts = manaCurveCounts
                )
            }
        }

        // 3. Categorized Decklist Editor Rows (List, Details, Grid, or Visual Stacks)
        if (entries.isEmpty()) {
            item {
                ArenaSectionCard {
                    Text(
                        text = "Your deck is currently empty. Tap Deck Menu & Library above to load or import a decklist, grab an official precon below, or switch to the DB Search tab to add cards.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = onOpenPreconImporter,
                        enabled = !isImportingDeck,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Crown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import Official Precon", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            item(key = "decklist_view_mode_toolbar") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Decklist (${entries.sumOf { it.quantity }} Cards)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ArenaSegmentedSelector(
                        options = listOf("List", "Details", "Grid", "Stacks"),
                        selectedIndex = editorViewModeIndex.coerceIn(0, 3),
                        onSelect = { editorViewModeIndex = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (editorViewModeIndex == 3) {
                // Visual Stacks View: 2-column Moxfield/Archidekt-style overlapping card stacks by category
                val categoryPairs = groupedEntries.chunked(2)
                items(
                    items = categoryPairs,
                    key = { pair -> "stacks_${pair.joinToString("_") { it.key }}" }
                ) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        pair.forEach { (category, catEntries) ->
                            val catTotal = catEntries.sumOf { it.quantity }
                            val catColor = when (category) {
                                "Commander" -> MaterialTheme.colorScheme.primary
                                "Sideboard" -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.secondary
                            }
                            DeckEditorCategoryStackColumn(
                                category = category,
                                totalCount = catTotal,
                                accentColor = catColor,
                                entries = catEntries,
                                onIncrement = { entry -> onUpdateQuantity(entry, entry.quantity + 1) },
                                onDecrement = { entry ->
                                    if (entry.quantity <= 1) {
                                        entryPendingRemoval = entry
                                    } else {
                                        onUpdateQuantity(entry, entry.quantity - 1)
                                    }
                                },
                                onInspect = { entry ->
                                    entry.card?.let { onInspectCard(it, orderedDeckCards) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                groupedEntries.forEach { (category, catEntries) ->
                    val catTotal = catEntries.sumOf { it.quantity }
                    item(key = "header_$category") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = category.uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = when (category) {
                                    "Commander" -> MaterialTheme.colorScheme.primary
                                    "Sideboard" -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.secondary
                                }
                            )
                            ArenaStatusPill(
                                text = "$catTotal",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (editorViewModeIndex == 2) {
                        // 3-Column Visual Spoiler Card Grid
                        val gridRows = catEntries.chunked(3)
                        items(
                            items = gridRows,
                            key = { row -> "grid_${category}_${row.joinToString("_") { it.key }}" }
                        ) { rowEntries ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                rowEntries.forEach { entry ->
                                    DeckEditorVisualGridCard(
                                        entry = entry,
                                        onIncrement = { onUpdateQuantity(entry, entry.quantity + 1) },
                                        onDecrement = {
                                            if (entry.quantity <= 1) {
                                                entryPendingRemoval = entry
                                            } else {
                                                onUpdateQuantity(entry, entry.quantity - 1)
                                            }
                                        },
                                        onInspect = { entry.card?.let { onInspectCard(it, orderedDeckCards) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(3 - rowEntries.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(catEntries, key = { it.key }) { entry ->
                            if (editorViewModeIndex == 0) {
                                DeckEditorCardRow(
                                    entry = entry,
                                    onIncrement = { onUpdateQuantity(entry, entry.quantity + 1) },
                                    onDecrement = {
                                        if (entry.quantity <= 1) {
                                            entryPendingRemoval = entry
                                        } else {
                                            onUpdateQuantity(entry, entry.quantity - 1)
                                        }
                                    },
                                    onMoveZone = { target -> onMoveZone(entry, target) },
                                    onRemoveAll = { entryPendingRemoval = entry },
                                    onInspect = { entry.card?.let { onInspectCard(it, orderedDeckCards) } },
                                    onPickVersion = { onPickVersion(entry.name, entry.card?.oracleId) }
                                )
                            } else {
                                DeckEditorDetailedCardRow(
                                    entry = entry,
                                    onIncrement = { onUpdateQuantity(entry, entry.quantity + 1) },
                                    onDecrement = {
                                        if (entry.quantity <= 1) {
                                            entryPendingRemoval = entry
                                        } else {
                                            onUpdateQuantity(entry, entry.quantity - 1)
                                        }
                                    },
                                    onMoveZone = { target -> onMoveZone(entry, target) },
                                    onRemoveAll = { entryPendingRemoval = entry },
                                    onInspect = { entry.card?.let { onInspectCard(it, orderedDeckCards) } },
                                    onPickVersion = { onPickVersion(entry.name, entry.card?.oracleId) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeckManagerDialog) {
        Dialog(
            onDismissRequest = { showDeckManagerDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 560.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .verticalScrollWithIndicator(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Deck Menu",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Save, load, create, import, or export decks",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { showDeckManagerDialog = false },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Close,
                                contentDescription = "Close Deck Menu",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = deckName,
                        onValueChange = onDeckNameChange,
                        label = { Text("Deck Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveDeck()
                                showDeckManagerDialog = false
                            },
                            enabled = entries.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Save,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Deck", fontWeight = FontWeight.Bold)
                        }

                        FilledTonalButton(
                            onClick = {
                                onEquipDeck()
                                showDeckManagerDialog = false
                            },
                            enabled = entries.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Icon(
                                imageVector = if (isCurrentDeckEquipped) ArenaIcons.Check else ArenaIcons.Play,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isCurrentDeckEquipped) "Re-Equip" else "Equip Deck",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = "Deck Actions",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onNewBlankDeck()
                                showDeckManagerDialog = false
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        ) {
                            Text("New Blank", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                showDeckManagerDialog = false
                                showLoadDeckMenu = true
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        ) {
                            Text(
                                text = if (savedDecks.isNotEmpty()) {
                                    "Load (${savedDecks.size})"
                                } else {
                                    "Load Saved"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                showDeckManagerDialog = false
                                showExportDialog = true
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        ) {
                            Text("Export", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Import Deck",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = ".cod • .dec • .txt • URL • Precons",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ImportActionTile(
                            label = "File",
                            sublabel = ".cod / .txt",
                            icon = ArenaIcons.Folder,
                            enabled = !isImportingDeck,
                            onClick = {
                                showDeckManagerDialog = false
                                onImportFromFile()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ImportActionTile(
                            label = "Clipboard",
                            sublabel = "Paste list",
                            icon = ArenaIcons.Clipboard,
                            enabled = !isImportingDeck,
                            onClick = {
                                showDeckManagerDialog = false
                                showClipboardImportDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ImportActionTile(
                            label = "From URL",
                            sublabel = "Moxfield / etc",
                            icon = ArenaIcons.Globe,
                            enabled = !isImportingDeck,
                            onClick = {
                                showDeckManagerDialog = false
                                showUrlImportDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ImportActionTile(
                            label = "Precons",
                            sublabel = "Official decks",
                            icon = ArenaIcons.Crown,
                            enabled = !isImportingDeck,
                            onClick = {
                                showDeckManagerDialog = false
                                onOpenPreconImporter()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showLoadDeckMenu) {
        SavedDecksPopupModal(
            savedDecks = savedDecks,
            activeDeckName = deckName,
            showOpponentControls = false,
            showEditButton = false,
            primaryActionLabel = "Load in Editor",
            onLoadForPlayer = { saved ->
                onLoadSavedDeck(saved)
                showLoadDeckMenu = false
            },
            onEditDeck = { saved ->
                onLoadSavedDeck(saved)
                showLoadDeckMenu = false
            },
            onRenameDeck = { saved -> deckPendingRename = saved },
            onChangeCoverCard = { saved -> deckPendingCoverChange = saved },
            onDeleteDeck = { saved -> deckPendingDeletion = saved },
            onDismiss = { showLoadDeckMenu = false }
        )
    }

    val pendingRenameSaved = deckPendingRename
    if (pendingRenameSaved != null) {
        RenameSavedDeckDialog(
            deck = pendingRenameSaved,
            existingDeckNames = savedDecks
                .filter { it.deckId != pendingRenameSaved.deckId }
                .map { it.name },
            onConfirmRename = { newName ->
                onRenameSavedDeck(pendingRenameSaved.deckId, newName)
                deckPendingRename = null
            },
            onDismiss = { deckPendingRename = null }
        )
    }

    val pendingCoverSaved = deckPendingCoverChange
    if (pendingCoverSaved != null) {
        ChangeDeckCoverCardDialog(
            deck = pendingCoverSaved,
            onLoadDeckCards = onLoadCoverCardOptionsForDeck,
            onSearchDbCards = onSearchCoverCardOptionsInDb,
            onSelectCoverCard = { cardName, imageUri ->
                onUpdateSavedDeckCoverCard(pendingCoverSaved.deckId, cardName, imageUri)
                deckPendingCoverChange = null
            },
            onDismiss = { deckPendingCoverChange = null }
        )
    }

    val pendingDeleteSaved = deckPendingDeletion
    if (pendingDeleteSaved != null) {
        AlertDialog(
            onDismissRequest = { deckPendingDeletion = null },
            title = {
                Text(
                    text = "Delete \"${pendingDeleteSaved.name}\"?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to permanently delete this saved deck (${pendingDeleteSaved.cardCount} cards • ${pendingDeleteSaved.formatLabel})?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSavedDeck(pendingDeleteSaved)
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

    val pendingRemoval = entryPendingRemoval
    if (pendingRemoval != null) {
        val zoneLabel = when (pendingRemoval.zone) {
            DeckZone.COMMANDER -> "Command Zone"
            DeckZone.SIDEBOARD -> "Sideboard"
            DeckZone.MAIN -> "Maindeck"
        }
        AlertDialog(
            onDismissRequest = { entryPendingRemoval = null },
            title = {
                Text(
                    text = "Remove \"${pendingRemoval.name}\"?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (pendingRemoval.quantity <= 1) {
                        "Remove the last copy of \"${pendingRemoval.name}\" from your $zoneLabel?"
                    } else {
                        "Remove all ${pendingRemoval.quantity} copies of \"${pendingRemoval.name}\" from your $zoneLabel?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateQuantity(pendingRemoval, 0)
                        entryPendingRemoval = null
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
                    Text("Remove", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { entryPendingRemoval = null }) {
                    Text("Keep Card")
                }
            }
        )
    }

    if (showClipboardImportDialog) {
        CockatriceClipboardImportDialog(
            initialClipboardText = clipboardManager.getText()?.text.orEmpty(),
            onReadClipboard = { clipboardManager.getText()?.text.orEmpty() },
            onImport = { pastedText, customName ->
                onImportFromClipboard(pastedText, customName)
                showClipboardImportDialog = false
            },
            onDismiss = { showClipboardImportDialog = false }
        )
    }

    if (showUrlImportDialog) {
        CockatriceUrlImportDialog(
            initialUrl = clipboardManager.getText()?.text
                ?.trim()
                ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                .orEmpty(),
            onPasteUrlFromClipboard = { clipboardManager.getText()?.text?.trim().orEmpty() },
            onImportUrl = { url, customName ->
                onImportFromUrl(url, customName)
                showUrlImportDialog = false
            },
            onDismiss = { showUrlImportDialog = false }
        )
    }

    if (showExportDialog) {
        var selectedFormat by rememberSaveable { mutableStateOf(DeckExportFormat.PLAINTEXT_FULL) }
        val cleanTitle = deckName.trim().ifEmpty { "Custom Deck" }
        val exportFormatScrollState = rememberScrollState()

        Dialog(
            onDismissRequest = { showExportDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .heightIn(max = 680.dp)
                    .padding(vertical = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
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
                                text = "Export \"$cleanTitle\"",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Choose a format, then copy, save, or share",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { showExportDialog = false },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScrollWithIndicator(exportFormatScrollState)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DeckExportFormat.entries.forEach { format ->
                            val isSelected = selectedFormat == format
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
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
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedFormat = format }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = format.displayName,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            ArenaStatusPill(
                                                text = ".${format.fileExtension}",
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.secondary
                                                }
                                            )
                                        }
                                        Text(
                                            text = format.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = ArenaIcons.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Button(
                        onClick = {
                            val exported = onExportDeck(selectedFormat)
                            clipboardManager.setText(AnnotatedString(exported))
                            onNotifyExportStatus("Copied \"$cleanTitle\" (${selectedFormat.displayName})")
                            showExportDialog = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Copy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Copy to Clipboard (.${selectedFormat.fileExtension})",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val exported = onExportDeck(selectedFormat)
                                showExportDialog = false
                                onSaveExportToFile(selectedFormat, exported)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Download,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Save File", maxLines = 1, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = {
                                val exported = onExportDeck(selectedFormat)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "$cleanTitle (.${selectedFormat.fileExtension})")
                                    putExtra(Intent.EXTRA_TEXT, exported)
                                }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, "Share $cleanTitle")
                                    )
                                }
                                showExportDialog = false
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Share,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Share", maxLines = 1, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportActionTile(
    label: String,
    sublabel: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CockatriceClipboardImportDialog(
    initialClipboardText: String,
    onReadClipboard: () -> String,
    onImport: (String, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var deckName by remember { mutableStateOf("") }
    var rawText by remember { mutableStateOf(initialClipboardText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Import Deck from Clipboard",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Supports MTGA, Moxfield, Archidekt, MTGGoldfish, Cockatrice XML (.cod), MTGO (.dek), JSON, or CSV.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { rawText = onReadClipboard() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Clipboard,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Paste Clipboard")
                    }
                    OutlinedButton(onClick = { rawText = "" }) {
                        Text("Clear")
                    }
                }

                OutlinedTextField(
                    value = deckName,
                    onValueChange = { deckName = it },
                    label = { Text("Deck Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Decklist Content") },
                    placeholder = {
                        Text("1 Atraxa, Praetors' Voice\n1 Sol Ring\n1 Command Tower\n...")
                    },
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(rawText, deckName.takeIf { it.isNotBlank() }) },
                enabled = rawText.isNotBlank()
            ) {
                Text("Import Deck")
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
private fun CockatriceUrlImportDialog(
    initialUrl: String,
    onPasteUrlFromClipboard: () -> String,
    onImportUrl: (String, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var urlInput by remember { mutableStateOf(initialUrl) }
    var customDeckName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Import Deck from URL",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Paste a public link from Moxfield, Archidekt, MTGGoldfish, TappedOut, Deckstats, or a direct .cod / .txt URL:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Deck URL") },
                        placeholder = { Text("https://moxfield.com/decks/...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = { urlInput = onPasteUrlFromClipboard() }
                    ) {
                        Text("Paste")
                    }
                }

                OutlinedTextField(
                    value = customDeckName,
                    onValueChange = { customDeckName = it },
                    label = { Text("Deck Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImportUrl(urlInput, customDeckName.takeIf { it.isNotBlank() }) },
                enabled = urlInput.isNotBlank()
            ) {
                Text("Fetch & Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeckStatsAndAnalyticsCard(
    entries: List<DeckEditorEntry>,
    curveCounts: List<Int>
) {
    var analyticsExpanded by rememberSaveable { mutableStateOf(false) }

    val stats = remember(entries) {
        val activeEntries = entries.filter { it.zone != DeckZone.SIDEBOARD }
        val totalActiveCards = activeEntries.sumOf { it.quantity }
        val uniqueCardsCount = activeEntries.size

        var landCount = 0
        var nonLandCount = 0
        var totalNonLandCmc = 0.0
        var creatureCount = 0
        var totalCreaturePower = 0.0
        var totalCreatureToughness = 0.0
        var numericCreatureQty = 0
        var tokenCreatorCount = 0
        var rampOrDrawCount = 0
        var interactionCount = 0

        val pipCounts = linkedMapOf(
            "W" to 0,
            "U" to 0,
            "B" to 0,
            "R" to 0,
            "G" to 0,
            "C" to 0
        )

        val typeCounts = linkedMapOf(
            "Creatures" to 0,
            "Instants & Sorceries" to 0,
            "Artifacts" to 0,
            "Enchantments" to 0,
            "Planeswalkers" to 0,
            "Lands" to 0
        )

        activeEntries.forEach { entry ->
            val qty = entry.quantity
            val card = entry.card
            val typeLine = card?.typeLine.orEmpty()
            val oracle = card?.oracleText.orEmpty()
            val isLand = typeLine.contains("Land", ignoreCase = true)

            if (isLand) {
                landCount += qty
                typeCounts["Lands"] = (typeCounts["Lands"] ?: 0) + qty
            } else {
                nonLandCount += qty
                totalNonLandCmc += (card?.cmc ?: 0.0) * qty
                when {
                    typeLine.contains("Creature", ignoreCase = true) -> {
                        creatureCount += qty
                        typeCounts["Creatures"] = (typeCounts["Creatures"] ?: 0) + qty
                        val p = card?.power?.toDoubleOrNull()
                        val t = card?.toughness?.toDoubleOrNull()
                        if (p != null && t != null) {
                            totalCreaturePower += p * qty
                            totalCreatureToughness += t * qty
                            numericCreatureQty += qty
                        }
                    }
                    typeLine.contains("Instant", ignoreCase = true) ||
                        typeLine.contains("Sorcery", ignoreCase = true) -> {
                        typeCounts["Instants & Sorceries"] =
                            (typeCounts["Instants & Sorceries"] ?: 0) + qty
                    }
                    typeLine.contains("Planeswalker", ignoreCase = true) -> {
                        typeCounts["Planeswalkers"] = (typeCounts["Planeswalkers"] ?: 0) + qty
                    }
                    typeLine.contains("Artifact", ignoreCase = true) -> {
                        typeCounts["Artifacts"] = (typeCounts["Artifacts"] ?: 0) + qty
                    }
                    typeLine.contains("Enchantment", ignoreCase = true) -> {
                        typeCounts["Enchantments"] = (typeCounts["Enchantments"] ?: 0) + qty
                    }
                }
            }

            if (!card?.allPartsJson.isNullOrBlank() ||
                oracle.contains("create ", ignoreCase = true) && oracle.contains("token", ignoreCase = true)
            ) {
                tokenCreatorCount += qty
            }
            if (oracle.contains("draw a card", ignoreCase = true) ||
                oracle.contains("draw two", ignoreCase = true) ||
                oracle.contains("search your library for a", ignoreCase = true) ||
                (!isLand && oracle.contains("Add {", ignoreCase = false))
            ) {
                rampOrDrawCount += qty
            }
            if (oracle.contains("destroy target", ignoreCase = true) ||
                oracle.contains("exile target", ignoreCase = true) ||
                oracle.contains("counter target", ignoreCase = true) ||
                oracle.contains("deals ", ignoreCase = true) && oracle.contains(" damage to any target", ignoreCase = true)
            ) {
                interactionCount += qty
            }

            parseManaSymbols(card?.manaCost).forEach { sym ->
                sym.split("/").forEach { part ->
                    if (part in pipCounts) {
                        pipCounts[part] = (pipCounts[part] ?: 0) + qty
                    }
                }
            }
        }

        val avgCmc = if (nonLandCount > 0) totalNonLandCmc / nonLandCount else 0.0
        val landPct = if (totalActiveCards > 0) (landCount * 100f / totalActiveCards) else 0f
        val spellPct = if (totalActiveCards > 0) (nonLandCount * 100f / totalActiveCards) else 0f
        val avgPower = if (numericCreatureQty > 0) totalCreaturePower / numericCreatureQty else null
        val avgTough = if (numericCreatureQty > 0) totalCreatureToughness / numericCreatureQty else null

        DeckAnalyticsSnapshot(
            totalActiveCards = totalActiveCards,
            uniqueCards = uniqueCardsCount,
            landCount = landCount,
            nonLandCount = nonLandCount,
            landPct = landPct,
            spellPct = spellPct,
            avgCmc = avgCmc,
            totalCmc = totalNonLandCmc.toInt(),
            creatureCount = creatureCount,
            avgPower = avgPower,
            avgToughness = avgTough,
            tokenCreatorCount = tokenCreatorCount,
            rampOrDrawCount = rampOrDrawCount,
            interactionCount = interactionCount,
            pipCounts = pipCounts,
            typeCounts = typeCounts
        )
    }

    val maxBucket = (curveCounts.maxOrNull() ?: 1).coerceAtLeast(1)
    val totalColoredPips = stats.pipCounts.values.sum().coerceAtLeast(1)

    ArenaSectionCard(
        contentPadding = PaddingValues(
            horizontal = 14.dp,
            vertical = if (analyticsExpanded) 12.dp else 7.dp
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { analyticsExpanded = !analyticsExpanded }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (analyticsExpanded) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Deck Stats & Analytics",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${stats.totalActiveCards} cards (${stats.uniqueCards} unique) • Avg MV ${
                                String.format(Locale.US, "%.2f", stats.avgCmc)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Deck Stats",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${stats.totalActiveCards} cards • MV ${
                                String.format(Locale.US, "%.2f", stats.avgCmc)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (analyticsExpanded) ArenaIcons.ChevronUp else ArenaIcons.ChevronDown,
                    contentDescription = if (analyticsExpanded) "Collapse deck stats" else "Expand deck stats",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }

            AnimatedVisibility(visible = analyticsExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                // Key Metric Tiles Grid (2x2)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeckMetricTile(
                        label = "Avg Mana Value",
                        value = String.format(Locale.US, "%.2f", stats.avgCmc),
                        subvalue = "Total MV: ${stats.totalCmc}",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    DeckMetricTile(
                        label = "Lands vs Spells",
                        value = "${stats.landCount} / ${stats.nonLandCount}",
                        subvalue = "${String.format(Locale.US, "%.0f%%", stats.landPct)} Lands • ${
                            String.format(Locale.US, "%.0f%%", stats.spellPct)
                        } Spells",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val creatureAvgLabel = if (stats.avgPower != null && stats.avgToughness != null) {
                        "Avg P/T ${String.format(Locale.US, "%.1f/%.1f", stats.avgPower, stats.avgToughness)}"
                    } else {
                        "Combat Bodies"
                    }
                    DeckMetricTile(
                        label = "Creatures",
                        value = "${stats.creatureCount}",
                        subvalue = creatureAvgLabel,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                    DeckMetricTile(
                        label = "Packages",
                        value = "${stats.rampOrDrawCount} Ramp/Draw",
                        subvalue = "${stats.interactionCount} Removal • ${stats.tokenCreatorCount} Token",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Non-Land Mana Curve Bar Chart
                if (curveCounts.any { it > 0 }) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Non-Land Mana Curve",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ArenaStatusPill(
                            text = "Avg ${String.format(Locale.US, "%.2f", stats.avgCmc)}",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        curveCounts.forEachIndexed { idx, count ->
                            val fraction = (count.toFloat() / maxBucket.toFloat()).coerceIn(0.06f, 1f)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Text(
                                    text = if (count > 0) count.toString() else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .height((38.dp * fraction))
                                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                        .background(
                                            if (count > 0) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceContainerHighest
                                        )
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = if (idx == 7) "7+" else idx.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Mana Pip / Devotion Distribution
                if (stats.pipCounts.values.any { it > 0 }) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Mana Pip Devotion (${stats.pipCounts.values.sum()} Pips)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        stats.pipCounts.forEach { (sym, count) ->
                            if (count > 0) {
                                val pct = (count * 100f / totalColoredPips).toInt()
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        ManaSymbolPip(symbol = sym, size = 18.dp)
                                        Text(
                                            text = "$count ($pct%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Card Type Breakdown Bars
                val nonZeroTypes = stats.typeCounts.filterValues { it > 0 }
                if (nonZeroTypes.isNotEmpty() && stats.totalActiveCards > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Card Type Breakdown",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        nonZeroTypes.forEach { (typeLabel, count) ->
                            val pct = (count.toFloat() / stats.totalActiveCards.toFloat()).coerceIn(0f, 1f)
                            val pctInt = (pct * 100f).toInt()
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = typeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$count ($pctInt%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { pct },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = if (typeLabel == "Lands") {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    },
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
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

private data class DeckAnalyticsSnapshot(
    val totalActiveCards: Int,
    val uniqueCards: Int,
    val landCount: Int,
    val nonLandCount: Int,
    val landPct: Float,
    val spellPct: Float,
    val avgCmc: Double,
    val totalCmc: Int,
    val creatureCount: Int,
    val avgPower: Double?,
    val avgToughness: Double?,
    val tokenCreatorCount: Int,
    val rampOrDrawCount: Int,
    val interactionCount: Int,
    val pipCounts: Map<String, Int>,
    val typeCounts: Map<String, Int>
)

@Composable
private fun DeckMetricTile(
    label: String,
    value: String,
    subvalue: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subvalue,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeckEditorCardRow(
    entry: DeckEditorEntry,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onMoveZone: (DeckZone) -> Unit,
    onRemoveAll: () -> Unit,
    onInspect: () -> Unit,
    onPickVersion: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = entry.card != null, onClick = onInspect)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // - / Qty / + Stepper
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Minus,
                        contentDescription = "Decrease quantity",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = "${entry.quantity}x",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.widthIn(min = 24.dp),
                    textAlign = TextAlign.Center
                )
                IconButton(
                    onClick = onIncrement,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Plus,
                        contentDescription = "Increase quantity",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val entryManaCost = entry.card?.manaCost
                CardNameAndManaHeader(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalGap = 6.dp,
                    name = {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    mana = {
                        if (!entryManaCost.isNullOrBlank()) {
                            ManaCostPipsRow(
                                manaCost = entryManaCost,
                                pipSize = 16.dp,
                                spacing = 2.dp
                            )
                        }
                    }
                )
                Text(
                    text = entry.card?.typeLine ?: "Unrecognized (Sync Oracle DB)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (entry.card != null) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (entry.card != null) {
                IconButton(
                    onClick = onInspect,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Eye,
                        contentDescription = "Inspect Card Details",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(28.dp)
                ) {
                    Text("⋮", style = MaterialTheme.typography.titleMedium)
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Change Art / Set / Version") },
                        onClick = {
                            onPickVersion()
                            menuExpanded = false
                        }
                    )
                    if (entry.zone != DeckZone.COMMANDER) {
                        DropdownMenuItem(
                            text = { Text("Move to Commander") },
                            onClick = {
                                onMoveZone(DeckZone.COMMANDER)
                                menuExpanded = false
                            }
                        )
                    }
                    if (entry.zone != DeckZone.MAIN) {
                        DropdownMenuItem(
                            text = { Text("Move to Maindeck") },
                            onClick = {
                                onMoveZone(DeckZone.MAIN)
                                menuExpanded = false
                            }
                        )
                    }
                    if (entry.zone != DeckZone.SIDEBOARD) {
                        DropdownMenuItem(
                            text = { Text("Move to Sideboard") },
                            onClick = {
                                onMoveZone(DeckZone.SIDEBOARD)
                                menuExpanded = false
                            }
                        )
                    }
                    if (entry.card != null) {
                        DropdownMenuItem(
                            text = { Text("View Large Card") },
                            onClick = {
                                onInspect()
                                menuExpanded = false
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Remove Card", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            onRemoveAll()
                            menuExpanded = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeckEditorDetailedCardRow(
    entry: DeckEditorEntry,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onMoveZone: (DeckZone) -> Unit,
    onRemoveAll: () -> Unit,
    onInspect: () -> Unit,
    onPickVersion: () -> Unit
) {
    val card = entry.card
    val displayArtUri = entry.customImageUri ?: card?.imageUriNormal
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = card != null, onClick = onInspect)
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
                    .width(68.dp)
                    .aspectRatio(0.714f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (displayArtUri != null) {
                    AsyncImage(
                        model = displayArtUri,
                        contentDescription = entry.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = ArenaIcons.Cards,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // - / Qty / + Stepper
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            IconButton(
                                onClick = onDecrement,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Minus,
                                    contentDescription = "Decrease quantity",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = "${entry.quantity}x",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.widthIn(min = 22.dp),
                                textAlign = TextAlign.Center
                            )
                            IconButton(
                                onClick = onIncrement,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Plus,
                                    contentDescription = "Increase quantity",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    CardNameAndManaHeader(
                        modifier = Modifier.weight(1f),
                        horizontalGap = 6.dp,
                        name = {
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        mana = {
                            if (!card?.manaCost.isNullOrBlank()) {
                                ManaCostPipsRow(
                                    manaCost = card?.manaCost,
                                    pipSize = 16.dp,
                                    spacing = 2.dp
                                )
                            }
                        }
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = card?.typeLine ?: "Unrecognized (Sync Oracle DB)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (card != null) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (card?.power != null && card.toughness != null) {
                        ArenaStatusPill(
                            text = "${card.power}/${card.toughness}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!card?.oracleText.isNullOrBlank()) {
                    OracleTextWithInlineMana(
                        oracleText = card?.oracleText,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        maxLines = 3
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledTonalButton(
                        onClick = onPickVersion,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Cards,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = entry.versionBadgeLabel ?: "Art / Set",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (card != null) {
                        OutlinedButton(
                            onClick = onInspect,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Eye,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Full Info", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (entry.zone != DeckZone.MAIN) {
                        FilledTonalButton(
                            onClick = { onMoveZone(DeckZone.MAIN) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("→ Main", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (entry.zone != DeckZone.SIDEBOARD) {
                        FilledTonalButton(
                            onClick = { onMoveZone(DeckZone.SIDEBOARD) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("→ SB", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (entry.zone != DeckZone.COMMANDER) {
                        OutlinedButton(
                            onClick = { onMoveZone(DeckZone.COMMANDER) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("→ Cmdr", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    IconButton(
                        onClick = onRemoveAll,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Trash,
                            contentDescription = "Remove Card",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckEditorVisualGridCard(
    entry: DeckEditorEntry,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val card = entry.card
    val imageUrl = entry.customImageUri ?: card?.imageUriNormal
    val borderColor = when (entry.zone) {
        DeckZone.COMMANDER -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        DeckZone.SIDEBOARD -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
        DeckZone.MAIN -> MaterialTheme.colorScheme.outlineVariant
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.716f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = card != null) { onInspect() }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (!imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = entry.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Quantity badge (top-left)
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xD90A101D),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                ) {
                    Text(
                        text = "${entry.quantity}x",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }

                // Optional Set / Version badge (top-right)
                entry.versionBadgeLabel?.let { badge ->
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = Color(0xCC0A101D),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = badge,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }

                // Bottom quick stepper overlay
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xE605080F))
                            )
                        )
                        .padding(horizontal = 4.dp, vertical = 3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onDecrement,
                            shape = CircleShape,
                            color = Color(0xCC1E293B),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = ArenaIcons.Minus,
                                    contentDescription = "Decrease quantity",
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                        Surface(
                            onClick = onIncrement,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = ArenaIcons.Plus,
                                    contentDescription = "Increase quantity",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = entry.name,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun DeckEditorCategoryStackColumn(
    category: String,
    totalCount: Int,
    accentColor: Color,
    entries: List<DeckEditorEntry>,
    onIncrement: (DeckEditorEntry) -> Unit,
    onDecrement: (DeckEditorEntry) -> Unit,
    onInspect: (DeckEditorEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = category.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            ArenaStatusPill(
                text = "$totalCount",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            entries.forEachIndexed { idx, entry ->
                val card = entry.card
                val imageUrl = entry.customImageUri ?: card?.imageUriNormal
                val isLastInStack = idx == entries.lastIndex

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        width = if (isLastInStack) 1.2.dp else 1.dp,
                        color = if (isLastInStack) accentColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    shadowElevation = if (isLastInStack) 4.dp else 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = (idx * 32).dp)
                        .aspectRatio(0.716f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = card != null) { onInspect(entry) }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (!imageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = imageUrl,
                                contentDescription = entry.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                            )
                        }

                        // Top header bar (always visible in the 32dp peek for every card in the stack!)
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xEB070C16), Color(0xB8070C16), Color.Transparent)
                                    )
                                )
                                .padding(horizontal = 5.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = accentColor.copy(alpha = 0.9f)
                            ) {
                                Text(
                                    text = "${entry.quantity}x",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF041019),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                            Text(
                                text = entry.name,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                onClick = { onDecrement(entry) },
                                shape = CircleShape,
                                color = Color(0xB81E293B),
                                modifier = Modifier.size(18.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = ArenaIcons.Minus,
                                        contentDescription = "Decrease quantity",
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                            Surface(
                                onClick = { onIncrement(entry) },
                                shape = CircleShape,
                                color = Color(0xCC1E293B),
                                modifier = Modifier.size(18.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = ArenaIcons.Plus,
                                        contentDescription = "Increase quantity",
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp)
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

// ============================================================================
// LARGE CARD MODAL, ART / SET / VERSION PICKER & ORACLE SYNC BANNER
// ============================================================================

@Composable
private fun CardDetailDialog(
    cards: List<OracleCard>,
    initialIndex: Int,
    deckEditorName: String,
    onPageChanged: (OracleCard) -> Unit,
    onAddMain: (OracleCard) -> Unit,
    onAddSideboard: (OracleCard) -> Unit,
    onSetCommander: (OracleCard) -> Unit,
    onPickVersion: (OracleCard) -> Unit,
    onDismiss: () -> Unit
) {
    if (cards.isEmpty()) return
    val safeInitial = initialIndex.coerceIn(0, cards.size - 1)
    val pagerState = rememberPagerState(initialPage = safeInitial) { cards.size }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage, cards.size) {
        val current = cards.getOrNull(pagerState.currentPage)
        if (current != null) {
            onPageChanged(current)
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
                .fillMaxHeight(0.92f)
                .padding(vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (cards.size > 1) {
                        ArenaCardPagerNavigationBar(
                            currentIndex = pagerState.currentPage,
                            totalCount = cards.size,
                            compact = true,
                            onSelectPage = { page ->
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(page.coerceIn(0, cards.size - 1))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    FilledTonalButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Close", style = MaterialTheme.typography.labelLarge)
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    pageSpacing = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { pageIndex ->
                    val pageCard = cards.getOrElse(pageIndex) { cards.first() }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScrollWithIndicator(rememberScrollState())
                    ) {
                        LargeVerticalCardShowcase(
                            card = pageCard,
                            deckEditorName = deckEditorName,
                            onAddMain = { onAddMain(pageCard) },
                            onAddSideboard = { onAddSideboard(pageCard) },
                            onSetCommander = { onSetCommander(pageCard) },
                            onPickVersion = { onPickVersion(pageCard) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardVersionPickerModal(
    cardName: String,
    oracleId: String?,
    currentSetCode: String?,
    currentCollectorNumber: String?,
    currentImageUri: String?,
    onFetchPrintings: suspend () -> List<CardPrintingOption>,
    onSelectPrinting: (CardPrintingOption) -> Unit,
    onDismiss: () -> Unit
) {
    var printings by remember(cardName, oracleId) { mutableStateOf<List<CardPrintingOption>>(emptyList()) }
    var isLoading by remember(cardName, oracleId) { mutableStateOf(true) }
    var errorMessage by remember(cardName, oracleId) { mutableStateOf<String?>(null) }
    var filterQuery by remember { mutableStateOf("") }

    LaunchedEffect(cardName, oracleId) {
        isLoading = true
        errorMessage = null
        val loaded = runCatching { onFetchPrintings() }
            .onFailure { errorMessage = it.localizedMessage ?: "Failed to load printings from Scryfall" }
            .getOrDefault(emptyList())
        printings = loaded
        isLoading = false
    }

    val filteredPrintings = remember(printings, filterQuery) {
        val q = filterQuery.trim()
        if (q.isEmpty()) {
            printings
        } else {
            printings.filter { p ->
                p.setCode.contains(q, ignoreCase = true) ||
                    p.setName.contains(q, ignoreCase = true) ||
                    p.collectorNumber.contains(q, ignoreCase = true) ||
                    p.artist.orEmpty().contains(q, ignoreCase = true) ||
                    p.treatmentLabel.orEmpty().contains(q, ignoreCase = true) ||
                    p.releasedAt.orEmpty().contains(q, ignoreCase = true)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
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
                            text = "Select Art, Set & Version — $cardName",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isLoading) {
                                "Fetching all printings & artworks from Scryfall..."
                            } else {
                                "${filteredPrintings.size} of ${printings.size} printing(s) • Synced to all players in matches"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    FilledTonalButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Close", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (printings.size > 4) {
                    OutlinedTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        label = { Text("Filter by set code, set name, artist, year, or border/frame...") },
                        singleLine = true,
                        trailingIcon = {
                            if (filterQuery.isNotEmpty()) {
                                IconButton(onClick = { filterQuery = "" }) {
                                    Icon(
                                        imageVector = ArenaIcons.Close,
                                        contentDescription = "Clear filter",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Loading Scryfall printings for \"$cardName\"...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    filteredPrintings.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = errorMessage ?: "No matching printings found for \"$cardName\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    else -> {
                        val listState = rememberLazyListState()
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .arenaLazyVerticalScrollbar(listState),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(filteredPrintings, key = { it.scryfallId }) { printing ->
                                val isSelected = (!currentSetCode.isNullOrBlank() &&
                                    currentSetCode.equals(printing.setCode, ignoreCase = true) &&
                                    (currentCollectorNumber.isNullOrBlank() || currentCollectorNumber == printing.collectorNumber)) ||
                                    (currentSetCode.isNullOrBlank() &&
                                        !currentImageUri.isNullOrBlank() &&
                                        currentImageUri == printing.imageUriNormal)

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectPrinting(printing) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(106.dp)
                                                .aspectRatio(0.714f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (printing.imageUriNormal != null) {
                                                AsyncImage(
                                                    model = printing.imageUriNormal,
                                                    contentDescription = "${cardName} (${printing.shortBadgeLabel})",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = ArenaIcons.Cards,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                            }
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                ArenaStatusPill(
                                                    text = printing.shortBadgeLabel,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (!printing.rarity.isNullOrBlank()) {
                                                    ArenaStatusPill(
                                                        text = printing.rarity.replaceFirstChar {
                                                            if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
                                                        },
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                }
                                                if (isSelected) {
                                                    ArenaStatusPill(
                                                        text = "Selected",
                                                        color = MaterialTheme.colorScheme.tertiary,
                                                        icon = ArenaIcons.Check
                                                    )
                                                }
                                            }

                                            Text(
                                                text = printing.setName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )

                                            if (!printing.treatmentLabel.isNullOrBlank()) {
                                                Text(
                                                    text = printing.treatmentLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.tertiary
                                                )
                                            }

                                            val metaParts = buildList {
                                                if (!printing.releasedAt.isNullOrBlank()) add("Released ${printing.releasedAt}")
                                                if (!printing.artist.isNullOrBlank()) add("Art by ${printing.artist}")
                                            }
                                            if (metaParts.isNotEmpty()) {
                                                Text(
                                                    text = metaParts.joinToString(" • "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            Button(
                                                onClick = { onSelectPrinting(printing) },
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                                modifier = Modifier.height(34.dp)
                                            ) {
                                                Icon(
                                                    imageVector = ArenaIcons.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (isSelected) "Keep This Version" else "Use This Art / Set",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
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
    }
}

@Composable
private fun OracleSyncSection(
    cardCount: Int,
    syncProgress: SyncProgress,
    onSyncClick: () -> Unit,
    onClose: (() -> Unit)? = null
) {
    val isSyncing = syncProgress is SyncProgress.FetchingMetadata ||
        syncProgress is SyncProgress.Streaming ||
        syncProgress is SyncProgress.RebuildingSearchIndex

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
                SyncProgress.FetchingMetadata -> {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = "Fetching Scryfall bulk-data/oracle-cards metadata...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is SyncProgress.Streaming -> {
                    val fraction = syncProgress.fraction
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
                    val mbRead = syncProgress.bytesRead / (1024f * 1024f)
                    val totalMbText = syncProgress.totalBytes?.let {
                        String.format(Locale.US, " / %.1f MB", it / (1024f * 1024f))
                    }.orEmpty()
                    Text(
                        text = String.format(
                            Locale.US,
                            "Streaming & indexing: %,d cards (%.1f MB%s)",
                            syncProgress.cardsSynced,
                            mbRead,
                            totalMbText
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SyncProgress.RebuildingSearchIndex -> {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = "Rebuilding FTS4 full-text search index...",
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
