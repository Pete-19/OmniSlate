package com.omnislate.app.ui.home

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.omnislate.app.data.persistence.SavedDeck
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.ManaSymbolPip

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

                    val cmdName = deck.commanderName
                    if (!cmdName.isNullOrBlank()) {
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
                                    text = cmdName,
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
