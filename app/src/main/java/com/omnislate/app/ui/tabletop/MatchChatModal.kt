package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnislate.app.data.network.RoomChatMessage
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.game.model.formatMatchTimer
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.arenaLazyVerticalScrollbar
import com.omnislate.app.ui.seatAccentColor
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceLowDark
import com.omnislate.app.ui.theme.LocalTabletopPalette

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
