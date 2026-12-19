package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.CardNameAndManaHeader
import com.omnislate.app.ui.ManaCostPipsRow
import com.omnislate.app.ui.practice.PracticeMove
import com.omnislate.app.ui.practice.practiceTarget
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark

@Composable
internal fun StackOverlayDrawer(
    stackCards: List<CardInstance>,
    viewerPlayerId: String,
    isMultiplayer: Boolean,
    onCardPositioned: (String, LayoutCoordinates) -> Unit,
    onResolveSmart: (CardInstance) -> Unit,
    onMoveCard: (CardInstance, GameZone) -> Unit,
    onCloneStackCard: (CardInstance) -> Unit,
    onTargetFromStackCard: (CardInstance) -> Unit,
    onInspectCard: (CardInstance) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifoCards = remember(stackCards) { stackCards.asReversed() }
    val topCard = lifoCards.first()
    val canControlTop = !isMultiplayer || topCard.controllerId == viewerPlayerId

    Surface(
        modifier = modifier
            .width(228.dp)
            .onGloballyPositioned { coords -> onCardPositioned(topCard.instanceId, coords) },
        shape = RoundedCornerShape(14.dp),
        color = ArenaSurfaceDark.copy(alpha = 0.96f),
        border = BorderStroke(1.5.dp, ArenaCyan),
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(ArenaIcons.Layers, contentDescription = null, tint = ArenaCyan, modifier = Modifier.size(13.dp))
                    Text(
                        text = "THE STACK (${stackCards.size})",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ArenaCyan
                    )
                }
                Text(
                    text = "Inspect ›",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = ArenaGold,
                    modifier = Modifier.clickable { onInspectCard(topCard) }
                )
            }

            CardNameAndManaHeader(
                modifier = Modifier.fillMaxWidth(),
                horizontalGap = 6.dp,
                minNameWidth = 72.dp,
                name = {
                    Text(
                        text = topCard.name,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                mana = {
                    ManaCostPipsRow(manaCost = topCard.manaCost, pipSize = 12.dp)
                }
            )

            if (canControlTop) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HudCompactChip(
                        label = "Resolve ✓",
                        modifier = Modifier.practiceTarget(PracticeMove.RESOLVE),
                        accent = ArenaEmerald,
                        filled = true,
                        onClick = { onResolveSmart(topCard) }
                    )
                    HudCompactChip(
                        label = "Counter (GY)",
                        modifier = Modifier.practiceTarget(PracticeMove.COUNTER),
                        accent = ArenaCrimson,
                        onClick = { onMoveCard(topCard, GameZone.GRAVEYARD) }
                    )
                    HudCompactChip(
                        label = "Target →",
                        accent = ArenaGold,
                        onClick = { onTargetFromStackCard(topCard) }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HudCompactChip("→ Board", ArenaCyan, onClick = { onMoveCard(topCard, GameZone.BATTLEFIELD) })
                    HudCompactChip("Bounce", ArenaOnSurfaceVariantDark, onClick = { onMoveCard(topCard, GameZone.HAND) })
                    HudCompactChip("Exile", Color(0xFFC084FC), onClick = { onMoveCard(topCard, GameZone.EXILE) })
                    HudCompactChip("Copy", ArenaGold, onClick = { onCloneStackCard(topCard) })
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ArenaStatusPill(text = "Opponent's Spell", color = ArenaCrimson)
                    HudCompactChip("Copy Spell", ArenaGold, onClick = { onCloneStackCard(topCard) })
                }
            }

            if (lifoCards.size > 1) {
                HorizontalDivider(color = ArenaOutlineVariantDark)
                lifoCards.drop(1).take(3).forEachIndexed { idx, queued ->
                    Text(
                        text = "${lifoCards.size - 1 - idx}. ${queued.name}",
                        fontSize = 9.sp,
                        color = ArenaOnSurfaceVariantDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords -> onCardPositioned(queued.instanceId, coords) }
                            .clickable { onInspectCard(queued) }
                    )
                }
            }
        }
    }
}
