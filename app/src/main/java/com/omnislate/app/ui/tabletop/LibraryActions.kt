package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.omnislate.app.ui.ArenaStatusPill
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VisualScrySurveilModal(
    scryCards: List<CardInstance>,
    totalLibrarySize: Int,
    initialChosenCount: Int,
    onKeepOnTop: (CardInstance) -> Unit,
    onPutOnBottom: (CardInstance) -> Unit,
    onMoveCard: (CardInstance, GameZone, Boolean) -> Unit,
    onInspectCard: (CardInstance) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(18.dp),
            color = ArenaSurfaceDark,
            border = BorderStroke(1.5.dp, ArenaCyan.copy(alpha = 0.6f))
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
                    Column {
                        Text(
                            text = "Scry / Surveil — Locked to Top $initialChosenCount (${scryCards.size} remaining)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "Library has $totalLibrarySize cards remaining (#1 is very top)",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArenaOnSurfaceVariantDark
                        )
                    }

                    Button(onClick = onDismiss, modifier = Modifier.height(32.dp)) {
                        Text("Done", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = ArenaOutlineVariantDark)

                if (scryCards.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("All scried cards resolved.", color = ArenaOnSurfaceVariantDark)
                    }
                } else {
                    val scryRowState = rememberLazyListState()
                    LazyRow(
                        state = scryRowState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .arenaLazyHorizontalScrollbar(scryRowState),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        items(scryCards.size, key = { scryCards[it].instanceId }) { index ->
                            val card = scryCards[index]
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
                                    ArenaStatusPill(
                                        text = if (index == 0) "#1 (Top)" else "#${index + 1} from Top",
                                        color = if (index == 0) ArenaGold else ArenaCyan
                                    )

                                    Box(
                                        modifier = Modifier
                                            .width(96.dp)
                                            .aspectRatio(0.714f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ArenaSurfaceLowDark)
                                            .combinedClickable(onClick = { onInspectCard(card) }),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val uri = card.activeImageUri ?: card.imageUri
                                        CardArtwork(uri, card.name) {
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
                                        text = card.name,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        InspectorChipButton("↑ Top", ArenaGold) { onKeepOnTop(card) }
                                        InspectorChipButton("↓ Bot", ArenaCyan) { onPutOnBottom(card) }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        InspectorChipButton("Surveil GY", ArenaCrimson) {
                                            onMoveCard(card, GameZone.GRAVEYARD, false)
                                        }
                                        InspectorChipButton("Hand", ArenaEmerald) {
                                            onMoveCard(card, GameZone.HAND, false)
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        InspectorChipButton("Play", ArenaEmerald) {
                                            onMoveCard(card, GameZone.BATTLEFIELD, false)
                                        }
                                        InspectorChipButton("Exile", Color(0xFFC084FC)) {
                                            onMoveCard(card, GameZone.EXILE, false)
                                        }
                                    }
                                    InspectorChipButton("Exile FD", Color(0xFFC084FC)) {
                                        onMoveCard(card, GameZone.EXILE, true)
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
internal fun LibraryBatchActionModal(
    onDrawCount: (Int) -> Unit,
    onMillCount: (Int) -> Unit,
    onExileTopCount: (count: Int, isFaceDown: Boolean) -> Unit,
    onRevealTopCount: (count: Int) -> Unit = {},
    onMulliganTo: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var customX by remember { mutableStateOf("2") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaSurfaceDark,
        title = {
            Text(
                text = "Library Batch Actions (Draw / Mill / Exile / Reveal)",
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScrollWithIndicator(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                InspectorSectionLabel("QUICK DRAW")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 2, 3, 5, 7).forEach { n ->
                        InspectorChipButton("Draw $n", ArenaCyan) { onDrawCount(n) }
                    }
                }
                InspectorSectionLabel("QUICK MILL")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 2, 3, 5, 10).forEach { n ->
                        InspectorChipButton("Mill $n", ArenaCrimson) { onMillCount(n) }
                    }
                }
                InspectorSectionLabel("REVEAL TOP X (CHOOSE WHERE TO SEND EACH CARD)")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 2, 3, 5).forEach { n ->
                        InspectorChipButton("Reveal $n", ArenaEmerald) {
                            onRevealTopCount(n)
                        }
                    }
                }
                InspectorSectionLabel("EXILE TOP X (FACE-UP)")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 2, 3, 5).forEach { n ->
                        InspectorChipButton("Exile $n", Color(0xFFC084FC)) { onExileTopCount(n, false) }
                    }
                }
                InspectorSectionLabel("EXILE TOP X (FACE-DOWN)")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 2, 3, 5).forEach { n ->
                        InspectorChipButton("Exile $n FD", ArenaGold) { onExileTopCount(n, true) }
                    }
                }
                InspectorSectionLabel("CUSTOM X")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customX,
                        onValueChange = { customX = it.filter(Char::isDigit) },
                        label = { Text("X") },
                        singleLine = true,
                        modifier = Modifier.width(86.dp)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val parsedX = customX.toIntOrNull()?.coerceAtLeast(1) ?: 1
                        InspectorChipButton("Draw X", ArenaCyan, filled = true) { onDrawCount(parsedX) }
                        InspectorChipButton("Mill X", ArenaCrimson, filled = true) { onMillCount(parsedX) }
                        InspectorChipButton("Reveal X", ArenaEmerald, filled = true) {
                            onRevealTopCount(parsedX)
                        }
                        InspectorChipButton("Exile X", Color(0xFFC084FC), filled = true) {
                            onExileTopCount(parsedX, false)
                        }
                        InspectorChipButton("Exile X FD", ArenaGold, filled = true) {
                            onExileTopCount(parsedX, true)
                        }
                    }
                }
                InspectorSectionLabel("MULLIGAN (SHUFFLE HAND + DRAW)")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(7, 6, 5, 4).forEach { n ->
                        InspectorChipButton("Mull to $n", ArenaGold) { onMulliganTo(n) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
