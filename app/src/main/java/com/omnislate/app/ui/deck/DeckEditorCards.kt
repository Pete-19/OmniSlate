package com.omnislate.app.ui.deck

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnislate.app.ui.CardArtwork
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.CardNameAndManaHeader
import com.omnislate.app.ui.ManaCostPipsRow
import com.omnislate.app.ui.OracleTextWithInlineMana

@Composable
internal fun DeckEditorCardRow(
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
internal fun DeckEditorDetailedCardRow(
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
                CardArtwork(displayArtUri, entry.name) {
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
internal fun DeckEditorVisualGridCard(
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
                CardArtwork(imageUrl, entry.name) {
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
internal fun DeckEditorCategoryStackColumn(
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
                        CardArtwork(imageUrl, entry.name) {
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
