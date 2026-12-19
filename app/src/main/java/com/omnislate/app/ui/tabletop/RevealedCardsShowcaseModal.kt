package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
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
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.LogCardRef
import com.omnislate.app.game.model.RevealedCardsEvent
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.arenaLazyHorizontalScrollbar
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import com.omnislate.app.ui.theme.ArenaSurfaceLowDark
import com.omnislate.app.ui.verticalScrollWithIndicator

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun RevealedCardsShowcaseModal(
    revealEvent: RevealedCardsEvent,
    onInspectCard: (LogCardRef) -> Unit,
    canControlCards: Boolean = false,
    onKeepOnTop: (LogCardRef) -> Unit = {},
    onPutOnBottom: (LogCardRef) -> Unit = {},
    onMoveCard: (LogCardRef, GameZone, Boolean) -> Unit = { _, _, _ -> },
    onSendAllToTop: ((List<LogCardRef>) -> Unit)? = null,
    onSendAllToBottom: ((List<LogCardRef>) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var resolvedIds by remember(revealEvent) { mutableStateOf(emptySet<String>()) }
    val remainingCards = remember(revealEvent.cards, resolvedIds) {
        revealEvent.cards.filter { it.instanceId !in resolvedIds }
    }

    LaunchedEffect(remainingCards.isEmpty(), revealEvent.cards.isNotEmpty(), resolvedIds.isNotEmpty()) {
        if (canControlCards && revealEvent.cards.isNotEmpty() && resolvedIds.isNotEmpty() && remainingCards.isEmpty()) {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(18.dp),
            color = ArenaSurfaceDark,
            border = BorderStroke(1.5.dp, ArenaGold.copy(alpha = 0.75f)),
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Eye,
                            contentDescription = null,
                            tint = ArenaGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "${revealEvent.revealerName} — ${revealEvent.title}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = if (canControlCards) {
                                    "${remainingCards.size} card(s) remaining • Tap card to inspect, or choose destination below"
                                } else {
                                    "${revealEvent.cards.size} card(s) revealed • Tap any card to inspect & swipe"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = ArenaOnSurfaceVariantDark
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (canControlCards && remainingCards.isNotEmpty()) {
                            if (onSendAllToTop != null) {
                                InspectorChipButton(
                                    label = "↑ All Top",
                                    accent = ArenaEmerald,
                                    filled = true,
                                    onClick = {
                                        onSendAllToTop(remainingCards)
                                        onDismiss()
                                    }
                                )
                            }
                            if (onSendAllToBottom != null) {
                                InspectorChipButton(
                                    label = "↓ All Bot",
                                    accent = ArenaGold,
                                    filled = true,
                                    onClick = {
                                        onSendAllToBottom(remainingCards)
                                        onDismiss()
                                    }
                                )
                            }
                        }

                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = ArenaGold),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(
                                text = if (canControlCards) "Done" else "Got It",
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1E1300)
                            )
                        }
                    }
                }

                HorizontalDivider(color = ArenaOutlineVariantDark)

                if (remainingCards.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (revealEvent.cards.isEmpty()) {
                                "${revealEvent.revealerName} revealed an empty zone."
                            } else {
                                "All revealed cards resolved."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ArenaOnSurfaceVariantDark
                        )
                    }
                } else {
                    val revealRowState = rememberLazyListState()
                    LazyRow(
                        state = revealRowState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .arenaLazyHorizontalScrollbar(revealRowState),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        items(remainingCards, key = { it.instanceId }) { ref ->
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
                                            .combinedClickable(onClick = { onInspectCard(ref) }),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CardArtwork(ref.imageUri, ref.name) {
                                            Text(
                                                text = ref.name,
                                                fontSize = 10.sp,
                                                color = Color.White,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(6.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = ref.name,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                    if (canControlCards) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            InspectorChipButton("↑ Top", ArenaGold) {
                                                onKeepOnTop(ref)
                                                resolvedIds = resolvedIds + ref.instanceId
                                            }
                                            InspectorChipButton("↓ Bot", ArenaCyan) {
                                                onPutOnBottom(ref)
                                                resolvedIds = resolvedIds + ref.instanceId
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            InspectorChipButton("GY", ArenaCrimson) {
                                                onMoveCard(ref, GameZone.GRAVEYARD, false)
                                                resolvedIds = resolvedIds + ref.instanceId
                                            }
                                            InspectorChipButton("Hand", ArenaEmerald) {
                                                onMoveCard(ref, GameZone.HAND, false)
                                                resolvedIds = resolvedIds + ref.instanceId
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            InspectorChipButton("Play", ArenaEmerald) {
                                                onMoveCard(ref, GameZone.BATTLEFIELD, false)
                                                resolvedIds = resolvedIds + ref.instanceId
                                            }
                                            InspectorChipButton("Exile", Color(0xFFC084FC)) {
                                                onMoveCard(ref, GameZone.EXILE, false)
                                                resolvedIds = resolvedIds + ref.instanceId
                                            }
                                        }
                                        InspectorChipButton("Exile FD", Color(0xFFC084FC)) {
                                            onMoveCard(ref, GameZone.EXILE, true)
                                            resolvedIds = resolvedIds + ref.instanceId
                                        }
                                    } else {
                                        Text(
                                            text = ref.typeLine,
                                            fontSize = 9.5.sp,
                                            color = ArenaCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
