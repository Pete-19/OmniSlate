package com.omnislate.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.omnislate.app.domain.deck.DeckParseResult
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.CardNameAndManaHeader
import com.omnislate.app.ui.ManaCostPipsRow
import com.omnislate.app.ui.arenaLazyVerticalScrollbar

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
