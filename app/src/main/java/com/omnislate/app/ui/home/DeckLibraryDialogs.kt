package com.omnislate.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaSegmentedSelector
import com.omnislate.app.ui.CoverCardOption
import com.omnislate.app.ui.arenaLazyGridVerticalScrollbar
import com.omnislate.app.ui.arenaLazyVerticalScrollbar
import kotlinx.coroutines.delay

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
