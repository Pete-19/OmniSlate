package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.zIndex
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.game.model.formatMatchTimer
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.seatAccentColor
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaOnSurfaceVariantDark
import com.omnislate.app.ui.theme.ArenaOutlineVariantDark
import com.omnislate.app.ui.theme.ArenaSurfaceContainerDark
import com.omnislate.app.ui.theme.ArenaSurfaceDark
import com.omnislate.app.ui.verticalScrollWithIndicator

@Composable
internal fun TabletopPresence(
    overlays: TabletopOverlayState,
    matchState: MatchState,
    localPlayer: PlayerState,
    isMultiplayer: Boolean,
    isGuestPeer: Boolean,
    hostSeatId: String?,
    readElapsedSeconds: () -> Long,
    presentPlayerIds: Set<String>,
    onOpenMultiplayerLobby: () -> Unit,
    onRequestSync: () -> Unit
) {
    // Optional non-blocking Player Presence Sheet (opened only when tapping an Away notice/badge)
    if (overlays.showPresenceDialog && isMultiplayer) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(500f)
                .background(Color(0xA6070C16))
                .clickable(
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                ) { overlays.showPresenceDialog = false },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ArenaSurfaceDark,
                border = BorderStroke(1.5.dp, ArenaGold.copy(alpha = 0.7f)),
                shadowElevation = 20.dp,
                modifier = Modifier
                    .widthIn(min = 340.dp, max = 500.dp)
                    .heightIn(max = 360.dp)
                    .clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    ) { /* consume clicks inside card */ }
            ) {
                Column(
                    modifier = Modifier
                        .padding(18.dp)
                        .verticalScrollWithIndicator(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = ArenaIcons.Eye,
                            contentDescription = null,
                            tint = ArenaGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Tabletop Presence (⏱ ${formatMatchTimer(readElapsedSeconds())})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }

                    Text(
                        text = "The match stays live and playable while anyone is away. Returning players automatically re-sync to the current board.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ArenaOnSurfaceVariantDark,
                        textAlign = TextAlign.Center
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        matchState.players.forEach { seat ->
                            val isConceded = seat.playerId in matchState.concededPlayerIds
                            val isPresent = seat.playerId in presentPlayerIds ||
                                seat.playerId == localPlayer.playerId
                            val seatAccent = seatAccentColor(seat.seatColorIndex)
                            val borderTint = when {
                                isConceded -> ArenaOutlineVariantDark
                                isPresent -> ArenaEmerald.copy(alpha = 0.5f)
                                else -> ArenaGold.copy(alpha = 0.55f)
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ArenaSurfaceContainerDark,
                                border = BorderStroke(1.dp, borderTint),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(seatAccent)
                                        )
                                        Text(
                                            text = buildString {
                                                append(seat.name)
                                                if (seat.playerId == localPlayer.playerId) append(" (You)")
                                                else if (seat.playerId == hostSeatId) append(" (Host)")
                                            },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isConceded) ArenaOnSurfaceVariantDark else Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val statusText = when {
                                        isConceded -> "🏳️ Conceded"
                                        isPresent -> "✓ Present"
                                        else -> "⏳ Away"
                                    }
                                    val statusColor = when {
                                        isConceded -> ArenaOnSurfaceVariantDark
                                        isPresent -> ArenaEmerald
                                        else -> ArenaGold
                                    }
                                    ArenaStatusPill(text = statusText, color = statusColor)
                                }
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isGuestPeer) {
                            Button(
                                onClick = {
                                    onRequestSync()
                                    overlays.showPresenceDialog = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ArenaCyan)
                            ) {
                                Text(
                                    text = "Re-Sync with Host",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF041E2B)
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    overlays.showPresenceDialog = false
                                    onOpenMultiplayerLobby()
                                },
                                border = BorderStroke(1.dp, ArenaGold.copy(alpha = 0.65f))
                            ) {
                                Text("Open Lobby", color = ArenaGold)
                            }
                        }

                        Button(
                            onClick = { overlays.showPresenceDialog = false },
                            colors = ButtonDefaults.buttonColors(containerColor = ArenaSurfaceContainerDark)
                        ) {
                            Text("Back to Match", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
