package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.omnislate.app.ui.arenaLazyHorizontalScrollbar
import com.omnislate.app.ui.theme.ArenaCardBackView
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import com.omnislate.app.ui.theme.ArenaSurfaceLowDark
import com.omnislate.app.ui.theme.LocalCardSleeveId
import com.omnislate.app.ui.verticalScrollWithIndicator

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ZoneBrowserModal(
    ownerName: String,
    zone: GameZone,
    cards: List<CardInstance>,
    viewerPlayerId: String,
    isMultiplayer: Boolean,
    readOnly: Boolean = false,
    onDismiss: (shuffleLibraryOnClose: Boolean) -> Unit,
    onMoveCard: (card: CardInstance, targetZone: GameZone, enterTapped: Boolean, shuffleImmediately: Boolean) -> Unit,
    onInspectCard: (CardInstance) -> Unit
) {
    var filterQuery by remember(zone) { mutableStateOf("") }
    var shuffleWhenClosing by remember(zone, readOnly) {
        mutableStateOf(zone == GameZone.LIBRARY && !readOnly)
    }

    val filteredCards = remember(cards, filterQuery, viewerPlayerId, isMultiplayer) {
        val trimmed = filterQuery.trim()
        if (trimmed.isEmpty()) {
            cards
        } else {
            cards.filter { card ->
                val canSee = card.canViewerSeeIdentity(viewerPlayerId, isMultiplayer)
                if (!canSee) {
                    "face-down exiled card".contains(trimmed, ignoreCase = true)
                } else {
                    card.name.contains(trimmed, ignoreCase = true) ||
                        card.typeLine.contains(trimmed, ignoreCase = true) ||
                        (card.oracleText?.contains(trimmed, ignoreCase = true) == true)
                }
            }
        }
    }

    Dialog(
        onDismissRequest = { onDismiss(shuffleWhenClosing && zone == GameZone.LIBRARY && !readOnly) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.90f),
            shape = RoundedCornerShape(18.dp),
            color = ArenaSurfaceDark,
            border = BorderStroke(1.5.dp, ArenaOutlineDark)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.width(220.dp)) {
                        Text(
                            text = "$ownerName • ${zone.displayName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${filteredCards.size} of ${cards.size} cards shown" +
                                if (readOnly) " (Read-Only)" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArenaOnSurfaceVariantDark
                        )
                    }

                    OutlinedTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        placeholder = { Text("Search name, type, or oracle text...", fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(ArenaIcons.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        trailingIcon = {
                            if (filterQuery.isNotEmpty()) {
                                IconButton(onClick = { filterQuery = "" }) {
                                    Icon(ArenaIcons.Close, contentDescription = "Clear", modifier = Modifier.size(15.dp))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    )
                }

                HorizontalDivider(color = ArenaOutlineVariantDark)

                if (filteredCards.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (cards.isEmpty()) {
                                "No cards in ${zone.displayName}."
                            } else {
                                "No cards matching \"$filterQuery\"."
                            },
                            color = ArenaOnSurfaceVariantDark
                        )
                    }
                } else {
                    val zoneRowState = rememberLazyListState()
                    LazyRow(
                        state = zoneRowState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .arenaLazyHorizontalScrollbar(zoneRowState),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        items(filteredCards, key = { it.instanceId }) { card ->
                            val canSeeIdentity = card.canViewerSeeIdentity(viewerPlayerId, isMultiplayer)
                            val canMoveCard = !readOnly && (!isMultiplayer || card.controllerId == viewerPlayerId)
                            val cardDisplayTitle = when {
                                !canSeeIdentity -> "Face-Down Exiled Card"
                                card.isFaceDown -> "Face-Down (${card.name})"
                                else -> card.name
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ArenaSurfaceContainerDark,
                                border = BorderStroke(1.dp, ArenaOutlineDark),
                                modifier = Modifier
                                    .width(158.dp)
                                    .fillMaxHeight()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp)
                                        .verticalScrollWithIndicator(rememberScrollState()),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(96.dp)
                                            .aspectRatio(0.714f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ArenaSurfaceLowDark)
                                            .combinedClickable(onClick = { onInspectCard(card) }),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val imageUri = if (canSeeIdentity) card.activeImageUri else null
                                        if (!canSeeIdentity || card.isFaceDown) {
                                            ArenaCardBackView(
                                                sleeveId = LocalCardSleeveId.current,
                                                label = "Face-Down",
                                                subLabel = if (card.zone == GameZone.EXILE) "Exile" else null,
                                                cornerRadius = 8.dp,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else CardArtwork(imageUri, cardDisplayTitle) {
                                            Text(
                                                text = card.name,
                                                fontSize = 10.sp,
                                                color = Color.White,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(6.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = cardDisplayTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = if (canSeeIdentity) card.typeLine else "Hidden Identity",
                                        fontSize = 9.sp,
                                        color = ArenaOnSurfaceVariantDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    if (canMoveCard) {
                                        InspectorChipButton(
                                            label = "→ Battlefield",
                                            accent = ArenaEmerald,
                                            filled = true,
                                            onClick = {
                                                onMoveCard(
                                                    card,
                                                    GameZone.BATTLEFIELD,
                                                    false,
                                                    zone == GameZone.LIBRARY && shuffleWhenClosing
                                                )
                                            }
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            InspectorChipButton(
                                                label = "Tapped",
                                                accent = ArenaGold,
                                                onClick = {
                                                    onMoveCard(
                                                        card,
                                                        GameZone.BATTLEFIELD,
                                                        true,
                                                        zone == GameZone.LIBRARY && shuffleWhenClosing
                                                    )
                                                }
                                            )
                                            InspectorChipButton(
                                                label = "Hand",
                                                accent = ArenaCyan,
                                                onClick = {
                                                    onMoveCard(
                                                        card,
                                                        GameZone.HAND,
                                                        false,
                                                        zone == GameZone.LIBRARY && shuffleWhenClosing
                                                    )
                                                }
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            InspectorChipButton(
                                                label = "Stack",
                                                accent = ArenaCyan,
                                                onClick = {
                                                    onMoveCard(
                                                        card,
                                                        GameZone.STACK,
                                                        false,
                                                        zone == GameZone.LIBRARY && shuffleWhenClosing
                                                    )
                                                }
                                            )
                                            InspectorChipButton(
                                                label = if (zone == GameZone.EXILE) "GY" else "Exile",
                                                accent = Color(0xFFC084FC),
                                                onClick = {
                                                    val dest = if (zone == GameZone.EXILE) GameZone.GRAVEYARD else GameZone.EXILE
                                                    onMoveCard(
                                                        card,
                                                        dest,
                                                        false,
                                                        zone == GameZone.LIBRARY && shuffleWhenClosing
                                                    )
                                                }
                                            )
                                        }
                                    } else {
                                        InspectorChipButton(
                                            label = if (canSeeIdentity) "Inspect Card" else "Hidden",
                                            accent = ArenaCyan,
                                            onClick = { onInspectCard(card) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = ArenaOutlineVariantDark)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (zone == GameZone.LIBRARY && !readOnly) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { shuffleWhenClosing = !shuffleWhenClosing }
                        ) {
                            Checkbox(
                                checked = shuffleWhenClosing,
                                onCheckedChange = { shuffleWhenClosing = it }
                            )
                            Text(
                                text = "Shuffle Library when closing",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else {
                        Spacer(Modifier.width(8.dp))
                    }

                    Button(onClick = { onDismiss(shuffleWhenClosing && zone == GameZone.LIBRARY && !readOnly) }) {
                        Text(
                            text = if (zone == GameZone.LIBRARY && shuffleWhenClosing && !readOnly) "Shuffle & Done" else "Done",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
