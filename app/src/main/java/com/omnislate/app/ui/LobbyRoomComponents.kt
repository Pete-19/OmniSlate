package com.omnislate.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.omnislate.app.data.network.FriendOnlineStatus
import com.omnislate.app.data.network.LobbyRoomState
import com.omnislate.app.data.network.PeerSeatState
import com.omnislate.app.data.network.PeerSeatStatus
import com.omnislate.app.data.network.PublicDeckSummary
import com.omnislate.app.data.network.RoomChatMessage
import com.omnislate.app.data.network.RoomPhase
import com.omnislate.app.data.network.RoomSeatInfo
import com.omnislate.app.data.network.StartingPlayerRule
import com.omnislate.app.data.persistence.FriendRelationStatus
import com.omnislate.app.data.persistence.SavedFriend
import com.omnislate.app.domain.deck.DeckEditorEntry
import com.omnislate.app.domain.deck.DeckZone
import com.omnislate.app.game.model.formatMatchTimer

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PostMatchScoreboardBanner(
    roomState: LobbyRoomState
) {
    val lastWinnerName = roomState.lastWinnerSeatId?.let { wid ->
        roomState.seats.firstOrNull { it.seatPlayerId == wid }?.displayName
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Crown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                    Column {
                        Text(
                            text = if (roomState.phase == RoomPhase.POST_MATCH) {
                                "Post-Match Room — Up Next: Game ${roomState.gamesPlayed + 1}"
                            } else {
                                "Series Scoreboard (${roomState.gamesPlayed} Played)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        if (lastWinnerName != null) {
                            Text(
                                text = "Last Game Winner: $lastWinnerName • Swap decks, sideboard, or Ready Up!",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                roomState.seats.forEach { seat ->
                    val wins = roomState.winCountsBySeat[seat.seatPlayerId] ?: 0
                    ArenaStatusPill(
                        text = "${seat.displayName}: $wins Win${if (wins == 1) "" else "s"}",
                        color = if (wins > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoomRulesConfigCard(
    roomState: LobbyRoomState,
    isHost: Boolean,
    onSelectStartingLife: (Int) -> Unit,
    onSelectStartingHandSize: (Int) -> Unit,
    onSelectStartingPlayer: (StartingPlayerRule, String?) -> Unit,
    onToggleOpenDecklists: () -> Unit,
    onToggleAllowUndo: () -> Unit,
    onToggleAllowUndoDuringOtherTurns: () -> Unit,
    onRollHighDie: () -> Unit
) {
    var rulesExpanded by rememberSaveable { mutableStateOf(false) }
    var showCustomLifeDialog by remember { mutableStateOf(false) }
    var customLifeText by remember(roomState.startingLife) {
        mutableStateOf(roomState.startingLife.toString())
    }

    val undoRuleSummary = when {
        !roomState.allowUndo -> "Undo Off"
        roomState.allowUndoDuringOtherTurns -> "Undo Any Turn"
        else -> "Undo Own Turn"
    }
    val resolvedFirstLabel = when (roomState.startingPlayerRule) {
        StartingPlayerRule.RANDOM -> "Random"
        StartingPlayerRule.HOST -> {
            val hostName = roomState.seats.firstOrNull { it.isHost }?.displayName ?: "Host"
            "$hostName (Host)"
        }
        StartingPlayerRule.SEAT -> {
            roomState.seats.firstOrNull { it.seatPlayerId == roomState.designatedFirstPlayerId }?.displayName
                ?: "Selected Seat"
        }
        StartingPlayerRule.LAST_LOSER -> {
            val loserName = roomState.seats.firstOrNull { it.seatPlayerId == roomState.lastLoserSeatId }?.displayName
            if (loserName != null) "$loserName (Loser)" else "Last Loser"
        }
    }

    ArenaSectionCard(accentColor = MaterialTheme.colorScheme.secondary) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { rulesExpanded = !rulesExpanded }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                ArenaSectionHeader(
                    title = "Room Match Rules",
                    subtitle = if (rulesExpanded) {
                        if (isHost) {
                            "Configure life, starting player, decklists, and undo rules"
                        } else {
                            "Synced live from Host • Tap Roll d20 to roll for Turn 1"
                        }
                    } else {
                        "${roomState.startingLife} Life • Hand ${roomState.startingHandSize} • $resolvedFirstLabel • $undoRuleSummary"
                    },
                    icon = ArenaIcons.Shield,
                    accentColor = MaterialTheme.colorScheme.secondary
                )
            }
            FilledTonalButton(
                onClick = onRollHighDie,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Icon(
                    imageVector = ArenaIcons.Dice,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Roll d20", style = MaterialTheme.typography.labelMedium)
            }
            Icon(
                imageVector = if (rulesExpanded) ArenaIcons.ChevronUp else ArenaIcons.ChevronDown,
                contentDescription = if (rulesExpanded) "Collapse match rules" else "Expand match rules",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(visible = rulesExpanded) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // 1. Starting Life Total
                Text(
                    text = "STARTING LIFE: ${roomState.startingLife}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
                if (isHost) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            40 to "40 (EDH)",
                            20 to "20 (60-Card)",
                            25 to "25 (Brawl)",
                            30 to "30 (2HG)"
                        ).forEach { (lifeVal, label) ->
                            FilterChip(
                                selected = roomState.startingLife == lifeVal,
                                onClick = { onSelectStartingLife(lifeVal) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        val isCustomLife = roomState.startingLife !in setOf(20, 25, 30, 40)
                        FilterChip(
                            selected = isCustomLife,
                            onClick = {
                                customLifeText = roomState.startingLife.toString()
                                showCustomLifeDialog = true
                            },
                            label = {
                                Text(
                                    text = if (isCustomLife) "Custom (${roomState.startingLife})" else "Custom...",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }

                // 2. Who Goes First
                val detailedFirstLabel = when (roomState.startingPlayerRule) {
                    StartingPlayerRule.RANDOM -> "Random Roll on Launch"
                    StartingPlayerRule.HOST -> {
                        val hostName = roomState.seats.firstOrNull { it.isHost }?.displayName ?: "Host"
                        "$hostName (Host)"
                    }
                    StartingPlayerRule.SEAT -> {
                        roomState.seats.firstOrNull { it.seatPlayerId == roomState.designatedFirstPlayerId }?.displayName
                            ?: "Selected Seat"
                    }
                    StartingPlayerRule.LAST_LOSER -> {
                        val loserName = roomState.seats.firstOrNull { it.seatPlayerId == roomState.lastLoserSeatId }?.displayName
                        if (loserName != null) "$loserName (Last Game's Loser)" else "Last Game's Loser"
                    }
                }
                Text(
                    text = "WHO GOES FIRST: $detailedFirstLabel",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (isHost) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = roomState.startingPlayerRule == StartingPlayerRule.RANDOM,
                            onClick = { onSelectStartingPlayer(StartingPlayerRule.RANDOM, null) },
                            label = { Text("Random", style = MaterialTheme.typography.labelSmall) }
                        )
                        if (roomState.lastLoserSeatId != null) {
                            FilterChip(
                                selected = roomState.startingPlayerRule == StartingPlayerRule.LAST_LOSER,
                                onClick = {
                                    onSelectStartingPlayer(StartingPlayerRule.LAST_LOSER, roomState.lastLoserSeatId)
                                },
                                label = { Text("Last Game's Loser", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        roomState.seats.forEach { seat ->
                            val isSelectedSeat = (seat.isHost && roomState.startingPlayerRule == StartingPlayerRule.HOST) ||
                                (roomState.startingPlayerRule == StartingPlayerRule.SEAT &&
                                    roomState.designatedFirstPlayerId == seat.seatPlayerId)
                            FilterChip(
                                selected = isSelectedSeat,
                                onClick = {
                                    if (seat.isHost) {
                                        onSelectStartingPlayer(StartingPlayerRule.HOST, seat.seatPlayerId)
                                    } else {
                                        onSelectStartingPlayer(StartingPlayerRule.SEAT, seat.seatPlayerId)
                                    }
                                },
                                label = {
                                    val rollSuffix = seat.highRollResult?.let { " (d20: $it)" } ?: ""
                                    Text("${seat.displayName}$rollSuffix", style = MaterialTheme.typography.labelSmall)
                                }
                            )
                        }
                    }
                }

                // 3. Hand Size & Decklist Visibility Row
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Hand Size: ${roomState.startingHandSize}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (isHost) {
                            OutlinedButton(
                                onClick = { onSelectStartingHandSize(roomState.startingHandSize - 1) },
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(26.dp)
                            ) {
                                Text("−", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onSelectStartingHandSize(roomState.startingHandSize + 1) },
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(26.dp)
                            ) {
                                Text("+", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (isHost) {
                        FilterChip(
                            selected = roomState.openDecklists,
                            onClick = onToggleOpenDecklists,
                            label = {
                                Text(
                                    text = if (roomState.openDecklists) "✓ Open Decklists" else "Deck Summary Only",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    } else {
                        ArenaStatusPill(
                            text = if (roomState.openDecklists) "Open Decklists" else "Hidden Maindecks",
                            color = if (roomState.openDecklists) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 4. Sandbox Undo Rules
                Text(
                    text = "UNDO RULES",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
                if (isHost) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = roomState.allowUndo,
                            onClick = onToggleAllowUndo,
                            label = {
                                Text(
                                    text = if (roomState.allowUndo) "✓ Undos Enabled" else "Undos Disabled",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                        if (roomState.allowUndo) {
                            FilterChip(
                                selected = roomState.allowUndoDuringOtherTurns,
                                onClick = onToggleAllowUndoDuringOtherTurns,
                                label = {
                                    Text(
                                        text = if (roomState.allowUndoDuringOtherTurns) {
                                            "✓ Allow Undo on Other Players' Turns"
                                        } else {
                                            "Active Player's Turn Only"
                                        },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ArenaStatusPill(
                            text = if (roomState.allowUndo) "Undos Enabled" else "Undos Disabled",
                            color = if (roomState.allowUndo) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (roomState.allowUndo) {
                            ArenaStatusPill(
                                text = if (roomState.allowUndoDuringOtherTurns) {
                                    "Any Player's Turn"
                                } else {
                                    "Own Turn Only"
                                },
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomLifeDialog) {
        AlertDialog(
            onDismissRequest = { showCustomLifeDialog = false },
            title = { Text("Set Custom Starting Life", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = customLifeText,
                    onValueChange = { customLifeText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Starting Life (1–999)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = customLifeText.toIntOrNull()?.coerceIn(1, 999) ?: 40
                        onSelectStartingLife(parsed)
                        showCustomLifeDialog = false
                    }
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomLifeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

internal fun seatAccentColor(seatColorIndex: Int): Color {
    return when (Math.floorMod(seatColorIndex, 4)) {
        0 -> Color(0xFF38BDF8) // Cyan (Seat 1 / Host)
        1 -> Color(0xFFF43F5E) // Crimson (Seat 2)
        2 -> Color(0xFF10B981) // Emerald (Seat 3)
        else -> Color(0xFFC084FC) // Violet (Seat 4)
    }
}

@Composable
internal fun RoomSeatCard(
    seat: RoomSeatInfo,
    seatOrderNumber: Int = 1,
    isLocalSeat: Boolean,
    isDesignatedFirst: Boolean,
    isResumingMatch: Boolean = false,
    canManageSeat: Boolean = false,
    canReinviteSeat: Boolean = false,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
    onRemoveOrKick: () -> Unit = {},
    onReinviteSeat: () -> Unit = {},
    onInspectDeck: (RoomSeatInfo) -> Unit
) {
    val summary = seat.deckSummary
    val seatColor = seatAccentColor(seat.seatColorIndex)
    val borderAccent = when {
        !seat.isConnected -> MaterialTheme.colorScheme.outlineVariant
        seat.isReady -> MaterialTheme.colorScheme.tertiary
        else -> seatColor
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isLocalSeat) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(1.2.dp, borderAccent.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(seatColor.copy(alpha = 0.22f))
                            .border(1.dp, seatColor.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = seatOrderNumber.toString(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = seatColor
                        )
                    }
                    Text(
                        text = buildString {
                            append(seat.displayName)
                            if (isLocalSeat) append(" (You)")
                            if (seat.isHost) append(" • Host")
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isDesignatedFirst) {
                        ArenaStatusPill(
                            text = "1st",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val seatTransport = seat.transportLabel
                    if (!seat.isHost && seat.isConnected && !seatTransport.isNullOrBlank()) {
                        ArenaStatusPill(
                            text = when {
                                seatTransport.contains("WebRTC", ignoreCase = true) -> "WebRTC"
                                seatTransport.contains("Wi-Fi", ignoreCase = true) -> "Wi-Fi"
                                else -> "Relay"
                            },
                            color = when {
                                seatTransport.contains("WebRTC", ignoreCase = true) ||
                                    seatTransport.contains("Wi-Fi", ignoreCase = true) -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.secondary
                            }
                        )
                    }
                    seat.highRollResult?.let { roll ->
                        ArenaStatusPill(
                            text = "d20: $roll",
                            color = MaterialTheme.colorScheme.primary,
                            icon = ArenaIcons.Dice
                        )
                    }
                    ArenaStatusPill(
                        text = when {
                            !seat.isConnected -> "Waiting..."
                            isResumingMatch && seat.isHost -> "Host ✓"
                            isResumingMatch -> when (seat.resumeVerification) {
                                com.omnislate.app.data.network.ResumeSeatVerification.VERIFIED -> "✓ Verified"
                                com.omnislate.app.data.network.ResumeSeatVerification.HOST_NEWER -> "✓ Will Sync"
                                com.omnislate.app.data.network.ResumeSeatVerification.GUEST_NEWER -> "⚠ Newer Save"
                                com.omnislate.app.data.network.ResumeSeatVerification.MATCH_MISMATCH -> "⚠ Wrong Match"
                                com.omnislate.app.data.network.ResumeSeatVerification.IDENTITY_CONFLICT -> "⛔ Conflict"
                                com.omnislate.app.data.network.ResumeSeatVerification.NONE -> "Connected"
                            }
                            seat.isHost && summary != null -> "Host Ready"
                            seat.isReady -> "✓ Ready"
                            else -> "Selecting Deck"
                        },
                        color = when {
                            !seat.isConnected -> MaterialTheme.colorScheme.onSurfaceVariant
                            isResumingMatch && seat.resumeVerification == com.omnislate.app.data.network.ResumeSeatVerification.IDENTITY_CONFLICT -> MaterialTheme.colorScheme.error
                            isResumingMatch && (seat.resumeVerification == com.omnislate.app.data.network.ResumeSeatVerification.GUEST_NEWER ||
                                seat.resumeVerification == com.omnislate.app.data.network.ResumeSeatVerification.MATCH_MISMATCH) -> MaterialTheme.colorScheme.secondary
                            isResumingMatch -> MaterialTheme.colorScheme.tertiary
                            seat.isReady || (seat.isHost && summary != null) -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.secondary
                        }
                    )
                    if (canReinviteSeat && !seat.isHost && !seat.isConnected && !seat.friendCode.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onReinviteSeat)
                        ) {
                            Text(
                                text = "Ping",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (canManageSeat && !seat.isHost) {
                        if (canMoveUp) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onMoveUp)
                            ) {
                                Text(
                                    text = "↑",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (canMoveDown) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onMoveDown)
                            ) {
                                Text(
                                    text = "↓",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onRemoveOrKick)
                        ) {
                            Text(
                                text = "✕",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Public Deck Summary Row
            if (summary == null) {
                Text(
                    text = if (seat.isConnected) {
                        "No deck selected yet — picking deck in room..."
                    } else {
                        "Invite a friend to fill this seat."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { onInspectDeck(seat) }
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .aspectRatio(0.714f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        if (summary.commanderImageUri != null) {
                            AsyncImage(
                                model = summary.commanderImageUri,
                                contentDescription = summary.deckName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = ArenaIcons.Cards,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = summary.deckName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                summary.colorIdentity.forEach { sym ->
                                    ManaSymbolPip(symbol = sym, size = 14.dp)
                                }
                            }
                        }

                        val cmdText = summary.commanderNames.takeIf { it.isNotEmpty() }
                            ?.joinToString(" / ")
                            ?.let { "Cmdr: $it • " }
                            ?: ""
                        Text(
                            text = "${cmdText}${summary.totalMainAndCommander} cards" +
                                (if (summary.sideboardCount > 0) " (SB ${summary.sideboardCount})" else "") +
                                " • Avg CMC ${summary.averageCmc}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { onInspectDeck(seat) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Eye,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Deck Info", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DeckProfileDialog(
    seat: RoomSeatInfo,
    canViewFullCardList: Boolean,
    onDismiss: () -> Unit
) {
    val summary = seat.deckSummary ?: return
    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${seat.displayName} — ${summary.deckName}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ArenaStatusPill(
                        text = summary.formatLabel,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Main: ${summary.mainboardCount}" +
                            (if (summary.commanderCount > 0) " • Cmdr: ${summary.commanderCount}" else "") +
                            (if (summary.sideboardCount > 0) " • SB: ${summary.sideboardCount}" else ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.76f)
                    .verticalScrollWithIndicator(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Color Identity & Avg CMC
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "Colors:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (summary.colorIdentity.isEmpty()) {
                            ManaSymbolPip(symbol = "C", size = 18.dp)
                        } else {
                            summary.colorIdentity.forEach { sym ->
                                ManaSymbolPip(symbol = sym, size = 18.dp)
                            }
                        }
                    }
                    ArenaStatusPill(
                        text = "Avg Mana Value: ${summary.averageCmc}",
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                // Commander Spotlight Card (if present)
                var showCommanderFullDetail by remember { mutableStateOf(false) }
                if (summary.commanderNames.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showCommanderFullDetail = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            if (summary.commanderImageUri != null) {
                                AsyncImage(
                                    model = summary.commanderImageUri,
                                    contentDescription = summary.commanderNames.first(),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(86.dp)
                                        .aspectRatio(0.714f)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "COMMANDER",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = ArenaIcons.Eye,
                                            contentDescription = "Inspect Full Card",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Full View",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Text(
                                    text = summary.commanderNames.joinToString(" // "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                ManaCostPipsRow(manaCost = summary.commanderManaCost, pipSize = 14.dp)
                                val cmdTypeLine = summary.commanderTypeLine
                                if (!cmdTypeLine.isNullOrBlank()) {
                                    Text(
                                        text = cmdTypeLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                val cmdOracleText = summary.commanderOracleText
                                if (!cmdOracleText.isNullOrBlank()) {
                                    OracleTextWithInlineMana(
                                        oracleText = cmdOracleText,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }
                    }

                    if (showCommanderFullDetail) {
                        RoomCardDetailModal(
                            cardName = summary.commanderNames.joinToString(" // "),
                            manaCost = summary.commanderManaCost,
                            typeLine = summary.commanderTypeLine ?: "Legendary Creature — Commander",
                            oracleText = summary.commanderOracleText,
                            imageUri = summary.commanderImageUri,
                            backImageUri = summary.commanderBackImageUri,
                            power = summary.commanderPower,
                            toughness = summary.commanderToughness,
                            cmc = PublicDeckSummary.estimateManaValue(summary.commanderManaCost),
                            onDismiss = { showCommanderFullDetail = false }
                        )
                    }
                }

                // Card Type Composition Breakdown
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "DECK COMPOSITION",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ArenaStatusPill("Creatures: ${summary.creatureCount}", MaterialTheme.colorScheme.tertiary)
                            ArenaStatusPill("Instants/Sorceries: ${summary.spellCount}", MaterialTheme.colorScheme.secondary)
                            ArenaStatusPill("Artifacts/Ench/Other: ${summary.artifactEnchantmentCount}", MaterialTheme.colorScheme.primary)
                            ArenaStatusPill("Lands: ${summary.landCount}", MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // Full List (only if Open Decklists is enabled or viewing your own seat)
                if (canViewFullCardList && summary.cardListLines.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "CARD LIST (${summary.totalMainAndCommander} CARDS)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        summary.cardListLines.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                } else if (!canViewFullCardList) {
                    Text(
                        text = "Maindeck card list is hidden (Host can enable \"Open Decklists\" in Room Rules if desired).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SideboardSwapModal(
    deckName: String,
    entries: List<DeckEditorEntry>,
    hasSwaps: Boolean,
    onSwapCard: (cardName: String, fromZone: DeckZone, toZone: DeckZone) -> Unit,
    onResetSwaps: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedZoneTab by remember { mutableIntStateOf(0) } // 0 = Mainboard, 1 = Sideboard
    var viewModeIndex by remember { mutableIntStateOf(0) } // 0 = Compact, 1 = Detailed
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var inspectedCardName by remember { mutableStateOf<String?>(null) }

    val mainEntries = remember(entries) {
        entries.filter { it.zone == DeckZone.MAIN }.sortedBy { it.name }
    }
    val sbEntries = remember(entries) {
        entries.filter { it.zone == DeckZone.SIDEBOARD }.sortedBy { it.name }
    }
    val cmdEntries = remember(entries) {
        entries.filter { it.zone == DeckZone.COMMANDER }
    }

    val mainTotalQty = remember(mainEntries) { mainEntries.sumOf { it.quantity } }
    val sbTotalQty = remember(sbEntries) { sbEntries.sumOf { it.quantity } }
    val cmdTotalQty = remember(cmdEntries) { cmdEntries.sumOf { it.quantity } }

    val activeZone = if (selectedZoneTab == 0) DeckZone.MAIN else DeckZone.SIDEBOARD
    val targetZone = if (selectedZoneTab == 0) DeckZone.SIDEBOARD else DeckZone.MAIN
    val rawZoneEntries = if (selectedZoneTab == 0) mainEntries else sbEntries

    val filteredEntries = remember(rawZoneEntries, searchQuery, selectedCategory) {
        val trimmed = searchQuery.trim()
        rawZoneEntries.filter { entry ->
            val tl = entry.card?.typeLine.orEmpty()
            val matchesCategory = when (selectedCategory) {
                "All" -> true
                "Creatures" -> tl.contains("Creature", ignoreCase = true)
                "Spells" -> tl.contains("Instant", ignoreCase = true) || tl.contains("Sorcery", ignoreCase = true)
                "Artifacts/Ench" -> tl.contains("Artifact", ignoreCase = true) ||
                    tl.contains("Enchantment", ignoreCase = true) ||
                    tl.contains("Planeswalker", ignoreCase = true)
                "Lands" -> tl.contains("Land", ignoreCase = true)
                else -> true
            }
            val matchesQuery = trimmed.isEmpty() ||
                entry.name.contains(trimmed, ignoreCase = true) ||
                tl.contains(trimmed, ignoreCase = true) ||
                (entry.card?.oracleText?.contains(trimmed, ignoreCase = true) == true)
            matchesCategory && matchesQuery
        }
    }

    val listState = rememberLazyListState()

    LaunchedEffect(searchQuery, selectedCategory, selectedZoneTab) {
        listState.scrollToItem(0)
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
                            text = "In-Room Sideboarding",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = deckName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            val playableCount = mainTotalQty + cmdTotalQty
                            val isStandardCount = playableCount == 60 || playableCount == 100 || playableCount == 40
                            ArenaStatusPill(
                                text = "Deck: $playableCount • SB: $sbTotalQty",
                                color = if (isStandardCount) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                }
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasSwaps) {
                            OutlinedButton(
                                onClick = onResetSwaps,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Undo,
                                    contentDescription = "Reset Swaps",
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset", style = MaterialTheme.typography.labelMedium)
                            }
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

                // 2. Selectable Mainboard / Sideboard Zone Tabs
                ArenaSegmentedSelector(
                    options = listOf(
                        "Mainboard ($mainTotalQty)",
                        "Sideboard ($sbTotalQty)"
                    ),
                    selectedIndex = selectedZoneTab,
                    onSelect = { selectedZoneTab = it }
                )

                // 3. View Mode Toggle (Compact vs Detailed) & Search Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Filter cards...", style = MaterialTheme.typography.bodySmall) },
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
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )

                    ArenaSegmentedSelector(
                        options = listOf("Compact", "Detailed"),
                        selectedIndex = viewModeIndex,
                        onSelect = { viewModeIndex = it },
                        modifier = Modifier.width(156.dp)
                    )
                }

                // 4. Quick Category Filter Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("All", "Creatures", "Spells", "Artifacts/Ench", "Lands").forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // 5. Full-Width Card List (Compact or Detailed)
                if (filteredEntries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (rawZoneEntries.isEmpty()) {
                                if (selectedZoneTab == 0) {
                                    "Mainboard is empty."
                                } else {
                                    "Sideboard is empty — switch to the Mainboard tab and tap \"→ SB\" on any card to move it here."
                                }
                            } else {
                                "No cards in ${if (selectedZoneTab == 0) "Mainboard" else "Sideboard"} match your filter."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .arenaLazyVerticalScrollbar(listState),
                        verticalArrangement = Arrangement.spacedBy(if (viewModeIndex == 0) 6.dp else 8.dp)
                    ) {
                        items(
                            items = filteredEntries,
                            key = { "${activeZone.name}_${it.name}" }
                        ) { entry ->
                            if (viewModeIndex == 0) {
                                SideboardCompactCardRow(
                                    entry = entry,
                                    activeZone = activeZone,
                                    onInspect = { inspectedCardName = entry.name },
                                    onSwapOne = {
                                        onSwapCard(entry.name, activeZone, targetZone)
                                    }
                                )
                            } else {
                                SideboardDetailedCardRow(
                                    entry = entry,
                                    activeZone = activeZone,
                                    onInspect = { inspectedCardName = entry.name },
                                    onSwapOne = {
                                        onSwapCard(entry.name, activeZone, targetZone)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val currentInspectedName = inspectedCardName
    if (currentInspectedName != null) {
        val inspectList = remember(filteredEntries.map { it.name }) {
            if (filteredEntries.any { it.name.equals(currentInspectedName, ignoreCase = true) }) {
                filteredEntries.map { it.name }
            } else {
                entries.map { it.name }.distinct()
            }
        }
        val initialIdx = inspectList.indexOfFirst { it.equals(currentInspectedName, ignoreCase = true) }.coerceAtLeast(0)
        val items = inspectList.mapNotNull { candidateName ->
            val mainEntry = mainEntries.firstOrNull { it.name.equals(candidateName, ignoreCase = true) }
            val sbEntry = sbEntries.firstOrNull { it.name.equals(candidateName, ignoreCase = true) }
            val refEntry = mainEntry ?: sbEntry ?: entries.firstOrNull { it.name.equals(candidateName, ignoreCase = true) }
            refEntry?.let {
                val card = it.card
                RoomCardDetailItem(
                    cardName = card?.name ?: it.name,
                    manaCost = card?.manaCost,
                    typeLine = card?.typeLine ?: it.typeCategory,
                    oracleText = card?.oracleText,
                    imageUri = card?.imageUriNormal,
                    backImageUri = card?.backImageUri,
                    power = card?.power,
                    toughness = card?.toughness,
                    cmc = card?.cmc?.toInt() ?: PublicDeckSummary.estimateManaValue(card?.manaCost),
                    mainboardQty = mainEntry?.quantity ?: 0,
                    sideboardQty = sbEntry?.quantity ?: 0,
                    onMoveOneToSideboard = if ((mainEntry?.quantity ?: 0) > 0) {
                        { onSwapCard(it.name, DeckZone.MAIN, DeckZone.SIDEBOARD) }
                    } else {
                        null
                    },
                    onMoveOneToMainboard = if ((sbEntry?.quantity ?: 0) > 0) {
                        { onSwapCard(it.name, DeckZone.SIDEBOARD, DeckZone.MAIN) }
                    } else {
                        null
                    }
                )
            }
        }
        if (items.isNotEmpty()) {
            RoomCardDetailPagerModal(
                items = items,
                initialIndex = initialIdx.coerceIn(0, items.size - 1),
                onPageChanged = { item -> inspectedCardName = item.cardName },
                onDismiss = { inspectedCardName = null }
            )
        } else {
            inspectedCardName = null
        }
    }
}

@Composable
private fun SideboardCompactCardRow(
    entry: DeckEditorEntry,
    activeZone: DeckZone,
    onInspect: () -> Unit,
    onSwapOne: () -> Unit
) {
    val card = entry.card
    val isMain = activeZone == DeckZone.MAIN
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onInspect() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                ) {
                    Text(
                        text = "${entry.quantity}x",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CardNameAndManaHeader(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalGap = 6.dp,
                        name = {
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        mana = {
                            if (!card?.manaCost.isNullOrBlank()) {
                                ManaCostPipsRow(
                                    manaCost = card?.manaCost,
                                    pipSize = 15.dp,
                                    spacing = 2.dp
                                )
                            }
                        }
                    )
                    if (!card?.typeLine.isNullOrBlank()) {
                        Text(
                            text = card.typeLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {

                IconButton(
                    onClick = onInspect,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Eye,
                        contentDescription = "Inspect Card Details",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                FilledTonalButton(
                    onClick = onSwapOne,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isMain) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        },
                        contentColor = if (isMain) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        }
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text(
                        text = if (isMain) "→ SB" else "← Main",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SideboardDetailedCardRow(
    entry: DeckEditorEntry,
    activeZone: DeckZone,
    onInspect: () -> Unit,
    onSwapOne: () -> Unit
) {
    val card = entry.card
    val isMain = activeZone == DeckZone.MAIN
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onInspect() }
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
                if (card?.imageUriNormal != null) {
                    AsyncImage(
                        model = card.imageUriNormal,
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
                    ArenaStatusPill(
                        text = "${entry.quantity}x",
                        color = MaterialTheme.colorScheme.primary
                    )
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
                        text = card?.typeLine ?: entry.typeCategory,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary,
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onInspect,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Eye,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Full Info", style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onSwapOne,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isMain) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            }
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(
                            text = if (isMain) "Move 1 → Sideboard" else "Move 1 ← Mainboard",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

internal data class RoomCardDetailItem(
    val cardName: String,
    val manaCost: String?,
    val typeLine: String,
    val oracleText: String?,
    val imageUri: String?,
    val backImageUri: String? = null,
    val power: String? = null,
    val toughness: String? = null,
    val cmc: Int = 0,
    val mainboardQty: Int? = null,
    val sideboardQty: Int? = null,
    val onMoveOneToSideboard: (() -> Unit)? = null,
    val onMoveOneToMainboard: (() -> Unit)? = null
)

/**
 * Full-page card inspection & details modal used inside the Game Room (Sideboarding & Deck Info).
 */
@Composable
internal fun RoomCardDetailModal(
    cardName: String,
    manaCost: String?,
    typeLine: String,
    oracleText: String?,
    imageUri: String?,
    backImageUri: String? = null,
    power: String? = null,
    toughness: String? = null,
    cmc: Int = 0,
    mainboardQty: Int? = null,
    sideboardQty: Int? = null,
    onMoveOneToSideboard: (() -> Unit)? = null,
    onMoveOneToMainboard: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    RoomCardDetailPagerModal(
        items = listOf(
            RoomCardDetailItem(
                cardName = cardName,
                manaCost = manaCost,
                typeLine = typeLine,
                oracleText = oracleText,
                imageUri = imageUri,
                backImageUri = backImageUri,
                power = power,
                toughness = toughness,
                cmc = cmc,
                mainboardQty = mainboardQty,
                sideboardQty = sideboardQty,
                onMoveOneToSideboard = onMoveOneToSideboard,
                onMoveOneToMainboard = onMoveOneToMainboard
            )
        ),
        initialIndex = 0,
        onPageChanged = {},
        onDismiss = onDismiss
    )
}

@Composable
internal fun RoomCardDetailPagerModal(
    items: List<RoomCardDetailItem>,
    initialIndex: Int,
    onPageChanged: (RoomCardDetailItem) -> Unit,
    onDismiss: () -> Unit
) {
    if (items.isEmpty()) return
    val safeInitial = initialIndex.coerceIn(0, items.size - 1)
    val pagerState = rememberPagerState(initialPage = safeInitial) { items.size }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage, items.size) {
        val current = items.getOrNull(pagerState.currentPage)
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
                    if (items.size > 1) {
                        ArenaCardPagerNavigationBar(
                            currentIndex = pagerState.currentPage,
                            totalCount = items.size,
                            compact = true,
                            onSelectPage = { page ->
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(page.coerceIn(0, items.size - 1))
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
                    val item = items.getOrElse(pageIndex) { items.first() }
                    var showBackFace by remember(item.cardName) { mutableStateOf(false) }
                    val activeImageUri = if (showBackFace && item.backImageUri != null) {
                        item.backImageUri
                    } else {
                        item.imageUri
                    }
                    var isLoadingImage by remember(activeImageUri) { mutableStateOf(false) }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScrollWithIndicator(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ArenaSectionCard {
                            // 1. Large Card Image Centered on Top
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.94f)
                                        .widthIn(max = 420.dp)
                                        .aspectRatio(0.714f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (activeImageUri != null) {
                                        AsyncImage(
                                            model = activeImageUri,
                                            contentDescription = item.cardName,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize(),
                                            onLoading = { isLoadingImage = true },
                                            onSuccess = { isLoadingImage = false },
                                            onError = { isLoadingImage = false }
                                        )
                                        if (isLoadingImage) {
                                            CircularProgressIndicator(modifier = Modifier.size(34.dp))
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

                                if (item.backImageUri != null) {
                                    FilledTonalButton(
                                        onClick = { showBackFace = !showBackFace },
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = ArenaIcons.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (showBackFace) "Show Front Face" else "Flip Double-Faced Card",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            // 2. Card Name, Mana Cost, Type Line, Oracle Text & P/T
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CardNameAndManaHeader(
                                    modifier = Modifier.fillMaxWidth(),
                                    name = {
                                        Text(
                                            text = item.cardName,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    },
                                    mana = {
                                        if (!item.manaCost.isNullOrBlank()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                itemVerticalAlignment = Alignment.CenterVertically
                                            ) {
                                                ManaCostPipsRow(
                                                    manaCost = item.manaCost,
                                                    pipSize = 20.dp,
                                                    spacing = 3.dp
                                                )
                                                ArenaStatusPill(
                                                    text = "MV ${item.cmc}",
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                )

                                Text(
                                    text = item.typeLine,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold
                                )

                                if (!item.oracleText.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OracleTextWithInlineMana(
                                            oracleText = item.oracleText,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (item.power != null && item.toughness != null) {
                                        ArenaStatusPill(
                                            text = "P/T ${item.power} / ${item.toughness}",
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (item.mainboardQty != null && item.sideboardQty != null) {
                                        ArenaStatusPill(
                                            text = "In Mainboard: ${item.mainboardQty}x",
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        ArenaStatusPill(
                                            text = "In Sideboard: ${item.sideboardQty}x",
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }

                            // 3. Direct Sideboard Swap Buttons inside the Full-Page Modal
                            if (item.onMoveOneToSideboard != null || item.onMoveOneToMainboard != null) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { item.onMoveOneToSideboard?.invoke() },
                                        enabled = item.onMoveOneToSideboard != null,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.secondary
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "Move 1 → Sideboard (${item.mainboardQty ?: 0})",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                    Button(
                                        onClick = { item.onMoveOneToMainboard?.invoke() },
                                        enabled = item.onMoveOneToMainboard != null,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.tertiary
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "Move 1 ← Mainboard (${item.sideboardQty ?: 0})",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoomRollAndChatCard(
    chatLog: List<RoomChatMessage>,
    onSendChat: (String) -> Unit,
    onRollHighDie: () -> Unit
) {
    var messageDraft by remember { mutableStateOf("") }
    val feedState = rememberLazyListState()

    ArenaSectionCard {
        ArenaSectionHeader(
            title = "Room Feed & Quick Status",
            subtitle = "Coordinate deck swaps, sideboarding, and starting rolls",
            icon = ArenaIcons.Clipboard,
            accentColor = MaterialTheme.colorScheme.tertiary,
            trailing = {
                OutlinedButton(
                    onClick = onRollHighDie,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(30.dp)
                ) {
                    Icon(
                        imageVector = ArenaIcons.Dice,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("d20", style = MaterialTheme.typography.labelSmall)
                }
            }
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "Ready!",
                "Swapping decks",
                "One sec, sideboarding",
                "Good game!",
                "Rematch?"
            ).forEach { preset ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onSendChat(preset) }
                ) {
                    Text(
                        text = preset,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (chatLog.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp, max = 160.dp)
            ) {
                val reversed = remember(chatLog) { chatLog.asReversed() }
                LazyColumn(
                    state = feedState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .arenaLazyVerticalScrollbar(feedState)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(reversed, key = { it.id }) { msg ->
                        val timestampPrefix = msg.matchElapsedSeconds?.let {
                            "[${formatMatchTimer(it)}] "
                        }.orEmpty()
                        Text(
                            text = "$timestampPrefix${msg.senderName}: ${msg.text}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (msg.isSystemEvent) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            fontWeight = if (msg.isSystemEvent) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = messageDraft,
                onValueChange = { messageDraft = it.take(180) },
                placeholder = { Text("Send message to room...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (messageDraft.isNotBlank()) {
                        onSendChat(messageDraft)
                        messageDraft = ""
                    }
                },
                enabled = messageDraft.isNotBlank()
            ) {
                Text("Send")
            }
        }
    }
}

@Composable
internal fun RoomInviteFriendsDialog(
    localFriendCode: String,
    savedFriends: List<SavedFriend>,
    onlineFriends: Map<String, FriendOnlineStatus>,
    hostSeats: List<PeerSeatState>,
    onScanFriends: () -> Unit,
    onAddFriendByCode: (String) -> Unit,
    onConfirmFriendRequest: (String) -> Unit = {},
    onDenyOrCancelFriendRequest: (String) -> Unit = {},
    onInviteAndConnectFriend: (SavedFriend) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onCopyCode: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newFriendCodeInput by remember { mutableStateOf("") }
    var copiedMyCode by remember { mutableStateOf(false) }
    var friendPendingRemoval by remember { mutableStateOf<SavedFriend?>(null) }
    val scrollState = rememberScrollState()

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
                .fillMaxHeight(0.88f)
                .padding(vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val connectedGuests = hostSeats.count { it.status == PeerSeatStatus.CONNECTED }
                        Text(
                            text = "Invite Friends to Room (${1 + connectedGuests}/4 Seats)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Invite up to 3 friends for 1v1, 3-player, or 4-player pods",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(
                            onClick = onScanFriends,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Refresh,
                                contentDescription = "Scan Online Friends",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Scan", style = MaterialTheme.typography.labelMedium)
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

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScrollWithIndicator(scrollState),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Your Friend Code Banner
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "YOUR FRIEND CODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = localFriendCode.ifEmpty { "......" },
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    if (localFriendCode.isNotEmpty()) {
                                        onCopyCode(localFriendCode)
                                        copiedMyCode = true
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (copiedMyCode) ArenaIcons.Check else ArenaIcons.Copy,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (copiedMyCode) "Copied!" else "Copy Code",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    // 2. Quick Request Friend by Code inside the Room
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "SEND FRIEND REQUEST BY CODE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newFriendCodeInput,
                                    onValueChange = { newFriendCodeInput = it.uppercase().take(8) },
                                    label = { Text("Friend's 6-Char Code") },
                                    placeholder = { Text("K7M9P2") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        onAddFriendByCode(newFriendCodeInput)
                                        newFriendCodeInput = ""
                                    },
                                    enabled = newFriendCodeInput.trim().length >= 4,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Send Request", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // 3. Friends & Requests List with Confirm/Deny and 1-Tap Invite
                    ArenaSectionCard {
                        ArenaSectionHeader(
                            title = "Friends & Requests (${savedFriends.size})",
                            subtitle = "Confirm incoming requests • Invite confirmed friends to a seat",
                            icon = ArenaIcons.People,
                            accentColor = MaterialTheme.colorScheme.secondary
                        )

                        if (savedFriends.isEmpty()) {
                            Text(
                                text = "No friends or requests yet. Enter a friend's 6-character code above to send a friend request.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                savedFriends.forEach { friend ->
                                    val onlineStatus = onlineFriends[friend.friendCode.uppercase()]
                                    val connectedSeat = hostSeats.firstOrNull {
                                        it.friendCode.equals(friend.friendCode, ignoreCase = true)
                                    }
                                    RoomFriendInviteRow(
                                        friend = friend,
                                        onlineStatus = onlineStatus,
                                        seatState = connectedSeat,
                                        onConfirmRequest = { onConfirmFriendRequest(friend.friendCode) },
                                        onDenyOrCancelRequest = { onDenyOrCancelFriendRequest(friend.friendCode) },
                                        onResendRequest = { onAddFriendByCode(friend.friendCode) },
                                        onInviteAndConnect = { onInviteAndConnectFriend(friend) },
                                        onRemove = { friendPendingRemoval = friend }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingRemoveFriend = friendPendingRemoval
    if (pendingRemoveFriend != null) {
        val resolvedName = com.omnislate.app.data.persistence.FriendsRepository.pickBetterDisplayName(
            existing = pendingRemoveFriend.displayName,
            incoming = onlineFriends[pendingRemoveFriend.friendCode.uppercase()]?.displayName,
            fallback = pendingRemoveFriend.displayName
        )
        AlertDialog(
            onDismissRequest = { friendPendingRemoval = null },
            title = {
                Text(
                    text = "Remove \"$resolvedName\" from Friends?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Remove $resolvedName (${pendingRemoveFriend.friendCode}) from your friends list? You'll need to re-add their friend code to invite or reconnect with them later.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveFriend(pendingRemoveFriend.friendCode)
                        friendPendingRemoval = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Remove Friend", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { friendPendingRemoval = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
internal fun RoomFriendInviteRow(
    friend: SavedFriend,
    onlineStatus: FriendOnlineStatus?,
    seatState: PeerSeatState?,
    onConfirmRequest: () -> Unit = {},
    onDenyOrCancelRequest: () -> Unit = {},
    onResendRequest: () -> Unit = {},
    onInviteAndConnect: () -> Unit,
    onRemove: () -> Unit
) {
    val isConnectedInSeat = seatState?.status == PeerSeatStatus.CONNECTED
    val isConnectingInSeat = seatState?.status == PeerSeatStatus.GATHERING_ICE ||
        seatState?.status == PeerSeatStatus.OFFER_READY ||
        seatState?.status == PeerSeatStatus.CONNECTING

    val statusText = when (friend.status) {
        FriendRelationStatus.INCOMING_REQUEST -> "Incoming Friend Request • Confirm to invite"
        FriendRelationStatus.SENT -> "Request Sent • Waiting for confirmation"
        FriendRelationStatus.CONFIRMED -> when {
            isConnectedInSeat -> "Connected in ${seatState?.seatPlayerId}"
            isConnectingInSeat -> "Inviting & negotiating P2P..."
            onlineStatus?.isSameWifiLan == true -> "Online • Same Wi-Fi (Instant)"
            onlineStatus?.isOnline == true -> "Online • Ready"
            else -> "Code: ${friend.friendCode}"
        }
    }

    val statusColor = when (friend.status) {
        FriendRelationStatus.INCOMING_REQUEST -> MaterialTheme.colorScheme.primary
        FriendRelationStatus.SENT -> MaterialTheme.colorScheme.secondary
        FriendRelationStatus.CONFIRMED -> when {
            isConnectedInSeat || onlineStatus?.isOnline == true -> MaterialTheme.colorScheme.tertiary
            isConnectingInSeat -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    val resolvedFriendName = com.omnislate.app.data.persistence.FriendsRepository.pickBetterDisplayName(
        existing = friend.displayName,
        incoming = onlineStatus?.displayName,
        fallback = friend.displayName
    )
    val avatarInitial = resolvedFriendName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (friend.status == FriendRelationStatus.INCOMING_REQUEST) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                friend.status == FriendRelationStatus.INCOMING_REQUEST ->
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                friend.status == FriendRelationStatus.SENT ->
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                isConnectedInSeat || onlineStatus?.isOnline == true ->
                    statusColor.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = avatarInitial,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = resolvedFriendName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = friend.friendCode,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            when (friend.status) {
                FriendRelationStatus.INCOMING_REQUEST -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onConfirmRequest,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Confirm", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onDenyOrCancelRequest,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Deny", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                FriendRelationStatus.SENT -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArenaStatusPill("Sent", MaterialTheme.colorScheme.secondary)
                        OutlinedButton(
                            onClick = onResendRequest,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Resend", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(
                            onClick = onDenyOrCancelRequest,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Close,
                                contentDescription = "Cancel Friend Request",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
                FriendRelationStatus.CONFIRMED -> {
                    Button(
                        onClick = onInviteAndConnect,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = when {
                                isConnectedInSeat -> "Connected"
                                isConnectingInSeat -> "Retry"
                                else -> "Invite"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Close,
                            contentDescription = "Remove Friend",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}
