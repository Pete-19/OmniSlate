package com.omnislate.app.ui.tabletop

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ManaCostPipsRow
import com.omnislate.app.ui.horizontalScrollWithIndicator
import com.omnislate.app.ui.isPermanentCard
import com.omnislate.app.ui.practice.practiceTarget
import com.omnislate.app.ui.practice.LocalPracticeTargets
import com.omnislate.app.ui.practice.PracticeMove
import com.omnislate.app.ui.practice.practiceControl
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import kotlin.math.roundToInt
import kotlin.random.Random

internal enum class HandSortMode(val label: String) {
    DRAWN("As Drawn"),
    MANA("Mana Value"),
    TYPE("Card Type"),
    NAME("Name")
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun InteractiveHandDock(
    handCards: List<CardInstance>,
    selectedCardId: String?,
    isCollapsed: Boolean,
    sortMode: HandSortMode,
    onToggleCollapsed: () -> Unit,
    onOpenSpreadHand: () -> Unit = {},
    onSelectCard: (CardInstance) -> Unit,
    onLongPressCard: (CardInstance) -> Unit,
    onPlayCard: (
        card: CardInstance,
        targetZone: GameZone,
        enterTapped: Boolean,
        isFaceDown: Boolean,
        toBottom: Boolean
    ) -> Unit,
    onDragStateChanged: (Boolean) -> Unit,
    onChangeSortMode: (HandSortMode) -> Unit,
    onMulliganSeven: () -> Unit,
    onDiscardRandom: () -> Unit,
    onRevealSingleCard: (CardInstance) -> Unit = {},
    onRevealHandToLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val practice = LocalPracticeTargets.current
    var showHandToolsMenu by remember { mutableStateOf(false) }
    val handScrollState = rememberScrollState()
    val quickCastScrollState = rememberScrollState()
    val selectedCard = remember(handCards, selectedCardId) {
        handCards.firstOrNull { it.instanceId == selectedCardId }
    }

    Box(
        modifier = modifier.padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        // Center Hand Area (Scrollable when > 8 cards; leaves room on right so controls stay pinned)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(end = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Floating Quick-Cast Action Bar right above the selected hand card
            if (selectedCard != null && !isCollapsed) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArenaSurfaceDark.copy(alpha = 0.97f),
                    border = BorderStroke(1.2.dp, ArenaGold.copy(alpha = 0.75f)),
                    shadowElevation = 12.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .horizontalScrollWithIndicator(quickCastScrollState, thickness = 2.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = selectedCard.name,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1
                        )
                        ManaCostPipsRow(manaCost = selectedCard.manaCost, pipSize = 13.dp)

                        Spacer(Modifier.width(4.dp))

                        if (selectedCard.isPermanentCard()) {
                            HudCompactChip(
                                label = "Play",
                                accent = ArenaEmerald,
                                filled = true,
                                onClick = { onPlayCard(selectedCard, GameZone.BATTLEFIELD, false, false, false) }
                            )
                            HudCompactChip(
                                label = "Tapped",
                                accent = ArenaGold,
                                onClick = { onPlayCard(selectedCard, GameZone.BATTLEFIELD, true, false, false) }
                            )
                        }
                        HudCompactChip(
                            label = if (selectedCard.isPermanentCard()) "To Stack" else "Cast Spell",
                            accent = ArenaCyan,
                            filled = !selectedCard.isPermanentCard(),
                            onClick = { onPlayCard(selectedCard, GameZone.STACK, false, false, false) }
                        )
                        HudCompactChip(
                            label = "Face-Down",
                            accent = ArenaOnSurfaceVariantDark,
                            onClick = { onPlayCard(selectedCard, GameZone.BATTLEFIELD, false, true, false) }
                        )
                        HudCompactChip(
                            label = "Reveal",
                            accent = ArenaGold,
                            icon = ArenaIcons.Eye,
                            onClick = { onRevealSingleCard(selectedCard) }
                        )
                        HudCompactChip(
                            label = "Inspect",
                            accent = ArenaCyan,
                            icon = ArenaIcons.Eye,
                            onClick = { onLongPressCard(selectedCard) }
                        )
                        HudCompactChip(
                            label = "Discard",
                            accent = ArenaCrimson,
                            onClick = { onPlayCard(selectedCard, GameZone.GRAVEYARD, false, false, false) }
                        )
                        HudCompactChip(
                            label = "Bottom Lib",
                            accent = ArenaGold,
                            onClick = { onPlayCard(selectedCard, GameZone.LIBRARY, false, false, true) }
                        )
                        HudCompactChip(
                            label = "Exile FD",
                            accent = Color(0xFFC084FC),
                            onClick = { onPlayCard(selectedCard, GameZone.EXILE, false, true, false) }
                        )
                    }
                }
            }

            if (handCards.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ArenaSurfaceDark.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, ArenaOutlineDark)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Cards,
                            contentDescription = null,
                            tint = ArenaGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Hand Empty — 2×Tap Library to Draw",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            } else if (!isCollapsed) {
                val centerIndex = ((handCards.size.coerceAtMost(8)) - 1) / 2f
                Row(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .horizontalScrollWithIndicator(handScrollState)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (practice != null) 14.dp else (-14).dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    handCards.forEachIndexed { index, card ->
                        val isSelected = card.instanceId == selectedCardId
                        val fanAngle = if (practice != null || isSelected || handCards.size > 8) {
                            0f
                        } else {
                            ((index - centerIndex) * 1.6f).coerceIn(-8f, 8f)
                        }
                        var dragOffsetY by remember(card.instanceId) { mutableFloatStateOf(0f) }
                        val liftDp = animateDpAsState(
                            targetValue = if (isSelected) (-14).dp else 0.dp,
                            animationSpec = tween(150),
                            label = "handCardLift"
                        )

                        Box(
                            modifier = Modifier
                                .zIndex(if (isSelected) 100f else index.toFloat())
                                .offset {
                                    IntOffset(
                                        x = 0,
                                        y = liftDp.value.roundToPx() + dragOffsetY.roundToInt().coerceAtMost(0)
                                    )
                                }
                                .height(114.dp)
                                .aspectRatio(0.714f)
                                .graphicsLayer { rotationZ = fanAngle }
                                .clip(RoundedCornerShape(8.dp))
                                .background(ArenaSurfaceContainerDark)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) ArenaGold else ArenaOutlineDark,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .practiceTarget(if (practice != null) card.practiceControl() else null)
                                .pointerInput(card.instanceId) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            dragOffsetY = 0f
                                            onDragStateChanged(true)
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount
                                        },
                                        onDragEnd = {
                                            onDragStateChanged(false)
                                            if (dragOffsetY < -44f) {
                                                val defaultZone = if (card.isPermanentCard()) {
                                                    GameZone.BATTLEFIELD
                                                } else {
                                                    GameZone.STACK
                                                }
                                                onPlayCard(card, defaultZone, false, false, false)
                                            } else if (practice != null) {
                                                practice.showAlternative = true
                                            }
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            onDragStateChanged(false)
                                            dragOffsetY = 0f
                                        }
                                    )
                                }
                                .combinedClickable(
                                    onClick = {
                                        if (practice == null) onSelectCard(card) else practice.showAlternative = true
                                    },
                                    onLongClick = {
                                        if (practice == null) onLongPressCard(card) else practice.inspectedCard = card
                                    }
                                )
                        ) {
                            ReadableCardFace(card)
                        }
                    }
                }
            }
        }

        // Right-Pinned Hand Controls (Stays anchored on the right even when Hand is collapsed!)
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (handCards.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ArenaSurfaceDark.copy(alpha = 0.94f),
                    border = BorderStroke(
                        1.dp,
                        if (isCollapsed) ArenaCyan.copy(alpha = 0.65f) else ArenaOutlineVariantDark
                    ),
                    modifier = Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .practiceTarget(if (isCollapsed) PracticeMove.OPEN_HAND else null)
                        .clickable(onClick = onToggleCollapsed)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = if (isCollapsed) 8.dp else 6.dp)
                    ) {
                        if (isCollapsed) {
                            Text(
                                text = "Hand (${handCards.size})",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Icon(
                            imageVector = if (isCollapsed) ArenaIcons.ChevronUp else ArenaIcons.ChevronDown,
                            contentDescription = if (isCollapsed) "Expand Hand" else "Minimize Hand",
                            tint = if (isCollapsed) ArenaCyan else ArenaOnSurfaceVariantDark,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Spread-Out Hand Popup Button
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ArenaSurfaceDark.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenSpreadHand)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = ArenaIcons.SpreadGrid,
                            contentDescription = "Spread Hand View",
                            tint = ArenaGold,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            Box {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ArenaSurfaceDark.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                    modifier = Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showHandToolsMenu = true }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 7.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Cards,
                            contentDescription = "Hand Tools",
                            tint = ArenaCyan,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${handCards.size}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                DropdownMenu(
                    expanded = showHandToolsMenu,
                    onDismissRequest = { showHandToolsMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("View Spread Hand (${handCards.size})...") },
                        onClick = {
                            showHandToolsMenu = false
                            onOpenSpreadHand()
                        }
                    )
                    HorizontalDivider(color = ArenaOutlineVariantDark)
                    HandSortMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (sortMode == mode) "✓ Sort: ${mode.label}" else "Sort: ${mode.label}"
                                )
                            },
                            onClick = {
                                showHandToolsMenu = false
                                onChangeSortMode(mode)
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Discard Random Card") },
                        onClick = {
                            showHandToolsMenu = false
                            onDiscardRandom()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Reveal Hand...") },
                        onClick = {
                            showHandToolsMenu = false
                            onRevealHandToLog()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Mulligan (New 7)...") },
                        onClick = {
                            showHandToolsMenu = false
                            onMulliganSeven()
                        }
                    )
                }
            }
        }
    }
}
