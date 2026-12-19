package com.omnislate.app.ui.deck

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.data.persistence.BackupFolderInfo
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckExportFormat
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.domain.deck.PlayFormat
import com.omnislate.app.domain.deck.PlayFormatValidator
import com.omnislate.app.domain.deck.ValidationSeverity
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaSectionCard
import com.omnislate.app.ui.ArenaSegmentedSelector
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.CoverCardOption
import com.omnislate.app.ui.arenaLazyVerticalScrollbar
import com.omnislate.app.ui.home.ChangeDeckCoverCardDialog
import com.omnislate.app.ui.home.RenameSavedDeckDialog
import com.omnislate.app.ui.home.SavedDecksPopupModal
import com.omnislate.app.ui.verticalScrollWithIndicator

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun DeckBuilderEditorTab(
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
