package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.game.model.TurnPhase
import com.omnislate.app.ui.ARROW_COLOR_PRESETS
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.horizontalScrollWithIndicator
import com.omnislate.app.ui.practice.PracticeMove
import com.omnislate.app.ui.practice.LocalPracticeTargets
import com.omnislate.app.ui.practice.practiceTarget
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCrimsonContainer
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaGoldContainer
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import com.omnislate.app.ui.theme.ArenaSurfaceHighDark

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OpponentHudStrip(
    opponent: PlayerState,
    allOpponents: List<PlayerState>,
    isMultiplayer: Boolean,
    isOpponentActiveTurn: Boolean,
    isOpponentAway: Boolean = false,
    onAwayBadgeTapped: () -> Unit = {},
    topLibraryCard: CardInstance?,
    commandCount: Int,
    libraryCount: Int,
    handCount: Int,
    graveyardCount: Int,
    exileCount: Int,
    isTargetSelectionActive: Boolean,
    onSelectOpponent: (PlayerState) -> Unit,
    onLifeBadgePositioned: (LayoutCoordinates) -> Unit,
    onLifeBadgeTapped: () -> Unit,
    onLifeDelta: (Int) -> Unit,
    onOpenCountersModal: () -> Unit,
    onOpponentDraw: () -> Unit,
    onOpponentUntapAll: () -> Unit,
    onOpponentTokenModal: () -> Unit,
    onInspectRevealedTopCard: (CardInstance) -> Unit,
    onOpenZone: (GameZone) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScrollWithIndicator(rememberScrollState(), thickness = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Opponent Seat Switcher + Targetable Life Control + Counters
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (allOpponents.size > 1) {
                allOpponents.forEach { seat ->
                    val isSelected = seat.playerId == opponent.playerId
                    HudCompactChip(
                        label = "${seat.name} (${seat.life})",
                        accent = if (isSelected) ArenaCrimson else ArenaOnSurfaceVariantDark,
                        filled = isSelected,
                        onClick = { onSelectOpponent(seat) }
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isOpponentActiveTurn) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(ArenaCrimson)
                        )
                    }
                    Text(
                        text = opponent.name,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1
                    )
                    if (isOpponentAway) {
                        Surface(
                            onClick = onAwayBadgeTapped,
                            shape = RoundedCornerShape(6.dp),
                            color = ArenaGoldContainer.copy(alpha = 0.9f),
                            border = BorderStroke(0.8.dp, ArenaGold.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = "⏳ Away",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ArenaGold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            // Opponent Life Pill (Read-Only Targetable Badge in P2P; Editable in Solo Goldfish)
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = if (isTargetSelectionActive) ArenaCrimsonContainer else ArenaSurfaceContainerDark,
                border = BorderStroke(
                    width = if (isTargetSelectionActive) 1.5.dp else 1.dp,
                    color = if (isTargetSelectionActive) ArenaGold else ArenaCrimson.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .practiceTarget(PracticeMove.AIM)
                    .onGloballyPositioned(onLifeBadgePositioned)
                    .combinedClickable(
                        onClick = onLifeBadgeTapped,
                        onLongClick = onOpenCountersModal
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    if (!isMultiplayer) {
                        Text(
                            text = "−5",
                            fontSize = 9.sp,
                            color = ArenaCrimson,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onLifeDelta(-5) }
                        )
                        Text(
                            text = "−",
                            fontSize = 11.sp,
                            color = Color(0xFFFCA5A5),
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .padding(horizontal = 2.dp)
                                .practiceTarget(PracticeMove.HIT)
                                .clickable { onLifeDelta(-1) }
                                .padding(horizontal = if (LocalPracticeTargets.current != null) 12.dp else 0.dp)
                        )
                    }
                    Icon(
                        imageVector = ArenaIcons.Heart,
                        contentDescription = null,
                        tint = ArenaCrimson,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = opponent.life.toString(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    if (!isMultiplayer) {
                        Text(
                            text = "+",
                            fontSize = 11.sp,
                            color = ArenaEmerald,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .padding(horizontal = 2.dp)
                                .clickable { onLifeDelta(1) }
                        )
                        Text(
                            text = "+5",
                            fontSize = 9.sp,
                            color = ArenaEmerald,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onLifeDelta(5) }
                        )
                    }
                }
            }

            val cmdTotal = opponent.commanderDamageReceived.values.sum()
            if (opponent.poisonCounters > 0 || cmdTotal > 0 || opponent.energyCounters > 0) {
                HudCompactChip(
                    label = buildString {
                        if (opponent.poisonCounters > 0) append("Psn:${opponent.poisonCounters} ")
                        if (cmdTotal > 0) append("Cmd:$cmdTotal ")
                        if (opponent.energyCounters > 0) append("E:${opponent.energyCounters}")
                    }.trim(),
                    accent = ArenaGold,
                    onClick = onOpenCountersModal
                )
            }

            if (opponent.totalFloatingMana > 0 || opponent.manaPoolLocked) {
                val manaSummary = if (opponent.totalFloatingMana > 0) {
                    opponent.manaPool.entries.joinToString(" ") { "${it.value}${it.key}" }
                } else {
                    "Locked"
                }
                HudCompactChip(
                    label = "Pool: $manaSummary",
                    accent = if (opponent.manaPoolLocked) ArenaGold else ArenaCyan,
                    icon = if (opponent.manaPoolLocked) ArenaIcons.Lock else null,
                    onClick = onOpenCountersModal
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        // Right: Opponent Zone Chips (Hidden Zones & Goldfish Helpers Locked in P2P)
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (topLibraryCard != null) {
                HudCompactChip(
                    label = "Top: ${topLibraryCard.name}",
                    accent = ArenaGold,
                    icon = ArenaIcons.Eye,
                    onClick = { onInspectRevealedTopCard(topLibraryCard) }
                )
            }
            HudCompactChip(
                label = if (opponent.commanderTax > 0) "CMD $commandCount (+${opponent.commanderTax})" else "CMD $commandCount",
                accent = ArenaGold,
                onClick = { onOpenZone(GameZone.COMMAND) }
            )
            if (isMultiplayer) {
                ArenaStatusPill(text = "Lib $libraryCount", color = ArenaOutlineDark, icon = ArenaIcons.Lock)
                ArenaStatusPill(text = "Hand $handCount", color = ArenaOutlineDark, icon = ArenaIcons.Lock)
            } else {
                HudCompactChip(
                    label = "Lib $libraryCount",
                    accent = ArenaCyan,
                    onClick = onOpponentDraw,
                    onLongClick = { onOpenZone(GameZone.LIBRARY) }
                )
                HudCompactChip("Hand $handCount", ArenaOnSurfaceVariantDark, onClick = { onOpenZone(GameZone.HAND) })
            }
            HudCompactChip("GY $graveyardCount", ArenaOnSurfaceVariantDark, onClick = { onOpenZone(GameZone.GRAVEYARD) })
            HudCompactChip("Ex $exileCount", Color(0xFFC084FC), onClick = { onOpenZone(GameZone.EXILE) })
            if (!isMultiplayer) {
                HudCompactChip("Untap", ArenaOnSurfaceVariantDark, onClick = onOpponentUntapAll)
                HudCompactChip("+Token", ArenaEmerald, onClick = onOpponentTokenModal)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HudCompactChip(
    label: String,
    accent: Color,
    filled: Boolean = false,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = if (filled) accent.copy(alpha = 0.22f) else ArenaSurfaceContainerDark,
        border = BorderStroke(1.dp, accent.copy(alpha = if (filled) 0.75f else 0.35f)),
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(10.dp))
            }
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (filled) Color.White else accent,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun CenterBattleDividerStrip(
    activePlayerName: String,
    currentPhase: TurnPhase,
    latestLogMessage: String?,
    arrowCount: Int,
    selectedArrowColorHex: Long,
    onSelectArrowColor: (Long) -> Unit,
    onClearArrows: () -> Unit,
    onOpenLog: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp),
        contentAlignment = Alignment.Center
    ) {
        HorizontalDivider(
            color = if (currentPhase.isCombatStep) {
                ArenaCrimson.copy(alpha = 0.45f)
            } else {
                ArenaOutlineDark.copy(alpha = 0.65f)
            },
            thickness = 1.dp,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Active Turn & Phase Pill
            Surface(
                shape = RoundedCornerShape(50),
                color = ArenaSurfaceHighDark,
                border = BorderStroke(
                    1.dp,
                    if (currentPhase.isCombatStep) ArenaCrimson.copy(alpha = 0.7f) else ArenaGold.copy(alpha = 0.55f)
                )
            ) {
                Text(
                    text = "$activePlayerName • ${currentPhase.label}",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (currentPhase.isCombatStep) Color(0xFFFECACA) else ArenaGold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                )
            }

            // Live Cockatrice Action Ticker (taps to open full Action Log)
            if (!latestLogMessage.isNullOrBlank()) {
                Surface(
                    onClick = onOpenLog,
                    shape = RoundedCornerShape(50),
                    color = ArenaSurfaceDark.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 6.dp)
                ) {
                    Text(
                        text = latestLogMessage,
                        fontSize = 9.sp,
                        color = ArenaOnSurfaceVariantDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                    )
                }
            }

            // Always-visible Targeting Arrow Color Selector (+ Clear pill when arrows exist)
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ArenaSurfaceDark.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, ArenaOutlineVariantDark)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Target,
                            contentDescription = "Arrow color",
                            tint = Color(selectedArrowColorHex),
                            modifier = Modifier.size(10.dp)
                        )
                        ARROW_COLOR_PRESETS.forEach { (hex, _) ->
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selectedArrowColorHex == hex) 1.5.dp else 0.dp,
                                        color = Color.White,
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectArrowColor(hex) }
                            )
                        }
                    }
                }
                if (arrowCount > 0) {
                    Surface(
                        onClick = onClearArrows,
                        modifier = Modifier.practiceTarget(PracticeMove.CLEAR),
                        shape = RoundedCornerShape(50),
                        color = ArenaCrimsonContainer,
                        border = BorderStroke(1.dp, ArenaCrimson)
                    ) {
                        Text(
                            text = "Clear ($arrowCount)",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFECACA),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}
