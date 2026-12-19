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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ManaSymbolPip
import com.omnislate.app.ui.practice.practiceTarget
import com.omnislate.app.ui.practice.LocalPracticeTargets
import com.omnislate.app.ui.practice.PracticeMove
import com.omnislate.app.ui.theme.ArenaCardBackView
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCrimsonContainer
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaCyanContainer
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaGoldContainer
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import com.omnislate.app.ui.theme.ArenaSurfaceLowDark
import com.omnislate.app.ui.theme.LocalCardSleeveId
import com.omnislate.app.ui.theme.LocalTabletopPalette
import com.omnislate.app.ui.verticalScrollWithIndicator

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RightCommandHub(
    player: PlayerState,
    allPlayers: List<PlayerState>,
    turnNumber: Int,
    activePlayerId: String,
    topLibraryCard: CardInstance?,
    libraryCount: Int,
    graveyardCount: Int,
    exileCount: Int,
    commandCount: Int,
    sideboardCount: Int,
    actionLogCount: Int,
    canUndo: Boolean,
    isMultiplayer: Boolean,
    isGuestPeer: Boolean,
    canControlPhases: Boolean,
    isTargetSelectionActive: Boolean,
    onUndo: () -> Unit,
    unreadChatCount: Int = 0,
    onOpenChat: () -> Unit = {},
    onOpenTokenCreator: () -> Unit,
    onOpenDiceRoller: () -> Unit,
    onOpenActionLog: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenHelp: () -> Unit,
    onSetStartingPlayer: (String) -> Unit,
    onReturnToRoom: () -> Unit,
    onRestartMatch: () -> Unit,
    onRequestSync: () -> Unit,
    onConcedeToLog: () -> Unit,
    onExitToHome: () -> Unit,
    onLifeBadgePositioned: (LayoutCoordinates) -> Unit,
    onLifeBadgeTapped: () -> Unit,
    onLifeDelta: (Int) -> Unit,
    onOpenCountersModal: () -> Unit,
    onManaDelta: (String, Int) -> Unit,
    onClearManaPool: () -> Unit,
    onToggleManaPoolLock: () -> Unit,
    onUntapAll: () -> Unit,
    onNextStep: () -> Unit,
    onSendPriorityAlert: () -> Unit,
    onDrawOne: () -> Unit,
    onOpenDrawMillModal: () -> Unit,
    onSearchLibrary: () -> Unit,
    onScryTop: () -> Unit,
    onToggleRevealTopCard: () -> Unit,
    onShuffle: () -> Unit,
    onMillOne: () -> Unit,
    onInspectTopLibraryCard: (CardInstance) -> Unit,
    onOpenZoneBrowser: (GameZone) -> Unit,
    modifier: Modifier = Modifier
) {
    val practice = LocalPracticeTargets.current
    var showTopMenu by remember { mutableStateOf(false) }
    var showLibraryMenu by remember { mutableStateOf(false) }
    val undoEnabled = canUndo
    val tabletopPalette = LocalTabletopPalette.current

    Surface(
        color = tabletopPalette.hudSurface.copy(alpha = 0.93f),
        border = BorderStroke(1.dp, tabletopPalette.outlineVariant),
        modifier = modifier
            .width(150.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScrollWithIndicator(rememberScrollState(), thickness = 2.5.dp)
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Top Utility Icon Strip (Undo, Chat, Menu)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HubIconButton(
                    icon = ArenaIcons.Undo,
                    tint = if (undoEnabled) tabletopPalette.accentSecondary else tabletopPalette.outline,
                    enabled = undoEnabled,
                    onClick = onUndo,
                    modifier = Modifier.weight(1f).practiceTarget(PracticeMove.UNDO)
                )
                HubIconButton(
                    icon = ArenaIcons.Chat,
                    tint = tabletopPalette.accentPrimary,
                    showBadge = unreadChatCount > 0,
                    onClick = onOpenChat,
                    modifier = Modifier.weight(1f)
                )
                Box(modifier = Modifier.weight(1f)) {
                    HubIconButton(
                        icon = ArenaIcons.Menu,
                        description = "Tabletop menu",
                        tint = Color.White,
                        onClick = { showTopMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(
                        expanded = showTopMenu,
                        onDismissRequest = { showTopMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Controls & Help...") },
                            onClick = {
                                showTopMenu = false
                                onOpenHelp()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Playmat & Theme...") },
                            onClick = {
                                showTopMenu = false
                                onOpenThemePicker()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Action Log ($actionLogCount)") },
                            onClick = {
                                showTopMenu = false
                                onOpenActionLog()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Create Token...") },
                            onClick = {
                                showTopMenu = false
                                onOpenTokenCreator()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Dice & Coin Roller") },
                            onClick = {
                                showTopMenu = false
                                onOpenDiceRoller()
                            }
                        )
                        if (turnNumber <= 1 && allPlayers.size > 1) {
                            allPlayers.forEach { seat ->
                                val marker = if (seat.playerId == activePlayerId) "✓ " else ""
                                DropdownMenuItem(
                                    text = { Text("${marker}Turn 1: ${seat.name} First") },
                                    onClick = {
                                        showTopMenu = false
                                        onSetStartingPlayer(seat.playerId)
                                    }
                                )
                            }
                        }
                        if (isGuestPeer) {
                            DropdownMenuItem(
                                text = { Text("Re-Sync Board from Host") },
                                onClick = {
                                    showTopMenu = false
                                    onRequestSync()
                                }
                            )
                        } else {
                            if (isMultiplayer) {
                                DropdownMenuItem(
                                    text = { Text("Return to Room (Swap Decks)...") },
                                    onClick = {
                                        showTopMenu = false
                                        onReturnToRoom()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("New Game / Rematch...") },
                                onClick = {
                                    showTopMenu = false
                                    onRestartMatch()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Concede Match...") },
                            onClick = {
                                showTopMenu = false
                                onConcedeToLog()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Exit to Home...") },
                            onClick = {
                                showTopMenu = false
                                onExitToHome()
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // 2. Your Life & Player Counters Card (Tight [-5][-1] 40 [+1][+5])
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isTargetSelectionActive) ArenaCyanContainer else ArenaSurfaceContainerDark,
                border = BorderStroke(
                    width = if (isTargetSelectionActive) 1.8.dp else 1.dp,
                    color = if (isTargetSelectionActive) ArenaGold else ArenaCyan.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned(onLifeBadgePositioned)
                    .combinedClickable(
                        onClick = onLifeBadgeTapped,
                        onLongClick = onOpenCountersModal
                    )
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = player.name.uppercase(),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ArenaCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val cmdDmg = player.commanderDamageReceived.values.sum()
                        Text(
                            text = buildString {
                                if (player.poisonCounters > 0) append("P:${player.poisonCounters} ")
                                if (cmdDmg > 0) append("C:$cmdDmg ")
                                if (player.stormCount > 0) append("S:${player.stormCount}")
                            }.trim().ifEmpty { "Counters ›" },
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = ArenaGold,
                            modifier = Modifier.clickable(onClick = onOpenCountersModal)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LifeStepPill("−5", ArenaCrimson) { onLifeDelta(-5) }
                            LifeStepPill("−1", ArenaCrimson, Modifier.practiceTarget(PracticeMove.HURT)) { onLifeDelta(-1) }
                        }
                        Text(
                            text = player.life.toString(),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LifeStepPill("+1", ArenaEmerald, Modifier.practiceTarget(PracticeMove.HEAL)) { onLifeDelta(1) }
                            LifeStepPill("+5", ArenaEmerald) { onLifeDelta(5) }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // 3. Cockatrice Floating Mana Pool (`W U B R G C`) with +/- Controls & Phase/Turn Lock
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (player.manaPoolLocked) {
                    ArenaGoldContainer.copy(alpha = 0.24f)
                } else {
                    ArenaSurfaceLowDark
                },
                border = BorderStroke(
                    width = if (player.manaPoolLocked) 1.2.dp else 1.dp,
                    color = if (player.manaPoolLocked) ArenaGold.copy(alpha = 0.8f) else ArenaOutlineVariantDark
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "MANA POOL",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (player.manaPoolLocked) ArenaGold else ArenaOnSurfaceVariantDark
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (player.totalFloatingMana > 0) {
                                Surface(
                                    onClick = onClearManaPool,
                                    shape = RoundedCornerShape(5.dp),
                                    color = ArenaCrimsonContainer.copy(alpha = 0.75f),
                                    border = BorderStroke(0.8.dp, ArenaCrimson.copy(alpha = 0.75f))
                                ) {
                                    Text(
                                        text = "Clr",
                                        fontSize = 7.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ArenaCrimson,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.5.dp)
                                    )
                                }
                            }
                            // Icon-only Lock / Unlock toggle pinned at the right edge
                            Surface(
                                onClick = onToggleManaPoolLock,
                                shape = RoundedCornerShape(5.dp),
                                color = if (player.manaPoolLocked) {
                                    ArenaGoldContainer
                                } else {
                                    ArenaSurfaceContainerDark
                                },
                                border = BorderStroke(
                                    0.8.dp,
                                    if (player.manaPoolLocked) ArenaGold else ArenaOutlineDark
                                )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = if (player.manaPoolLocked) {
                                            ArenaIcons.Lock
                                        } else {
                                            ArenaIcons.Unlock
                                        },
                                        contentDescription = if (player.manaPoolLocked) {
                                            "Unlock mana pool"
                                        } else {
                                            "Lock mana pool"
                                        },
                                        tint = if (player.manaPoolLocked) ArenaGold else ArenaOnSurfaceVariantDark,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("W", "U", "B", "R", "G", "C").forEach { sym ->
                            val count = player.manaPool[sym] ?: 0
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.width(20.dp)
                            ) {
                                // Tap pip to add +1 mana (long-press also decrements -1)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .practiceTarget(if (sym == "W") PracticeMove.WHITE else null)
                                        .clip(CircleShape)
                                        .combinedClickable(
                                            onClick = { onManaDelta(sym, 1) },
                                            onLongClick = { if (count > 0) onManaDelta(sym, -1) }
                                        )
                                ) {
                                    ManaSymbolPip(symbol = sym, size = 17.dp)
                                }
                                Text(
                                    text = count.toString(),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (count > 0) ArenaGold else ArenaOnSurfaceVariantDark.copy(alpha = 0.45f)
                                )
                                // Dedicated -1 decrement button
                                Surface(
                                    onClick = { if (count > 0) onManaDelta(sym, -1) },
                                    enabled = count > 0,
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (count > 0) {
                                        ArenaCrimsonContainer.copy(alpha = 0.85f)
                                    } else {
                                        ArenaSurfaceContainerDark.copy(alpha = 0.45f)
                                    },
                                    border = BorderStroke(
                                        0.7.dp,
                                        if (count > 0) ArenaCrimson.copy(alpha = 0.7f) else ArenaOutlineDark.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .width(19.dp)
                                        .height(15.dp)
                                        .practiceTarget(if (sym == "W") PracticeMove.PAY else null)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "−",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (count > 0) Color.White else ArenaOnSurfaceVariantDark.copy(alpha = 0.35f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // 4. Quick Turn & Untap / Priority Response Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = onUntapAll,
                    shape = RoundedCornerShape(8.dp),
                    color = ArenaSurfaceContainerDark,
                    border = BorderStroke(1.dp, ArenaOutlineDark),
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Untap", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
                Surface(
                    onClick = { if (canControlPhases) onNextStep() else onSendPriorityAlert() },
                    shape = RoundedCornerShape(8.dp),
                    color = ArenaGoldContainer,
                    border = BorderStroke(1.dp, ArenaGold),
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (canControlPhases) "Step ›" else "⚡ Response!",
                            fontSize = if (canControlPhases) 9.5.sp else 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ArenaGold
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // 5. Interactive Zone Cluster (Library: Double-Tap Draw 1, Single-Tap Menu + 2x2 CMD/GY/EX/SB)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ArenaCyanContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.2.dp, ArenaCyan.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .practiceTarget(PracticeMove.DRAW)
                            .combinedClickable(
                                onClick = {
                                    if (practice == null) showLibraryMenu = true else practice.showAlternative = true
                                },
                                onDoubleClick = onDrawOne,
                                onLongClick = {
                                    if (practice == null) showLibraryMenu = true else practice.showAlternative = true
                                }
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    ArenaCardBackView(
                                        sleeveId = LocalCardSleeveId.current,
                                        cornerRadius = 3.dp,
                                        modifier = Modifier
                                            .width(17.dp)
                                            .aspectRatio(0.714f)
                                    )
                                    Column {
                                        Text(
                                            text = "LIBRARY",
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ArenaCyan
                                        )
                                        Text(
                                            text = if (practice == null) "2×Tap: Draw • Tap: Menu" else "Double-tap to draw",
                                            fontSize = 7.sp,
                                            color = Color(0xFFBAE6FD)
                                        )
                                    }
                                }
                                Text(
                                    text = libraryCount.toString(),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }

                            if (player.revealTopOfLibrary && topLibraryCard != null) {
                                Surface(
                                    onClick = { onInspectTopLibraryCard(topLibraryCard) },
                                    shape = RoundedCornerShape(5.dp),
                                    color = ArenaSurfaceDark.copy(alpha = 0.85f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = ArenaIcons.Eye,
                                            contentDescription = null,
                                            tint = ArenaGold,
                                            modifier = Modifier.size(10.dp)
                                        )
                                        Text(
                                            text = topLibraryCard.name,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ArenaGold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = showLibraryMenu,
                        onDismissRequest = { showLibraryMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Search / Tutor Library") },
                            onClick = {
                                showLibraryMenu = false
                                onSearchLibrary()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Scry / Surveil Top X...") },
                            onClick = {
                                showLibraryMenu = false
                                onScryTop()
                            }
                        )
                        if (topLibraryCard != null) {
                            DropdownMenuItem(
                                text = { Text("Peek Top Card") },
                                onClick = {
                                    showLibraryMenu = false
                                    onInspectTopLibraryCard(topLibraryCard)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (player.revealTopOfLibrary) {
                                        "✓ Play with Top Revealed"
                                    } else {
                                        "Play with Top Revealed"
                                    }
                                )
                            },
                            onClick = {
                                showLibraryMenu = false
                                onToggleRevealTopCard()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Draw / Mill / Exile X...") },
                            onClick = {
                                showLibraryMenu = false
                                onOpenDrawMillModal()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Mill Top Card") },
                            onClick = {
                                showLibraryMenu = false
                                onMillOne()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Shuffle Library") },
                            onClick = {
                                showLibraryMenu = false
                                onShuffle()
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ZoneCompactTile(
                        title = if (player.commanderTax > 0) "CMD +${player.commanderTax}" else "CMD",
                        count = commandCount,
                        accent = ArenaGold,
                        onClick = { onOpenZoneBrowser(GameZone.COMMAND) },
                        modifier = Modifier.weight(1f)
                    )
                    ZoneCompactTile(
                        title = "GY",
                        count = graveyardCount,
                        accent = ArenaOnSurfaceVariantDark,
                        onClick = { onOpenZoneBrowser(GameZone.GRAVEYARD) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ZoneCompactTile(
                        title = "EXILE",
                        count = exileCount,
                        accent = Color(0xFFC084FC),
                        onClick = { onOpenZoneBrowser(GameZone.EXILE) },
                        modifier = Modifier.weight(1f)
                    )
                    ZoneCompactTile(
                        title = "SIDE",
                        count = sideboardCount,
                        accent = ArenaEmerald,
                        onClick = { onOpenZoneBrowser(GameZone.SIDEBOARD) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HubIconButton(
    icon: ImageVector,
    tint: Color,
    description: String? = null,
    enabled: Boolean = true,
    showBadge: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = ArenaSurfaceContainerDark,
        border = BorderStroke(1.dp, ArenaOutlineVariantDark),
        modifier = modifier.height(26.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            if (showBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 3.dp, end = 4.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(ArenaCrimson)
                )
            }
        }
    }
}

@Composable
private fun LifeStepPill(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ZoneCompactTile(
    title: String,
    count: Int,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = ArenaSurfaceContainerDark,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier.height(26.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp)
        ) {
            Text(
                text = title,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = count.toString(),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        }
    }
}
