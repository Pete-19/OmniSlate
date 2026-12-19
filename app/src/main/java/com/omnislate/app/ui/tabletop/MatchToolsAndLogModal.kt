package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnislate.app.game.model.GameLogEntry
import com.omnislate.app.game.model.LogCardRef
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.game.model.formatMatchTimer
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.arenaLazyVerticalScrollbar
import com.omnislate.app.ui.seatAccentColor
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceLowDark
import com.omnislate.app.ui.theme.LocalTabletopPalette
import com.omnislate.app.ui.verticalScrollWithIndicator

internal enum class MatchToolsTab {
    DICE,
    LOG
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MatchToolsAndLogModal(
    selectedTab: MatchToolsTab,
    onSelectTab: (MatchToolsTab) -> Unit,
    localPlayer: PlayerState,
    opponentPlayer: PlayerState,
    allPlayers: List<PlayerState> = listOf(localPlayer, opponentPlayer),
    isMultiplayer: Boolean = false,
    readElapsedSeconds: () -> Long,
    actionLog: List<GameLogEntry>,
    onRollDie: (playerId: String, sides: Int) -> Unit,
    onInspectLoggedCard: (LogCardRef) -> Unit = {},
    onExitToHome: () -> Unit,
    onDismiss: () -> Unit
) {
    val playersList = remember(allPlayers, localPlayer, opponentPlayer) {
        allPlayers.ifEmpty { listOf(localPlayer, opponentPlayer) }
    }
    val seatColorByName = remember(playersList) {
        playersList.associate { it.name to seatAccentColor(it.seatColorIndex) }
    }
    var rollingPlayerId by remember(localPlayer.playerId, isMultiplayer) {
        mutableStateOf(localPlayer.playerId)
    }
    var logFilter by remember { mutableStateOf("ALL") }

    val latestRollEntry = remember(actionLog) {
        actionLog.lastOrNull {
            it.message.startsWith("Rolled d") || it.message.startsWith("Flipped a coin")
        }
    }

    val tabletopPalette = LocalTabletopPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(18.dp),
            color = tabletopPalette.hudSurface,
            border = BorderStroke(1.5.dp, tabletopPalette.accentSecondary.copy(alpha = 0.6f))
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArenaStatusPill(
                            text = "Dice & Coin",
                            color = if (selectedTab == MatchToolsTab.DICE) ArenaGold else ArenaOnSurfaceVariantDark,
                            icon = ArenaIcons.Dice,
                            onClick = { onSelectTab(MatchToolsTab.DICE) }
                        )
                        ArenaStatusPill(
                            text = "Action Log (${actionLog.size})",
                            color = if (selectedTab == MatchToolsTab.LOG) ArenaCyan else ArenaOnSurfaceVariantDark,
                            icon = ArenaIcons.Clipboard,
                            onClick = { onSelectTab(MatchToolsTab.LOG) }
                        )
                        ArenaStatusPill(
                            text = "⏱ ${formatMatchTimer(readElapsedSeconds())}",
                            color = ArenaGold,
                            monospace = true
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onExitToHome,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Exit to Home", fontSize = 11.sp, color = ArenaCrimson)
                        }
                        Button(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Close", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider(color = ArenaOutlineVariantDark)

                if (selectedTab == MatchToolsTab.DICE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                                .verticalScrollWithIndicator(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Rolling as:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ArenaOnSurfaceVariantDark,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                val selectableSeats = if (isMultiplayer) listOf(localPlayer) else playersList
                                selectableSeats.forEach { seat ->
                                    val accent = seatAccentColor(seat.seatColorIndex)
                                    ArenaStatusPill(
                                        text = if (seat.playerId == localPlayer.playerId) "${seat.name} (You)" else seat.name,
                                        color = if (rollingPlayerId == seat.playerId) accent else ArenaOnSurfaceVariantDark,
                                        onClick = { rollingPlayerId = seat.playerId }
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val effectiveRollerId = if (isMultiplayer) localPlayer.playerId else rollingPlayerId
                                Button(
                                    onClick = { onRollDie(effectiveRollerId, 2) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ArenaGold),
                                    modifier = Modifier.height(38.dp)
                                ) {
                                    Text("Flip Coin", fontWeight = FontWeight.ExtraBold, color = Color(0xFF1E1300))
                                }

                                listOf(4, 6, 8, 10, 12, 20, 100).forEach { sides ->
                                    OutlinedButton(
                                        onClick = { onRollDie(effectiveRollerId, sides) },
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Text(
                                            text = "d$sides",
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (sides == 20) ArenaCyan else Color.White
                                        )
                                    }
                                }

                                if (!isMultiplayer) {
                                    FilledTonalButton(
                                        onClick = {
                                            playersList.forEach { seat ->
                                                onRollDie(seat.playerId, 20)
                                            }
                                        },
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        val label = if (playersList.size > 2) {
                                            "Pod High Roll (All ${playersList.size} Roll d20)"
                                        } else {
                                            "High Roll (Both Roll d20)"
                                        }
                                        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ArenaSurfaceLowDark,
                            border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                InspectorSectionLabel("LATEST RESULT")
                                if (latestRollEntry != null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = ArenaSurfaceContainerDark,
                                        border = BorderStroke(1.dp, ArenaGold),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(8.dp)
                                        ) {
                                            Text(
                                                text = latestRollEntry.actorName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ArenaCyan,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = latestRollEntry.message,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = ArenaGold,
                                                fontWeight = FontWeight.ExtraBold,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Select any die or flip a coin.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ArenaOnSurfaceVariantDark,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                HorizontalDivider(color = ArenaOutlineVariantDark)

                                val rollHistory = remember(actionLog) {
                                    actionLog.filter {
                                        it.message.startsWith("Rolled d") || it.message.startsWith("Flipped a coin")
                                    }.asReversed()
                                }
                                val rollListState = rememberLazyListState()
                                LazyColumn(
                                    state = rollListState,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .arenaLazyVerticalScrollbar(rollListState),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    items(rollHistory, key = { it.id }) { entry ->
                                        Text(
                                            text = "[${formatMatchTimer(entry.matchElapsedSeconds)}] ${entry.actorName}: ${entry.message}",
                                            fontSize = 11.sp,
                                            color = Color(0xFFE2E8F0)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        ArenaStatusPill(
                            text = "All (${actionLog.size})",
                            color = if (logFilter == "ALL") ArenaCyan else ArenaOnSurfaceVariantDark,
                            onClick = { logFilter = "ALL" }
                        )
                        playersList.forEach { seat ->
                            val filterKey = "PLAYER:${seat.playerId}"
                            val accent = seatAccentColor(seat.seatColorIndex)
                            ArenaStatusPill(
                                text = if (seat.playerId == localPlayer.playerId) "${seat.name} (You)" else seat.name,
                                color = if (logFilter == filterKey) accent else ArenaOnSurfaceVariantDark,
                                onClick = { logFilter = filterKey }
                            )
                        }
                        ArenaStatusPill(
                            text = "Dice / Coins",
                            color = if (logFilter == "DICE") ArenaGold else ArenaOnSurfaceVariantDark,
                            onClick = { logFilter = "DICE" }
                        )
                    }

                    val filteredLog = remember(actionLog, logFilter, playersList) {
                        val selectedSeatName = if (logFilter.startsWith("PLAYER:")) {
                            val pid = logFilter.removePrefix("PLAYER:")
                            playersList.firstOrNull { it.playerId == pid }?.name
                        } else {
                            null
                        }
                        actionLog.filter { entry ->
                            when {
                                selectedSeatName != null -> entry.actorName == selectedSeatName
                                logFilter == "DICE" -> entry.message.startsWith("Rolled d") || entry.message.startsWith("Flipped a coin")
                                else -> true
                            }
                        }.asReversed()
                    }

                    if (filteredLog.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No actions recorded yet.", color = ArenaOnSurfaceVariantDark)
                        }
                    } else {
                        val logListState = rememberLazyListState()
                        LazyColumn(
                            state = logListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .arenaLazyVerticalScrollbar(logListState),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            items(filteredLog, key = { it.id }) { entry ->
                                val isLocalActor = entry.actorName == localPlayer.name
                                val actorColor = seatColorByName[entry.actorName]
                                    ?: if (isLocalActor) ArenaCyan else ArenaCrimson
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ArenaSurfaceContainerDark,
                                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            ArenaStatusPill(
                                                text = "⏱ ${formatMatchTimer(entry.matchElapsedSeconds)}",
                                                color = ArenaCyan,
                                                monospace = true
                                            )
                                            ArenaStatusPill(
                                                text = "T${entry.turnNumber} • ${entry.phase.railLabel}",
                                                color = ArenaGold,
                                                monospace = true
                                            )
                                            ArenaStatusPill(
                                                text = entry.actorName,
                                                color = actorColor
                                            )
                                            if (entry.hasPrivateDetailsFor(localPlayer.playerId)) {
                                                ArenaStatusPill(
                                                    text = "Only You",
                                                    color = ArenaEmerald
                                                )
                                            }
                                            Text(
                                                text = entry.visibleMessageFor(localPlayer.playerId),
                                                fontSize = 12.sp,
                                                color = Color.White,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        val visibleRefs = entry.visibleMentionedCardsFor(localPlayer.playerId)
                                        if (visibleRefs.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                visibleRefs
                                                    .distinctBy { it.instanceId }
                                                    .forEach { cardRef ->
                                                        ArenaStatusPill(
                                                            text = cardRef.name,
                                                            color = ArenaCyan,
                                                            icon = ArenaIcons.Eye,
                                                            onClick = { onInspectLoggedCard(cardRef) }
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
}
