package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnislate.app.ui.CardArtwork
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.CardNameAndManaHeader
import com.omnislate.app.ui.ManaCostPipsRow
import com.omnislate.app.ui.OracleTextWithInlineMana
import com.omnislate.app.ui.arenaLazyVerticalScrollbar
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import com.omnislate.app.ui.theme.ArenaSurfaceHighDark
import com.omnislate.app.ui.theme.ArenaSurfaceLowDark
import com.omnislate.app.ui.verticalScrollWithIndicator

internal enum class HandSpreadViewMode(val label: String) {
    GRID("Grid"),
    COMPACT("Compact"),
    DETAILED("Detailed"),
    LARGE("Large")
}

private fun isPermanentTypeLine(typeLine: String): Boolean {
    val lower = typeLine.lowercase()
    return lower.contains("land") ||
        lower.contains("creature") ||
        lower.contains("artifact") ||
        lower.contains("enchantment") ||
        lower.contains("planeswalker") ||
        lower.contains("battle")
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun HandSpreadModal(
    handCards: List<CardInstance>,
    viewMode: HandSpreadViewMode = HandSpreadViewMode.GRID,
    onViewModeChange: (HandSpreadViewMode) -> Unit = {},
    sortMode: HandSortMode = HandSortMode.DRAWN,
    onSortModeChange: (HandSortMode) -> Unit = {},
    onPlayCard: (card: CardInstance, targetZone: GameZone, enterTapped: Boolean, isFaceDown: Boolean, toBottom: Boolean) -> Unit,
    onRevealCard: (CardInstance) -> Unit,
    onInspectCard: (CardInstance) -> Unit,
    onDismiss: () -> Unit
) {
    val gridScrollState = rememberScrollState()
    val listState = rememberLazyListState()
    var showSortDropdown by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(18.dp),
            color = ArenaSurfaceDark,
            border = BorderStroke(1.5.dp, ArenaGold.copy(alpha = 0.7f)),
            shadowElevation = 18.dp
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
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = ArenaIcons.SpreadGrid,
                            contentDescription = null,
                            tint = ArenaGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Hand",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ArenaGold.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "${handCards.size}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ArenaGold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Compact Sort-By dropdown
                        Box {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sortMode != HandSortMode.DRAWN) {
                                    ArenaCyan.copy(alpha = 0.16f)
                                } else {
                                    ArenaSurfaceLowDark
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (sortMode != HandSortMode.DRAWN) {
                                        ArenaCyan.copy(alpha = 0.65f)
                                    } else {
                                        ArenaOutlineVariantDark
                                    }
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showSortDropdown = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Sort: ${sortMode.label}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (sortMode != HandSortMode.DRAWN) ArenaCyan else Color.White,
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = ArenaIcons.ChevronDown,
                                        contentDescription = "Sort hand",
                                        tint = if (sortMode != HandSortMode.DRAWN) ArenaCyan else ArenaOnSurfaceVariantDark,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showSortDropdown,
                                onDismissRequest = { showSortDropdown = false }
                            ) {
                                HandSortMode.entries.forEach { mode ->
                                    val isSelected = sortMode == mode
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (isSelected) "✓ ${mode.label}" else mode.label,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) ArenaCyan else Color.Unspecified
                                            )
                                        },
                                        onClick = {
                                            showSortDropdown = false
                                            onSortModeChange(mode)
                                        }
                                    )
                                }
                            }
                        }

                        // Selectable view modes: Grid, Compact, Detailed, Large
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ArenaSurfaceLowDark,
                            border = BorderStroke(1.dp, ArenaOutlineVariantDark)
                        ) {
                            Row(
                                modifier = Modifier.padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HandSpreadViewMode.entries.forEach { mode ->
                                    val selected = viewMode == mode
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (selected) ArenaGold.copy(alpha = 0.22f) else Color.Transparent,
                                        border = if (selected) BorderStroke(1.dp, ArenaGold.copy(alpha = 0.75f)) else null,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .clickable { onViewModeChange(mode) }
                                    ) {
                                        Text(
                                            text = mode.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                            color = if (selected) ArenaGold else ArenaOnSurfaceVariantDark,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("Close", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider(color = ArenaOutlineVariantDark)

                if (handCards.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Your hand is empty.", color = ArenaOnSurfaceVariantDark)
                    }
                } else {
                    when (viewMode) {
                        HandSpreadViewMode.GRID -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .verticalScrollWithIndicator(gridScrollState)
                                    .padding(end = 6.dp)
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    handCards.forEach { card ->
                                        val isPermanent = isPermanentTypeLine(card.typeLine)
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = ArenaSurfaceContainerDark,
                                            border = BorderStroke(1.dp, ArenaOutlineDark),
                                            modifier = Modifier.width(162.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                HandSpreadCardArtThumbnail(
                                                    card = card,
                                                    modifier = Modifier
                                                        .width(122.dp)
                                                        .aspectRatio(0.714f),
                                                    onClick = {
                                                        onInspectCard(card)
                                                    }
                                                )

                                                Text(
                                                    text = card.name,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )

                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (isPermanent) {
                                                        InspectorChipButton("Play", ArenaEmerald, filled = true) {
                                                            onPlayCard(card, GameZone.BATTLEFIELD, false, false, false)
                                                        }
                                                        InspectorChipButton("Tapped", ArenaGold) {
                                                            onPlayCard(card, GameZone.BATTLEFIELD, true, false, false)
                                                        }
                                                    }
                                                    InspectorChipButton(
                                                        label = if (isPermanent) "Stack" else "Cast",
                                                        accent = ArenaCyan,
                                                        filled = !isPermanent
                                                    ) {
                                                        onPlayCard(card, GameZone.STACK, false, false, false)
                                                    }
                                                    InspectorChipButton("Reveal", ArenaGold) {
                                                        onRevealCard(card)
                                                    }
                                                    InspectorChipButton("Discard", ArenaCrimson) {
                                                        onPlayCard(card, GameZone.GRAVEYARD, false, false, false)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HandSpreadViewMode.COMPACT -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .arenaLazyVerticalScrollbar(listState),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(end = 6.dp, bottom = 6.dp)
                            ) {
                                items(handCards, key = { it.instanceId }) { card ->
                                    val isPermanent = isPermanentTypeLine(card.typeLine)
                                    val ptText = if (!card.power.isNullOrBlank() && !card.toughness.isNullOrBlank()) {
                                        "${card.power}/${card.toughness}"
                                    } else {
                                        null
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = ArenaSurfaceContainerDark,
                                        border = BorderStroke(1.dp, ArenaOutlineDark),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            HandSpreadCardArtThumbnail(
                                                card = card,
                                                modifier = Modifier
                                                    .width(34.dp)
                                                    .aspectRatio(0.714f),
                                                showFallbackDetails = false,
                                                onClick = {
                                                    onInspectCard(card)
                                                }
                                            )

                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable {
                                                        onInspectCard(card)
                                                    },
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                CardNameAndManaHeader(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalGap = 8.dp,
                                                    alignManaEnd = false,
                                                    name = {
                                                        Text(
                                                            text = card.name,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = Color.White,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    mana = {
                                                        if (!card.manaCost.isNullOrBlank() || ptText != null) {
                                                            FlowRow(
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                                                itemVerticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                ManaCostPipsRow(manaCost = card.manaCost, pipSize = 14.dp)
                                                                if (ptText != null) {
                                                                    Surface(
                                                                        shape = RoundedCornerShape(5.dp),
                                                                        color = ArenaSurfaceHighDark,
                                                                        border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.45f))
                                                                    ) {
                                                                        Text(
                                                                            text = ptText,
                                                                            fontSize = 10.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = ArenaGold,
                                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                )
                                                Text(
                                                    text = card.typeLine,
                                                    fontSize = 10.5.sp,
                                                    color = ArenaOnSurfaceVariantDark,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (isPermanent) {
                                                    InspectorChipButton("Play", ArenaEmerald, filled = true) {
                                                        onPlayCard(card, GameZone.BATTLEFIELD, false, false, false)
                                                    }
                                                    InspectorChipButton("Tapped", ArenaGold) {
                                                        onPlayCard(card, GameZone.BATTLEFIELD, true, false, false)
                                                    }
                                                }
                                                InspectorChipButton(
                                                    label = if (isPermanent) "Stack" else "Cast",
                                                    accent = ArenaCyan,
                                                    filled = !isPermanent
                                                ) {
                                                    onPlayCard(card, GameZone.STACK, false, false, false)
                                                }
                                                InspectorChipButton("Reveal", ArenaGold) {
                                                    onRevealCard(card)
                                                }
                                                InspectorChipButton("Discard", ArenaCrimson) {
                                                    onPlayCard(card, GameZone.GRAVEYARD, false, false, false)
                                                }
                                                InspectorChipButton("Info", ArenaCyan) {
                                                    onInspectCard(card)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HandSpreadViewMode.DETAILED -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .arenaLazyVerticalScrollbar(listState),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(end = 6.dp, bottom = 6.dp)
                            ) {
                                items(handCards, key = { it.instanceId }) { card ->
                                    val isPermanent = isPermanentTypeLine(card.typeLine)
                                    val ptText = if (!card.power.isNullOrBlank() && !card.toughness.isNullOrBlank()) {
                                        "${card.power}/${card.toughness}"
                                    } else {
                                        null
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ArenaSurfaceContainerDark,
                                        border = BorderStroke(1.dp, ArenaOutlineDark),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            HandSpreadCardArtThumbnail(
                                                card = card,
                                                modifier = Modifier
                                                    .width(72.dp)
                                                    .aspectRatio(0.714f),
                                                onClick = {
                                                    onInspectCard(card)
                                                }
                                            )

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                CardNameAndManaHeader(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalGap = 8.dp,
                                                    name = {
                                                        Text(
                                                            text = card.name,
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = Color.White,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    mana = {
                                                        ManaCostPipsRow(manaCost = card.manaCost, pipSize = 15.dp)
                                                    }
                                                )

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = card.typeLine,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = ArenaGold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (ptText != null) {
                                                        Surface(
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = ArenaSurfaceHighDark,
                                                            border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.5f))
                                                        ) {
                                                            Text(
                                                                text = "P/T $ptText",
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = Color.White,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }

                                                if (!card.oracleText.isNullOrBlank()) {
                                                    OracleTextWithInlineMana(
                                                        oracleText = card.oracleText,
                                                        fontSize = 11.5.sp,
                                                        lineHeight = 16.sp,
                                                        textColor = Color(0xFFE2E8F0),
                                                        maxLines = 3
                                                    )
                                                }

                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                                    modifier = Modifier.padding(top = 2.dp)
                                                ) {
                                                    if (isPermanent) {
                                                        InspectorChipButton("Play", ArenaEmerald, filled = true) {
                                                            onPlayCard(card, GameZone.BATTLEFIELD, false, false, false)
                                                        }
                                                        InspectorChipButton("Play Tapped", ArenaGold) {
                                                            onPlayCard(card, GameZone.BATTLEFIELD, true, false, false)
                                                        }
                                                    }
                                                    InspectorChipButton(
                                                        label = if (isPermanent) "To Stack" else "Cast",
                                                        accent = ArenaCyan,
                                                        filled = !isPermanent
                                                    ) {
                                                        onPlayCard(card, GameZone.STACK, false, false, false)
                                                    }
                                                    InspectorChipButton("Reveal", ArenaGold) {
                                                        onRevealCard(card)
                                                    }
                                                    InspectorChipButton("Discard", ArenaCrimson) {
                                                        onPlayCard(card, GameZone.GRAVEYARD, false, false, false)
                                                    }
                                                    InspectorChipButton("Full Info", ArenaCyan) {
                                                        onInspectCard(card)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HandSpreadViewMode.LARGE -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .arenaLazyVerticalScrollbar(listState),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(end = 6.dp, bottom = 8.dp)
                            ) {
                                items(handCards, key = { it.instanceId }) { card ->
                                    val isPermanent = isPermanentTypeLine(card.typeLine)
                                    val ptText = if (!card.power.isNullOrBlank() && !card.toughness.isNullOrBlank()) {
                                        "${card.power}/${card.toughness}"
                                    } else {
                                        null
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = ArenaSurfaceContainerDark,
                                        border = BorderStroke(1.2.dp, ArenaGold.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            HandSpreadCardArtThumbnail(
                                                card = card,
                                                modifier = Modifier
                                                    .width(142.dp)
                                                    .aspectRatio(0.714f),
                                                onClick = {
                                                    onInspectCard(card)
                                                }
                                            )

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                CardNameAndManaHeader(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalGap = 8.dp,
                                                    name = {
                                                        Text(
                                                            text = card.name,
                                                            fontSize = 16.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = Color.White
                                                        )
                                                    },
                                                    mana = {
                                                        ManaCostPipsRow(manaCost = card.manaCost, pipSize = 17.dp)
                                                    }
                                                )

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = card.typeLine,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = ArenaGold
                                                    )
                                                    if (ptText != null) {
                                                        Surface(
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = ArenaSurfaceHighDark,
                                                            border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.65f))
                                                        ) {
                                                            Text(
                                                                text = "P/T $ptText",
                                                                fontSize = 11.5.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = Color.White,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }

                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = ArenaSurfaceLowDark,
                                                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Box(modifier = Modifier.padding(10.dp)) {
                                                        OracleTextWithInlineMana(
                                                            oracleText = card.oracleText,
                                                            fontSize = 13.sp,
                                                            lineHeight = 18.5.sp,
                                                            textColor = Color(0xFFF1F5F9)
                                                        )
                                                    }
                                                }

                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier.padding(top = 2.dp)
                                                ) {
                                                    if (isPermanent) {
                                                        InspectorChipButton("Play to Battlefield", ArenaEmerald, filled = true) {
                                                            onPlayCard(card, GameZone.BATTLEFIELD, false, false, false)
                                                        }
                                                        InspectorChipButton("Play Tapped", ArenaGold) {
                                                            onPlayCard(card, GameZone.BATTLEFIELD, true, false, false)
                                                        }
                                                    }
                                                    InspectorChipButton(
                                                        label = if (isPermanent) "Put on Stack" else "Cast to Stack",
                                                        accent = ArenaCyan,
                                                        filled = !isPermanent
                                                    ) {
                                                        onPlayCard(card, GameZone.STACK, false, false, false)
                                                    }
                                                    InspectorChipButton("Play Face-Down", ArenaOnSurfaceVariantDark) {
                                                        onPlayCard(card, GameZone.BATTLEFIELD, false, true, false)
                                                    }
                                                    InspectorChipButton("Reveal", ArenaGold) {
                                                        onRevealCard(card)
                                                    }
                                                    InspectorChipButton("Library Top", ArenaCyan) {
                                                        onPlayCard(card, GameZone.LIBRARY, false, false, false)
                                                    }
                                                    InspectorChipButton("Library Bottom", ArenaCyan) {
                                                        onPlayCard(card, GameZone.LIBRARY, false, false, true)
                                                    }
                                                    InspectorChipButton("Discard", ArenaCrimson) {
                                                        onPlayCard(card, GameZone.GRAVEYARD, false, false, false)
                                                    }
                                                    InspectorChipButton("Exile", ArenaCrimson) {
                                                        onPlayCard(card, GameZone.EXILE, false, false, false)
                                                    }
                                                    InspectorChipButton("Inspect Card", ArenaCyan) {
                                                        onInspectCard(card)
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
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HandSpreadCardArtThumbnail(
    card: CardInstance,
    modifier: Modifier = Modifier,
    showFallbackDetails: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ArenaSurfaceLowDark)
            .border(1.dp, ArenaOutlineVariantDark, RoundedCornerShape(8.dp))
            .combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val uri = card.activeImageUri ?: card.imageUri
        CardArtwork(uri, card.name) {
            if (showFallbackDetails) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = card.name,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    ManaCostPipsRow(manaCost = card.manaCost, pipSize = 13.dp)
                    Text(
                        text = card.typeLine,
                        fontSize = 9.sp,
                        color = ArenaOnSurfaceVariantDark,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = card.name.take(2).uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ArenaGold
                )
            }
        }
    }
}
