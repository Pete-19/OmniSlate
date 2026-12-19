package com.omnislate.app.ui

import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.data.remote.PreconCategory
import com.omnislate.app.domain.deck.DeckExportFormat
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.ui.deck.CardDetailDialog
import com.omnislate.app.ui.deck.CardVersionPickerModal
import com.omnislate.app.ui.deck.CockatriceDbBrowserTab
import com.omnislate.app.ui.deck.DeckBuilderEditorTab
import com.omnislate.app.ui.deck.OracleSyncSection
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeckBuilderScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    onBackToHome: (() -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null
) {
    val session = viewModel.session
    val catalog = viewModel.catalog
    val decks = viewModel.decks
    val editor = decks.editor
    val backups = decks.backups

    val context = LocalContext.current
    val cardCount by catalog.cardCount.collectAsStateWithLifecycle()
    val syncProgress by catalog.syncProgress.collectAsStateWithLifecycle()
    val incomingInvite by session.incomingInvite.collectAsStateWithLifecycle()

    val dbSearchFilter by catalog.search.filter.collectAsStateWithLifecycle()

    val deckEditorName by editor.deckEditorName.collectAsStateWithLifecycle()
    val equippedDeckName by decks.deckNameInput.collectAsStateWithLifecycle()
    val deckEditorFormat by editor.deckEditorFormat.collectAsStateWithLifecycle()
    val deckEditorEntries by editor.deckEditorEntries.collectAsStateWithLifecycle()
    val deckEditorStatus by editor.deckEditorStatus.collectAsStateWithLifecycle()
    val deckImportStatus by decks.deckImportStatus.collectAsStateWithLifecycle()
    val isImportingDeck by viewModel.imports.isImportingDeck.collectAsStateWithLifecycle()
    val savedDecks by decks.savedDecks.collectAsStateWithLifecycle()
    val backupFolderInfo by backups.backupFolderInfo.collectAsStateWithLifecycle()
    val deckBackupStatus by backups.deckBackupStatus.collectAsStateWithLifecycle()
    val isSyncingBackupFolder by backups.isSyncingBackupFolder.collectAsStateWithLifecycle()
    val selectedSubTab by session.oracleInitialTab.collectAsStateWithLifecycle()

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            backups.linkAndSyncBackupFolder(treeUri)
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
            viewModel.imports.importDeckFromUri(uri, fallbackFileName = fileName)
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
                editor.setDeckEditorStatus("Saved \"${deckEditorName.ifBlank { "Custom Deck" }}\" as .${format.fileExtension}")
            } else {
                editor.setDeckEditorStatus("Failed to save export file: ${result.exceptionOrNull()?.message ?: "Unknown error"}")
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

    val isSyncing = syncProgress.isSyncing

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
                    onAccept = { session.acceptIncomingInvite(activeInvite) },
                    onDismiss = session::dismissIncomingInvite
                )
            }

            // Show Oracle Sync Banner if syncing, if user tapped the Sync DB pill, or if DB is empty
            AnimatedVisibility(visible = showSyncModal || isSyncing || cardCount == 0) {
                OracleSyncSection(
                    cardCount = cardCount,
                    syncProgress = syncProgress,
                    onSyncClick = catalog::startOracleSync,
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
                onSelect = { session.setOracleTab(it) }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (selectedSubTab.coerceIn(0, 1)) {
                    0 -> {
                        val page by catalog.search.page.collectAsStateWithLifecycle()
                        CockatriceDbBrowserTab(
                            filter = dbSearchFilter,
                            results = page.cards,
                            totalMatchCount = page.total,
                            isSearching = page.searching,
                            onUpdateFilter = catalog.search::updateFilter,
                            onResetFilter = catalog.search::resetFilter,
                            onInspectCard = { card ->
                                val list = page.cards.ifEmpty { listOf(card) }
                                val idx = list.indexOfFirst { it.oracleId == card.oracleId }.coerceAtLeast(0)
                                inspectedModalList = list
                                inspectedModalInitialIndex = idx
                                inspectedModalCard = card
                            },
                            onQuickAddMain = { card ->
                                editor.addCardToDeckEditor(card, zone = DeckZone.MAIN, quantityDelta = 1)
                            },
                            onQuickAddSideboard = { card ->
                                editor.addCardToDeckEditor(card, zone = DeckZone.SIDEBOARD, quantityDelta = 1)
                            },
                            onQuickSetCommander = { card ->
                                editor.addCardToDeckEditor(card, zone = DeckZone.COMMANDER, quantityDelta = 1)
                            }
                        )
                    }
                    else -> {
                        DeckBuilderEditorTab(
                            deckName = deckEditorName,
                            onDeckNameChange = editor::onDeckEditorNameChange,
                            deckFormat = deckEditorFormat,
                            onDeckFormatChange = editor::onDeckEditorFormatChange,
                            entries = deckEditorEntries,
                            statusMessage = deckEditorStatus,
                            onClearStatus = editor::clearDeckEditorStatus,
                            deckImportStatus = deckImportStatus,
                            onClearDeckImportStatus = decks::clearDeckImportStatus,
                            isImportingDeck = isImportingDeck,
                            onImportFromFile = { deckFileLauncher.launch(arrayOf("*/*")) },
                            onImportFromClipboard = viewModel.imports::importDeckFromClipboardText,
                            onImportFromUrl = viewModel.imports::importDeckFromUrl,
                            onOpenPreconImporter = { showPreconImporterDialog = true },
                            savedDecks = savedDecks,
                            onUpdateQuantity = editor::updateDeckEditorEntryQuantity,
                            onMoveZone = editor::moveDeckEditorEntryToZone,
                            onInspectCard = { card, contextCards ->
                                val list = contextCards.ifEmpty { listOf(card) }
                                val idx = list.indexOfFirst { it.oracleId == card.oracleId }.coerceAtLeast(0)
                                inspectedModalList = list
                                inspectedModalInitialIndex = idx
                                inspectedModalCard = card
                            },
                            onPickVersion = { cardName, oracleId ->
                                versionPickerTarget = cardName to oracleId
                            },
                            onSaveDeck = decks::saveEditorDeck,
                    onEquipDeck = decks::equipEditorDeck,
                    equippedDeckName = equippedDeckName,
                    onNewBlankDeck = { editor.startNewBlankDeckInEditor() },
                            onLoadSavedDeck = editor::loadSavedDeckIntoEditor,
                            backupFolderInfo = backupFolderInfo,
                            deckBackupStatus = deckBackupStatus,
                            isSyncingBackupFolder = isSyncingBackupFolder,
                            onPickBackupFolder = { backupFolderLauncher.launch(backupFolderInfo.treeUri) },
                            onRestoreFromLinkedFolder = backups::restoreDecksFromLinkedFolder,
                            onClearDeckBackupStatus = backups::clearDeckBackupStatus,
                            onRenameSavedDeck = decks::renameSavedDeck,
                            onUpdateSavedDeckCoverCard = decks::updateSavedDeckCoverCard,
                            onLoadCoverCardOptionsForDeck = decks::loadCoverCardOptionsForDeck,
                            onSearchCoverCardOptionsInDb = decks::searchCoverCardOptionsInDb,
                            onDeleteSavedDeck = { decks.deleteSavedDeck(it.deckId) },
                            onExportDeck = editor::exportEditorDeck,
                            onSaveExportToFile = { format, content ->
                                val baseName = deckEditorName.trim()
                                    .ifEmpty { "Custom_Deck" }
                                    .replace(Regex("[^A-Za-z0-9._-]+"), "_")
                                    .trim('_')
                                    .ifEmpty { "Custom_Deck" }
                                pendingExportFileContent = format to content
                                deckExportFileLauncher.launch("$baseName.${format.fileExtension}")
                            },
                            onNotifyExportStatus = editor::setDeckEditorStatus,
                            onOpenDbBrowser = { session.setOracleTab(0) }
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
                inspectedModalCard = currentCard
            },
            onAddMain = { targetCard ->
                editor.addCardToDeckEditor(targetCard, DeckZone.MAIN, 1)
            },
            onAddSideboard = { targetCard ->
                editor.addCardToDeckEditor(targetCard, DeckZone.SIDEBOARD, 1)
            },
            onSetCommander = { targetCard ->
                editor.addCardToDeckEditor(targetCard, DeckZone.COMMANDER, 1)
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
            onFetchPrintings = { catalog.fetchCardPrintings(targetName, targetOracleId) },
            onSelectPrinting = { printing ->
                editor.applyPrintingVersionToDeckEditorCard(targetName, printing)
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
