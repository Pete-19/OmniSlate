package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnislate.app.game.model.BattlefieldRow
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.horizontalScrollWithIndicator
import com.omnislate.app.ui.seatAccentColor
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCrimsonContainer
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaCyanContainer
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PodFocusSwitcherStrip(
    allOpponents: List<PlayerState>,
    focusedOpponentId: String,
    activeTurnPlayerId: String,
    concededPlayerIds: Set<String>,
    awayPlayerIds: Set<String> = emptySet(),
    battlefieldCountByPlayer: (String) -> Int,
    handCountByPlayer: (String) -> Int,
    isTargetSelectionActive: Boolean,
    onExitFocusToPodSplit: () -> Unit,
    onFocusOpponent: (PlayerState) -> Unit,
    onOpponentPillPositioned: (String, LayoutCoordinates) -> Unit,
    onTargetOpponentLife: (PlayerState) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScrollWithIndicator(rememberScrollState(), thickness = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Zoom back out to side-by-side Pod Split view (preserves targeting mode!)
        Surface(
            onClick = onExitFocusToPodSplit,
            shape = RoundedCornerShape(7.dp),
            color = ArenaCyanContainer,
            border = BorderStroke(1.dp, ArenaCyan.copy(alpha = 0.75f))
        ) {
            Text(
                text = "⊞ All Boards",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ArenaCyan,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }

        allOpponents.forEach { seat ->
            val isFocused = seat.playerId == focusedOpponentId
            val isActive = seat.playerId == activeTurnPlayerId
            val isConceded = seat.playerId in concededPlayerIds
            val isAway = !isConceded && seat.playerId in awayPlayerIds
            val accent = seatAccentColor(seat.seatColorIndex)
            val boardCount = battlefieldCountByPlayer(seat.playerId)
            val handCount = handCountByPlayer(seat.playerId)

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isFocused) accent.copy(alpha = 0.24f) else ArenaSurfaceContainerDark,
                border = BorderStroke(
                    width = if (isFocused || isActive) 1.5.dp else 1.dp,
                    color = when {
                        isFocused -> accent
                        isActive -> accent.copy(alpha = 0.75f)
                        else -> ArenaOutlineVariantDark
                    }
                ),
                modifier = Modifier
                    .graphicsLayer { alpha = if (isConceded) 0.55f else 1f }
                    .onGloballyPositioned { coords -> onOpponentPillPositioned(seat.playerId, coords) }
                    .clickable { onFocusOpponent(seat) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = when {
                            isConceded -> "🏳️ ${seat.name}"
                            isAway -> "⏳ ${seat.name}"
                            else -> seat.name
                        },
                        fontSize = 9.5.sp,
                        fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Direct Targetable Life Pill (taps target opponent during arrow mode, or switches focus)
                    Surface(
                        onClick = { onTargetOpponentLife(seat) },
                        shape = RoundedCornerShape(5.dp),
                        color = if (isTargetSelectionActive) ArenaCrimsonContainer else ArenaSurfaceDark,
                        border = BorderStroke(
                            width = if (isTargetSelectionActive) 1.dp else 0.5.dp,
                            color = if (isTargetSelectionActive) ArenaGold else accent.copy(alpha = 0.55f)
                        )
                    ) {
                        Text(
                            text = "♥${seat.life}",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = "B:$boardCount H:$handCount",
                        fontSize = 8.sp,
                        color = ArenaOnSurfaceVariantDark,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PodSplitOpponentPanel(
    opponent: PlayerState,
    battlefieldCards: List<CardInstance>,
    topLibraryCard: CardInstance?,
    commandCount: Int,
    libraryCount: Int,
    handCount: Int,
    graveyardCount: Int,
    exileCount: Int,
    isActiveTurn: Boolean,
    isConceded: Boolean,
    isAway: Boolean,
    hasPriorityAlert: Boolean,
    isMultiplayer: Boolean,
    isTargetSelectionActive: Boolean,
    isSelectionHighlight: Boolean,
    arrowCardIds: Set<String>,
    onZoomFocus: () -> Unit,
    onLifeBadgePositioned: (LayoutCoordinates) -> Unit,
    onLifeBadgeTapped: () -> Unit,
    onLifeDelta: (Int) -> Unit,
    onOpenCountersModal: () -> Unit,
    onInspectRevealedTopCard: (CardInstance) -> Unit,
    onOpenZone: (GameZone) -> Unit,
    onTapCard: (CardInstance) -> Unit,
    onLongPressCard: (CardInstance) -> Unit,
    onCardPositioned: (String, LayoutCoordinates) -> Unit,
    rootCoordinatesProvider: () -> LayoutCoordinates?,
    onStartArrowDrag: (String, Offset) -> Unit,
    onUpdateArrowDrag: (Offset) -> Unit,
    onEndArrowDrag: (String, Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val seatAccent = seatAccentColor(opponent.seatColorIndex)
    val cmdTotal = opponent.commanderDamageReceived.values.sum()

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF101827).copy(alpha = if (isConceded) 0.50f else 0.88f),
        border = BorderStroke(
            width = if (isActiveTurn) 1.8.dp else 1.dp,
            color = when {
                isConceded -> ArenaOutlineVariantDark
                hasPriorityAlert -> ArenaGold
                isActiveTurn -> seatAccent
                else -> seatAccent.copy(alpha = 0.40f)
            }
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Compact Pod Mini-Header: Seat Dot + Name + Life (Targetable) + Zoom Focus Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isConceded) ArenaOutlineDark else seatAccent)
                    )
                    Text(
                        text = opponent.name,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isConceded) ArenaOnSurfaceVariantDark else Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isActiveTurn && !isConceded) {
                        Text(
                            text = "TURN",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = seatAccent
                        )
                    } else if (isConceded) {
                        Text(
                            text = "OUT",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = ArenaOnSurfaceVariantDark
                        )
                    } else if (hasPriorityAlert) {
                        Text(
                            text = "⚡",
                            fontSize = 9.sp,
                            color = ArenaGold
                        )
                    }
                    if (isAway && !isConceded) {
                        Text(
                            text = "⏳ Away",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ArenaGold
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Targetable Life Pill
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (isTargetSelectionActive) ArenaCrimsonContainer else ArenaSurfaceContainerDark,
                        border = BorderStroke(
                            width = if (isTargetSelectionActive) 1.4.dp else 1.dp,
                            color = if (isTargetSelectionActive) ArenaGold else seatAccent.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .onGloballyPositioned(onLifeBadgePositioned)
                            .combinedClickable(
                                onClick = onLifeBadgeTapped,
                                onLongClick = onOpenCountersModal
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                        ) {
                            if (!isMultiplayer) {
                                Text(
                                    text = "−",
                                    fontSize = 10.sp,
                                    color = ArenaCrimson,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.clickable { onLifeDelta(-1) }
                                )
                            }
                            Icon(
                                imageVector = ArenaIcons.Heart,
                                contentDescription = null,
                                tint = ArenaCrimson,
                                modifier = Modifier.size(9.dp)
                            )
                            Text(
                                text = opponent.life.toString(),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            if (!isMultiplayer) {
                                Text(
                                    text = "+",
                                    fontSize = 10.sp,
                                    color = ArenaEmerald,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.clickable { onLifeDelta(1) }
                                )
                            }
                        }
                    }

                    // Tap-to-Focus Zoom Button (keeps targeting active!)
                    Surface(
                        onClick = onZoomFocus,
                        shape = RoundedCornerShape(6.dp),
                        color = seatAccent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, seatAccent.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = "⤢",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = seatAccent,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            // Ultra-compact Zone & Counter Ticker Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollWithIndicator(rememberScrollState(), thickness = 1.5.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (topLibraryCard != null) {
                    HudCompactChip(
                        label = "Top:${topLibraryCard.name.take(8)}",
                        accent = ArenaGold,
                        onClick = { onInspectRevealedTopCard(topLibraryCard) }
                    )
                }
                if (opponent.poisonCounters > 0 || cmdTotal > 0) {
                    HudCompactChip(
                        label = buildString {
                            if (opponent.poisonCounters > 0) append("P:${opponent.poisonCounters} ")
                            if (cmdTotal > 0) append("C:$cmdTotal")
                        }.trim(),
                        accent = ArenaGold,
                        onClick = onOpenCountersModal
                    )
                }
                HudCompactChip("CMD $commandCount", ArenaGold, onClick = { onOpenZone(GameZone.COMMAND) })
                HudCompactChip("H $handCount", ArenaOnSurfaceVariantDark, onClick = { onOpenZone(GameZone.HAND) })
                HudCompactChip("L $libraryCount", ArenaCyan, onClick = { onOpenZone(GameZone.LIBRARY) })
                HudCompactChip("GY $graveyardCount", ArenaOnSurfaceVariantDark, onClick = { onOpenZone(GameZone.GRAVEYARD) })
                HudCompactChip("Ex $exileCount", Color(0xFFC084FC), onClick = { onOpenZone(GameZone.EXILE) })
            }

            // Compact 2-Lane Opponent Battlefield (Backline + Frontline)
            PlaymatBattlefieldLane(
                laneTitle = "LANDS",
                cards = battlefieldCards.filter { it.row == BattlefieldRow.BACKLINE },
                allControllerBattlefield = battlefieldCards,
                arrowCardIds = arrowCardIds,
                splitLandsAndOthers = true,
                isSelectionHighlight = isSelectionHighlight,
                cardHeight = 44.dp,
                onTapCard = onTapCard,
                onLongPressCard = onLongPressCard,
                onCardPositioned = onCardPositioned,
                rootCoordinatesProvider = rootCoordinatesProvider,
                onStartArrowDrag = onStartArrowDrag,
                onUpdateArrowDrag = onUpdateArrowDrag,
                onEndArrowDrag = onEndArrowDrag,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            PlaymatBattlefieldLane(
                laneTitle = "FRONT",
                cards = battlefieldCards.filter { it.row == BattlefieldRow.FRONTLINE },
                allControllerBattlefield = battlefieldCards,
                arrowCardIds = arrowCardIds,
                splitLandsAndOthers = false,
                isSelectionHighlight = isSelectionHighlight,
                cardHeight = 46.dp,
                onTapCard = onTapCard,
                onLongPressCard = onLongPressCard,
                onCardPositioned = onCardPositioned,
                rootCoordinatesProvider = rootCoordinatesProvider,
                onStartArrowDrag = onStartArrowDrag,
                onUpdateArrowDrag = onUpdateArrowDrag,
                onEndArrowDrag = onEndArrowDrag,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}
