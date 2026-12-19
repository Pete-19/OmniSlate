package com.omnislate.app.ui.tabletop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.MatchState
import com.omnislate.app.game.model.PlayerState
import com.omnislate.app.ui.ARROW_COLOR_PRESETS
import com.omnislate.app.ui.ArenaIcons
import com.omnislate.app.ui.ArenaStatusPill
import com.omnislate.app.ui.TabletopQuickControlsTipBanner
import com.omnislate.app.ui.seatAccentColor
import com.omnislate.app.ui.theme.ArenaCrimson
import com.omnislate.app.ui.theme.ArenaCyan
import com.omnislate.app.ui.theme.ArenaEmerald
import com.omnislate.app.ui.theme.ArenaGold
import com.omnislate.app.ui.theme.ArenaGoldContainer
import com.omnislate.app.ui.theme.ArenaSurfaceDark

@Composable
internal fun BoxScope.TabletopBanners(
    overlays: TabletopOverlayState,
    matchState: MatchState,
    localPlayer: PlayerState,
    isMultiplayer: Boolean,
    isGuestPeer: Boolean,
    isPodMode: Boolean,
    awayPlayers: List<PlayerState>,
    awayBannerSignature: String?,
    isHostCurrentlyAway: Boolean,
    showFirstMatchQuickTip: Boolean,
    onDismissFirstMatchQuickTip: () -> Unit,
    effectiveArrowColor: () -> Long,
    onChooseArrowColor: (Long) -> Unit,
    onDispatchAction: (GameAction) -> Unit,
    onRequestSync: () -> Unit,
    onRestartMatch: () -> Unit,
    onReturnToRoom: () -> Unit,
    requestExitToHome: () -> Unit
) {
    val activeTargetSource = overlays.pendingTargetSourceCard
    val activeAttachSource = overlays.pendingAttachSourceCard
    val activePriorityAlerts = remember(matchState.activePriorityAlerts, matchState.activePriorityAlert) {
        matchState.effectivePriorityAlerts()
    }
    val activeControlRequests = remember(matchState.pendingControlRequests, matchState.pendingControlRequest) {
        matchState.effectiveControlRequests()
    }
    val concedeSignature = remember(matchState.matchId, matchState.concededPlayerIds) {
        if (matchState.concededPlayerIds.isEmpty()) null
        else "${matchState.matchId}:${matchState.concededPlayerIds.sorted().joinToString(",")}"
    }
    val showConcedeBanner = concedeSignature != null && concedeSignature != overlays.dismissedConcedeSignature
    val showAwayNotice = awayBannerSignature != null && awayBannerSignature != overlays.dismissedAwayBannerSignature
    val showQuickControlsTip = showFirstMatchQuickTip &&
        activeTargetSource == null &&
        activeAttachSource == null &&
        activePriorityAlerts.isEmpty() &&
        activeControlRequests.isEmpty() &&
        !showConcedeBanner &&
        !showAwayNotice

    if (activeTargetSource != null ||
        activeAttachSource != null ||
        activePriorityAlerts.isNotEmpty() ||
        activeControlRequests.isNotEmpty() ||
        showConcedeBanner ||
        showAwayNotice ||
        showQuickControlsTip
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp)
        ) {
            if (showQuickControlsTip) {
                TabletopQuickControlsTipBanner(
                    onOpenControls = {
                        onDismissFirstMatchQuickTip()
                        overlays.showHelpModal = true
                    },
                    onDismiss = onDismissFirstMatchQuickTip
                )
            }
            if (showAwayNotice && awayPlayers.isNotEmpty()) {
                TabletopAwayNoticeBanner(
                    awayPlayers = awayPlayers,
                    isHostCurrentlyAway = isHostCurrentlyAway,
                    isGuestPeer = isGuestPeer,
                    onOpenPresence = { overlays.showPresenceDialog = true },
                    onRequestSync = onRequestSync,
                    onDismiss = { overlays.dismissedAwayBannerSignature = awayBannerSignature }
                )
            }
            if (activeTargetSource != null || activeAttachSource != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArenaSurfaceDark.copy(alpha = 0.96f),
                    border = BorderStroke(
                        1.5.dp,
                        if (activeAttachSource != null) ArenaCyan else Color(effectiveArrowColor())
                    ),
                    shadowElevation = 10.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (activeAttachSource != null) ArenaIcons.Link else ArenaIcons.Target,
                            contentDescription = null,
                            tint = if (activeAttachSource != null) ArenaCyan else Color(effectiveArrowColor()),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (activeAttachSource != null) {
                                if (isPodMode) {
                                    "Attach ${activeAttachSource.name}: Tap host • Zoom freely"
                                } else {
                                    "Attach ${activeAttachSource.name}: Tap host permanent"
                                }
                            } else {
                                if (isPodMode) {
                                    "Target from ${activeTargetSource!!.name}: Tap card/Life • Zoom freely"
                                } else {
                                    "Target from ${activeTargetSource!!.name}: Tap card or Life"
                                }
                            },
                            fontSize = 11.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )

                        if (activeTargetSource != null) {
                            val activeColorHex = effectiveArrowColor()
                            ARROW_COLOR_PRESETS.forEach { (hex, _) ->
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(
                                            width = if (activeColorHex == hex) 2.dp else 0.dp,
                                            color = Color.White,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            onChooseArrowColor(hex)
                                        }
                                )
                            }
                        }

                        ArenaStatusPill(
                            text = "Cancel",
                            color = ArenaCrimson,
                            icon = ArenaIcons.Close,
                            onClick = {
                                overlays.pendingTargetSourceCard = null
                                overlays.pendingAttachSourceCard = null
                            }
                        )
                    }
                }
            }

            activePriorityAlerts.forEach { priorityAlert ->
                val senderSeat = matchState.playerById(priorityAlert.senderPlayerId)
                val alertAccent = senderSeat?.let { seatAccentColor(it.seatColorIndex) } ?: ArenaGold
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArenaGoldContainer.copy(alpha = 0.97f),
                    border = BorderStroke(1.5.dp, if (isPodMode) alertAccent else ArenaGold),
                    shadowElevation = 12.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "⚡ ${priorityAlert.senderName}: ${priorityAlert.message}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ArenaGold
                        )
                        ArenaStatusPill(
                            text = "Acknowledge",
                            color = ArenaCyan,
                            onClick = {
                                onDispatchAction(
                                    GameAction.DismissPriorityAlert(
                                        alertId = priorityAlert.alertId,
                                        senderPlayerId = priorityAlert.senderPlayerId
                                    )
                                )
                            }
                        )
                    }
                }
            }

            activeControlRequests.forEach { controlReq ->
                val isController = controlReq.currentControllerId == localPlayer.playerId
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArenaSurfaceDark.copy(alpha = 0.97f),
                    border = BorderStroke(1.5.dp, ArenaCyan),
                    shadowElevation = 12.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        if (isController) {
                            Text(
                                text = "${controlReq.requesterName} requests control of ${controlReq.cardName}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            ArenaStatusPill(
                                text = "Allow",
                                color = ArenaEmerald,
                                onClick = {
                                    onDispatchAction(
                                        GameAction.RespondControlRequest(
                                            responderId = localPlayer.playerId,
                                            accept = true,
                                            requestId = controlReq.requestId
                                        )
                                    )
                                }
                            )
                            ArenaStatusPill(
                                text = "Decline",
                                color = ArenaCrimson,
                                onClick = {
                                    onDispatchAction(
                                        GameAction.RespondControlRequest(
                                            responderId = localPlayer.playerId,
                                            accept = false,
                                            requestId = controlReq.requestId
                                        )
                                    )
                                }
                            )
                        } else {
                            val controllerName = matchState.playerById(controlReq.currentControllerId)?.name ?: "opponent"
                            Text(
                                text = "Waiting for $controllerName to approve control of ${controlReq.cardName}...",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ArenaCyan
                            )
                        }
                    }
                }
            }

            if (showConcedeBanner) {
                TabletopConcedeBanner(
                    players = matchState.players,
                    concededPlayerIds = matchState.concededPlayerIds,
                    isGuestPeer = isGuestPeer,
                    isMultiplayer = isMultiplayer,
                    onReturnToRoomClick = {
                        overlays.pendingConfirm = PendingConfirmation(
                            title = "Return All Players to Room?",
                            message = "Bring everyone back to the Post-Match Game Room to swap decks, sideboard, or adjust rules?",
                            confirmLabel = "Return to Room",
                            confirmColor = ArenaCyan,
                            onConfirm = onReturnToRoom
                        )
                    },
                    onRematchClick = {
                        overlays.pendingConfirm = PendingConfirmation(
                            title = "Start New Game / Rematch?",
                            message = "Reset the board, life totals, and shuffle decks for a fresh match?",
                            confirmLabel = "Start Rematch",
                            confirmColor = ArenaGold,
                            onConfirm = onRestartMatch
                        )
                    },
                    onExitClick = { requestExitToHome() },
                    onHideClick = { overlays.dismissedConcedeSignature = concedeSignature }
                )
            }
        }
    }
}
