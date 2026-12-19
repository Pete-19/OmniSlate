package com.omnislate.app.ui.deck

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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnislate.app.ui.CardArtwork
import com.omnislate.app.data.remote.CardPrintingOption
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.arenaLazyVerticalScrollbar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CardVersionPickerModal(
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
                                            CardArtwork(printing.imageUriNormal, "${cardName} (${printing.shortBadgeLabel})") {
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
