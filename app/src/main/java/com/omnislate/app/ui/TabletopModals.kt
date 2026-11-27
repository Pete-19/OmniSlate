package com.omnislate.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import com.omnislate.app.data.local.OracleCard
import com.omnislate.app.data.network.RoomChatMessage
import kotlinx.coroutines.delay
import com.omnislate.app.game.model.BattlefieldRow
import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameLogEntry
import com.omnislate.app.game.model.GameZone
import com.omnislate.app.game.model.LogCardRef
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.game.model.RevealedCardsEvent
import com.omnislate.app.game.model.formatMatchTimer
import com.omnislate.app.ui.theme.AppThemeId
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import com.omnislate.app.ui.theme.ArenaSurfaceHighDark
import com.omnislate.app.ui.theme.ArenaSurfaceLowDark
import com.omnislate.app.ui.theme.ArenaCardBackView
import com.omnislate.app.ui.theme.CardSleeveId
import com.omnislate.app.ui.theme.CustomThemeEditorTarget
import com.omnislate.app.ui.theme.CustomThemePaletteConfig
import com.omnislate.app.ui.theme.LocalCardSleeveId
import com.omnislate.app.ui.theme.LocalTabletopPalette
import com.omnislate.app.ui.theme.PlaymatPattern
import com.omnislate.app.ui.theme.SavedCustomThemeSlot
import com.omnislate.app.ui.theme.TabletopThemeId
import com.omnislate.app.ui.theme.ThemeAppearanceSelectorSection

internal enum class MatchToolsTab {
    DICE,
    LOG
}

@Composable
internal fun ArenaConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    confirmColor: Color = ArenaCrimson,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val tabletopPalette = LocalTabletopPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tabletopPalette.hudSurface,
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFE2E8F0)
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = confirmColor)
            ) {
                Text(
                    text = confirmLabel,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (confirmColor == ArenaGold) Color(0xFF1E1300) else Color.White
                )
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel", color = Color.White)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScryCountPromptDialog(
    librarySize: Int,
    onConfirmCount: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var customCount by remember { mutableStateOf("3") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaSurfaceDark,
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = {
            Text(
                text = "How many cards to Scry / Look at?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose X before revealing cards (${librarySize} in Library). Looking at top X will be logged.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ArenaOnSurfaceVariantDark
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 2, 3, 4, 5, 7).forEach { count ->
                        InspectorChipButton(
                            label = "Scry $count",
                            accent = ArenaCyan,
                            filled = count == 1 || count == 2 || count == 3,
                            onClick = { onConfirmCount(count.coerceAtMost(librarySize.coerceAtLeast(1))) }
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customCount,
                        onValueChange = { customCount = it.filter(Char::isDigit) },
                        label = { Text("Custom X") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val x = (customCount.toIntOrNull() ?: 1)
                                .coerceIn(1, librarySize.coerceAtLeast(1))
                            onConfirmCount(x)
                        }
                    ) {
                        Text("Look at X", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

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
                                        if (ref.imageUri != null) {
                                            AsyncImage(
                                                model = ref.imageUri,
                                                contentDescription = ref.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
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

internal enum class HandSpreadViewMode(val label: String) {
    GRID("Grid"),
    COMPACT("Compact"),
    DETAILED("Detailed"),
    LARGE("Large")
}

private fun isPermanentTypeLine(typeLine: String): Boolean {
    val lower = typeLine.lowercase()
    return lower.contains("land") ||
        lower.contains("creature") ||
        lower.contains("artifact") ||
        lower.contains("enchantment") ||
        lower.contains("planeswalker") ||
        lower.contains("battle")
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun HandSpreadModal(
    handCards: List<CardInstance>,
    viewMode: HandSpreadViewMode = HandSpreadViewMode.GRID,
    onViewModeChange: (HandSpreadViewMode) -> Unit = {},
    sortMode: HandSortMode = HandSortMode.DRAWN,
    onSortModeChange: (HandSortMode) -> Unit = {},
    onPlayCard: (card: CardInstance, targetZone: GameZone, enterTapped: Boolean, isFaceDown: Boolean, toBottom: Boolean) -> Unit,
    onRevealCard: (CardInstance) -> Unit,
    onInspectCard: (CardInstance) -> Unit,
    onDismiss: () -> Unit
) {
    val gridScrollState = rememberScrollState()
    val listState = rememberLazyListState()
    var showSortDropdown by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(18.dp),
            color = ArenaSurfaceDark,
            border = BorderStroke(1.5.dp, ArenaGold.copy(alpha = 0.7f)),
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = ArenaIcons.SpreadGrid,
                            contentDescription = null,
                            tint = ArenaGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Hand",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ArenaGold.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "${handCards.size}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ArenaGold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Compact Sort-By dropdown
                        Box {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sortMode != HandSortMode.DRAWN) {
                                    ArenaCyan.copy(alpha = 0.16f)
                                } else {
                                    ArenaSurfaceLowDark
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (sortMode != HandSortMode.DRAWN) {
                                        ArenaCyan.copy(alpha = 0.65f)
                                    } else {
                                        ArenaOutlineVariantDark
                                    }
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showSortDropdown = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Sort: ${sortMode.label}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (sortMode != HandSortMode.DRAWN) ArenaCyan else Color.White,
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = ArenaIcons.ChevronDown,
                                        contentDescription = "Sort hand",
                                        tint = if (sortMode != HandSortMode.DRAWN) ArenaCyan else ArenaOnSurfaceVariantDark,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showSortDropdown,
                                onDismissRequest = { showSortDropdown = false }
                            ) {
                                HandSortMode.entries.forEach { mode ->
                                    val isSelected = sortMode == mode
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (isSelected) "✓ ${mode.label}" else mode.label,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) ArenaCyan else Color.Unspecified
                                            )
                                        },
                                        onClick = {
                                            showSortDropdown = false
                                            onSortModeChange(mode)
                                        }
                                    )
                                }
                            }
                        }

                        // Selectable view modes: Grid, Compact, Detailed, Large
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ArenaSurfaceLowDark,
                            border = BorderStroke(1.dp, ArenaOutlineVariantDark)
                        ) {
                            Row(
                                modifier = Modifier.padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HandSpreadViewMode.entries.forEach { mode ->
                                    val selected = viewMode == mode
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (selected) ArenaGold.copy(alpha = 0.22f) else Color.Transparent,
                                        border = if (selected) BorderStroke(1.dp, ArenaGold.copy(alpha = 0.75f)) else null,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .clickable { onViewModeChange(mode) }
                                    ) {
                                        Text(
                                            text = mode.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                            color = if (selected) ArenaGold else ArenaOnSurfaceVariantDark,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("Close", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider(color = ArenaOutlineVariantDark)

                if (handCards.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Your hand is empty.", color = ArenaOnSurfaceVariantDark)
                    }
                } else {
                    when (viewMode) {
                        HandSpreadViewMode.GRID -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .verticalScrollWithIndicator(gridScrollState)
                                    .padding(end = 6.dp)
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    handCards.forEach { card ->
                                        val isPermanent = isPermanentTypeLine(card.typeLine)
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = ArenaSurfaceContainerDark,
                                            border = BorderStroke(1.dp, ArenaOutlineDark),
                                            modifier = Modifier.width(162.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                HandSpreadCardArtThumbnail(
                                                    card = card,
                                                    modifier = Modifier
                                                        .width(122.dp)
                                                        .aspectRatio(0.714f),
                                                    onClick = {
                                                        onInspectCard(card)
                                                    }
                                                )

                                                Text(
                                                    text = card.name,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )

                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (isPermanent) {
                                                        InspectorChipButton("Play", ArenaEmerald, filled = true) {
                                                            onPlayCard(card, GameZone.BATTLEFIELD, false, false, false)
                                                        }
                                                        InspectorChipButton("Tapped", ArenaGold) {
                                                            onPlayCard(card, GameZone.BATTLEFIELD, true, false, false)
                                                        }
                                                    }
                                                    InspectorChipButton(
                                                        label = if (isPermanent) "Stack" else "Cast",
                                                        accent = ArenaCyan,
                                                        filled = !isPermanent
                                                    ) {
                                                        onPlayCard(card, GameZone.STACK, false, false, false)
                                                    }
                                                    InspectorChipButton("Reveal", ArenaGold) {
                                                        onRevealCard(card)
                                                    }
                                                    InspectorChipButton("Discard", ArenaCrimson) {
                                                        onPlayCard(card, GameZone.GRAVEYARD, false, false, false)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HandSpreadViewMode.COMPACT -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .arenaLazyVerticalScrollbar(listState),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(end = 6.dp, bottom = 6.dp)
                            ) {
                                items(handCards, key = { it.instanceId }) { card ->
                                    val isPermanent = isPermanentTypeLine(card.typeLine)
                                    val ptText = if (!card.power.isNullOrBlank() && !card.toughness.isNullOrBlank()) {
                                        "${card.power}/${card.toughness}"
                                    } else {
                                        null
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = ArenaSurfaceContainerDark,
                                        border = BorderStroke(1.dp, ArenaOutlineDark),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            HandSpreadCardArtThumbnail(
                                                card = card,
                                                modifier = Modifier
                                                    .width(34.dp)
                                                    .aspectRatio(0.714f),
                                                showFallbackDetails = false,
                                                onClick = {
                                                    onInspectCard(card)
                                                }
                                            )

                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable {
                                                        onInspectCard(card)
                                                    },
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                CardNameAndManaHeader(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalGap = 8.dp,
                                                    alignManaEnd = false,
                                                    name = {
                                                        Text(
                                                            text = card.name,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = Color.White,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    mana = {
                                                        if (!card.manaCost.isNullOrBlank() || ptText != null) {
                                                            FlowRow(
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                                                itemVerticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                ManaCostPipsRow(manaCost = card.manaCost, pipSize = 14.dp)
                                                                if (ptText != null) {
                                                                    Surface(
                                                                        shape = RoundedCornerShape(5.dp),
                                                                        color = ArenaSurfaceHighDark,
                                                                        border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.45f))
                                                                    ) {
                                                                        Text(
                                                                            text = ptText,
                                                                            fontSize = 10.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = ArenaGold,
                                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                )
                                                Text(
                                                    text = card.typeLine,
                                                    fontSize = 10.5.sp,
                                                    color = ArenaOnSurfaceVariantDark,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (isPermanent) {
                                                    InspectorChipButton("Play", ArenaEmerald, filled = true) {
                                                        onPlayCard(card, GameZone.BATTLEFIELD, false, false, false)
                                                    }
                                                    InspectorChipButton("Tapped", ArenaGold) {
                                                        onPlayCard(card, GameZone.BATTLEFIELD, true, false, false)
                                                    }
                                                }
                                                InspectorChipButton(
                                                    label = if (isPermanent) "Stack" else "Cast",
                                                    accent = ArenaCyan,
                                                    filled = !isPermanent
                                                ) {
                                                    onPlayCard(card, GameZone.STACK, false, false, false)
                                                }
                                                InspectorChipButton("Reveal", ArenaGold) {
                                                    onRevealCard(card)
                                                }
                                                InspectorChipButton("Discard", ArenaCrimson) {
                                                    onPlayCard(card, GameZone.GRAVEYARD, false, false, false)
                                                }
                                                InspectorChipButton("Info", ArenaCyan) {
                                                    onInspectCard(card)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HandSpreadViewMode.DETAILED -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .arenaLazyVerticalScrollbar(listState),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(end = 6.dp, bottom = 6.dp)
                            ) {
                                items(handCards, key = { it.instanceId }) { card ->
                                    val isPermanent = isPermanentTypeLine(card.typeLine)
                                    val ptText = if (!card.power.isNullOrBlank() && !card.toughness.isNullOrBlank()) {
                                        "${card.power}/${card.toughness}"
                                    } else {
                                        null
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ArenaSurfaceContainerDark,
                                        border = BorderStroke(1.dp, ArenaOutlineDark),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            HandSpreadCardArtThumbnail(
                                                card = card,
                                                modifier = Modifier
                                                    .width(72.dp)
                                                    .aspectRatio(0.714f),
                                                onClick = {
                                                    onInspectCard(card)
                                                }
                                            )

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                CardNameAndManaHeader(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalGap = 8.dp,
                                                    name = {
                                                        Text(
                                                            text = card.name,
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = Color.White,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    mana = {
                                                        ManaCostPipsRow(manaCost = card.manaCost, pipSize = 15.dp)
                                                    }
                                                )

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = card.typeLine,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = ArenaGold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (ptText != null) {
                                                        Surface(
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = ArenaSurfaceHighDark,
                                                            border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.5f))
                                                        ) {
                                                            Text(
                                                                text = "P/T $ptText",
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = Color.White,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }

                                                if (!card.oracleText.isNullOrBlank()) {
                                                    OracleTextWithInlineMana(
                                                        oracleText = card.oracleText,
                                                        fontSize = 11.5.sp,
                                                        lineHeight = 16.sp,
                                                        textColor = Color(0xFFE2E8F0),
                                                        maxLines = 3
                                                    )
                                                }

                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                                    modifier = Modifier.padding(top = 2.dp)
                                                ) {
                                                    if (isPermanent) {
                                                        InspectorChipButton("Play", ArenaEmerald, filled = true) {
                                                            onPlayCard(card, GameZone.BATTLEFIELD, false, false, false)
                                                        }
                                                        InspectorChipButton("Play Tapped", ArenaGold) {
                                                            onPlayCard(card, GameZone.BATTLEFIELD, true, false, false)
                                                        }
                                                    }
                                                    InspectorChipButton(
                                                        label = if (isPermanent) "To Stack" else "Cast",
                                                        accent = ArenaCyan,
                                                        filled = !isPermanent
                                                    ) {
                                                        onPlayCard(card, GameZone.STACK, false, false, false)
                                                    }
                                                    InspectorChipButton("Reveal", ArenaGold) {
                                                        onRevealCard(card)
                                                    }
                                                    InspectorChipButton("Discard", ArenaCrimson) {
                                                        onPlayCard(card, GameZone.GRAVEYARD, false, false, false)
                                                    }
                                                    InspectorChipButton("Full Info", ArenaCyan) {
                                                        onInspectCard(card)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HandSpreadViewMode.LARGE -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .arenaLazyVerticalScrollbar(listState),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(end = 6.dp, bottom = 8.dp)
                            ) {
                                items(handCards, key = { it.instanceId }) { card ->
                                    val isPermanent = isPermanentTypeLine(card.typeLine)
                                    val ptText = if (!card.power.isNullOrBlank() && !card.toughness.isNullOrBlank()) {
                                        "${card.power}/${card.toughness}"
                                    } else {
                                        null
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = ArenaSurfaceContainerDark,
                                        border = BorderStroke(1.2.dp, ArenaGold.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            HandSpreadCardArtThumbnail(
                                                card = card,
                                                modifier = Modifier
                                                    .width(142.dp)
                                                    .aspectRatio(0.714f),
                                                onClick = {
                                                    onInspectCard(card)
                                                }
                                            )

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                CardNameAndManaHeader(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalGap = 8.dp,
                                                    name = {
                                                        Text(
                                                            text = card.name,
                                                            fontSize = 16.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = Color.White
                                                        )
                                                    },
                                                    mana = {
                                                        ManaCostPipsRow(manaCost = card.manaCost, pipSize = 17.dp)
                                                    }
                                                )

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = card.typeLine,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = ArenaGold
                                                    )
                                                    if (ptText != null) {
                                                        Surface(
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = ArenaSurfaceHighDark,
                                                            border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.65f))
                                                        ) {
                                                            Text(
                                                                text = "P/T $ptText",
                                                                fontSize = 11.5.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = Color.White,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }

                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = ArenaSurfaceLowDark,
                                                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Box(modifier = Modifier.padding(10.dp)) {
                                                        OracleTextWithInlineMana(
                                                            oracleText = card.oracleText,
                                                            fontSize = 13.sp,
                                                            lineHeight = 18.5.sp,
                                                            textColor = Color(0xFFF1F5F9)
                                                        )
                                                    }
                                                }

                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier.padding(top = 2.dp)
                                                ) {
                                                    if (isPermanent) {
                                                        InspectorChipButton("Play to Battlefield", ArenaEmerald, filled = true) {
                                                            onPlayCard(card, GameZone.BATTLEFIELD, false, false, false)
                                                        }
                                                        InspectorChipButton("Play Tapped", ArenaGold) {
                                                            onPlayCard(card, GameZone.BATTLEFIELD, true, false, false)
                                                        }
                                                    }
                                                    InspectorChipButton(
                                                        label = if (isPermanent) "Put on Stack" else "Cast to Stack",
                                                        accent = ArenaCyan,
                                                        filled = !isPermanent
                                                    ) {
                                                        onPlayCard(card, GameZone.STACK, false, false, false)
                                                    }
                                                    InspectorChipButton("Play Face-Down", ArenaOnSurfaceVariantDark) {
                                                        onPlayCard(card, GameZone.BATTLEFIELD, false, true, false)
                                                    }
                                                    InspectorChipButton("Reveal", ArenaGold) {
                                                        onRevealCard(card)
                                                    }
                                                    InspectorChipButton("Library Top", ArenaCyan) {
                                                        onPlayCard(card, GameZone.LIBRARY, false, false, false)
                                                    }
                                                    InspectorChipButton("Library Bottom", ArenaCyan) {
                                                        onPlayCard(card, GameZone.LIBRARY, false, false, true)
                                                    }
                                                    InspectorChipButton("Discard", ArenaCrimson) {
                                                        onPlayCard(card, GameZone.GRAVEYARD, false, false, false)
                                                    }
                                                    InspectorChipButton("Exile", ArenaCrimson) {
                                                        onPlayCard(card, GameZone.EXILE, false, false, false)
                                                    }
                                                    InspectorChipButton("Inspect Card", ArenaCyan) {
                                                        onInspectCard(card)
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HandSpreadCardArtThumbnail(
    card: CardInstance,
    modifier: Modifier = Modifier,
    showFallbackDetails: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ArenaSurfaceLowDark)
            .border(1.dp, ArenaOutlineVariantDark, RoundedCornerShape(8.dp))
            .combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val uri = card.activeImageUri ?: card.imageUri
        if (uri != null) {
            AsyncImage(
                model = uri,
                contentDescription = card.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (showFallbackDetails) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = card.name,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                ManaCostPipsRow(manaCost = card.manaCost, pipSize = 13.dp)
                Text(
                    text = card.typeLine,
                    fontSize = 9.sp,
                    color = ArenaOnSurfaceVariantDark,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Text(
                text = card.name.take(2).uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ArenaGold
            )
        }
    }
}

internal data class TokenPreset(
    val name: String,
    val typeLine: String,
    val power: String?,
    val toughness: String?,
    val oracleText: String,
    val accent: Color
)

private val COMMON_TOKEN_PRESETS = listOf(
    TokenPreset(
        name = "Treasure",
        typeLine = "Token Artifact — Treasure",
        power = null,
        toughness = null,
        oracleText = "{T}, Sacrifice this artifact: Add one mana of any color.",
        accent = ArenaGold
    ),
    TokenPreset(
        name = "Clue",
        typeLine = "Token Artifact — Clue",
        power = null,
        toughness = null,
        oracleText = "{2}, Sacrifice this artifact: Draw a card.",
        accent = ArenaCyan
    ),
    TokenPreset(
        name = "Food",
        typeLine = "Token Artifact — Food",
        power = null,
        toughness = null,
        oracleText = "{2}, {T}, Sacrifice this artifact: You gain 3 life.",
        accent = ArenaEmerald
    ),
    TokenPreset(
        name = "Blood",
        typeLine = "Token Artifact — Blood",
        power = null,
        toughness = null,
        oracleText = "{1}, {T}, Discard a card, Sacrifice this artifact: Draw a card.",
        accent = ArenaCrimson
    ),
    TokenPreset(
        name = "Map",
        typeLine = "Token Artifact — Map",
        power = null,
        toughness = null,
        oracleText = "{1}, {T}, Sacrifice this artifact: Target creature you control explores. Activate only as a sorcery.",
        accent = ArenaCyan
    ),
    TokenPreset(
        name = "Soldier",
        typeLine = "Token Creature — Soldier",
        power = "1",
        toughness = "1",
        oracleText = "",
        accent = Color(0xFFFDE68A)
    ),
    TokenPreset(
        name = "Spirit",
        typeLine = "Token Creature — Spirit",
        power = "1",
        toughness = "1",
        oracleText = "Flying",
        accent = Color(0xFFBAE6FD)
    ),
    TokenPreset(
        name = "Goblin",
        typeLine = "Token Creature — Goblin",
        power = "1",
        toughness = "1",
        oracleText = "",
        accent = ArenaCrimson
    ),
    TokenPreset(
        name = "Zombie",
        typeLine = "Token Creature — Zombie",
        power = "2",
        toughness = "2",
        oracleText = "",
        accent = Color(0xFFC084FC)
    ),
    TokenPreset(
        name = "Beast",
        typeLine = "Token Creature — Beast",
        power = "3",
        toughness = "3",
        oracleText = "",
        accent = ArenaEmerald
    ),
    TokenPreset(
        name = "Angel",
        typeLine = "Token Creature — Angel",
        power = "4",
        toughness = "4",
        oracleText = "Flying, vigilance",
        accent = ArenaGold
    ),
    TokenPreset(
        name = "Copy Token",
        typeLine = "Token Creature — Shapeshifter",
        power = "0",
        toughness = "0",
        oracleText = "Token copy of a permanent or spell.",
        accent = ArenaCyan
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CardInspectorSheet(
    card: CardInstance,
    siblingCards: List<CardInstance> = listOf(card),
    onSelectCard: (CardInstance) -> Unit = {},
    players: List<PlayerState>,
    viewerPlayerId: String,
    isMultiplayer: Boolean,
    ownerRevealsTopCard: Boolean = false,
    isTopOfLibrary: Boolean = false,
    hasAttachedArrows: Boolean,
    attachedHostName: String?,
    alignment: Alignment,
    onDismiss: () -> Unit,
    onReadCard: () -> Unit,
    onToggleTap: () -> Unit,
    onStartTargetingFromCard: () -> Unit,
    onRemoveArrowsFromCard: () -> Unit,
    onStartAttachFromCard: () -> Unit,
    onDetachCard: () -> Unit,
    onModifyCounter: (String, Int) -> Unit,
    onAdjustTempPt: (Int, Int, Boolean) -> Unit,
    onToggleDoesNotUntap: () -> Unit,
    onSetAnnotation: (String?) -> Unit,
    onTransformOrFlip: (toggleFaceDown: Boolean) -> Unit,
    onCloneCard: () -> Unit,
    onSpawnLinkedToken: () -> Unit,
    onToggleRow: () -> Unit,
    onGiveControlTo: (String) -> Unit,
    onRequestControl: () -> Unit = {},
    onRevealCard: () -> Unit = {},
    onMoveToZone: (targetZone: GameZone, enterTapped: Boolean, toBottom: Boolean, isFaceDown: Boolean, libraryOffset: Int?) -> Unit
) {
    val activeSiblings = remember(siblingCards, card.instanceId) {
        if (siblingCards.any { it.instanceId == card.instanceId }) siblingCards else listOf(card)
    }
    val currentIndex = remember(activeSiblings, card.instanceId) {
        activeSiblings.indexOfFirst { it.instanceId == card.instanceId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = currentIndex) { activeSiblings.size }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(currentIndex) {
        if (pagerState.currentPage != currentIndex && currentIndex in activeSiblings.indices) {
            pagerState.scrollToPage(currentIndex)
        }
    }
    LaunchedEffect(pagerState.currentPage) {
        val target = activeSiblings.getOrNull(pagerState.currentPage)
        if (target != null && target.instanceId != card.instanceId) {
            onSelectCard(target)
        }
    }

    val canSeeIdentity = card.canViewerSeeIdentity(
        viewerPlayerId = viewerPlayerId,
        isMultiplayer = isMultiplayer,
        ownerRevealsTopCard = ownerRevealsTopCard,
        isTopOfLibrary = isTopOfLibrary
    )
    val canControlCard = !isMultiplayer || card.controllerId == viewerPlayerId
    val maskedTitle = if (card.zone == GameZone.BATTLEFIELD) {
        "Face-Down Permanent"
    } else {
        "Face-Down Exiled Card"
    }
    val displayTitle = when {
        !canSeeIdentity -> maskedTitle
        card.isFaceDown -> "Face-Down (${card.name})"
        else -> card.name
    }

    var noteDraft by remember(card.instanceId, card.annotation) {
        mutableStateOf(card.annotation.orEmpty())
    }
    var customCounterName by remember(card.instanceId) { mutableStateOf("") }
    var showNoteEditor by remember(card.instanceId) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            ) { onDismiss() }
            .padding(8.dp)
    ) {
        Surface(
            modifier = Modifier
                .align(alignment)
                .widthIn(min = 530.dp, max = 660.dp)
                .fillMaxWidth(0.78f)
                .fillMaxHeight(0.96f)
                .clickable(
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                ) { /* consume tap inside inspector sheet */ },
            shape = RoundedCornerShape(18.dp),
            color = ArenaSurfaceDark.copy(alpha = 0.98f),
            border = BorderStroke(1.5.dp, ArenaCyan.copy(alpha = 0.65f)),
            shadowElevation = 16.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left Column: High-Res Card Art (with HorizontalPager swipe) + Core Status + Oracle Text Preview
                Column(
                    modifier = Modifier
                        .width(152.dp)
                        .fillMaxHeight()
                        .verticalScrollWithIndicator(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        pageSpacing = 8.dp,
                        modifier = Modifier
                            .width(142.dp)
                            .aspectRatio(0.714f)
                    ) { pageIdx ->
                        val pageCard = activeSiblings.getOrElse(pageIdx) { card }
                        val pageCanSee = pageCard.canViewerSeeIdentity(
                            viewerPlayerId = viewerPlayerId,
                            isMultiplayer = isMultiplayer,
                            ownerRevealsTopCard = ownerRevealsTopCard,
                            isTopOfLibrary = isTopOfLibrary && pageCard.instanceId == card.instanceId
                        )
                        val previewUri = if (pageCanSee) {
                            if (pageCard.isFaceDown) pageCard.imageUri else pageCard.activeImageUri
                        } else {
                            null
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ArenaSurfaceHighDark)
                                .border(
                                    width = 1.dp,
                                    color = if (pageCard.isToken && pageCanSee) ArenaGold else ArenaOutlineDark,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .then(
                                    if (pageCanSee) Modifier.clickable(onClick = onReadCard) else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!pageCanSee || pageCard.isFaceDown) {
                                ArenaCardBackView(
                                    sleeveId = LocalCardSleeveId.current,
                                    label = if (!pageCanSee) maskedTitle else "Face-Down Card",
                                    subLabel = if (pageCard.isFaceDown && pageCard.zone == GameZone.BATTLEFIELD) {
                                        "2/2 Creature"
                                    } else {
                                        "Hidden Identity"
                                    },
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (previewUri != null) {
                                AsyncImage(
                                    model = previewUri,
                                    contentDescription = pageCard.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = pageCard.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        textAlign = TextAlign.Center
                                    )
                                    ManaCostPipsRow(manaCost = pageCard.manaCost, pipSize = 14.dp)
                                    Text(
                                        text = pageCard.typeLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ArenaOnSurfaceVariantDark,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        if (canSeeIdentity && !card.isFaceDown) {
                            ManaCostPipsRow(manaCost = card.manaCost, pipSize = 14.dp)
                        }
                        card.formattedPowerToughness()?.let { pt ->
                            ArenaStatusPill(text = pt, color = ArenaGold)
                        }
                    }

                    if (canSeeIdentity) {
                        FilledTonalButton(
                            onClick = onReadCard,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Eye,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("Oracle Text", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (canSeeIdentity && !card.oracleText.isNullOrBlank() && !card.isFaceDown) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ArenaSurfaceLowDark,
                            border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OracleTextWithInlineMana(
                                oracleText = card.oracleText,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                textColor = Color(0xFFE2E8F0),
                                modifier = Modifier.padding(6.dp)
                            )
                        }
                    }
                }

                // Right Column: Sticky Header (with inline pager control tucked between zone tag and Close) + Scrollable Card Inspector Controls
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ArenaStatusPill(text = card.zone.displayName, color = ArenaCyan)
                            if (!canControlCard) {
                                ArenaStatusPill(text = "Opponent Read-Only", color = ArenaGold, icon = ArenaIcons.Lock)
                            }
                            if (card.doesNotUntap) {
                                ArenaStatusPill(text = "No Untap", color = ArenaCrimson, icon = ArenaIcons.Lock)
                            }
                        }

                        if (activeSiblings.size > 1) {
                            ArenaInlinePagerControl(
                                currentIndex = pagerState.currentPage,
                                totalCount = activeSiblings.size,
                                accentColor = ArenaCyan,
                                onSelectPage = { page ->
                                    val clamped = page.coerceIn(0, activeSiblings.size - 1)
                                    onSelectCard(activeSiblings[clamped])
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(clamped)
                                    }
                                }
                            )
                        }

                        InspectorChipButton(
                            label = "Close ✕",
                            accent = ArenaOnSurfaceVariantDark,
                            onClick = onDismiss
                        )
                    }

                    HorizontalDivider(color = ArenaOutlineVariantDark)

                    val controlsScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScrollWithIndicator(controlsScrollState)
                            .padding(end = 6.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!canControlCard) {
                            if (!card.annotation.isNullOrBlank()) {
                                ArenaStatusPill(text = "Note: ${card.annotation}", color = ArenaGold)
                            }
                            if (card.zone == GameZone.BATTLEFIELD && card.counters.isNotEmpty()) {
                                InspectorSectionLabel("ACTIVE COUNTERS")
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    card.counters.forEach { (type, value) ->
                                        ArenaStatusPill(text = "$type: $value", color = ArenaCyan)
                                    }
                                }
                            }
                            if (!canSeeIdentity) {
                                Text(
                                    text = "This card is face-down. Its name, mana cost, and rules text are hidden.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ArenaOnSurfaceVariantDark
                                )
                            }
                            if (card.zone == GameZone.BATTLEFIELD ||
                                (canSeeIdentity && card.zone != GameZone.LIBRARY && card.zone != GameZone.HAND)
                            ) {
                                InspectorSectionLabel("LEGAL MULTIPLAYER ACTIONS")
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (card.zone == GameZone.BATTLEFIELD) {
                                        InspectorChipButton(
                                            label = "Request Control (Steal)",
                                            accent = ArenaGold,
                                            filled = true,
                                            onClick = onRequestControl
                                        )
                                    }
                                    if (canSeeIdentity && card.zone != GameZone.LIBRARY && card.zone != GameZone.HAND) {
                                        InspectorChipButton(
                                            label = "Clone Copy (To Your Board)",
                                            accent = ArenaCyan,
                                            onClick = onCloneCard
                                        )
                                    }
                                    if (hasAttachedArrows) {
                                        InspectorChipButton(
                                            label = "Clear Arrows",
                                            accent = ArenaCrimson,
                                            onClick = onRemoveArrowsFromCard
                                        )
                                    }
                                }
                            }
                        } else {
                            InspectorSectionLabel(
                                if (card.zone == GameZone.BATTLEFIELD) "BOARD & COMBAT" else "PLAY & CARD ACTIONS"
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (card.zone == GameZone.BATTLEFIELD) {
                                    InspectorChipButton(
                                        label = if (card.isTapped) "Untap" else "Tap",
                                        accent = ArenaGold,
                                        onClick = onToggleTap
                                    )
                                    InspectorChipButton(
                                        label = "Target →",
                                        accent = ArenaCrimson,
                                        onClick = onStartTargetingFromCard
                                    )
                                    if (hasAttachedArrows) {
                                        InspectorChipButton(
                                            label = "Clear Arrows",
                                            accent = ArenaCrimson,
                                            onClick = onRemoveArrowsFromCard
                                        )
                                    }
                                    InspectorChipButton(
                                        label = if (attachedHostName != null) "Re-Attach →" else "Attach To →",
                                        accent = ArenaCyan,
                                        onClick = onStartAttachFromCard
                                    )
                                    if (card.attachedToCardId != null) {
                                        InspectorChipButton(
                                            label = "Unattach",
                                            accent = ArenaGold,
                                            onClick = onDetachCard
                                        )
                                    }
                                    InspectorChipButton(
                                        label = if (card.doesNotUntap) "Unlock Untap" else "Do Not Untap",
                                        accent = if (card.doesNotUntap) ArenaEmerald else ArenaOnSurfaceVariantDark,
                                        onClick = onToggleDoesNotUntap
                                    )
                                    InspectorChipButton(
                                        label = if (card.row == BattlefieldRow.FRONTLINE) "→ Backline" else "→ Frontline",
                                        accent = ArenaOnSurfaceVariantDark,
                                        onClick = onToggleRow
                                    )
                                } else {
                                    InspectorChipButton(
                                        label = "Play to Board",
                                        accent = ArenaEmerald,
                                        filled = true,
                                        onClick = { onMoveToZone(GameZone.BATTLEFIELD, false, false, false, null) }
                                    )
                                    InspectorChipButton(
                                        label = "Play Tapped",
                                        accent = ArenaGold,
                                        onClick = { onMoveToZone(GameZone.BATTLEFIELD, true, false, false, null) }
                                    )
                                    if (card.zone != GameZone.STACK) {
                                        InspectorChipButton(
                                            label = "Cast to Stack",
                                            accent = ArenaCyan,
                                            onClick = { onMoveToZone(GameZone.STACK, false, false, false, null) }
                                        )
                                    }
                                    InspectorChipButton(
                                        label = "Play Face-Down",
                                        accent = ArenaOnSurfaceVariantDark,
                                        onClick = { onMoveToZone(GameZone.BATTLEFIELD, false, false, true, null) }
                                    )
                                }

                                if (card.zone == GameZone.HAND || card.zone == GameZone.LIBRARY || card.isFaceDown) {
                                    InspectorChipButton(
                                        label = "Reveal Card",
                                        accent = ArenaGold,
                                        onClick = onRevealCard
                                    )
                                }
                                if (card.zone == GameZone.BATTLEFIELD) {
                                    InspectorChipButton(
                                        label = "Clone Copy",
                                        accent = ArenaCyan,
                                        onClick = onCloneCard
                                    )
                                }
                                InspectorChipButton(
                                    label = "+ Linked Token",
                                    accent = ArenaGold,
                                    onClick = onSpawnLinkedToken
                                )
                                if (card.backImageUri != null) {
                                    InspectorChipButton(
                                        label = "Transform DFC",
                                        accent = ArenaGold,
                                        onClick = { onTransformOrFlip(false) }
                                    )
                                }
                                if (card.zone == GameZone.BATTLEFIELD || card.isFaceDown) {
                                    InspectorChipButton(
                                        label = if (card.isFaceDown) "Turn Face-Up" else "Turn Face-Down",
                                        accent = ArenaOnSurfaceVariantDark,
                                        onClick = { onTransformOrFlip(true) }
                                    )
                                }
                            }

                            if (card.zone == GameZone.BATTLEFIELD) {
                                InspectorSectionLabel("COUNTERS & TEMP P/T (EOT)")

                                // 1. Permanent P/T Counters
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ArenaSurfaceLowDark,
                                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 6.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Permanent P/T Counters",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = ArenaEmerald
                                            )
                                            val permP = card.permanentPowerCounters
                                            val permT = card.permanentToughnessCounters
                                            val permPSign = if (permP >= 0) "+$permP" else "$permP"
                                            val permTSign = if (permT >= 0) "+$permT" else "$permT"
                                            ArenaStatusPill(
                                                text = "Perm: $permPSign/$permTSign",
                                                color = when {
                                                    permP > 0 || permT > 0 -> ArenaEmerald
                                                    permP < 0 || permT < 0 -> ArenaCrimson
                                                    else -> ArenaOnSurfaceVariantDark
                                                }
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                InspectorChipButton("+1/+1 Ctr", ArenaEmerald, modifier = Modifier.weight(1f)) {
                                                    onModifyCounter("+1/+1", 1)
                                                }
                                                InspectorChipButton("+1/+0 Ctr", ArenaGold, modifier = Modifier.weight(1f)) {
                                                    onModifyCounter("+1/+0", 1)
                                                }
                                                InspectorChipButton("+0/+1 Ctr", ArenaCyan, modifier = Modifier.weight(1f)) {
                                                    onModifyCounter("+0/+1", 1)
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                InspectorChipButton("−1/−1 Ctr", ArenaCrimson, modifier = Modifier.weight(1f)) {
                                                    onModifyCounter("-1/-1", 1)
                                                }
                                                InspectorChipButton("−1/+0 Ctr", ArenaCrimson, modifier = Modifier.weight(1f)) {
                                                    onModifyCounter("-1/+0", 1)
                                                }
                                                InspectorChipButton("+0/−1 Ctr", ArenaCrimson, modifier = Modifier.weight(1f)) {
                                                    onModifyCounter("+0/-1", 1)
                                                }
                                            }
                                        }
                                    }
                                }

                                // 2. Temporary EOT P/T (Pump)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ArenaSurfaceLowDark,
                                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 6.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        val pSign = if (card.powerMod >= 0) "+${card.powerMod}" else "${card.powerMod}"
                                        val tSign = if (card.toughnessMod >= 0) "+${card.toughnessMod}" else "${card.toughnessMod}"
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Temp EOT Pump (Until End of Turn)",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = ArenaGold
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                ArenaStatusPill(
                                                    text = "EOT: $pSign/$tSign",
                                                    color = when {
                                                        card.powerMod > 0 || card.toughnessMod > 0 -> ArenaGold
                                                        card.powerMod < 0 || card.toughnessMod < 0 -> ArenaCrimson
                                                        else -> ArenaOnSurfaceVariantDark
                                                    }
                                                )
                                                if (card.powerMod != 0 || card.toughnessMod != 0) {
                                                    InspectorChipButton("Reset", ArenaOnSurfaceVariantDark) {
                                                        onAdjustTempPt(0, 0, true)
                                                    }
                                                }
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                InspectorChipButton("+1/+1", ArenaEmerald, modifier = Modifier.weight(1f)) {
                                                    onAdjustTempPt(1, 1, false)
                                                }
                                                InspectorChipButton("+1/+0", ArenaGold, modifier = Modifier.weight(1f)) {
                                                    onAdjustTempPt(1, 0, false)
                                                }
                                                InspectorChipButton("+0/+1", ArenaCyan, modifier = Modifier.weight(1f)) {
                                                    onAdjustTempPt(0, 1, false)
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                InspectorChipButton("−1/−1", ArenaCrimson, modifier = Modifier.weight(1f)) {
                                                    onAdjustTempPt(-1, -1, false)
                                                }
                                                InspectorChipButton("−1/+0", ArenaCrimson, modifier = Modifier.weight(1f)) {
                                                    onAdjustTempPt(-1, 0, false)
                                                }
                                                InspectorChipButton("+0/−1", ArenaCrimson, modifier = Modifier.weight(1f)) {
                                                    onAdjustTempPt(0, -1, false)
                                                }
                                            }
                                        }
                                    }
                                }

                                // 3. Other Counters & Board Label
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ArenaSurfaceLowDark,
                                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 6.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Other Counters & Label",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ArenaCyan
                                        )
                                        val presetOtherCounters = listOf(
                                            "Loyalty" to ArenaGold,
                                            "Charge" to ArenaCyan,
                                            "Stun" to ArenaCrimson,
                                            "Shield" to ArenaEmerald
                                        )
                                        val ptCounterKeys = setOf("+1/+1", "-1/-1", "+1/+0", "-1/+0", "+0/+1", "+0/-1")
                                        val presetNames = presetOtherCounters.map { it.first }.toSet()
                                        val customOtherCounters = card.counters.entries.filter { (type, value) ->
                                            value > 0 && type !in ptCounterKeys && type !in presetNames
                                        }

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            presetOtherCounters.forEach { (name, color) ->
                                                InspectorSplitCounterPill(
                                                    label = name,
                                                    count = card.counters[name] ?: 0,
                                                    accent = color,
                                                    onDecrement = { onModifyCounter(name, -1) },
                                                    onIncrement = { onModifyCounter(name, 1) }
                                                )
                                            }
                                            customOtherCounters.forEach { (type, value) ->
                                                InspectorSplitCounterPill(
                                                    label = type,
                                                    count = value,
                                                    accent = ArenaCyan,
                                                    onDecrement = { onModifyCounter(type, -1) },
                                                    onIncrement = { onModifyCounter(type, 1) }
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            InspectorChipButton(
                                                label = if (card.annotation.isNullOrBlank()) "Set Note / Label..." else "Note: ${card.annotation}",
                                                accent = ArenaGold,
                                                onClick = { showNoteEditor = !showNoteEditor }
                                            )
                                            OutlinedTextField(
                                                value = customCounterName,
                                                onValueChange = { customCounterName = it },
                                                placeholder = { Text("Custom ctr", fontSize = 10.sp) },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (customCounterName.isNotBlank()) {
                                                InspectorChipButton("+1", ArenaCyan, filled = true) {
                                                    val trimmed = customCounterName.trim()
                                                    val normalized = presetOtherCounters
                                                        .firstOrNull { it.first.equals(trimmed, ignoreCase = true) }
                                                        ?.first ?: trimmed
                                                    onModifyCounter(normalized, 1)
                                                    customCounterName = ""
                                                }
                                            }
                                        }

                                        if (showNoteEditor) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedTextField(
                                                    value = noteDraft,
                                                    onValueChange = { noteDraft = it },
                                                    placeholder = { Text("Annotation (e.g. Chosen type, Ring-bearer, Suspect)", fontSize = 10.sp) },
                                                    singleLine = true,
                                                    textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                InspectorChipButton("Save", ArenaEmerald, filled = true) {
                                                    onSetAnnotation(noteDraft)
                                                    showNoteEditor = false
                                                }
                                                if (!card.annotation.isNullOrBlank()) {
                                                    InspectorChipButton("Clear", ArenaCrimson) {
                                                        noteDraft = ""
                                                        onSetAnnotation(null)
                                                        showNoteEditor = false
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            InspectorSectionLabel("MOVE TO ZONE / TUCK")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (card.zone != GameZone.GRAVEYARD) {
                                    InspectorChipButton("Graveyard", ArenaOnSurfaceVariantDark) {
                                        onMoveToZone(GameZone.GRAVEYARD, false, false, false, null)
                                    }
                                }
                                if (card.zone != GameZone.EXILE || card.isFaceDown) {
                                    InspectorChipButton("Exile", Color(0xFFC084FC)) {
                                        onMoveToZone(GameZone.EXILE, false, false, false, null)
                                    }
                                }
                                if (card.zone != GameZone.EXILE || !card.isFaceDown) {
                                    InspectorChipButton("Exile Face-Down", Color(0xFFC084FC)) {
                                        onMoveToZone(GameZone.EXILE, false, false, true, null)
                                    }
                                }
                                if (card.zone != GameZone.HAND) {
                                    InspectorChipButton("Hand", ArenaCyan) {
                                        onMoveToZone(GameZone.HAND, false, false, false, null)
                                    }
                                }
                                InspectorChipButton("Lib Top", ArenaGold) {
                                    onMoveToZone(GameZone.LIBRARY, false, false, false, 0)
                                }
                                InspectorChipButton("Lib Bottom", ArenaGold) {
                                    onMoveToZone(GameZone.LIBRARY, false, true, false, null)
                                }
                                InspectorChipButton("Lib 2nd", ArenaOnSurfaceVariantDark) {
                                    onMoveToZone(GameZone.LIBRARY, false, false, false, 1)
                                }
                                InspectorChipButton("Lib 3rd", ArenaOnSurfaceVariantDark) {
                                    onMoveToZone(GameZone.LIBRARY, false, false, false, 2)
                                }
                                if (card.zone != GameZone.COMMAND) {
                                    InspectorChipButton("Command", ArenaGold) {
                                        onMoveToZone(GameZone.COMMAND, false, false, false, null)
                                    }
                                }
                                if (card.zone != GameZone.SIDEBOARD) {
                                    InspectorChipButton("Sideboard", ArenaEmerald) {
                                        onMoveToZone(GameZone.SIDEBOARD, false, false, false, null)
                                    }
                                }
                            }

                            val otherSeats = players.filter { it.playerId != card.controllerId }
                            if (card.zone == GameZone.BATTLEFIELD && otherSeats.isNotEmpty()) {
                                InspectorSectionLabel("CHANGE CONTROLLER (STEAL / DONATE)")
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    otherSeats.forEach { seat ->
                                        InspectorChipButton(
                                            label = "Give to ${seat.name}",
                                            accent = ArenaCyan,
                                            onClick = { onGiveControlTo(seat.playerId) }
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

@Composable
private fun InspectorSplitCounterPill(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val view = LocalView.current
    val minusFlash = remember { Animatable(0f) }
    val plusFlash = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    val isActive = count > 0
    val canDecrement = count > 0
    val anyFlash = maxOf(minusFlash.value, plusFlash.value)

    val leftBg = ArenaCrimson.copy(
        alpha = ((if (canDecrement) 0.16f else 0.05f) + 0.34f * minusFlash.value).coerceIn(0f, 1f)
    )
    val rightBg = accent.copy(
        alpha = ((if (isActive) 0.26f else 0.14f) + 0.34f * plusFlash.value).coerceIn(0f, 1f)
    )
    val borderColor = if (anyFlash > 0.2f) {
        Color.White.copy(alpha = (0.55f + 0.4f * anyFlash).coerceIn(0f, 1f))
    } else {
        accent.copy(alpha = if (isActive) 0.85f else 0.45f)
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = ArenaSurfaceContainerDark,
        border = BorderStroke(
            width = if (isActive || anyFlash > 0.1f) 1.25.dp else 1.dp,
            color = borderColor
        ),
        modifier = modifier
            .graphicsLayer {
                val scale = 1f - (0.03f * anyFlash)
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(999.dp))
    ) {
        Box(contentAlignment = Alignment.Center) {
            // Half-and-half background and tap targets (left = −1, right = +1)
            Row(modifier = Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(leftBg)
                        .clickable(enabled = canDecrement) {
                            performArenaClickHaptic(view)
                            coroutineScope.launch {
                                minusFlash.snapTo(1f)
                                minusFlash.animateTo(0f, animationSpec = tween(durationMillis = 220))
                            }
                            onDecrement()
                        }
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(rightBg)
                        .clickable {
                            performArenaClickHaptic(view)
                            coroutineScope.launch {
                                plusFlash.snapTo(1f)
                                plusFlash.animateTo(0f, animationSpec = tween(durationMillis = 220))
                            }
                            onIncrement()
                        }
                )
            }

            // Foreground symbols + counter name/count
            Row(
                modifier = Modifier
                    .widthIn(min = 96.dp)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "−",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (canDecrement) ArenaCrimson else ArenaOnSurfaceVariantDark.copy(alpha = 0.4f)
                )
                Text(
                    text = if (isActive) "$label $count" else label,
                    fontSize = 10.sp,
                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                    color = if (isActive) Color.White else accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Text(
                    text = "+",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isActive) Color.White else accent
                )
            }
        }
    }
}

@Composable
private fun InspectorSectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 9.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.8.sp,
        color = ArenaOnSurfaceVariantDark
    )
}

@Composable
private fun InspectorChipButton(
    label: String,
    accent: Color,
    filled: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val flashAlpha = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    val baseBg = if (filled) accent.copy(alpha = 0.25f) else ArenaSurfaceContainerDark
    val activeBg = baseBg.copy(
        red = (baseBg.red + 0.35f * flashAlpha.value).coerceIn(0f, 1f),
        green = (baseBg.green + 0.35f * flashAlpha.value).coerceIn(0f, 1f),
        blue = (baseBg.blue + 0.35f * flashAlpha.value).coerceIn(0f, 1f),
        alpha = (baseBg.alpha + 0.45f * flashAlpha.value).coerceIn(0f, 1f)
    )
    val borderAlpha = ((if (filled) 0.8f else 0.45f) + 0.5f * flashAlpha.value).coerceIn(0f, 1f)

    Surface(
        onClick = {
            performArenaClickHaptic(view)
            coroutineScope.launch {
                flashAlpha.snapTo(1f)
                flashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 220))
            }
            onClick()
        },
        modifier = modifier.graphicsLayer {
            val scale = 1f - (0.04f * flashAlpha.value)
            scaleX = scale
            scaleY = scale
        },
        shape = RoundedCornerShape(8.dp),
        color = activeBg,
        border = BorderStroke(
            width = if (flashAlpha.value > 0.1f) 1.5.dp else 1.dp,
            color = if (flashAlpha.value > 0.2f) Color.White.copy(alpha = borderAlpha) else accent.copy(alpha = borderAlpha)
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (filled || flashAlpha.value > 0.2f) Color.White else accent,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TokenCreatorModal(
    players: List<PlayerState>,
    defaultControllerId: String,
    onSearchTokens: suspend (String) -> List<OracleCard> = { emptyList() },
    onSpawnOracleToken: (
        controllerId: String,
        tokenCard: OracleCard,
        count: Int,
        enterTapped: Boolean
    ) -> Unit = { _, _, _, _ -> },
    onCreateTokens: (
        controllerId: String,
        name: String,
        typeLine: String,
        power: String?,
        toughness: String?,
        oracleText: String?,
        count: Int,
        enterTapped: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedControllerId by remember { mutableStateOf(defaultControllerId) }
    var customName by remember { mutableStateOf("Spirit") }
    var customType by remember { mutableStateOf("Token Creature — Spirit") }
    var customPower by remember { mutableStateOf("1") }
    var customToughness by remember { mutableStateOf("1") }
    var customText by remember { mutableStateOf("Flying") }
    var quantity by remember { mutableIntStateOf(1) }
    var enterTapped by remember { mutableStateOf(false) }

    var showTokenSearch by remember { mutableStateOf(false) }
    var tokenSearchQuery by remember { mutableStateOf("") }
    var tokenSearchResults by remember { mutableStateOf<List<OracleCard>>(emptyList()) }
    var isSearchingTokens by remember { mutableStateOf(false) }
    var searchNonce by remember { mutableIntStateOf(0) }
    val searchListState = rememberLazyListState()

    LaunchedEffect(showTokenSearch, tokenSearchQuery, searchNonce) {
        if (!showTokenSearch) return@LaunchedEffect
        isSearchingTokens = true
        if (tokenSearchQuery.isNotBlank()) {
            delay(180L)
        }
        tokenSearchResults = runCatching { onSearchTokens(tokenSearchQuery) }.getOrDefault(emptyList())
        isSearchingTokens = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(18.dp),
            color = ArenaSurfaceDark,
            border = BorderStroke(1.5.dp, ArenaGold.copy(alpha = 0.6f))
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
                        Icon(
                            imageVector = if (showTokenSearch) ArenaIcons.Search else ArenaIcons.Sparkles,
                            contentDescription = null,
                            tint = if (showTokenSearch) ArenaCyan else ArenaGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = if (showTokenSearch) "Search Actual Tokens" else "Create Tokens",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = if (showTokenSearch) {
                                    "Search official MTG tokens & emblems — tap any card to spawn ×$quantity"
                                } else {
                                    "Tap a preset, search official tokens, or customize below"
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
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (showTokenSearch) ArenaCyan.copy(alpha = 0.22f) else ArenaSurfaceContainerDark,
                            border = BorderStroke(
                                1.dp,
                                if (showTokenSearch) ArenaCyan else ArenaCyan.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { showTokenSearch = !showTokenSearch }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (showTokenSearch) ArenaIcons.Sparkles else ArenaIcons.Search,
                                    contentDescription = null,
                                    tint = if (showTokenSearch) ArenaGold else ArenaCyan,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (showTokenSearch) "Presets & Custom" else "Search Tokens",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (showTokenSearch) ArenaGold else ArenaCyan
                                )
                            }
                        }
                        listOf(1, 2, 3, 5).forEach { countOption ->
                            ArenaStatusPill(
                                text = "×$countOption",
                                color = if (quantity == countOption) ArenaGold else ArenaOnSurfaceVariantDark,
                                onClick = { quantity = countOption }
                            )
                        }
                        ArenaStatusPill(
                            text = if (enterTapped) "Tapped ✓" else "Untapped",
                            color = if (enterTapped) ArenaGold else ArenaOnSurfaceVariantDark,
                            onClick = { enterTapped = !enterTapped }
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(ArenaIcons.Close, contentDescription = "Close", tint = ArenaOnSurfaceVariantDark)
                        }
                    }
                }

                if (players.size > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("For Seat:", fontSize = 11.sp, color = ArenaOnSurfaceVariantDark)
                        players.forEach { seat ->
                            ArenaStatusPill(
                                text = seat.name,
                                color = if (seat.playerId == selectedControllerId) ArenaCyan else ArenaOnSurfaceVariantDark,
                                onClick = { selectedControllerId = seat.playerId }
                            )
                        }
                    }
                }

                HorizontalDivider(color = ArenaOutlineVariantDark)

                if (showTokenSearch) {
                    // Real MTG Token & Emblem Search View
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = tokenSearchQuery,
                                onValueChange = { tokenSearchQuery = it },
                                placeholder = {
                                    Text(
                                        text = "Search tokens (e.g. Treasure, 4/4 Angel, Spirit, Zombie, Emblem)...",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = ArenaIcons.Search,
                                        contentDescription = null,
                                        tint = ArenaCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = if (tokenSearchQuery.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { tokenSearchQuery = "" }) {
                                            Icon(
                                                imageVector = ArenaIcons.Close,
                                                contentDescription = "Clear search",
                                                tint = ArenaOnSurfaceVariantDark,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                } else null,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { searchNonce++ }),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { searchNonce++ },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArenaCyan,
                                    contentColor = Color(0xFF041420)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(50.dp)
                            ) {
                                Icon(
                                    imageVector = ArenaIcons.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Search", fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        if (isSearchingTokens && tokenSearchResults.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = ArenaCyan
                                    )
                                    Text(
                                        text = "Searching official tokens...",
                                        color = ArenaOnSurfaceVariantDark,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        } else if (tokenSearchResults.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (tokenSearchQuery.isBlank()) {
                                        "Type a token name above and tap Search to find official tokens."
                                    } else {
                                        "No tokens matched \"$tokenSearchQuery\". Try another name, type, or P/T (e.g. \"1/1 Spirit\")."
                                    },
                                    color = ArenaOnSurfaceVariantDark,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            val pairedRows = remember(tokenSearchResults) {
                                tokenSearchResults.chunked(2)
                            }
                            LazyColumn(
                                state = searchListState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .arenaLazyVerticalScrollbar(searchListState),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(pairedRows, key = { row -> row.joinToString("_") { it.oracleId } }) { rowCards ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowCards.forEach { tokenCard ->
                                            val ptBadge = if (!tokenCard.power.isNullOrBlank() && !tokenCard.toughness.isNullOrBlank()) {
                                                "${tokenCard.power}/${tokenCard.toughness}"
                                            } else {
                                                null
                                            }
                                            Surface(
                                                onClick = {
                                                    onSpawnOracleToken(
                                                        selectedControllerId,
                                                        tokenCard,
                                                        quantity,
                                                        enterTapped
                                                    )
                                                    onDismiss()
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = ArenaSurfaceContainerDark,
                                                border = BorderStroke(1.dp, ArenaCyan.copy(alpha = 0.42f)),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(8.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (!tokenCard.imageUriNormal.isNullOrBlank()) {
                                                        AsyncImage(
                                                            model = tokenCard.imageUriNormal,
                                                            contentDescription = tokenCard.name,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .width(46.dp)
                                                                .height(64.dp)
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .border(
                                                                    0.8.dp,
                                                                    ArenaOutlineDark,
                                                                    RoundedCornerShape(6.dp)
                                                                )
                                                        )
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .width(46.dp)
                                                                .height(64.dp)
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(ArenaSurfaceLowDark)
                                                                .border(
                                                                    0.8.dp,
                                                                    ArenaOutlineDark,
                                                                    RoundedCornerShape(6.dp)
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = ArenaIcons.Sparkles,
                                                                contentDescription = null,
                                                                tint = ArenaGold,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }

                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = tokenCard.name,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = Color.White,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            if (ptBadge != null) {
                                                                ArenaStatusPill(
                                                                    text = ptBadge,
                                                                    color = ArenaGold,
                                                                    monospace = true
                                                                )
                                                            }
                                                        }
                                                        Text(
                                                            text = tokenCard.typeLine,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = ArenaCyan,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (!tokenCard.oracleText.isNullOrBlank()) {
                                                            Text(
                                                                text = tokenCard.oracleText.replace("\n", " • "),
                                                                fontSize = 9.5.sp,
                                                                color = ArenaOnSurfaceVariantDark,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (rowCards.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.55f)
                                .fillMaxHeight()
                                .verticalScrollWithIndicator(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            InspectorSectionLabel("QUICK PRESETS (SPAWNS ×$quantity)")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                COMMON_TOKEN_PRESETS.forEach { preset ->
                                    val ptLabel = if (preset.power != null && preset.toughness != null) {
                                        " (${preset.power}/${preset.toughness})"
                                    } else {
                                        ""
                                    }
                                    Surface(
                                        onClick = {
                                            onCreateTokens(
                                                selectedControllerId,
                                                preset.name,
                                                preset.typeLine,
                                                preset.power,
                                                preset.toughness,
                                                preset.oracleText.ifBlank { null },
                                                quantity,
                                                enterTapped
                                            )
                                            onDismiss()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = ArenaSurfaceContainerDark,
                                        border = BorderStroke(1.dp, preset.accent.copy(alpha = 0.5f))
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = "${preset.name}$ptLabel",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = preset.accent
                                            )
                                            Text(
                                                text = preset.typeLine.removePrefix("Token "),
                                                fontSize = 9.sp,
                                                color = ArenaOnSurfaceVariantDark
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .weight(0.45f)
                                .fillMaxHeight(),
                            shape = RoundedCornerShape(12.dp),
                            color = ArenaSurfaceLowDark,
                            border = BorderStroke(1.dp, ArenaOutlineVariantDark)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp)
                                    .verticalScrollWithIndicator(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                InspectorSectionLabel("CUSTOM TOKEN")
                                OutlinedTextField(
                                    value = customName,
                                    onValueChange = { customName = it },
                                    label = { Text("Token Name", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = customType,
                                    onValueChange = { customType = it },
                                    label = { Text("Type Line", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = customPower,
                                        onValueChange = { customPower = it },
                                        label = { Text("Power", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = customToughness,
                                        onValueChange = { customToughness = it },
                                        label = { Text("Toughness", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = customText,
                                    onValueChange = { customText = it },
                                    label = { Text("Abilities / Oracle Text", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        onCreateTokens(
                                            selectedControllerId,
                                            customName,
                                            customType,
                                            customPower.takeIf { it.isNotBlank() },
                                            customToughness.takeIf { it.isNotBlank() },
                                            customText.takeIf { it.isNotBlank() },
                                            quantity,
                                            enterTapped
                                        )
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Spawn ×$quantity Custom Token", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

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
                                        if (uri != null) {
                                            AsyncImage(
                                                model = uri,
                                                contentDescription = card.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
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
                                        } else if (imageUri != null) {
                                            AsyncImage(
                                                model = imageUri,
                                                contentDescription = cardDisplayTitle,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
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

internal data class CommanderDamageSourceEntry(
    val damageKey: String,
    val displayLabel: String,
    val subtitle: String,
    val accent: Color,
    val legacyKey: String? = null
)

@Composable
internal fun PlayerCountersAndCommanderModal(
    player: PlayerState,
    playerCommanders: List<String> = emptyList(),
    commanderDamageSources: List<CommanderDamageSourceEntry>,
    readOnly: Boolean = false,
    onPoisonDelta: (Int) -> Unit,
    onEnergyDelta: (Int) -> Unit,
    onExperienceDelta: (Int) -> Unit,
    onCommanderCastDelta: (commanderKey: String?, delta: Int) -> Unit,
    onStormDelta: (Int) -> Unit,
    onCommanderDamageDelta: (String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val tabletopPalette = LocalTabletopPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = tabletopPalette.hudSurface,
            border = BorderStroke(1.5.dp, tabletopPalette.accentPrimary.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 680.dp)
                .fillMaxHeight(0.90f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${player.name} — Counters & Commander Damage",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (readOnly) {
                            ArenaStatusPill(text = "Read-Only", color = ArenaGold, icon = ArenaIcons.Lock)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(ArenaIcons.Close, contentDescription = "Close", tint = ArenaOnSurfaceVariantDark)
                    }
                }

                HorizontalDivider(color = ArenaOutlineVariantDark)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScrollWithIndicator(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CounterAdjustRow(
                        label = "Poison Counters",
                        subtitle = if (player.poisonCounters >= 10) "10+ LETHAL" else "10 counters = lethal",
                        value = player.poisonCounters,
                        accent = if (player.poisonCounters >= 10) ArenaCrimson else ArenaEmerald,
                        readOnly = readOnly,
                        onDelta = onPoisonDelta
                    )

                    if (playerCommanders.size >= 2) {
                        // Separate cast tax tracker per Partner / Background commander
                        playerCommanders.forEach { cmdName ->
                            val casts = player.castCountForCommander(cmdName, isSingleCommander = false)
                            CounterAdjustRow(
                                label = "$cmdName — Cast Tax",
                                subtitle = "+${casts * 2} generic mana to recast from Command Zone",
                                value = casts,
                                accent = ArenaGold,
                                readOnly = readOnly,
                                onDelta = { delta -> onCommanderCastDelta(cmdName, delta) }
                            )
                        }
                    } else {
                        val singleCmd = playerCommanders.firstOrNull()
                        val casts = if (singleCmd != null) {
                            player.castCountForCommander(singleCmd, isSingleCommander = true)
                        } else {
                            player.commanderCastCount
                        }
                        CounterAdjustRow(
                            label = if (singleCmd != null) "Commander Cast Tax ($singleCmd)" else "Commander Cast Tax",
                            subtitle = "+${casts * 2} generic mana to recast from Command Zone",
                            value = casts,
                            accent = ArenaGold,
                            readOnly = readOnly,
                            onDelta = { delta -> onCommanderCastDelta(singleCmd, delta) }
                        )
                    }

                    CounterAdjustRow(
                        label = "Energy Counters {E}",
                        subtitle = "Spend on energy abilities",
                        value = player.energyCounters,
                        accent = ArenaCyan,
                        readOnly = readOnly,
                        onDelta = onEnergyDelta
                    )
                    CounterAdjustRow(
                        label = "Experience Counters",
                        subtitle = "Persists on player across turns",
                        value = player.experienceCounters,
                        accent = Color(0xFFC084FC),
                        readOnly = readOnly,
                        onDelta = onExperienceDelta
                    )
                    CounterAdjustRow(
                        label = "Storm Count",
                        subtitle = "Spells cast this turn (resets on turn pass)",
                        value = player.stormCount,
                        accent = ArenaCrimson,
                        readOnly = readOnly,
                        onDelta = onStormDelta
                    )

                    HorizontalDivider(color = ArenaOutlineVariantDark)

                    Text(
                        text = "COMMANDER DAMAGE RECEIVED (21 PER COMMANDER = LETHAL • ADJUSTS LIFE)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ArenaOnSurfaceVariantDark
                    )
                    commanderDamageSources.forEach { source ->
                        val currentDamage = player.commanderDamageReceived[source.damageKey]
                            ?: source.legacyKey?.let { player.commanderDamageReceived[it] }
                            ?: 0
                        CounterAdjustRow(
                            label = source.displayLabel,
                            subtitle = if (currentDamage >= 21) {
                                "${source.subtitle} • 21+ LETHAL"
                            } else {
                                source.subtitle
                            },
                            value = currentDamage,
                            accent = if (currentDamage >= 21) ArenaCrimson else source.accent,
                            readOnly = readOnly,
                            onDelta = { delta -> onCommanderDamageDelta(source.damageKey, delta) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp)
                    ) {
                        Text("Done", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CounterAdjustRow(
    label: String,
    value: Int,
    accent: Color,
    subtitle: String? = null,
    readOnly: Boolean = false,
    onDelta: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ArenaSurfaceContainerDark,
        border = BorderStroke(1.dp, ArenaOutlineVariantDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    fontSize = 13.5.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = if (subtitle.contains("LETHAL", ignoreCase = true)) {
                            ArenaCrimson
                        } else {
                            ArenaOnSurfaceVariantDark
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!readOnly) {
                    InspectorChipButton("−1", ArenaCrimson) { onDelta(-1) }
                }
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.widthIn(min = 24.dp),
                    textAlign = TextAlign.Center
                )
                if (!readOnly) {
                    InspectorChipButton("+1", ArenaEmerald) { onDelta(1) }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReadCardOracleDialog(
    card: CardInstance,
    cards: List<CardInstance> = listOf(card),
    initialIndex: Int = 0,
    maskIdentity: Boolean = false,
    isCardMasked: ((CardInstance) -> Boolean)? = null,
    onPageChanged: (CardInstance) -> Unit = {},
    onDismiss: () -> Unit
) {
    val activeCards = remember(cards, card.instanceId) {
        if (cards.isNotEmpty()) cards else listOf(card)
    }
    val safeInitial = remember(activeCards, initialIndex, card.instanceId) {
        val byId = activeCards.indexOfFirst { it.instanceId == card.instanceId }
        if (byId >= 0) byId else initialIndex.coerceIn(0, (activeCards.size - 1).coerceAtLeast(0))
    }
    val pagerState = rememberPagerState(initialPage = safeInitial) { activeCards.size }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage, activeCards.size) {
        val current = activeCards.getOrNull(pagerState.currentPage)
        if (current != null) {
            onPageChanged(current)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.94f),
            shape = RoundedCornerShape(18.dp),
            color = ArenaSurfaceDark,
            border = BorderStroke(1.5.dp, ArenaGold.copy(alpha = 0.75f)),
            shadowElevation = 20.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalPager(
                    state = pagerState,
                    pageSpacing = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { pageIndex ->
                    val pageCard = activeCards.getOrElse(pageIndex) { card }
                    val masked = isCardMasked?.invoke(pageCard) ?: maskIdentity
                    val headerManaSymbols = remember(pageCard.manaCost, masked) {
                        if (masked) emptyList() else parseManaSymbols(pageCard.manaCost)
                    }

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val artUri = if (masked) null else (pageCard.activeImageUri ?: pageCard.imageUri)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(0.714f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ArenaSurfaceHighDark)
                                .border(1.5.dp, ArenaGold.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (masked) {
                                ArenaCardBackView(
                                    sleeveId = LocalCardSleeveId.current,
                                    label = "Face-Down Card",
                                    subLabel = "Hidden Identity",
                                    cornerRadius = 12.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (artUri != null) {
                                AsyncImage(
                                    model = artUri,
                                    contentDescription = pageCard.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = pageCard.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = pageCard.typeLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ArenaOnSurfaceVariantDark,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CardNameAndManaHeader(
                                    modifier = Modifier.weight(1f),
                                    horizontalGap = 10.dp,
                                    alignManaEnd = false,
                                    name = {
                                        Text(
                                            text = if (masked) "Face-Down Card" else pageCard.name,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                    },
                                    mana = {
                                        if (headerManaSymbols.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                headerManaSymbols.forEach { symbol ->
                                                    ManaSymbolPip(symbol = symbol, size = 24.dp)
                                                }
                                            }
                                        }
                                    }
                                )

                                if (activeCards.size > 1) {
                                    ArenaInlinePagerControl(
                                        currentIndex = pagerState.currentPage,
                                        totalCount = activeCards.size,
                                        accentColor = ArenaGold,
                                        onSelectPage = { page ->
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(page.coerceIn(0, activeCards.size - 1))
                                            }
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                }

                                Button(
                                    onClick = onDismiss,
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Text("Close", fontWeight = FontWeight.Bold)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (masked) "Hidden Identity" else pageCard.typeLine,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ArenaCyan,
                                    modifier = Modifier.weight(1f)
                                )
                                pageCard.formattedPowerToughness()?.let { pt ->
                                    ArenaStatusPill(text = "P/T $pt", color = ArenaGold)
                                }
                            }

                            HorizontalDivider(color = ArenaOutlineVariantDark)

                            val oracleScrollState = rememberScrollState()
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ArenaSurfaceLowDark,
                                border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScrollWithIndicator(oracleScrollState)
                                        .padding(14.dp)
                                ) {
                                    OracleTextWithInlineMana(
                                        oracleText = if (masked) {
                                            "This card is face-down. Its rules text is hidden."
                                        } else if (pageCard.oracleText.isNullOrBlank()) {
                                            "(No rules text)"
                                        } else {
                                            pageCard.oracleText
                                        },
                                        fontSize = 16.sp,
                                        lineHeight = 24.sp,
                                        textColor = Color(0xFFF8FAFC)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MatchToolsAndLogModal(
    selectedTab: MatchToolsTab,
    onSelectTab: (MatchToolsTab) -> Unit,
    localPlayer: PlayerState,
    opponentPlayer: PlayerState,
    allPlayers: List<PlayerState> = listOf(localPlayer, opponentPlayer),
    isMultiplayer: Boolean = false,
    matchElapsedSeconds: Long = 0L,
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
                            text = "⏱ ${formatMatchTimer(matchElapsedSeconds)}",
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

@Composable
internal fun TabletopThemePickerModal(
    selectedMenuTheme: AppThemeId,
    selectedTabletopTheme: TabletopThemeId,
    customThemeColors: CustomThemePaletteConfig,
    selectedCardSleeve: CardSleeveId = CardSleeveId.CLASSIC_ARCANE,
    savedCustomThemes: List<SavedCustomThemeSlot> = emptyList(),
    activeDeckThemeNotice: String? = null,
    customPlaymatPath: String?,
    playmatDimAlpha: Float,
    playmatStatusMessage: String?,
    commanderBackdropUri: String? = null,
    onSelectMenuTheme: (AppThemeId) -> Unit,
    onSelectTabletopTheme: (TabletopThemeId) -> Unit,
    onSelectPlaymatPattern: (PlaymatPattern?) -> Unit = {},
    onPlaymatPatternIntensityChange: (Float) -> Unit = {},
    onSelectCardSleeve: (CardSleeveId) -> Unit = {},
    onUpdateCustomThemeColors: (CustomThemeEditorTarget, CustomThemePaletteConfig) -> Unit,
    onSaveCustomThemeSlot: (String, CustomThemePaletteConfig) -> Unit = { _, _ -> },
    onDeleteCustomThemeSlot: (String) -> Unit = {},
    onPickCustomPlaymatPhoto: () -> Unit,
    onClearCustomPlaymatPhoto: () -> Unit,
    onPlaymatDimAlphaChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val tabletopPalette = LocalTabletopPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = tabletopPalette.hudSurface.copy(alpha = 0.96f),
            border = BorderStroke(1.5.dp, tabletopPalette.accentPrimary.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 680.dp)
                .fillMaxHeight(0.88f)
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Sparkles,
                            contentDescription = null,
                            tint = tabletopPalette.accentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Playmat, Sleeves & Theme",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "Changes preview live on the battlefield behind this window",
                                fontSize = 11.sp,
                                color = tabletopPalette.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Close,
                            contentDescription = "Close",
                            tint = tabletopPalette.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = tabletopPalette.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScrollWithIndicator(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ThemeAppearanceSelectorSection(
                        selectedMenuTheme = selectedMenuTheme,
                        selectedTabletopTheme = selectedTabletopTheme,
                        customPlaymatPath = customPlaymatPath,
                        playmatDimAlpha = playmatDimAlpha,
                        playmatStatusMessage = playmatStatusMessage,
                        customThemeColors = customThemeColors,
                        commanderBackdropUri = commanderBackdropUri,
                        selectedCardSleeve = selectedCardSleeve,
                        onSelectCardSleeve = onSelectCardSleeve,
                        playmatPatternOverride = PlaymatPattern.fromNullableStoredName(
                            customThemeColors.playmatPatternOverride
                        ),
                        onSelectPlaymatPattern = onSelectPlaymatPattern,
                        playmatPatternIntensity = customThemeColors.playmatPatternIntensity,
                        onPlaymatPatternIntensityChange = onPlaymatPatternIntensityChange,
                        savedCustomThemes = savedCustomThemes,
                        onSaveCustomThemeSlot = onSaveCustomThemeSlot,
                        onDeleteCustomThemeSlot = onDeleteCustomThemeSlot,
                        activeDeckThemeNotice = activeDeckThemeNotice,
                        onSelectMenuTheme = onSelectMenuTheme,
                        onSelectTabletopTheme = onSelectTabletopTheme,
                        onUpdateCustomThemeColors = onUpdateCustomThemeColors,
                        onPickCustomPlaymatPhoto = onPickCustomPlaymatPhoto,
                        onClearCustomPlaymatPhoto = onClearCustomPlaymatPhoto,
                        onPlaymatDimAlphaChange = onPlaymatDimAlphaChange,
                        compact = true
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tabletopPalette.accentPrimary,
                            contentColor = Color(0xFF140E00)
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Done",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

private val QuickMatchChatMessages = listOf(
    "In response!",
    "Resolves",
    "Pass turn",
    "No blocks",
    "Thinking...",
    "Trigger!",
    "Hold on a sec",
    "Good game!"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MatchChatModal(
    chatMessages: List<RoomChatMessage>,
    localPlayer: PlayerState,
    allPlayers: List<PlayerState>,
    onSendMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var messageDraft by remember { mutableStateOf("") }
    var isHistoryExpanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val tabletopPalette = LocalTabletopPalette.current

    val seatColorById = remember(allPlayers) {
        allPlayers.associate { it.playerId to seatAccentColor(it.seatColorIndex) }
    }
    val seatColorByName = remember(allPlayers) {
        allPlayers.associate { it.name to seatAccentColor(it.seatColorIndex) }
    }

    val displayedMessages = remember(chatMessages, isHistoryExpanded) {
        if (isHistoryExpanded) chatMessages else chatMessages.takeLast(3)
    }
    val hiddenOlderCount = (chatMessages.size - displayedMessages.size).coerceAtLeast(0)

    LaunchedEffect(displayedMessages.size, isHistoryExpanded) {
        if (displayedMessages.isNotEmpty()) {
            listState.animateScrollToItem(displayedMessages.lastIndex)
        }
    }

    fun submitDraft() {
        val trimmed = messageDraft.trim()
        if (trimmed.isNotEmpty()) {
            onSendMessage(trimmed)
            messageDraft = ""
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = tabletopPalette.hudSurface,
            border = BorderStroke(1.2.dp, tabletopPalette.accentSecondary.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 560.dp)
                .fillMaxHeight(if (isHistoryExpanded) 0.90f else 0.78f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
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
                            imageVector = ArenaIcons.Chat,
                            contentDescription = null,
                            tint = tabletopPalette.accentSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Table Chat",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        if (chatMessages.isNotEmpty()) {
                            ArenaStatusPill(
                                text = "${chatMessages.size}",
                                color = tabletopPalette.accentSecondary,
                                monospace = true
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (chatMessages.size > 3) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = tabletopPalette.accentSecondary.copy(alpha = 0.16f),
                                border = BorderStroke(
                                    1.dp,
                                    tabletopPalette.accentSecondary.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { isHistoryExpanded = !isHistoryExpanded }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (isHistoryExpanded) {
                                            "Compact"
                                        } else {
                                            "Expand (+$hiddenOlderCount)"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tabletopPalette.accentSecondary
                                    )
                                    Icon(
                                        imageVector = if (isHistoryExpanded) ArenaIcons.ChevronUp else ArenaIcons.ChevronDown,
                                        contentDescription = null,
                                        tint = tabletopPalette.accentSecondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = ArenaIcons.Close,
                                contentDescription = "Close chat",
                                tint = ArenaOnSurfaceVariantDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Quick Messages Strip (1-tap instant table communication)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    QuickMatchChatMessages.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ArenaSurfaceContainerDark,
                            border = BorderStroke(
                                1.dp,
                                tabletopPalette.accentPrimary.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onSendMessage(preset) }
                        ) {
                            Text(
                                text = preset,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Short (expandable) previous messages list
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ArenaSurfaceLowDark,
                    border = BorderStroke(1.dp, ArenaOutlineVariantDark),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .heightIn(min = 76.dp)
                ) {
                    if (displayedMessages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No messages yet — tap a quick message above or type below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ArenaOnSurfaceVariantDark,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .arenaLazyVerticalScrollbar(listState)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (!isHistoryExpanded && hiddenOlderCount > 0) {
                                item(key = "expand_older_banner") {
                                    Text(
                                        text = "Show $hiddenOlderCount earlier message${if (hiddenOlderCount == 1) "" else "s"} ▾",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tabletopPalette.accentSecondary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { isHistoryExpanded = true }
                                            .padding(vertical = 2.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            items(displayedMessages, key = { it.id }) { msg ->
                                val isMine = msg.senderSeatId == localPlayer.playerId ||
                                    (msg.senderSeatId == null && msg.senderName == localPlayer.name)
                                val senderColor = when {
                                    msg.isSystemEvent -> ArenaGold
                                    msg.senderSeatId != null -> seatColorById[msg.senderSeatId] ?: ArenaCyan
                                    else -> seatColorByName[msg.senderName]
                                        ?: if (isMine) ArenaCyan else ArenaCrimson
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isMine) {
                                        tabletopPalette.accentSecondary.copy(alpha = 0.12f)
                                    } else {
                                        ArenaSurfaceContainerDark
                                    },
                                    border = BorderStroke(
                                        0.8.dp,
                                        if (isMine) {
                                            tabletopPalette.accentSecondary.copy(alpha = 0.35f)
                                        } else {
                                            ArenaOutlineVariantDark
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(senderColor)
                                        )
                                        Text(
                                            text = msg.matchElapsedSeconds?.let {
                                                "[${formatMatchTimer(it)}]"
                                            } ?: "[Lobby]",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = ArenaOnSurfaceVariantDark,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "${msg.senderName}:",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = senderColor,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = msg.text,
                                            fontSize = 12.sp,
                                            color = Color.White,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Input box + Send button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = messageDraft,
                        onValueChange = { messageDraft = it.take(180) },
                        placeholder = {
                            Text(
                                text = "Type a message...",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitDraft() }),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { submitDraft() },
                        enabled = messageDraft.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tabletopPalette.accentSecondary,
                            contentColor = Color(0xFF041420)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text(
                            text = "Send",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
